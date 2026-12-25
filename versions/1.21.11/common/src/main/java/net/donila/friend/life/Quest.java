package net.donila.friend.life;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Rights;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.mind.Settings;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.task.OtherWorld;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** The way through the whole game: which goal is next and what it still takes. The mod counts it, so that nobody has to guess. */
public final class Quest implements Part {
    /** Everything edible, whatever it is. */
    static final String FOOD = "#food";
    private static final int OFTEN = 200;
    private static final int EVERY = 3;
    private static final double NEAR = 12.0;
    private static final int EYES = 12;
    private static final int OBSIDIAN = 10;
    /** From here on the blocks of a mineral are counted as nine pieces. */
    private static final int PIECES = 9;

    /** Name, id without the material, ingots. */
    private static final List<Gear> GEAR = List.of(
        new Gear("железная кирка", "pickaxe", 3), new Gear("железный меч", "sword", 2), new Gear("железный шлем", "helmet", 5), new Gear("железный нагрудник", "chestplate", 8),
        new Gear("железные поножи", "leggings", 7), new Gear("железные ботинки", "boots", 4)
    );

    private record Gear(String name, String id, int iron) {
    }

    /** One after another; a goal that is left behind does not come back. */
    public enum Goal {
        IRON("железо и всё из него"),
        DIAMONDS("алмазы и алмазная кирка"),
        NETHER("портал в Ад"),
        RODS("стержни ифритов из крепости в Аду"),
        PEARLS("жемчуг Края, его роняют странники Края"),
        STRONGHOLD("крепость с порталом в Край, дорогу покажут очи Края"),
        DRAGON("дракон Края"),
        ELYTRA("элитры из корабля в городе Края"),
        WITHER("иссушитель"),
        DONE("");

        public final String words;

        Goal(String words) {
            this.words = words;
        }
    }

    /**
     * @param lacks what is to be got first
     * @param makes what can be made right now of what there is
     * @param better what is good to have on the way
     */
    public record Next(Goal goal, List<String> lacks, List<String> makes, List<String> better) {
    }

    /** The farthest goal he has already spoken about, -1 before the first look. */
    private int told = -1;

    /**
     * @param done the advancements of the player, for example {@code story/enter_the_nether}
     * @param has how many of what there is, by the ids of the game without {@code minecraft:}
     */
    static Next next(Set<String> done, Map<String, Integer> has) {
        List<String> lacks = new ArrayList<>();
        List<String> makes = new ArrayList<>();
        List<String> better = new ArrayList<>();
        Goal goal = goal(done, has);
        switch (goal) {
            case IRON -> {
                if (count(has, "stone_pickaxe", "copper_pickaxe", "iron_pickaxe", "diamond_pickaxe", "netherite_pickaxe") == 0) {
                    lacks.add("каменная кирка");
                }
                int need = 0;
                List<String> gear = new ArrayList<>();
                for (Gear one : GEAR) {
                    if (!iron(has, one.id())) {
                        need += one.iron();
                        gear.add(one.name());
                    }
                }
                int short2 = need - count(has, "iron_ingot", "raw_iron", "iron_ore", "deepslate_iron_ore") - PIECES * count(has, "iron_block", "raw_iron_block");
                if (short2 > 0) {
                    lacks.add("железо — " + short2);
                    better.addAll(gear);
                } else {
                    makes.addAll(gear);
                }
            }
            case DIAMONDS -> {
                if (!iron(has, "pickaxe")) {
                    lacks.add("железная кирка");
                }
                int diamonds = count(has, "diamond") + PIECES * count(has, "diamond_block");
                if (diamonds < 3) {
                    lacks.add("алмазы — " + (3 - diamonds));
                } else {
                    makes.add("алмазная кирка");
                }
                want(better, has, "факелы", 16, "torch");
                want(better, has, "еда", 8, FOOD);
            }
            case NETHER -> {
                want(lacks, has, "обсидиан", OBSIDIAN, "obsidian");
                if (count(has, "flint_and_steel", "fire_charge") == 0) {
                    if (count(has, "flint") > 0 && count(has, "iron_ingot") > 0) {
                        makes.add("огниво");
                    } else {
                        lacks.add("огниво");
                    }
                }
                if (count(has, "golden_helmet", "golden_chestplate", "golden_leggings", "golden_boots") == 0) {
                    better.add("что-нибудь золотое из брони, чтобы не злить пиглинов");
                }
                want(better, has, "еда", 16, FOOD);
            }
            case RODS -> {
                lacks.add("стержни ифритов — " + (EYES - powder(has) + 1) / 2);
                shoots(better, has);
                want(better, has, "щит", 1, "shield");
                want(better, has, "еда", 16, FOOD);
            }
            case PEARLS -> {
                want(lacks, has, "жемчуг Края", EYES - count(has, "ender_eye"), "ender_pearl");
                want(better, has, "еда", 16, FOOD);
            }
            case STRONGHOLD -> {
                if (count(has, "ender_eye") < EYES) {
                    makes.add("очи Края — " + (EYES - count(has, "ender_eye")));
                }
                want(better, has, "еда", 16, FOOD);
                want(better, has, "факелы", 32, "torch");
            }
            case DRAGON -> {
                shoots(lacks, has);
                want(better, has, "блоки для столбов", 64, "cobblestone", "cobbled_deepslate", "dirt", "netherrack", "end_stone");
                want(better, has, "зелья лечения", 2, "potion:healing", "potion:strong_healing", "splash_potion:healing", "splash_potion:strong_healing");
                want(better, has, "еда", 16, FOOD);
            }
            case ELYTRA -> {
                want(lacks, has, "жемчуг Края", 1, "ender_pearl");
                want(better, has, "блоки для мостов", 64, "cobblestone", "cobbled_deepslate", "dirt", "netherrack", "end_stone");
                want(better, has, "еда", 16, FOOD);
            }
            case WITHER -> {
                want(lacks, has, "черепа скелетов-иссушителей", 3, "wither_skeleton_skull");
                want(lacks, has, "песок или почва душ", 4, "soul_sand", "soul_soil");
                shoots(better, has);
                want(better, has, "зелья лечения", 2, "potion:healing", "potion:strong_healing", "splash_potion:healing", "splash_potion:strong_healing");
            }
            case DONE -> {
            }
        }
        return new Next(goal, List.copyOf(lacks), List.copyOf(makes), List.copyOf(better));
    }

