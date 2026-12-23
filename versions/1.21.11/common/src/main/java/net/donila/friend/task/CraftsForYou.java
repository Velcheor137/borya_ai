package net.donila.friend.task;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Planner;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.home.OwnChests;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Makes what the player has asked for, the whole way from raw materials. After every step the plan is made anew from what there
 * really is, so nothing breaks when the player takes something out of the chest or helps him.
 */
public final class CraftsForYou implements Task {
    static final int RANK = 11;
    private static final int LOOK_EVERY = 100;
    private static final int WALK_LONG = 900;
    private static final int KNOCK_EACH = 7;
    private static final int KNOCKS = 3;
    private static final int STACK = 64;
    private static final double CLOSE = 2.3;
    private static final String TABLE = "crafting_table";
    private static final String OVEN = "furnace";

    private enum Act {
        THINK, FETCH, HAND, TABLE, PUT, TAKE, TIDY
    }

    private final ToTheChest toChest = new ToTheChest();
    private final Parcel feet = new Parcel();
    private final Set<BlockPos> bad = new HashSet<>();
    private CraftOrder order;
    private Act act = Act.THINK;
    private Planner.Step step;
    private Map<String, Integer> fuel = Map.of();
    private Map<String, Integer> fetch = Map.of();
    private BlockPos at;
    private int since;
    private int knocks;
    private long lookIn;
    private boolean ended;

    @Override
    public String name() {
        return "мастерит по просьбе";
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public String doing() {
        return this.order == null ? "" : ItemNames.name(Recipes.item(this.order.what)) + (this.order.number > 1 ? " ×" + this.order.number : "");
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок попросил это сделать";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        CraftOrder now = who.life().craft;
        if (now == null || who.errand() != null || who.isSleeping() || who.inFaint() || you(who, now) == null) {
            return false;
        }
        if (now != this.order) {
            this.order = now;
            this.bad.clear();
            this.lookIn = 0L;
        }
        long time = who.level().getGameTime();
        if (now.cancelled) {
            return true;
        }
        if (now.furnace != null) {
            // While it is smelting he lives his own life.
            return time >= now.hotTo;
        }
        if (!now.waits()) {
            return true;
        }
        if (time < this.lookIn) {
            return false;
        }
        this.lookIn = time + LOOK_EVERY;
        return time >= now.waitTo || plan(who, you(who, now), now.what, now.number - now.made, now.precious).ready();
    }

    private static ServerPlayer you(BoryaEntity who, CraftOrder o) {
        return who.level() instanceof ServerLevel world && world.getPlayerByUUID(o.whose) instanceof ServerPlayer you && you.isAlive()
            && you.distanceTo(who) <= DoesErrand.YOU_FAR ? you : null;
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.go(Act.THINK, null, who);
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || who.life().craft != this.order || who.errand() != null || who.isSleeping() || you(who, this.order) == null;
    }

    @Override
    public void end(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world && this.act == Act.FETCH) {
            this.toChest.closes2(world);
        }
        if (this.at != null) {
            Gaze.release2(who, Vec3.atCenterOf(this.at));
        }
        who.stop();
    }

    private void go(Act next, BlockPos where, BoryaEntity who) {
        this.act = next;
        this.at = where;
        this.since = who.tickCount;
        this.knocks = 0;
        this.feet.reset();
    }

    @Override
    public void tick(BoryaEntity who) {
        ServerPlayer you = you(who, this.order);
        if (you == null || !(who.level() instanceof ServerLevel world)) {
            return;
        }
        switch (this.act) {
            case THINK -> this.thinks(who, world, you);
            case FETCH -> {
                ToTheChest.Result result = this.toChest.tick(world, who, box -> this.fetches(who, box));
                if (result == ToTheChest.Result.READY) {
                    this.go(Act.THINK, null, who);
                } else if (result == ToTheChest.Result.NOT_STEPPED_TO) {
                    this.bad.add(this.toChest.chest());
                    this.go(Act.THINK, null, who);
                }
            }
            case HAND -> {
                if (this.knocked(who, world, null)) {
                    this.makes(who, world);
                }
            }
            case TABLE -> {
                if (!world.getBlockState(this.at).is(Blocks.CRAFTING_TABLE)) {
                    this.go(Act.THINK, null, who);
                } else if (this.comes(who, world) && this.knocked(who, world, this.at)) {
                    this.makes(who, world);
                }
            }
            case PUT -> {
                if (!Furnace.free(world, this.at)) {
                    this.go(Act.THINK, null, who);
                } else if (this.comes(who, world)) {
                    this.puts(who, world, you);
                }
            }
            case TAKE -> {
                if (Furnace.there(world, this.at) == null) {
                    this.order.furnace = null;
                    this.go(Act.THINK, null, who);
                } else if (this.comes(who, world)) {
                    this.takes(who, world);
                }
            }
            case TIDY -> {
                if (this.comes(who, world)) {
                    if (this.at.equals(this.order.table)) {
                        WoodenThings.tookAwayCraftingTable(who, world, this.at);
                    } else {
                        Furnace.tookAway(who, world, this.at);
                    }
                    this.forgets(this.at);
                    this.go(Act.THINK, null, who);
                }
            }
        }
    }

