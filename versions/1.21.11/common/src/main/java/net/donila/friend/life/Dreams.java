package net.donila.friend.life;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.chat.Reply;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Moment;
import net.donila.friend.errand.Things;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** «Хочу большой дом у озера»: he remembers what the player dreams of and asks about it now and then. */
public final class Dreams implements Part {
    static final int MOST = 5;
    private static final int SHORTEST = 8;
    private static final int LONGEST = 100;
    private static final int FIRST = 3;
    private static final int RAREST = 24;
    private static final double NEAR = 12.0;
    /** «Хочу есть» is not a dream. */
    private static final List<String> NEEDS = List.of("есть", "пить", "спать", "домой", "кушать", "поесть", "отдохнуть", "в туалет");
    private final List<Dream> all = new ArrayList<>();

    /** @param next the day to ask again, @param pause days between the questions, twice as long every time */
    record Dream(String text, long next, int pause) {
    }

    /** @return why not, or an empty string */
    public String remember(String words, long day) {
        String text = ChatText.shorten(words, LONGEST);
        String bare = text.toLowerCase(Locale.ROOT).replaceFirst("^(я )?(хочу|хочется|мечтаю|мечтает|хочет|игрок хочет|игрок мечтает)( о| об)? ", "").replaceAll("[.!]+$", "");
        if (text.length() < SHORTEST || NEEDS.contains(bare)) {
            return "это не мечта, а желание на сейчас";
        }
        if (this.all.stream().anyMatch(one -> one.text().equalsIgnoreCase(text))) {
            return "эту мечту он уже помнит";
        }
        if (this.all.size() >= MOST) {
            return "мечт уже " + MOST + ", сначала надо закрыть какую-нибудь";
        }
        this.all.add(new Dream(text, day + FIRST, FIRST));
        return "";
    }

    /** The one with such words, or the only one. */
    public String close(String words) {
        Dream found = this.all.stream().filter(one -> Things.named(words, one.text())).findFirst().orElse(this.all.size() == 1 ? this.all.get(0) : null);
        this.all.remove(found);
        return found == null ? "" : found.text();
    }

    public List<String> words() {
        return this.all.stream().map(Dream::text).toList();
    }

    /** What he can help with: a house needs wood, a garden needs saplings. */
    static String help(String dream) {
        String text = dream.toLowerCase(Locale.ROOT);
        return text.matches(".*(дом|замок|замк|баш|мост|сарай|корабл|постро|терем|изб).*") ? "рубить_дерево" : text.matches(".*(сад|дерев|рощ|лес|алле).*") ? "посадить_саженцы" : "";
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % 200 != 0 || you == null || you.distanceTo(who) > NEAR || !Life.calm(who) || net.donila.friend.diary.Where.underGround(world, who.blockPosition())) {
            return;
        }
        long day = Life.day(world);
        for (Dream one : List.copyOf(this.all)) {
            if (day < one.next()) {
                continue;
            }
            String deed = help(one.text());
            boolean asked = deed.isEmpty()
                ? who.life().may(day, "мечта", 1) && tells(you, who, one)
                : who.life().proposes(who, you, "мечта", 1, "Помнишь, ты хотел: " + one.text() + "? " + (deed.equals("рубить_дерево") ? "Давай дров на это нарублю?" : "Давай саженцы посажу?"), () -> {
                    BoryaChat.order(you, new Reply.Call(deed, 0, "", "", ""), Moment.of(you));
                    return "";
                });
            if (asked) {
                int pause = Math.min(RAREST, one.pause() * 2);
                this.all.set(this.all.indexOf(one), new Dream(one.text(), day + pause, pause));
                return;
            }
        }
    }

    private static boolean tells(ServerPlayer you, BoryaEntity who, Dream one) {
        who.life().offers(Life.day(who.level()), "мечта", 1);
        BoryaChat.tells(you, who, "Игрок когда-то поделился мечтой: «" + one.text() + "». Спроси, как с этим дела.", "Помнишь, ты хотел: " + one.text() + "? Как оно?", () -> true);
        return true;
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (Dream one : this.all) {
            CompoundTag d = new CompoundTag();
            d.putString("text", one.text());
            d.putLong("next", one.next());
            d.putInt("pause", one.pause());
            list.add(d);
        }
        t.put("dreams", list);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.all.clear();
        t.getListOrEmpty("dreams").compoundStream().limit(MOST).forEach(d -> this.all.add(new Dream(d.getStringOr("text", ""), d.getLongOr("next", 0L), Math.max(1, d.getIntOr("pause", FIRST)))));
    }
}