    private static Goal goal(Set<String> done, Map<String, Integer> has) {
        boolean nether = done.contains("story/enter_the_nether");
        // Those who have been there have already used up what it took.
        boolean stronghold = done.contains("story/follow_ender_eye") || done.contains("story/enter_the_end");
        boolean pickaxe = count(has, "diamond_pickaxe", "netherite_pickaxe") > 0 || count(has, "obsidian") >= OBSIDIAN;
        if (!nether && !stronghold) {
            if (!pickaxe && !done.contains("story/mine_diamond") && GEAR.stream().anyMatch(one -> !iron(has, one.id()))) {
                return Goal.IRON;
            }
            return pickaxe ? Goal.NETHER : Goal.DIAMONDS;
        }
        if (!stronghold) {
            return powder(has) < EYES ? Goal.RODS : count(has, "ender_eye", "ender_pearl") < EYES ? Goal.PEARLS : Goal.STRONGHOLD;
        }
        return !done.contains("end/kill_dragon") ? Goal.DRAGON : !done.contains("end/elytra") ? Goal.ELYTRA : !done.contains("nether/summon_wither") ? Goal.WITHER : Goal.DONE;
    }

    /** Powder for the eyes, those that are ready and what is still in the rods included. */
    private static int powder(Map<String, Integer> has) {
        return count(has, "ender_eye", "blaze_powder") + 2 * count(has, "blaze_rod");
    }

    private static boolean iron(Map<String, Integer> has, String id) {
        return count(has, "iron_" + id, "diamond_" + id, "netherite_" + id) > 0;
    }

    private static void shoots(List<String> to, Map<String, Integer> has) {
        want(to, has, "лук", 1, "bow", "crossbow");
        want(to, has, "стрелы", 32, "arrow", "spectral_arrow");
    }

    private static void want(List<String> to, Map<String, Integer> has, String name, int need, String... ids) {
        int left = need - count(has, ids);
        if (left > 0) {
            to.add(need == 1 ? name : name + " — " + left);
        }
    }

    private static int count(Map<String, Integer> has, String... ids) {
        int all = 0;
        for (String id : ids) {
            all += has.getOrDefault(id, 0);
        }
        return all;
    }

    /** What he offers to do himself. Into the other worlds he goes only when he is called. */
    private static String share(Next next, boolean mines) {
        return switch (next.goal()) {
            case IRON, DIAMONDS -> !next.makes().isEmpty() && next.lacks().isEmpty() ? "Скажи, и я сделаю" : mines ? "Могу сам сходить в шахту, только скажи" : "Открой мне навык шахты на K, и я помогу копать";
            case NETHER, RODS -> "Позовёшь в Ад — пойду с тобой. Страшно, но пойду";
            case PEARLS -> "Странники Края выходят ночью, я буду рядом. Почти рядом";
            case STRONGHOLD -> "Очи Края могу сделать я";
            case DRAGON, ELYTRA -> "Позовёшь в Край — пойду с тобой. Только не к самому краю";
            case WITHER -> "Только давай подальше от дома";
            case DONE -> "";
        };
    }