    private void forgets(BlockPos own) {
        this.order.table = own.equals(this.order.table) ? null : this.order.table;
        this.order.oven = own.equals(this.order.oven) ? null : this.order.oven;
    }

    /** What to do next, from what there is now. */
    private void thinks(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        CraftOrder o = this.order;
        long time = world.getGameTime();
        if (o.furnace != null) {
            if (time >= o.hotTo || o.cancelled) {
                this.go(Act.TAKE, o.furnace, who);
            } else {
                this.ended = true;
            }
            return;
        }
        if (o.cancelled || o.made >= o.number) {
            BlockPos own = o.table != null ? o.table : o.oven;
            if (own != null) {
                boolean stands = own.equals(o.table) ? world.getBlockState(own).is(Blocks.CRAFTING_TABLE) : Furnace.there(world, own) != null;
                if (stands && !this.bad.contains(own)) {
                    this.go(Act.TIDY, own, who);
                } else {
                    this.forgets(own);
                }
                return;
            }
            who.life().craft = null;
            this.ended = true;
            if (!o.cancelled) {
                this.gives(who, world, you);
            }
            return;
        }

        Planner planner = Recipes.planner(world, who.memories().favouriteWood(o.whose));
        Map<String, Integer> stock = Stock.all(who, you, o.precious);
        Planner.Plan plan = planner.plan(o.what, o.number - o.made, stock);
        if (!plan.known()) {
            this.fails(who, you, "Я такого делать не умею.", "Крафт: рецепта нет");
            return;
        }
        Set<String> reserved = new HashSet<>(plan.take().keySet());
        // A table for the furnace, planks for the table: each station is made first when there is none.
        for (int i = 0; i < 3 && plan.missing().isEmpty(); i++) {
            Planner.Station station = plan.steps().get(0).way().station();
            String need = station == Planner.Station.TABLE && this.table(who, world) == null ? TABLE
                : station == Planner.Station.FURNACE && this.oven(who, world) == null ? OVEN : "";
            if (need.isEmpty() || Stock.bag(who).getOrDefault(need, 0) > 0) {
                break;
            }
            Map<String, Integer> rest = new HashMap<>(stock);
            if (rest.getOrDefault(need, 0) > 0) {
                plan = new Planner.Plan(plan.steps(), Map.of(need, 1), Map.of(), Map.of(), true);
                break;
            }
            plan.take().forEach((item, n) -> rest.merge(item, -n, Integer::sum));
            plan = planner.plan(need, 1, rest);
            reserved.addAll(plan.take().keySet());
        }
        o.reserved = reserved;
        if (!plan.missing().isEmpty()) {
            this.waits(who, you, plan.missing());
            return;
        }
        if (o.waits()) {
            o.waitTo = 0L;
            BoryaChat.report(you, who, "О, теперь хватает. Делаю.", "Материалов для крафта теперь хватает, Боря продолжил");
        }

        Map<String, Integer> bag = Stock.bag(who);
        Map<String, Integer> lacks = new LinkedHashMap<>();
        plan.take().forEach((item, n) -> {
            if (bag.getOrDefault(item, 0) < n) {
                lacks.put(item, n - bag.getOrDefault(item, 0));
            }
        });
        if (!lacks.isEmpty()) {
            this.sendsForThings(who, world, you, lacks);
            return;
        }

        this.step = plan.steps().get(0);
        this.fuel = plan.fuel();
        switch (this.step.way().station()) {
            case HAND -> this.go(Act.HAND, null, who);
            case TABLE -> {
                BlockPos table = this.table(who, world);
                if (table == null) {
                    table = WoodenThings.whereSetDown(world, who, who.blockPosition());
                    if (table == null || !WoodenThings.setDownCraftingTable(who, world, table)) {
                        this.fails(who, you, "Негде верстак поставить.", "Крафт: негде поставить верстак");
                        return;
                    }
                    o.table = table;
                }
                this.go(Act.TABLE, table, who);
            }
            case FURNACE -> {
                BlockPos oven = this.oven(who, world);
                if (oven == null) {
                    oven = WoodenThings.whereSetDown(world, who, who.blockPosition());
                    if (oven == null || !Furnace.setDown2(who, world, oven)) {
                        this.fails(who, you, "Негде печку поставить.", "Крафт: негде поставить печку");
                        return;
                    }
                    o.oven = oven;
                }
                this.go(Act.PUT, oven, who);
            }
        }
    }

