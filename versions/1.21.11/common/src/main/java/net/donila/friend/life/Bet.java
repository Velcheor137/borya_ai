package net.donila.friend.life;

import java.util.Locale;
import java.util.UUID;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Reply;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Moment;
import net.donila.friend.platform.Mc;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** «Спорим, я больше угля накопаю?»: one at a time, twenty minutes at most, the mod counts. */
public final class Bet implements Part {
    private static final int LONG = 24000;
    private static final int EVERY = 3;
    private static final double NEAR = 12.0;
    private static final int OFTEN = 100;
    /** Nothing new is begun in the last minute, nor towards the night. */
    private static final int LAST = 1200;
    private static final long EVENING = 11000L;
    private Kind kind;
    private UUID whose;
    private int target;
    private String stake = "";
    private int left;
    private int his;
    private int yours;
    /** He has won and waits for the stake since this day. */
    private long owed = -1L;
    /** The player has given him something else to do, or it does not work out: he does not go on by himself. */
    private boolean rests;

    public enum Kind {
        ORE("руда", "накопает руды", "идти_в_шахту"),
        WOOD("дрова", "нарубит брёвен", "рубить_дерево"),
        MOBS("монстры", "победит монстров", "");

        public final String word;
        final String does;
        final String deed;

        Kind(String word, String does, String deed) {
            this.word = word;
            this.does = does;
            this.deed = deed;
        }

        public static Kind of(String words) {
            String text = words.toLowerCase(Locale.ROOT);
            return text.matches(".*(руд|угл|желез|алмаз|копа|шахт).*") ? ORE : text.matches(".*(дров|дерев|брёв|брев|руб).*") ? WOOD : text.matches(".*(монстр|зомби|враг|скелет|моб|паук).*") ? MOBS : null;
        }
    }

    public boolean goes() {
        return this.kind != null;
    }

    /** @return {@code false} when he cannot do this work now: there is no bet then, and he has said why */
    public boolean begin(BoryaEntity who, ServerPlayer you, Kind kind, int target, String stake) {
        if (!kind.deed.isEmpty()) {
            if (!works(who, you, kind, target)) {
                return false;
            }
            who.flip(Wheel.FOLLOWS, false);
        } else {
            who.life().pact.agree(Pact.ATTACK, "", Life.day(who.level()));
        }
        this.rests = false;
        this.kind = kind;
        this.whose = you.getUUID();
        this.target = Math.max(0, target);
        this.stake = stake.isBlank() ? "рыба" : stake.strip();
        this.left = LONG;
        this.his = who.life().tally.borya(kind);
        this.yours = Tally.player(you, kind);
        return true;
    }

    /** @return whether he has really set about it: tired or in the rain he only answers */
    private static boolean works(BoryaEntity who, ServerPlayer you, Kind kind, int number) {
        return BoryaChat.order(you, new Reply.Call(kind.deed, number, "", "", ""), Moment.of(you))
            && (kind == Kind.WOOD ? who.firewood() != null && who.firewood().go2() : who.ownMine().inTrip() || who.ownMine().preparing());
    }

    /** Whether this button of the wheel is the work of a bet. */
    public static boolean works(String button) {
        return button.startsWith("дерево") || button.startsWith("в_шахту");
    }

    public void rests() {
        this.rests = true;
    }

    /** One tree or one trip is not twenty minutes: while the bet goes on he takes up the same work again. */
    private void goesOn(BoryaEntity who, ServerLevel world, ServerPlayer rival) {
        if (this.kind.deed.isEmpty() || this.rests || this.left < LAST || world.getDayTime() % 24000L > EVENING || !Life.calm(who) || who.waits() || who.switched(Wheel.FOLLOWS)
            || Wheel.nearest2(rival) != who) {
            return;
        }
        this.rests = !works(who, rival, this.kind, this.target == 0 ? 0 : Math.max(1, this.target - who.life().tally.borya(this.kind) + this.his));
    }

    /** @return who has won: 1 — Borya, -1 — the player, 0 — nobody, {@code null} while it goes on */
    static Integer winner(int his, int yours, int target, boolean over) {
        if (!over && (target == 0 || his < target && yours < target)) {
            return null;
        }
        return Integer.compare(his, yours);
    }