    /** What he says himself. The numbers are exact, so the model does not retell them. */
    static String says(Next next, boolean mines, boolean seesHome) {
        if (next.goal() == Goal.DONE) {
            return "Мы всё главное прошли! Теперь только мечты остались.";
        }
        StringBuilder all = new StringBuilder("Дальше у нас ").append(next.goal().words).append(".");
        part(all, "Не хватает", next.lacks());
        part(all, "Уже можно сделать", next.makes());
        if (next.lacks().isEmpty() && next.makes().isEmpty()) {
            all.append(" Всё нужное есть, можно идти!");
        }
        part(all, next.goal() == Goal.IRON ? "Это на" : "Ещё пригодится", next.better());
        all.append(' ').append(share(next, mines)).append('.');
        return all.append(seesHome ? "" : " Что в сундуках дома, отсюда не вижу.").toString();
    }

    private static void part(StringBuilder all, String title, List<String> what) {
        if (!what.isEmpty()) {
            all.append(' ').append(title).append(": ").append(String.join(", ", what)).append('.');
        }
    }

    public static String says(BoryaEntity who, ServerPlayer you) {
        return says(next(done(you), has(who, you)), OpenSkills.mines2(), seesHome(who));
    }

    /** For the model: the same facts without his manner of speaking. */
    public static String facts(BoryaEntity who, ServerPlayer you) {
        Next next = next(done(you), has(who, you));
        if (next.goal() == Goal.DONE) {
            return "Главные цели игры игрок уже прошёл.";
        }
        StringBuilder all = new StringBuilder("Следующая цель в игре: ").append(next.goal().words).append(".");
        part(all, "Не хватает", next.lacks());
        part(all, "Уже можно сделать", next.makes());
        part(all, next.goal() == Goal.IRON ? "Железо пойдёт на" : "Пригодится", next.better());
        return all.append(seesHome(who) ? " Сундуки дома посчитаны." : " Сундуки дома далеко, что в них, неизвестно.").toString();
    }

    private static boolean seesHome(BoryaEntity who) {
        if (!OtherWorld.top(who.level())) {
            return who.home().primaryHome() == null;
        }
        HomeMemory.Home home = who.home().home();
        return home == null || who.level().hasChunkAt(BlockPos.containing(home.x(), home.lower(), home.z()));
    }

    private static Set<String> done(ServerPlayer you) {
        Set<String> all = new HashSet<>();
        for (String id : List.of("story/mine_diamond", "story/enter_the_nether", "story/follow_ender_eye", "story/enter_the_end", "end/kill_dragon", "end/elytra", "nether/summon_wither")) {
            AdvancementHolder one = you.level().getServer().getAdvancements().get(Identifier.withDefaultNamespace(id));
            if (one != null && you.getAdvancements().getOrStartProgress(one).isDone()) {
                all.add(id);
            }
        }
        return all;
    }

    /** What the player has on him and in the chests of the home, and the materials in the bag of Borya. His own gear is not counted. */
    private static Map<String, Integer> has(BoryaEntity who, ServerPlayer you) {
        Map<String, Integer> all = new HashMap<>(Stock.bag(who));
        add(all, you.getInventory());
        for (BlockPos p : Stock.chests(who, you)) {
            add(all, Box.at(who.level(), p));
        }
        return all;
    }

    private static void add(Map<String, Integer> all, Container box) {
        for (int slot = 0; box != null && slot < box.getContainerSize(); slot++) {
            ItemStack stack = box.getItem(slot);
            if (!stack.isEmpty()) {
                all.merge(Recipes.id(stack), stack.getCount(), Integer::sum);
                if (stack.has(DataComponents.FOOD)) {
                    all.merge(FOOD, stack.getCount(), Integer::sum);
                }
            }
        }
    }

    /** At a new goal he speaks at once, about the old one he reminds now and then. Only the host's way through the game is followed. */
    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || !Settings.get().goals || you == null || Rights.guest(you) || you.distanceTo(who) > NEAR || !Life.free(who)) {
            return;
        }
        int now = next(done(you), has(who, you)).goal().ordinal();
        boolean further = this.told >= 0 && now > this.told;
        if (this.told < 0) {
            this.told = now;
        } else if (further || now == this.told && now != Goal.DONE.ordinal() && Life.day(world) > 0 && who.life().offers(Life.day(world), "цель", EVERY)) {
            this.told = now;
            BoryaChat.tells(you, who, (further ? "Вы с игроком дошли до новой цели в игре. " : "Боря вспомнил, куда вы с игроком идёте в игре. ") + facts(who, you)
                + " Порадуйся или предложи заняться этим, одной-двумя короткими фразами. Числа не меняй.", says(who, you), () -> true);
        }
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        t.putInt("questTold", this.told);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.told = t.getIntOr("questTold", -1);
    }
}