    private BlockPos table(BoryaEntity who, ServerLevel world) {
        if (this.order.table != null && world.getBlockState(this.order.table).is(Blocks.CRAFTING_TABLE)) {
            return this.order.table;
        }
        BlockPos near = WoodenThings.craftingTableNearby(world, who.blockPosition());
        return near == null || this.bad.contains(near) ? null : near;
    }

    private BlockPos oven(BoryaEntity who, ServerLevel world) {
        if (this.order.oven != null && Furnace.free(world, this.order.oven)) {
            return this.order.oven;
        }
        BlockPos near = Furnace.freeNearby(world, who.blockPosition(), who.stockIron().smelter2());
        return near == null || this.bad.contains(near) ? null : near;
    }

    private void sendsForThings(BoryaEntity who, ServerLevel world, ServerPlayer you, Map<String, Integer> lacks) {
        for (BlockPos p : Stock.chests(who, you)) {
            Map<String, Integer> inside = Stock.box(Box.at(world, p));
            if (!this.bad.contains(p) && lacks.keySet().stream().anyMatch(inside::containsKey)) {
                this.fetch = lacks;
                this.go(Act.FETCH, null, who);
                this.toChest.began2(who, p);
                return;
            }
        }
        this.fails(who, you, "До сундука никак не добраться.", "Крафт: материалы в сундуке, до которого не дойти");
    }

    private void fetches(BoryaEntity who, net.minecraft.world.Container box) {
        int moved = 0;
        for (Map.Entry<String, Integer> one : this.fetch.entrySet()) {
            moved += Box.move(box, who.bag(), s -> Stock.plain(s) && Recipes.id(s.getItem()).equals(one.getKey()), one.getValue());
        }
        if (moved == 0) {
            // The bag is full, or somebody has just taken it.
            this.bad.add(this.toChest.chest());
        }
    }

    private void waits(BoryaEntity who, ServerPlayer you, Map<String, Integer> missing) {
        long time = who.level().getGameTime();
        this.ended = true;
        String words = CraftOrder.words(missing);
        if (!this.order.waits()) {
            this.order.waitTo = time + CraftOrder.WAITS;
            who.refusals().add("сделать_вещь", "не хватает: " + words, time);
            BoryaChat.report(you, who, "Не хватает: " + words + ". Положи в сундук или дай мне, я подожду.", "Для крафта не хватает: " + words);
        } else if (time >= this.order.waitTo) {
            this.fails(who, you, "Так и не дождался: " + words + ". Потом попроси ещё раз.", "Крафт: не дождался материалов: " + words);
        }
    }

    private void fails(BoryaEntity who, ServerPlayer you, String said, String event) {
        McFriend.LOGGER.info("Боря: крафт {} — не вышло: {}", this.order.what, event);
        who.refusals().add("сделать_вещь", event.replaceFirst("^[^:]*: ", ""), who.level().getGameTime());
        BoryaChat.report(you, who, said, event);
        BoryaChat.giveUpSteps(you);
        // What he has put up himself still has to be taken away.
        this.order.cancelled = true;
        this.go(Act.THINK, null, who);
    }

