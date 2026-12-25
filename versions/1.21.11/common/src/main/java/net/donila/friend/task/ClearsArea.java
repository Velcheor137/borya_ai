package net.donila.friend.task;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.Notice;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.BoryaSack;
import net.donila.friend.move.Breaking;
import net.donila.friend.move.Terrain;
import net.donila.friend.skills.BoryaSkills;
import net.donila.friend.talk.PlayerLanguage;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.Filling;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.DirectionalPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Clears or fills what the player has measured off with the tape. It is a big work of the lowest rank: sleep, food, danger and
 * every errand go first, and from time to time he lets go of it himself for the sake of his other works.
 */
public final class ClearsArea implements Task {
    static final int RANK = 1;
    private static final int LOOK_EVERY = 20;
    private static final int SHIFT = 4000;
    private static final int REST = 400;
    private static final int GO_LONG = 400;
    private static final int PLACES = 3;
    private static final int TRIES = 3;
    private static final int LATER = 600;
    /** So long he looks for a tool himself before he asks for it. */
    private static final int ASK_AFTER = 1200;
    private static final int ASK_AGAIN = 12000;
    private static final int CHEST_NEAR = 5;
    private static final int GIFT_NEAR = 16;
    private static final int PACE = 6;
    private static final int NUDGE = 20;
    /** So much stone or earth he keeps for his own needs. */
    private static final int OWN = 64;
    private static final String WANTS = "участок";
    private static final List<WoodenThings.Thing> TOOLS = List.of(WoodenThings.Thing.PICKAXE, WoodenThings.Thing.SHOVEL, WoodenThings.Thing.AXE);
    private static final int LID = 12;
    /** So many blocks he makes himself at a time. */
    private static final int AT_ONCE = 128;
    private static final double FAR = 128.0;
    private static final double HAND = 4.5;
    private static final double TIRED = 5.0;

    private Clearing job;
    private BlockPos aim;
    private boolean lays;
    /** A step of the temporary stairs: he puts it up, or takes it away. */
    private boolean step;
    private boolean removes;
    private long layIn;
    private int nudged;
    private Filling filling;
    private BlockPos stand;
    private int place;
    private final Set<BlockPos> badPlaces = new HashSet<>();
    private int trip = -1;
    private long goTo;
    private boolean ended;
    private long shiftTo;
    /** Everything above this layer is clear already. */
    private int from;
    /** How much was done when he last tried once more what he could not reach. */
    private int dugBefore = -1;
    private long restTo;
    private long lookIn = -1L;
    private boolean may;
    private final Map<BlockPos, Long> later = new HashMap<>();
    private final Map<BlockPos, Integer> tries = new HashMap<>();
    private WoodenThings.Thing lacks;
    private long lacksSince;
    private long askedIn = -ASK_AGAIN;
    private BlockPos chest;
    private boolean opened;
    private long lidTo;
    private long chestAgain;
    private long toolsAgain;
    private boolean brought;
    private long giftAgain;
    private boolean noBlocks;
    private ItemEntity gift;
    /** What has come out of the area, it goes to the chest. */
    private final Set<Item> loot = new HashSet<>();

