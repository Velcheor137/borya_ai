package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.donila.friend.box.Box;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Planner;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.errand.Moment;
import net.donila.friend.home.OwnChests;
import net.donila.friend.task.CraftsForYou;
import net.donila.friend.task.Treasures;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;

/** «Сделай мне …» and his own chests. */
final class CraftDeeds {
    private CraftDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        return switch (deed) {
            case MAKE -> make(player, borya, reply.call());
            case YOUR_CHEST -> chest(player, borya, moment, true);
            case NOT_YOUR_CHEST -> chest(player, borya, moment, false);
            case STASH -> stash(player, borya, reply);
            default -> throw new IllegalArgumentException(deed.name());
        };
    }

    /** The model names the thing by its id in the game or by the name in the player's language; an empty string when there is no such thing. */
    static String thing(ServerLevel world, String words) {
        String id = words.strip().toLowerCase(Locale.ROOT).replace(' ', '_').replaceFirst("^minecraft:", "");
        if (Recipes.makes(world, id) || Recipes.item(id) != Items.AIR) {
            return id;
        }
        Item item = ItemNames.find(words, one -> Recipes.makes(world, one));
        return item != null ? Recipes.id(item) : Recipes.potion(world, words);
    }

    /** «Дверь», «забор», «кровать»: any wood and any colour will do. */
    private static List<String> kinds(ServerLevel world, String words) {
        return ItemNames.kinds(words, one -> Recipes.makes(world, one)).stream().map(Recipes::id).toList();
    }

    /** An order that waits for materials is dropped only by the one who made it or by the host. */
    static boolean mayReplace(ServerPlayer player, BoryaEntity borya) {
        CraftOrder now = borya.life().craft;
        return now == null || !Rights.guest(player) || now.whose.equals(player.getUUID());
    }

    private static Deeds.Outcome make(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        ServerLevel world = (ServerLevel)borya.level();
        List<String> kinds = kinds(world, call.choice());
        String id = kinds.isEmpty() ? thing(world, call.choice()) : CraftsForYou.choose(borya, player, kinds, Math.max(1, call.number()), false);
        if (id.isEmpty()) {
            return Deeds.refuse(player, borya, "Не пойму, что сделать. Как эта вещь называется?", "Не сделано: непонятно, какую вещь делать");
        }
        String name = Recipes.name(id);
        if (!Recipes.makes(world, id)) {
            return Deeds.refuse(player, borya, name + "? Такое не делают, такое находят.", "Не сделано: рецепта «" + name + "» нет");
        }
        CraftOrder now = borya.life().craft;
        if (now != null && !now.waits() && !now.cancelled) {
            return Deeds.refuse(player, borya, "Я ещё прошлое не доделал: " + Recipes.name(now.what) + ".", "Не сделано: он уже мастерит " + Recipes.name(now.what));
        }
        if (!mayReplace(player, borya)) {
            return Deeds.refuse(player, borya, "Я уже обещал сделать " + Recipes.name(now.what) + ", жду материалы.", "Не сделано: Боря ждёт материалы для другого игрока");
        }
        String how = call.text().toLowerCase(Locale.ROOT);
        CraftOrder order = new CraftOrder(player.getUUID(), id, Math.max(1, call.number()),
            how.contains("себе") ? CraftOrder.To.KEEP : how.contains("сундук") ? CraftOrder.To.CHEST : CraftOrder.To.GIVE);
        order.kinds.addAll(kinds);
        if (now != null) {
            // The table he has put up for the order that waits belongs to the new one now.
            order.table = now.table;
            order.oven = now.oven;
            order.stands.addAll(now.stands);
        }
        Planner.Plan plan = CraftsForYou.plan(borya, player, id, order.number, false);
        if (!plan.ready()) {
            Planner.Plan dear = CraftsForYou.plan(borya, player, id, order.number, true);
            Map<String, Integer> spent = new LinkedHashMap<>(dear.take());
            spent.keySet().retainAll(CraftOrder.PRECIOUS);
            // Whoever brings diamonds for a pickaxe after «не хватает» has agreed to spend them.
            order.precious = !spent.isEmpty() || dear.missing().keySet().stream().anyMatch(CraftOrder.PRECIOUS::contains);
            if (!spent.isEmpty() && Rights.guest(player)) {
                return Deeds.refuse(player, borya, "На это уйдёт " + CraftOrder.words(spent) + ". Это пусть хозяин мира решает.", "Не сделано: ценное тратит только хозяин мира");
            }
            if (!spent.isEmpty()) {
                return MoreDeeds.ask(player, borya, "На это уйдёт " + CraftOrder.words(spent) + ". Делать?", () -> begin(player, borya, order, name, dear));
            }
            return begin(player, borya, order, name, dear);
        }
        return begin(player, borya, order, name, plan);
    }

    private static Deeds.Outcome begin(ServerPlayer player, BoryaEntity borya, CraftOrder order, String name, Planner.Plan plan) {
        String many = name + (order.number > 1 ? " ×" + order.number : "");
        if (!plan.ready()) {
            Map<String, Integer> lacks = CraftsForYou.lacks(borya, player, plan, order.what, order.number);
            String missing = order.lacks(lacks);
            order.waitTo = borya.level().getGameTime() + CraftOrder.WAITS;
            borya.life().craft = order;
            borya.refusals().add(Deed.MAKE.id, "для «" + many + "» не хватает: " + missing, borya.level().getGameTime());
            return Deeds.say(player, borya, "Не хватает: " + missing + "." + advice(plan.missing()) + " Принесёшь — сразу сделаю.",
                "Боря ждёт материалы для «" + many + "»" + (order.kinds.isEmpty() ? "" : " (порода и цвет любые)") + ", не хватает: " + missing);
        }
        borya.life().craft = order;
        BoryaChat.buttons(player, BoryaChat.STOP);
        return Deeds.say(player, borya, plan.steps().size() > 1 ? "Сделаю! Сначала " + Recipes.name(plan.steps().get(0).way().makes()) + ", а там и всё остальное." : "Сейчас сделаю!",
            "Боря взялся сделать «" + many + "»: " + CraftOrder.words(plan));
    }

    /** What he can bring himself when he is asked. */
    private static String advice(Map<String, Integer> missing) {
        if (missing.keySet().stream().anyMatch(id -> id.endsWith("_log") || id.endsWith("_planks") || id.endsWith("_stem"))) {
            return " За деревом могу сходить, только скажи.";
        }
        return missing.keySet().stream().anyMatch(id -> id.startsWith("raw_") || List.of("coal", "redstone", "lapis_lazuli", "diamond", "cobblestone").contains(id))
            ? " Могу сходить в шахту, только скажи." : "";
    }

    /** The recipe for «узнать»: what is needed, by which steps, and what is not there. */
    static String recipe(ServerPlayer player, BoryaEntity borya, String words) {
        ServerLevel world = (ServerLevel)borya.level();
        List<String> kinds = kinds(world, words);
        String id = kinds.isEmpty() ? thing(world, words) : CraftsForYou.choose(borya, player, kinds, 1, true);
        if (!Recipes.makes(world, id)) {
            return "Рецепта «" + words + "» Боря не знает: такую вещь не делают ни в руках, ни на одном станке.";
        }
        Planner.Plan plan = CraftsForYou.plan(borya, player, id, 1, true);
        List<String> lines = new ArrayList<>();
        lines.add(Recipes.name(id) + ", как сделать из того, что есть в мешке Бори и в сундуках: " + CraftOrder.words(plan) + ".");
        lines.add(plan.ready() ? "Всё для этого есть." : "Не хватает: " + CraftOrder.words(CraftsForYou.lacks(borya, player, plan, id, 1)) + ".");
        return String.join("\n", lines);
    }

    static String order(BoryaEntity borya) {
        CraftOrder o = borya.life().craft;
        if (o == null || o.cancelled) {
            return "";
        }
        return "Боря делает по просьбе игрока: " + Recipes.name(o.what) + " ×" + o.number + ", готово " + Math.min(o.made, o.number)
            + (o.waits() ? ", ждёт материалы" : o.furnace != null ? ", сейчас готовится " + Recipes.name(o.hot) : "") + ".";
    }

    private static Deeds.Outcome chest(ServerPlayer player, BoryaEntity borya, Moment moment, boolean his) {
        ServerLevel world = (ServerLevel)borya.level();
        BlockPos look = moment.look();
        boolean box = look != null && (world.getBlockState(look).getBlock() instanceof ChestBlock || world.getBlockState(look).getBlock() instanceof BarrelBlock);
        if (!box) {
            return Deeds.refuse(player, borya, "Какой? Посмотри на него.", "Не сделано: игрок не смотрит на сундук");
        }
        OwnChests own = OwnChests.of(world);
        if (!his) {
            boolean was = own.remove(look) | Box.half(world, look).stream().map(own::remove).reduce(false, Boolean::logicalOr);
            return was ? Deeds.say(player, borya, "Ладно, теперь он общий.", "Сундук больше не личный")
                : Deeds.refuse(player, borya, "Да он и так не мой.", "Не сделано: этот сундук и так не его");
        }
        if (OwnChests.is(world, look)) {
            return Deeds.say(player, borya, "Так он и так мой!", "Это уже его сундук");
        }
        if (Box.inside(world, look) == null) {
            return Deeds.refuse(player, borya, "Этот какой-то подозрительный.", "Не сделано: сундук с ловушкой или не открывается");
        }
        if (!own.add(look)) {
            return Deeds.refuse(player, borya, "Куда мне столько сундуков!", "Не сделано: личных сундуков уже " + OwnChests.MOST);
        }
        // What lies there already is a present too: he goes and looks.
        return Deeds.say(player, borya, "Мой? Правда мой? Ура!", "У Бори появился личный сундук: туда он носит находки, а что туда положит игрок, возьмёт себе");
    }

    private static Deeds.Outcome stash(ServerPlayer player, BoryaEntity borya, Reply reply) {
        if (OwnChests.of((ServerLevel)borya.level()).all().isEmpty()) {
            return Deeds.refuse(player, borya, "А у меня нет своего сундука. Подаришь?", "Не сделано: личного сундука у него нет, его можно подарить словами «это твой сундук», глядя на сундук");
        }
        String what = reply.call().choice();
        if (!Box.has(borya.bag(), net.donila.friend.errand.Errands.mayGive(what))) {
            return Deeds.refuse(player, borya, "Такого у меня нет.", "Не сделано: такого в мешке нет");
        }
        borya.life().stash = what;
        return Deeds.say(player, borya, Deeds.spoken(reply, "Спрячу к себе!"), Deed.STASH.event);
    }

    /** What lies in his chests and where it comes from. */
    static List<String> finds(BoryaEntity borya) {
        List<String> lines = new ArrayList<>();
        for (OwnChests.One one : OwnChests.of((ServerLevel)borya.level()).all()) {
            one.content().forEach((what, n) -> lines.add(what + (n > 1 ? " ×" + n : "")
                + one.finds().stream().filter(find -> find.what().equals(what)).findFirst().map(find -> ", день " + (find.day() + 1) + (find.place().isEmpty() ? "" : ", " + find.place())).orElse("")));
        }
        return lines;
    }

    static String findsWords(BoryaEntity borya) {
        int boxes = OwnChests.of((ServerLevel)borya.level()).all().size();
        if (boxes == 0) {
            return "Личного сундука у Бори нет.";
        }
        List<String> finds = finds(borya);
        return "Личных сундуков у Бори: " + boxes + ". Там " + (finds.isEmpty() ? "пусто" : "лежит: " + String.join("; ", finds.subList(0, Math.min(30, finds.size())))) + ".";
    }

    static boolean cancel(BoryaEntity borya) {
        CraftOrder o = borya.life().craft;
        if (o == null || o.cancelled) {
            return false;
        }
        if (o.table == null && o.oven == null && o.furnace == null) {
            borya.life().craft = null;
        } else {
            o.cancelled = true;
        }
        return true;
    }
}