    private boolean comes(BoryaEntity who, ServerLevel world) {
        Vec3 centre = Vec3.atCenterOf(this.at);
        if (Math.hypot(who.getX() - centre.x, who.getZ() - centre.z) <= CLOSE && Math.abs(who.getY() - this.at.getY()) < 2.5) {
            if (this.feet.go2(who)) {
                who.stop();
            }
            Gaze.eye3(who, centre);
            return true;
        }
        if (who.tickCount - this.since > WALK_LONG) {
            this.bad.add(this.at);
            if (this.act == Act.TAKE) {
                this.order.furnace = null;
            }
            this.go(Act.THINK, null, who);
            return false;
        }
        this.feet.toward(who, WoodenThings.whereGettingUp(world, who, this.at), centre, 1.5);
        return false;
    }

    private boolean knocked(BoryaEntity who, ServerLevel world, BlockPos where) {
        if (this.knocks == 0) {
            this.since = who.tickCount;
        }
        int past = who.tickCount - this.since;
        if (this.knocks < KNOCKS && past >= this.knocks * KNOCK_EACH) {
            this.knocks++;
            who.swing(InteractionHand.MAIN_HAND);
            world.playSound(null, where == null ? who.blockPosition() : where, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.6F, 0.9F + who.getRandom().nextFloat() * 0.2F);
        }
        return past >= KNOCKS * KNOCK_EACH;
    }

    private void makes(BoryaEntity who, ServerLevel world) {
        Planner.Step now = this.step;
        if (Stock.spend(who, now.uses())) {
            this.order.tools.add(now.way().makes());
            Stock.gain(who, now.way().makes(), now.makes());
            now.way().leaves().forEach((item, n) -> Stock.gain(who, item, n * now.times()));
            world.playSound(null, who.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.3F, 1.5F);
            McFriend.LOGGER.info("Боря: крафт — сделал {} ×{}", now.way().makes(), now.makes());
            if (now.way().makes().equals(this.order.what)) {
                this.order.made += now.makes();
            }
        }
        this.go(Act.THINK, null, who);
    }

    /** One kind at a time and not more than there is fire for; the rest goes in the next time. */
    private void puts(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        AbstractFurnaceBlockEntity furnace = Furnace.there(world, this.at);
        Map.Entry<String, Integer> raw = this.step.uses().entrySet().iterator().next();
        int ticks = Math.max(1, this.step.way().ticks());
        int fire = Furnace.fire(world, furnace);
        String burns = "";
        int pieces = 0;
        int count = Math.min(STACK, raw.getValue());
        int can = Math.min(count, fire / ticks);
        for (String item : this.fuel.keySet()) {
            int one = Recipes.burns(world, Recipes.item(item));
            ItemStack inside = furnace.getItem(Furnace.FUEL);
            if (one <= 0 || !inside.isEmpty() && !Recipes.id(inside.getItem()).equals(item)) {
                continue;
            }
            int n = Math.min(Stock.bag(who).getOrDefault(item, 0), Math.min(STACK - inside.getCount(), (Math.max(0, count * ticks - fire) + one - 1) / one));
            int enough = Math.min(count, (fire + n * one) / ticks);
            if (enough > can) {
                can = enough;
                burns = item;
                pieces = n;
            }
        }
        if (can <= 0 || !Stock.spend(who, Map.of(raw.getKey(), can))) {
            // Foreign fuel in the furnace that is not enough: another one is needed.
            this.bad.add(this.at);
            this.go(Act.THINK, null, who);
            return;
        }
        if (!burns.isEmpty() && pieces > 0 && Stock.spend(who, Map.of(burns, pieces))) {
            ItemStack inside = furnace.getItem(Furnace.FUEL);
            furnace.setItem(Furnace.FUEL, new ItemStack(Recipes.item(burns), pieces + inside.getCount()));
        }
        furnace.setItem(Furnace.ENTRANCE, new ItemStack(Recipes.item(raw.getKey()), can));
        furnace.setChanged();
        who.swing(InteractionHand.MAIN_HAND);
        world.playSound(null, this.at, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.5F, 1.3F);
        this.order.furnace = this.at;
        this.order.hot = this.step.way().makes();
        this.order.hotCount = can * this.step.way().count();
        this.order.hotTo = world.getGameTime() + (long)can * ticks + 20L;
        McFriend.LOGGER.info("Боря: крафт — плавлю {} ×{} в {}", raw.getKey(), can, this.at.toShortString());
        if (can > 2 && this.order.to != CraftOrder.To.WORK) {
            BoryaChat.report(you, who, "Поставил плавиться. Это секунд " + can * ticks / 20 + ".", "Боря плавит для крафта: " + ItemNames.name(Recipes.item(this.order.hot)));
        }
        this.go(Act.THINK, null, who);
    }