    public String words(BoryaEntity who, ServerPlayer you) {
        if (this.kind == null || !you.getUUID().equals(this.whose)) {
            return "";
        }
        return "Спор: кто больше " + this.kind.does + (this.target > 0 ? ", до " + this.target : "") + ". У Бори " + (who.life().tally.borya(this.kind) - this.his) + ", у игрока " + (Tally.player(you, this.kind) - this.yours)
            + ", осталось минут " + Math.ceilDiv(this.left, 1200) + ", ставка: " + this.stake;
    }

    /** The player has given him something: the debt is paid. */
    public void given() {
        this.owed = -1L;
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0) {
            return;
        }
        if (this.kind == null) {
            this.idle(who, world, you);
            return;
        }
        // While the player is out of the world the time stands still.
        if (!(world.getServer().getPlayerList().getPlayer(this.whose) instanceof ServerPlayer rival)) {
            return;
        }
        this.left -= OFTEN;
        int b = who.life().tally.borya(this.kind) - this.his;
        int p = Tally.player(rival, this.kind) - this.yours;
        Integer won = winner(b, p, this.target, this.left <= 0);
        if (won == null) {
            this.goesOn(who, world, rival);
            return;
        }
        String score = "у Бори " + b + ", у игрока " + p;
        String what = this.kind.does;
        this.kind = null;
        if (won > 0) {
            this.owed = Life.day(world);
            BoryaChat.tells(rival, who, "Спор окончен, кто больше " + what + ": " + score + ". Боря выиграл, ставка: " + this.stake + ". Порадуйся и напомни про ставку.", "Я выиграл! " + b + " против " + p + ". С тебя: " + this.stake + ".", () -> true);
        } else if (won < 0) {
            boolean pays = Errands.give(rival, who, this.stake, 1) || Errands.give(rival, who, "еда", 1);
            BoryaChat.tells(rival, who, "Спор окончен, кто больше " + what + ": " + score + ". Боря проиграл" + (pays ? " и несёт ставку." : ", а отдать ему нечего."), "Ладно, ты выиграл. " + p + " против " + b + "." + (pays ? " Держи." : " Потом отдам."), () -> true);
        } else {
            BoryaChat.report(rival, who, "Ничья! По " + b + ".", "Спор окончен вничью: " + score);
        }
        who.life().closer(who, rival, "спор", 1);
        who.life().day.add("спорили, кто больше " + what + ": " + score, true);
    }

    private void idle(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        long day = Life.day(world);
        if (you == null || you.distanceTo(who) > NEAR || !Life.calm(who)) {
            return;
        }
        if (this.owed >= 0L && day > this.owed) {
            this.owed = -1L;
            who.life().nature.moves(Nature.Trait.GRUMBLE, 0.2);
            BoryaChat.report(you, who, "А ставка где? Спорили же. Ну и ладно.", "Игрок так и не отдал проигранную ставку, Боря немного обижен");
            return;
        }
        Tally tally = who.life().tally;
        long time = world.getDayTime() % 24000L;
        if (time < 1000L || time > 4000L || day % EVERY != 0L || !who.life().mayOffer(day, "спор", EVERY)) {
            return;
        }
        Kind can = tally.ores > 0 && BoryaChat.may(you, who, Kind.ORE.deed) ? Kind.ORE : tally.logs > 0 && BoryaChat.may(you, who, Kind.WOOD.deed) ? Kind.WOOD : null;
        if (can == null) {
            return;
        }
        who.life().proposes(who, you, "спор", EVERY, "Спорим на рыбку, я за двадцать минут больше тебя " + (can == Kind.ORE ? "руды накопаю" : "дров нарублю") + "?", () -> this.begin(who, you, can, 0, "рыба") ? "По рукам!" : "");
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag b = new CompoundTag();
        if (this.kind != null) {
            b.putString("kind", this.kind.name());
            Mc.putUUID(b, "whose", this.whose);
        }
        b.putInt("target", this.target);
        b.putString("stake", this.stake);
        b.putInt("left", this.left);
        b.putInt("his", this.his);
        b.putInt("yours", this.yours);
        b.putLong("owed", this.owed);
        t.put("bet", b);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag b = t.getCompoundOrEmpty("bet");
        this.kind = Mc.hasUUID(b, "whose") ? Kind.valueOf(b.getStringOr("kind", "ORE")) : null;
        this.whose = this.kind == null ? null : Mc.getUUID(b, "whose");
        this.target = b.getIntOr("target", 0);
        this.stake = b.getStringOr("stake", "");
        this.left = b.getIntOr("left", 0);
        this.his = b.getIntOr("his", 0);
        this.yours = b.getIntOr("yours", 0);
        this.owed = b.getLongOr("owed", -1L);
    }
}