    @Override
    public String name() {
        return this.job != null && this.job.fill != null ? "застраивает участок" : "расчищает участок";
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public String doing() {
        return this.job == null ? "" : this.job.dug + " из " + this.job.total + (this.aim == null ? "" : ", " + this.aim.toShortString());
    }

    @Override
    public String why(BoryaEntity who) {
        return this.job != null && this.job.fill != null ? "игрок выделил участок рулеткой и просил его застроить" : "игрок выделил участок рулеткой и просил его очистить";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        Clearing now = who.clearing();
        if (now == null || !(who.level() instanceof ServerLevel world) || CarriesHome.waits(who)) {
            return false;
        }
        long time = world.getGameTime();
        if (this.job != now || this.lookIn < 0L || time - this.lookIn >= LOOK_EVERY || time < this.lookIn) {
            this.lookIn = time;
            if (this.job != now) {
                this.job = now;
                this.later.clear();
                this.tries.clear();
                this.lacks = null;
                this.dugBefore = -1;
                this.noBlocks = false;
                this.loot.clear();
                this.askedIn = -ASK_AGAIN;
                this.restTo = 0L;
            }
            now.waits = this.whyNot(who, world, now);
            this.may = now.waits.isEmpty() && time >= this.restTo;
        }
        return this.may;
    }

    /** What keeps him from digging, for the window of the tape. */
    static String notNow(BoryaEntity who, ServerLevel world, boolean paused, String dimension, Area area) {
        if (paused) {
            return "Пауза";
        }
        if (!world.dimension().identifier().toString().equals(dimension)) {
            return "Он в другом мире";
        }
        if (who.isSleeping()) {
            return "Спит";
        }
        if (who.ordered() || who.inFaint() || who.angry() || who.isInWater()) {
            return "Сейчас ему не до этого";
        }
        if (who.switched(Wheel.FOLLOWS)) {
            return "Ходит за тобой";
        }
        if (!BlockStock.day(world) || Sleep.youLayDown(world, who)) {
            return "Ждёт утра";
        }
        if (Wood.rain(world, who)) {
            return "Ждёт, когда кончится дождь";
        }
        if (who.meters().value("энергия") < TIRED) {
            return "Устал, отдыхает";
        }
        return area.distance(who.getX(), who.getY(), who.getZ()) > FAR ? "Участок далеко от него" : "";
    }

    private String whyNot(BoryaEntity who, ServerLevel world, Clearing now) {
        String common = notNow(who, world, now.paused, now.dimension, now.area);
        if (!common.isEmpty()) {
            return common;
        }
        if (now.fill != null) {
            who.wanted(WANTS, e -> e.getItem().is(now.fill), world.getGameTime() + 2L * LOOK_EVERY);
            if (!now.tidy && blocks(who, now.fill) == 0 && (who.hasBagOverflow() || who.bag() instanceof BoryaSack sack && !sack.canAddItem(new ItemStack(now.fill)))) {
                return "Нет места в сумке";
            }
            if (this.noBlocks && !now.tidy && blocks(who, now.fill) <= (now.fill == Items.DIRT ? who.life().farm.earth : 0) && this.blockChest(who, world) == null && this.dropped(who, world) == null) {
                if (makes(who, now.whose, now.fill, now.total - now.dug)) {
                    return "Мастерит блоки";
                }
                this.asksBlocks(who, world, now);
                return "Кончились блоки";
            }
            this.noBlocks = false;
        }
        if (this.lacks != null) {
            if (hasTool(who, this.lacks) || world.getGameTime() >= this.toolsAgain && toolChest(who, world, now.area, List.of(this.lacks)) != null) {
                this.lacks = null;
            } else {
                this.asks(who, world, now);
                return lacksWords(this.lacks);
            }
        }
        return "";
    }

    private static String lacksWords(WoodenThings.Thing tool) {
        return !WoodenThings.can(tool) ? "Нужен навык добычи, клавиша K" : tool == WoodenThings.Thing.PICKAXE ? "Нет кирки" : "Нет инструмента";
    }

    /** First he takes a tool from the chests or makes one, that is another work of his. The player is asked when it does not help. */
    private void asks(BoryaEntity who, ServerLevel world, Clearing now) {
        long time = world.getGameTime();
        if (time - this.lacksSince >= ASK_AFTER && time - this.askedIn >= ASK_AGAIN && player(who, now) instanceof ServerPlayer you) {
            this.askedIn = time;
            String words = WoodenThings.can(this.lacks)
                ? "Для участка нужна кирка, а сделать её не из чего. Брось Боре кирку или дерево."
                : "Для участка нужна кирка, а держать её Боря не умеет. Открой ему навык добычи, клавиша K.";
            you.sendSystemMessage(Notice.line(you, Notice.Kind.ASK, Notice.part(you, words)));
        }
    }

    public static int blocks(BoryaEntity who, Item item) {
        return Box.count(who.bag(), s -> s.is(item)) + (who.getMainHandItem().is(item) ? who.getMainHandItem().getCount() : 0);
    }

    private BlockPos blockChest(BoryaEntity who, ServerLevel world) {
        return world.getGameTime() < this.chestAgain ? null : chestNear(who, world, this.job.area, box -> Box.has(box, s -> s.is(this.job.fill)));
    }

    private ItemEntity dropped(BoryaEntity who, ServerLevel world) {
        return world.getGameTime() < this.giftAgain ? null : world.getEntitiesOfClass(ItemEntity.class, who.getBoundingBox().inflate(GIFT_NEAR),
                e -> e.isAlive() && e.getItem().is(this.job.fill) && !e.isInWater())
            .stream().min(Comparator.comparingDouble(who::distanceToSqr)).orElse(null);
    }

    private void asksBlocks(BoryaEntity who, ServerLevel world, Clearing now) {
        long time = world.getGameTime();
        if (time - this.askedIn >= ASK_AGAIN && player(who, now) instanceof ServerPlayer you) {
            this.askedIn = time;
            Component words = Component.empty().append(Notice.part(you, "Кончились блоки:")).append(" ").append(new ItemStack(now.fill).getHoverName())
                .append(". ").append(String.format(Locale.ROOT, PlayerLanguage.tr(you, "Нужно ещё %s. Брось Боре или положи в сундук у участка."), Math.max(1, now.total - now.dug)));
            you.sendSystemMessage(Notice.line(you, Notice.Kind.ASK, words));
        }
    }

    /** Planks out of logs and the like: he makes himself what the work lacks, when there is something to make it of. */
    static boolean makes(BoryaEntity who, java.util.UUID whose, Item item, int need) {
        if (who.life().craft != null) {
            return who.life().craft.to == CraftOrder.To.WORK;
        }
        if (!(who.level() instanceof ServerLevel world) || !(world.getPlayerByUUID(whose) instanceof ServerPlayer you) || you.distanceTo(who) > DoesErrand.YOU_FAR) {
            return false;
        }
        for (int part = Math.clamp(need, 1, AT_ONCE); part > 0; part /= 4) {
            if (CraftsForYou.plan(who, you, Recipes.id(item), part, false).ready()) {
                who.life().craft = new CraftOrder(whose, Recipes.id(item), part, CraftOrder.To.WORK);
                return true;
            }
        }
        return false;
    }

    private static ServerPlayer player(BoryaEntity who, Clearing now) {
        return who.level().getServer().getPlayerList().getPlayer(now.whose);
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.shiftTo = who.level().getGameTime() + SHIFT;
        this.chest = null;
        this.opened = false;
        this.from = this.job.area.top();
        this.brought = false;
        this.gift = null;
        this.filling = null;
        this.forget();
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || who.clearing() != this.job || !this.claims(who);
    }

    @Override
    public void end(BoryaEntity who) {
        this.halt(who);
        if (this.aim != null) {
            who.level().destroyBlockProgress(who.getId(), this.aim, -1);
        }
        if (this.opened) {
            Box.close(who.level(), this.chest);
        }
        who.building3(false);
        this.opened = false;
        this.chest = null;
        this.forget();
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        long time = world.getGameTime();
        this.job.spent++;
        if (this.job.fill != null) {
            this.plansFilling(who, world);
        } else if (this.job.plan() == null) {
            this.job.plan(this.job.area.plan(p -> world.isLoaded(p) && Terrain.standable(world, p, who.getBbHeight()), who.blockPosition()));
        }
        if (this.chest != null) {
            this.trades(who, world, time);
            return;
        }
        if (this.gift != null) {
            this.collects(who, time);
            return;
        }
        if (this.aim == null) {
            if (time >= this.shiftTo) {
                this.restTo = time + REST;
                this.may = false;
                this.ended = true;
                return;
            }
            if (!who.onGround()) {
                return;
            }
            if (this.job.fill != null) {
                this.chooseFilling(who, world, time);
            } else if (!this.supplies(who, world, time)) {
                this.choose(who, world, time);
            }
            if (this.aim == null) {
                return;
            }
        }
        this.works(who, world, time);
    }

    private void plansFilling(BoryaEntity who, ServerLevel world) {
        if (this.filling != null) {
            return;
        }
        Predicate<BlockPos> free = p -> fills(world, p);
        if (this.job.tower == null) {
            this.filling = Filling.plan(this.job.area, free, p -> world.isLoaded(p) && Terrain.standable(world, p, who.getBbHeight()), who.blockPosition());
            this.job.steps = this.filling.steps();
            this.job.tower = this.filling.tower();
        } else {
            this.filling = Filling.again(this.job.area, this.job.steps, this.job.tower, free, who.blockPosition());
        }
    }

    /** A tool he does not have from the chest beside the area, and what he has dug out into it. */
    private boolean supplies(BoryaEntity who, ServerLevel world, long time) {
        if (time >= this.toolsAgain) {
            this.toolsAgain = time + LATER;
            this.chest = toolChest(who, world, this.job.area, TOOLS.stream().filter(t -> !hasTool(who, t)).toList());
        }
        if (this.chest == null && time >= this.chestAgain && full(who)) {
            this.chestAgain = time + LATER;
            this.chest = this.lootChest(who, world);
            if (this.chest == null && !this.job.quiet && CarriesHome.asks(who, this.loot)) {
                this.ended = true;
                return true;
            }
        }
        this.goTo = time + GO_LONG;
        return this.chest != null;
    }

    private static BlockPos toolChest(BoryaEntity who, ServerLevel world, Area area, List<WoodenThings.Thing> tools) {
        return tools.isEmpty() ? null : chestNear(who, world, area, box -> Box.has(box, s -> tools.stream().anyMatch(t -> WoodenThings.fit(t, s))));
    }

    private BlockPos lootChest(BoryaEntity who, ServerLevel world) {
        return !this.job.quiet && Box.has(who.bag(), s -> this.loot.contains(s.getItem())) ? chestNear(who, world, this.job.area, ClearsArea::roomIn) : null;
    }

    private void chooseFilling(BoryaEntity who, ServerLevel world, long time) {
        Filling.Next next = this.filling.next(
            p -> !this.job.left.contains(p) && fills(world, p), p -> !this.job.left.contains(p) && this.job.laid.contains(p),
            p -> time < this.later.getOrDefault(p, 0L), who.blockPosition(), this.job.tidy
        );
        if (next == null) {
            this.finish(who, world);
        } else if (next.kind() == Filling.Kind.WAIT) {
            this.halt(who);
        } else if (next.kind() != Filling.Kind.REMOVE && blocks(who, next.kind() == Filling.Kind.STEP ? this.forStairs(who) : this.job.fill) == 0) {
            this.goTo = time + GO_LONG;
            this.chest = this.blockChest(who, world);
            this.gift = this.chest == null ? this.dropped(who, world) : null;
            if (this.chest == null && this.gift == null) {
                this.noBlocks = true;
                who.life().farm.earth = 0;
                this.may = false;
                this.lookIn = -1L;
                this.ended = true;
            }
        } else {
            this.aim = next.at();
            this.lays = next.kind() != Filling.Kind.REMOVE;
            this.step = next.kind() == Filling.Kind.STEP;
            this.removes = !this.lays;
        }
    }

    /** The temporary stairs are made of plain stone or earth when he has it. */
    private Item forStairs(BoryaEntity who) {
        return blocks(who, Items.COBBLESTONE) > 0 ? Items.COBBLESTONE : blocks(who, Items.DIRT) > 0 ? Items.DIRT : this.job.fill;
    }

    private void collects(BoryaEntity who, long time) {
        if (!this.gift.isAlive() || time >= this.goTo || blocks(who, this.job.fill) > 0) {
            this.halt(who);
            this.giftAgain = time >= this.goTo ? time + LATER : 0L;
            this.gift = null;
        } else if (who.distanceToSqr(this.gift) < 2.25) {
            who.pull(this.gift);
        } else if (this.trip < 0 || who.trip() != this.trip || who.goalsMove() == null && time % LOOK_EVERY == 0L) {
            who.sendTo(this.gift.blockPosition());
            this.trip = who.trip();
        }
    }

    private void choose(BoryaEntity who, ServerLevel world, long time) {
        Area area = this.job.area;
        Set<BlockPos> steps = this.job.plan().steps();
        boolean waits = false;
        for (int y = this.from; y >= area.bottom(); y--) {
            BlockPos best = null;
            boolean lay = false;
            for (BlockPos c : area.layer(y)) {
                boolean step = steps.contains(c);
                if (this.job.left.contains(c) || !(step ? this.gone(who, world, c) : digs(world, c))) {
                    continue;
                }
                if (time < this.later.getOrDefault(c, 0L)) {
                    waits = true;
                } else if (best == null || c.distSqr(who.blockPosition()) < best.distSqr(who.blockPosition())) {
                    best = c;
                    lay = step;
                }
            }
            if (best != null) {
                this.aim = best;
                this.lays = lay;
                return;
            }
            if (!waits) {
                this.from = y;
            }
        }
        if (waits) {
            this.halt(who);
            return;
        }

        if (this.retries()) {
            // Now, while the stairs are still there.
            return;
        }
        BlockPos last = steps.stream().filter(c -> !this.job.left.contains(c) && digs(world, c))
            .min(Comparator.comparingInt(BlockPos::getY)).orElse(null);
        if (last == null) {
            if (!this.brought) {
                this.brought = true;
                this.chest = this.lootChest(who, world);
                this.goTo = time + GO_LONG;
                if (this.chest != null) {
                    return;
                }
            }
            this.finish(who, world);
        } else if (time >= this.later.getOrDefault(last, 0L)) {
            this.aim = last;
            this.lays = false;
        }
    }

    /** A step that has fallen or was never there: a hole in the stairs, and he has something to put into it. */
    private boolean gone(BoryaEntity who, ServerLevel world, BlockPos step) {
        return world.isLoaded(step) && world.getBlockState(step).isAir()
            && blocks(who, Items.COBBLESTONE) + blocks(who, Items.DIRT) > 0 && this.pitUnder(world, step);
    }

    /** The stairs are needed only while something is left to dig below them. */
    private boolean pitUnder(ServerLevel world, BlockPos step) {
        for (int y = step.getY() - 1; y >= this.job.area.bottom(); y--) {
            for (BlockPos c : this.job.area.layer(y)) {
                if (!this.job.left.contains(c) && !this.job.plan().steps().contains(c) && digs(world, c)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Chests, furnaces and everything else with something inside stay, as well as blocks that hold back water or lava. */
    public static boolean digs(ServerLevel world, BlockPos at) {
        if (!world.isLoaded(at)) {
            return false;
        }
        BlockState state = world.getBlockState(at);
        if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty() || !Breaking.breakable(world, at, state)) {
            return false;
        }
        for (Direction side : Direction.values()) {
            BlockPos beside = at.relative(side);
            if (world.isLoaded(beside) && !world.getFluidState(beside).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Air, water, grass, flowers: everything one can walk through gives way to the new block. */
    public static boolean fills(ServerLevel world, BlockPos at) {
        if (!world.isLoaded(at)) {
            return false;
        }
        BlockState state = world.getBlockState(at);
        return state.canBeReplaced() || !state.hasBlockEntity() && state.getCollisionShape(world, at).isEmpty() && Breaking.breakable(world, at, state);
    }

    /** @return {@code false} when he has no such block or it cannot be there */
    private static boolean lay(BoryaEntity who, ServerLevel world, BlockPos at, Item item) {
        ItemStack from = who.getMainHandItem().is(item) ? who.getMainHandItem() : ItemStack.EMPTY;
        for (int slot = 0; from.isEmpty() && slot < who.bag().getContainerSize(); slot++) {
            if (who.bag().getItem(slot).is(item)) {
                from = who.bag().getItem(slot);
            }
        }
        if (from.isEmpty() || !(item instanceof BlockItem block)) {
            return false;
        }
        BlockState state = block.getBlock().getStateForPlacement(new DirectionalPlaceContext(world, at, Direction.DOWN, from, Direction.UP));
        if (state == null) {
            state = block.getBlock().defaultBlockState();
        }
        if (!world.getBlockState(at).canBeReplaced()) {
            world.destroyBlock(at, true, who);
        }
        if (!world.setBlock(at, state, 3)) {
            return false;
        }
        world.playSound(null, at, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        world.gameEvent(GameEvent.BLOCK_PLACE, at, GameEvent.Context.of(who, state));
        who.swing(InteractionHand.MAIN_HAND);
        Gaze.eye3(who, Vec3.atCenterOf(at));
        from.shrink(1);
        who.bag().setChanged();
        return true;
    }

    /** He takes his own step back whole, whatever it is made of. */
    private void takesBack(BoryaEntity who, ServerLevel world, BlockPos at) {
        ItemStack back = new ItemStack(world.getBlockState(at).getBlock());
        who.swing(InteractionHand.MAIN_HAND);
        Gaze.eye3(who, Vec3.atCenterOf(at));
        world.destroyBlock(at, false, who);
        ItemStack rest = who.bag() instanceof BoryaSack sack ? sack.addItem(back) : back;
        if (!rest.isEmpty()) {
            Block.popResource(world, at, rest);
        }
        this.job.laid.remove(at);
    }

    private void works(BoryaEntity who, ServerLevel world, long time) {
        BlockPos at = this.aim;
        boolean fill = this.job.fill != null;
        if (this.removes ? world.getBlockState(at).isAir() : this.lays ? !(fill ? fills(world, at) : world.getBlockState(at).isAir()) : !digs(world, at)) {
            if (this.removes) {
                this.job.laid.remove(at);
            }
            this.forget();
            return;
        }
        AABB taken = this.lays ? new AABB(at) : new AABB(at).expandTowards(0.0, 1.0, 0.0);
        if (!world.getEntitiesOfClass(LivingEntity.class, taken, e -> e != who && !e.isSpectator() && (this.lays || e instanceof Player)).isEmpty()) {
            this.later.put(at, time + 100L);
            this.forget();
            return;
        }

        BlockState state = world.getBlockState(at);
        if (this.lays && fill && !this.step) {
            this.job.was(at, state);
        }
        if (!this.lays && !this.removes && !this.ready(who, world, at, state)) {
            return;
        }
        if (who.onGround() && this.reaches(world, who.position(), who.getEyePosition(), at)) {
            this.halt(who);
            if (this.lays && who.getBoundingBox().intersects(new AABB(at)) && this.nudged++ < NUDGE) {
                // He stands on the edge: a step to the middle of his own block.
                Vec3 off = Vec3.atBottomCenterOf(who.blockPosition()).subtract(who.position());
                who.setDeltaMovement(off.x * 0.3, who.getDeltaMovement().y, off.z * 0.3);
                return;
            }
            if (this.lays || this.removes) {
                if (time < this.layIn) {
                    return;
                }
                this.layIn = time + PACE;
                if (this.removes) {
                    this.takesBack(who, world, at);
                } else if (who.getBoundingBox().intersects(new AABB(at)) || !(fill ? lay(who, world, at, this.step ? this.forStairs(who) : this.job.fill) : Burrow.setDown2(who, world, at))) {
                    this.skip(at, time);
                } else if (this.step) {
                    this.job.laid.add(at);
                } else if (fill) {
                    this.job.dug++;
                }
                this.forget();
                return;
            }
            who.digDoes();
            ItemStack hand = who.getMainHandItem();
            boolean wears = state.getDestroySpeed(world, at) > 0.0F;
            List<ItemStack> drops = Block.getDrops(state, world, at, null, who, hand);
            if (Burrow.diggingOut(who, world, at, this)) {
                drops.forEach(s -> this.loot.add(s.getItem()));
                this.job.was(at, state);
                this.job.dug++;
                // It may have been in the way to those above it.
                this.later.keySet().removeIf(p -> p.closerThan(at, HAND));
                if (wears && hand == who.getMainHandItem() && hand.isDamageableItem()) {
                    hand.hurtAndBreak(1, who, EquipmentSlot.MAINHAND);
                }
                this.forget();
            }
            return;
        }
        if (this.trip >= 0 && who.trip() == this.trip && who.goalsMove() != null && time < this.goTo) {
            return;
        }

        if (this.stand != null) {
            this.badPlaces.add(this.stand);
            this.place++;
        }
        this.halt(who);
        this.stand = this.place < PLACES ? this.standFor(who, world, at) : null;
        if (this.stand == null) {
            this.skip(at, time);
            this.forget();
            return;
        }
        // Blocks under his feet are the last means: he would have to dig them out again.
        who.building3(!fill && this.place == PLACES - 1);
        who.swimming(false);
        who.sendTo(this.stand);
        this.trip = who.trip();
        this.goTo = time + GO_LONG;
    }

    private void skip(BlockPos at, long time) {
        if (this.tries.merge(at, 1, Integer::sum) >= TRIES) {
            this.job.left.add(at);
            McFriend.LOGGER.info("Боря: участок — {} не достать, оставляю", at.toShortString());
        } else {
            this.later.put(at, time + LATER);
        }
    }

    /** Soft blocks give way to a paw as well; for stone he needs a pickaxe that takes it. */
    private boolean ready(BoryaEntity who, ServerLevel world, BlockPos at, BlockState state) {
        if (!state.requiresCorrectToolForDrops() || Breaking.withMines(state, Burrow.bestFor(who, state))) {
            return true;
        }
        if (state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !hasTool(who, WoodenThings.Thing.PICKAXE)) {
            this.lacks = WoodenThings.Thing.PICKAXE;
            this.lacksSince = world.getGameTime();
            this.may = false;
            this.lookIn = -1L;
            this.ended = true;
            McFriend.LOGGER.info("Боря: участок — для {} нужна кирка, иду её добывать", at.toShortString());
            return false;
        }
        // Obsidian for a stone pickaxe and the like: he would only spoil it.
        this.job.left.add(at.immutable());
        this.forget();
        return false;
    }

    private static boolean hasTool(BoryaEntity who, WoodenThings.Thing tool) {
        return !WoodenThings.my(who, tool).isEmpty();
    }

    private boolean reaches(ServerLevel world, Vec3 feet, Vec3 eye, BlockPos at) {
        BlockPos under = BlockPos.containing(feet.x, feet.y - 0.01, feet.z);
        BlockPos in = BlockPos.containing(feet.x, feet.y + 0.01, feet.z);
        if (under.equals(at) || in.equals(at) || in.above().equals(at) || eye.distanceTo(Vec3.atCenterOf(at)) > HAND) {
            return false;
        }
        if (this.job.fill != null) {
            // The stairs go away from the top: he must be on what is left of them.
            return !this.removes || in.getY() <= at.getY();
        }
        Map<BlockPos, Integer> floors = this.job.plan().floors();
        boolean step = this.job.plan().steps().contains(at) && !this.lays;
        int lowest = step ? at.getY() + 1 : floors.getOrDefault(at, at.getY());
        // What has stayed behind under the stairs is taken from below, as long as the stairs lead out from there.
        boolean below = !step && !this.lays && floors.getOrDefault(in, Integer.MAX_VALUE) <= in.getY();
        return (in.getY() >= lowest || below) && (this.lays || Dismantle.saw22(world, eye, at));
    }

    private BlockPos standFor(BoryaEntity who, ServerLevel world, BlockPos at) {
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (BlockPos m : BlockPos.betweenClosed(at.offset(-4, -3, -4), at.offset(4, 4, 4))) {
            double far = who.position().distanceToSqr(Vec3.atBottomCenterOf(m));
            if (far < nearest && !this.badPlaces.contains(m) && world.isLoaded(m) && !Terrain.wet(world, m) && Terrain.standable(world, m, who.getBbHeight())) {
                Vec3 feet = Vec3.atBottomCenterOf(m);
                if (this.reaches(world, feet, feet.add(0.0, who.getEyeHeight(), 0.0), at)) {
                    nearest = far;
                    best = m.immutable();
                }
            }
        }
        return best;
    }

    private static boolean full(BoryaEntity who) {
        return who.bag() instanceof BoryaSack sack && (sack.hasOverflow() || !sack.canAddItem(new ItemStack(Items.STICK)));
    }

    /** The nearest suitable chest or barrel within five blocks of the area. */
    public static BlockPos chestNear(BoryaEntity who, ServerLevel world, Area area, Predicate<Container> fits) {
        BlockPos best = null;
        for (Area.Part part : area.parts()) {
            AABB box = part.box().inflate(CHEST_NEAR);
            for (int cx = (int)Math.floor(box.minX) >> 4; cx <= (int)Math.floor(box.maxX) >> 4; cx++) {
                for (int cz = (int)Math.floor(box.minZ) >> 4; cz <= (int)Math.floor(box.maxZ) >> 4; cz++) {
                    if (!world.hasChunk(cx, cz)) {
                        continue;
                    }
                    for (BlockEntity one : world.getChunk(cx, cz).getBlockEntities().values()) {
                        BlockPos p = one.getBlockPos();
                        if ((one instanceof ChestBlockEntity || one instanceof BarrelBlockEntity) && box.contains(Vec3.atCenterOf(p)) && !Box.trapped(world, p)
                            && Box.at(world, p) instanceof Container into && fits.test(into) && (best == null || p.distSqr(who.blockPosition()) < best.distSqr(who.blockPosition()))) {
                            best = p.immutable();
                        }
                    }
                }
            }
        }
        return best;
    }

    public static boolean roomIn(Container box) {
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            if (box.getItem(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** At the chest he does everything at once: takes tools or blocks and leaves what he has dug out. */
    private void trades(BoryaEntity who, ServerLevel world, long time) {
        Container into = Box.at(world, this.chest);
        if (into == null || !this.opened && time >= this.goTo) {
            this.halt(who);
            this.chestAgain = time + LATER;
            this.chest = null;
            return;
        }
        if (!this.opened) {
            if (who.getEyePosition().distanceTo(this.chest.getCenter()) <= 3.0) {
                this.halt(who);
                Gaze.eye3(who, this.chest.getCenter());
                Box.open(world, this.chest);
                this.opened = true;
                this.lidTo = time + LID;
            } else if (this.trip < 0 || who.trip() != this.trip || who.goalsMove() == null && time % LOOK_EVERY == 0L) {
                who.sendTo(this.chest);
                this.trip = who.trip();
            }
            return;
        }
        if (time >= this.lidTo) {
            if (this.job.fill != null) {
                int need = this.job.total - this.job.dug + this.job.tower.size() - blocks(who, this.job.fill);
                Box.move(into, who.bag(), s -> s.is(this.job.fill), Math.clamp(need, 1, new ItemStack(this.job.fill).getMaxStackSize() * Math.max(1, freeSlots(who) - 1)));
            } else {
                for (WoodenThings.Thing tool : TOOLS) {
                    if (!hasTool(who, tool)) {
                        Box.move(into, who.bag(), s -> WoodenThings.fit(tool, s), 1);
                    }
                }
                leaves(who, into, this.loot);
            }
            Box.close(world, this.chest);
            this.opened = false;
            this.chest = null;
        }
    }

    /** How many of these he does not need himself. */
    private static int spare(BoryaEntity who, Item item) {
        ItemStack one = new ItemStack(item);
        return BoryaSack.own2(one) >= 0 && !BoryaSack.block(one) ? 0 : Math.max(0, Box.count(who.bag(), s -> s.is(item)) - (BoryaSack.block(one) ? OWN : 0));
    }

    static int spare(BoryaEntity who, Collection<Item> items) {
        return items.stream().mapToInt(item -> spare(who, item)).sum();
    }

    /** @return what has gone into the chest, by name */
    static Map<String, Integer> leaves(BoryaEntity who, Container into, Collection<Item> items) {
        Map<String, Integer> put = new LinkedHashMap<>();
        for (Item item : items) {
            int moved = Box.move(who.bag(), into, s -> s.is(item), spare(who, item));
            if (moved > 0) {
                put.put(new ItemStack(item).getHoverName().getString(), moved);
            }
        }
        return put;
    }

    private static int freeSlots(BoryaEntity who) {
        int free = 0;
        for (int slot = 0; slot < BoryaSkills.bagSlots(); slot++) {
            free += who.bag().getItem(slot).isEmpty() ? 1 : 0;
        }
        return free;
    }

    /** What could not be reached in the middle of the work is often easy at its end: again, as long as that brings something. */
    private boolean retries() {
        if (this.job.dug <= this.dugBefore || this.job.left.isEmpty()) {
            return false;
        }
        this.dugBefore = this.job.dug;
        this.job.left.clear();
        this.tries.clear();
        this.later.clear();
        this.from = this.job.area.top();
        return true;
    }

    private void finish(BoryaEntity who, ServerLevel world) {
        Clearing now = this.job;
        if (this.retries()) {
            return;
        }
        who.notWanted(WANTS);
        who.life().finished(now);
        who.clearing(null);
        this.ended = true;
        if (!now.quiet) {
            CarriesHome.asks(who, this.loot);
        }
        McFriend.LOGGER.info("Боря: участок — готово: убрал {} из {}, не достал {}", now.dug, now.total, now.left.size());
        ServerPlayer you = player(who, now);
        if (you == null || now.tidy || now.quiet) {
            return;
        }
        List<Component> parts = new ArrayList<>();
        parts.add(Notice.part(you, now.dug == 0 ? now.fill == null ? "убирать нечего" : "не построил" : now.fill == null ? "готово" : "застроено"));
        if (now.dug > 0) {
            parts.add(Component.literal(String.format(Locale.ROOT, PlayerLanguage.tr(you, "блоков ×%s"), now.dug)));
            parts.add(Component.literal(String.format(Locale.ROOT, PlayerLanguage.tr(you, "за %s мин"), Math.max(1, now.spent / 1200))));
        }
        if (!now.left.isEmpty()) {
            parts.add(Component.literal(String.format(Locale.ROOT, PlayerLanguage.tr(you, "не достал: %s"), now.left.size())));
        }
        Notice.send(you, Notice.Kind.CLEAR, parts);
    }

    private void halt(BoryaEntity who) {
        if (this.trip >= 0 && who.trip() == this.trip) {
            who.stop();
        }
        this.trip = -1;
    }

    private void forget() {
        this.aim = null;
        this.lays = false;
        this.step = false;
        this.removes = false;
        this.nudged = 0;
        this.stand = null;
        this.place = 0;
        this.badPlaces.clear();
    }
}