    private void takes(BoryaEntity who, ServerLevel world) {
        AbstractFurnaceBlockEntity furnace = Furnace.there(world, this.at);
        ItemStack out = furnace.getItem(Furnace.EXIT);
        Item hot = Recipes.item(this.order.hot);
        if (out.is(hot)) {
            int n = Math.min(out.getCount(), this.order.hotCount);
            out.shrink(n);
            Stock.gain(who, this.order.hot, n);
            this.order.hotCount -= n;
            if (this.order.hot.equals(this.order.what)) {
                this.order.made += n;
            }
        }
        ItemStack in = furnace.getItem(Furnace.ENTRANCE);
        boolean burns = Furnace.fire(world, furnace) > 0;
        if (this.order.hotCount > 0 && !in.isEmpty() && burns && !this.order.cancelled) {
            this.order.hotTo = world.getGameTime() + 200L * in.getCount();
        } else {
            if (this.order.hotCount > 0 && !in.isEmpty()) {
                // The fire has gone out, or the work is given up: his things come back.
                Stock.gain(who, Recipes.id(in.getItem()), in.getCount());
                furnace.setItem(Furnace.ENTRANCE, ItemStack.EMPTY);
            }
            if (this.at.equals(this.order.oven) && !furnace.getItem(Furnace.FUEL).isEmpty()) {
                Stock.gain(who, Recipes.id(furnace.getItem(Furnace.FUEL).getItem()), furnace.getItem(Furnace.FUEL).getCount());
                furnace.setItem(Furnace.FUEL, ItemStack.EMPTY);
            }
            this.order.furnace = null;
        }
        furnace.setChanged();
        who.swing(InteractionHand.MAIN_HAND);
        world.playSound(null, who.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.NEUTRAL, 0.3F, 1.2F);
        this.go(Act.THINK, null, who);
    }

    private void gives(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        CraftOrder o = this.order;
        Item item = Recipes.item(o.what);
        String words = ItemNames.name(item) + (o.made > 1 ? " ×" + o.made : "");
        McFriend.LOGGER.info("Боря: крафт — готово: {} ×{}", o.what, o.made);
        String done = "Боря сделал: " + words;
        switch (o.to) {
            case GIVE -> {
                BoryaChat.report(you, who, "Готово! Несу.", done);
                Errands.bring(you, who, item, o.made);
            }
            case CHEST -> {
                String why = Errands.toChest(you, who, ItemNames.name(item), o.made, you.blockPosition());
                BoryaChat.report(you, who, why.isEmpty() ? "Готово! Отнесу в сундук." : "Готово! А сундука рядом нет, пока у меня.", done);
            }
            case WORK -> {
            }
            case KEEP -> {
                Dresses.wear(who, ItemNames.name(item));
                BoryaChat.report(you, who, "Готово. Моё!", done + ", и оставил себе");
            }
            case OWN -> {
                BlockPos bed = who.bed().where();
                BlockPos where = item == Items.CHEST ? WoodenThings.whereSetDown(world, who, bed == null ? who.blockPosition() : bed) : null;
                if (where == null || !Treasures.putUp(who, world, where)) {
                    BoryaChat.report(you, who, "Сундук сделал, а ставить некуда.", done + ", но места у кровати нет");
                } else {
                    OwnChests.of(world).add(where);
                    BoryaChat.report(you, who, "Вот мой сундук. Не подглядывай!", "Боря поставил себе личный сундук");
                }
            }
        }
    }

    /** What the player should know about the work before it begins. */
    public static Planner.Plan plan(BoryaEntity who, ServerPlayer you, String what, int number, boolean precious) {
        ServerLevel world = (ServerLevel)who.level();
        return Recipes.planner(world, who.memories().favouriteWood(you.getUUID())).plan(what, number, Stock.all(who, you, precious));
    }
}
