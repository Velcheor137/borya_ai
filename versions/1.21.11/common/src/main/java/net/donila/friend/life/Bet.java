package net.donila.friend.life;

import java.util.Locale;
import java.util.UUID;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Reply;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Moment;
import net.donila.friend.platform.Mc;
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
    private Kind kind;
    private UUID whose;
    private int target;
    private String stake = "";
    private int left;
    private int his;
    private int yours;
    /** He has won and waits for the stake since this day. */
    private long owed = -1L;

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

    public void begin(BoryaEntity who, ServerPlayer you, Kind kind, int target, String stake) {
        this.kind = kind;
        this.whose = you.getUUID();
        this.target = Math.max(0, target);
        this.stake = stake.isBlank() ? "рыба" : stake.strip();
        this.left = LONG;
        this.his = who.life().tally.borya(kind);
        this.yours = Tally.player(you, kind);
        if (!kind.deed.isEmpty()) {
            BoryaChat.order(you, new Reply.Call(kind.deed, target, "", "", ""), Moment.of(you));
        }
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
        Kind can = tally.ores > 0 ? Kind.ORE : tally.logs > 0 ? Kind.WOOD : null;
        if (can == null || time < 1000L || time > 4000L || day % EVERY != 0L) {
            return;
        }
        who.life().proposes(who, you, "спор", EVERY, "Спорим на рыбку, я за двадцать минут больше тебя " + (can == Kind.ORE ? "руды накопаю" : "дров нарублю") + "?", () -> {
            this.begin(who, you, can, 0, "рыба");
            return "По рукам!";
        });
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
