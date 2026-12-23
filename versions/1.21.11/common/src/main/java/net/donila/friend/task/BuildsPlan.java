package net.donila.friend.task;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.move.Breaking;
import net.donila.friend.move.Terrain;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Blueprint;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Makes the world look like the drawing: puts back what was there, changes one block for another, digs a well with a ladder, builds a copy of a house. */
public final class BuildsPlan implements Task {
    static final int RANK = 1;
    private static final int LOOK_EVERY = 20;
    private static final int SHIFT = 4000;
    private static final int REST = 400;
    private static final int GO_LONG = 400;
    private static final int LATER = 200;
    private static final int TRIES = 3;
    private static final int PLACES = 3;
    private static final int PACE = 6;
    private static final int ASK_AGAIN = 12000;
    private static final int KINDS = 6;
    private static final double HAND = 4.5;

    private final ToTheChest toChest = new ToTheChest();
    private final Map<BlockPos, Long> later = new HashMap<>();
    private final Map<BlockPos, Integer> tries = new HashMap<>();
    private final Set<BlockPos> badPlaces = new HashSet<>();
    private final Set<BlockPos> badChests = new HashSet<>();
    /** What stood in the way before he came; anything else there he has put himself. */
    private final Set<BlockPos> stood = new HashSet<>();
    private Blueprint job;
    private Area area;
    private BlockPos aim;
    private BlockPos stand;
    private int place;
    private int trip = -1;
    private long goTo;
    private long layIn;
    private long lookIn = -1L;
    private long restTo;
    private long shiftTo;
    private long askedIn = -ASK_AGAIN;
    private boolean may;
    private boolean ended;
    private boolean again;
    private boolean fetches;

    @Override
    public String name() {
        return this.job == null ? "строит по чертежу" : this.job.name;
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public String doing() {
        return this.job == null ? "" : this.job.done + " из " + this.job.total;
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок попросил это сделать";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        Blueprint now = who.life().plan;
        if (now == null || !(who.level() instanceof ServerLevel world)) {
            return false;
        }
        long time = world.getGameTime();
        if (now != this.job || this.lookIn < 0L || time - this.lookIn >= LOOK_EVERY || time < this.lookIn) {
            this.lookIn = time;
            if (now != this.job) {
                this.job = now;
                this.area = new Area(List.of(now.bounds()));
                this.later.clear();
                this.tries.clear();
                this.badChests.clear();
                this.again = false;
                this.stood.clear();
                now.cells.forEach((at, state) -> {
                    if (state.isAir() && !world.getBlockState(at).isAir()) {
                        this.stood.add(at);
                    }
                });
                this.askedIn = -ASK_AGAIN;
                this.restTo = 0L;
            }
            now.waits = ClearsArea.notNow(who, world, now.paused, now.dimension, this.area);
            if (now.waits.isEmpty() && who.life().craft != null && who.life().craft.to == CraftOrder.To.WORK) {
                now.waits = "Мастерит блоки";
            }
            if (now.waits.isEmpty()) {
                now.waits = this.lacks(who, world, now);
            }
            this.may = now.waits.isEmpty() && time >= this.restTo;
        }
        return this.may;
    }

    /** All that can be laid now has been laid and there is nothing to go on with. */
    private String lacks(BoryaEntity who, ServerLevel world, Blueprint now) {
        Map<Item, Integer> needs = now.needs(world::getBlockState);
        boolean digs = now.cells.entrySet().stream().anyMatch(e -> e.getValue().isAir() && !now.ready(e.getKey(), world.getBlockState(e.getKey())));
        if (digs || needs.isEmpty() || now.cells.entrySet().stream().anyMatch(e -> !now.ready(e.getKey(), world.getBlockState(e.getKey())) && this.has(who, e.getValue()))
            || this.chest(who, world, now) != null) {
            return "";
        }
        for (Map.Entry<Item, Integer> one : needs.entrySet()) {
            if (ClearsArea.makes(who, now.whose, one.getKey(), one.getValue())) {
                return "Мастерит блоки";
            }
        }
        long time = world.getGameTime();
        if (time - this.askedIn >= ASK_AGAIN && world.getPlayerByUUID(now.whose) instanceof ServerPlayer you) {
            this.askedIn = time;
            Map<String, Integer> words = new LinkedHashMap<>();
            needs.entrySet().stream().limit(KINDS).forEach(e -> words.put(Recipes.id(e.getKey()), e.getValue()));
            String list = CraftOrder.words(words);
            BoryaChat.report(you, who, "Кончились блоки. Нужно ещё: " + list + ". Дай мне или положи в сундук рядом.", "Для стройки не хватает: " + list);
        }
        return "Кончились блоки";
    }

    private boolean has(BoryaEntity who, BlockState state) {
        return Blueprint.costs(state) == 0 || Blueprint.materials(state).stream().anyMatch(item -> count(who, item) >= Blueprint.costs(state));
    }

    private static int count(BoryaEntity who, Item item) {
        return ClearsArea.blocks(who, item);
    }

    private Predicate<ItemStack> needed(ServerLevel world, Blueprint now) {
        Set<Item> all = new HashSet<>();
        now.cells.forEach((at, state) -> {
            if (Blueprint.costs(state) > 0 && !now.ready(at, world.getBlockState(at))) {
                all.addAll(Blueprint.materials(state));
            }
        });
        return stack -> Stock.plain(stack) && all.contains(stack.getItem());
    }

    private BlockPos chest(BoryaEntity who, ServerLevel world, Blueprint now) {
        Predicate<ItemStack> fits = this.needed(world, now);
        BlockPos beside = ClearsArea.chestNear(who, world, this.area, box -> Box.has(box, fits));
        if (beside != null && !this.badChests.contains(beside)) {
            return beside;
        }
        ServerPlayer you = world.getPlayerByUUID(now.whose) instanceof ServerPlayer near ? near : null;
        return Stock.chests(who, you).stream().filter(p -> !this.badChests.contains(p) && Box.at(world, p) != null && Box.has(Box.at(world, p), fits)).findFirst().orElse(null);
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.fetches = false;
        this.shiftTo = who.level().getGameTime() + SHIFT;
        this.forget();
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || who.life().plan != this.job || !this.claims(who);
    }

    @Override
    public void end(BoryaEntity who) {
        this.halt(who);
        if (this.fetches && who.level() instanceof ServerLevel world) {
            this.toChest.closes2(world);
        }
        if (this.aim != null) {
            who.level().destroyBlockProgress(who.getId(), this.aim, -1);
        }
        who.building3(false);
        this.fetches = false;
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
        if (this.fetches) {
            Predicate<ItemStack> fits = this.needed(world, this.job);
            ToTheChest.Result result = this.toChest.tick(world, who, box -> {
                if (Box.move(box, who.bag(), fits, 64 * KINDS) == 0) {
                    this.badChests.add(this.toChest.chest());
                }
            });
            if (result != ToTheChest.Result.GO) {
                if (result == ToTheChest.Result.NOT_STEPPED_TO) {
                    this.badChests.add(this.toChest.chest());
                }
                this.fetches = false;
            }
            return;
        }
        if (this.aim == null) {
            if (time >= this.shiftTo) {
                this.restTo = time + REST;
                this.may = false;
                this.ended = true;
                return;
            }
            if (who.onGround() || this.job.down) {
                this.choose(who, world, time);
            }
            return;
        }
        this.works(who, world, time);
    }

    private void choose(BoryaEntity who, ServerLevel world, long time) {
        BlockPos next = this.job.next(world::getBlockState, at -> time < this.later.getOrDefault(at, 0L) || !world.isLoaded(at)
            || !this.job.cells.get(at).isAir() && !this.has(who, this.job.cells.get(at)), who.blockPosition());
        if (next != null) {
            this.aim = next;
            return;
        }
        if (this.job.cells.entrySet().stream().allMatch(e -> this.job.ready(e.getKey(), world.getBlockState(e.getKey())))) {
            this.finish(who, world);
            return;
        }
        BlockPos chest = this.chest(who, world, this.job);
        if (chest != null) {
            this.fetches = true;
            this.toChest.began2(who, chest);
            return;
        }
        this.halt(who);
        // Either it has to be tried again a little later, or the blocks have run out: the next look at the work tells.
        this.lookIn = -1L;
        this.restTo = time + LOOK_EVERY;
        this.ended = true;
    }

    private void works(BoryaEntity who, ServerLevel world, long time) {
        BlockPos at = this.aim;
        BlockState now = world.getBlockState(at);
        BlockState want = this.job.cells.get(at);
        if (this.job.ready(at, now)) {
            this.forget();
            return;
        }
        boolean digs = !now.isAir() && !(now.canBeReplaced() && !want.isAir());
        if (digs && !ClearsArea.digs(world, at)) {
            // A chest, a bedrock, or water behind it.
            this.leave(at);
            return;
        }
        if (!digs && (!want.canSurvive(world, at) || !this.has(who, want))) {
            this.skip(at, time);
            return;
        }
        if (!digs && !want.getCollisionShape(world, at).isEmpty()
            && !world.getEntitiesOfClass(LivingEntity.class, new AABB(at), e -> e != who && !e.isSpectator()).isEmpty()) {
            this.later.put(at, time + LATER);
            this.forget();
            return;
        }
        if (this.reaches(who, at, digs, want)) {
            this.halt(who);
            if (digs) {
                this.digs(who, world, at, now, time);
            } else if (time >= this.layIn) {
                this.layIn = time + PACE;
                this.lays(who, world, at, now, want);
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
        this.stand = this.place < PLACES ? this.standFor(who, world, at, digs, want) : null;
        if (this.stand == null) {
            this.skip(at, time);
            return;
        }
        who.building3(!this.job.down);
        who.swimming(false);
        who.sendTo(this.stand);
        this.trip = who.trip();
        this.goTo = time + GO_LONG;
    }

    private void digs(BoryaEntity who, ServerLevel world, BlockPos at, BlockState now, long time) {
        if (this.job.cells.get(at).isAir() && !this.stood.contains(at) && now.getBlock().asItem() instanceof BlockItem) {
            // His own prop: he takes it back whole, with a tool or without.
            ItemStack back = new ItemStack(now.getBlock());
            world.destroyBlock(at, false, who);
            who.swing(InteractionHand.MAIN_HAND);
            who.stow(back);
            this.forget();
            return;
        }
        if (now.requiresCorrectToolForDrops() && !Breaking.withMines(now, Burrow.bestFor(who, now))) {
            this.leave(at);
            return;
        }
        if (this.job.down && Direction.stream().anyMatch(side -> !world.getFluidState(at.below().relative(side)).isEmpty())) {
            // Water or lava below: the well ends here.
            this.job.cells.keySet().stream().filter(p -> p.getY() <= at.getY()).forEach(this.job.left::add);
            this.forget();
            return;
        }
        ItemStack hand = who.getMainHandItem();
        boolean wears = now.getDestroySpeed(world, at) > 0.0F;
        if (Burrow.diggingOut(who, world, at, this)) {
            this.job.was.putIfAbsent(at.immutable(), now);
            if (wears && hand == who.getMainHandItem() && hand.isDamageableItem()) {
                hand.hurtAndBreak(1, who, EquipmentSlot.MAINHAND);
            }
            if (this.job.cells.get(at).isAir()) {
                this.job.done++;
                this.forget();
            }
            // Otherwise the new block goes into the same cell at once: there is no hole to fall into.
            this.layIn = time + PACE;
        }
    }

    private void lays(BoryaEntity who, ServerLevel world, BlockPos at, BlockState now, BlockState want) {
        BlockState state = want;
        int costs = Blueprint.costs(want);
        if (costs > 0) {
            Item item = Blueprint.materials(want).stream().filter(one -> count(who, one) >= costs).findFirst().orElse(null);
            if (item == null) {
                return;
            }
            if (item != want.getBlock().asItem()) {
                state = Block.byItem(item).defaultBlockState();
                this.job.settled.add(at);
            }
            spend(who, item, costs);
        }
        this.job.was.putIfAbsent(at.immutable(), now);
        BlockPos other = Blueprint.second(state) ? null : Blueprint.other(at, state);
        if (other != null && this.job.cells.containsKey(other) && world.getBlockState(other).canBeReplaced()) {
            // Both halves at once: alone each of them falls off.
            this.job.was.putIfAbsent(other.immutable(), world.getBlockState(other));
            world.setBlock(at, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            world.setBlock(other, this.job.cells.get(other), Block.UPDATE_ALL);
            this.job.done++;
        } else {
            world.setBlock(at, Block.updateFromNeighbourShapes(state, world, at), Block.UPDATE_ALL);
        }
        this.job.done++;
        world.playSound(null, at, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        world.gameEvent(GameEvent.BLOCK_PLACE, at, GameEvent.Context.of(who, state));
        who.swing(InteractionHand.MAIN_HAND);
        Gaze.eye3(who, Vec3.atCenterOf(at));
    }

    private static void spend(BoryaEntity who, Item item, int count) {
        int left = count;
        if (who.getMainHandItem().is(item)) {
            int part = Math.min(left, who.getMainHandItem().getCount());
            who.getMainHandItem().shrink(part);
            left -= part;
        }
        for (int slot = 0; left > 0 && slot < who.bag().getContainerSize(); slot++) {
            ItemStack stack = who.bag().getItem(slot);
            if (stack.is(item)) {
                int part = Math.min(left, stack.getCount());
                stack.shrink(part);
                left -= part;
            }
        }
        who.bag().setChanged();
    }

    private boolean reaches(BoryaEntity who, BlockPos at, boolean digs, BlockState want) {
        if (!who.onGround() && !(this.job.down && who.onClimbable())) {
            return false;
        }
        return this.reaches(who.position(), who.getEyePosition(), at, digs, want);
    }

    private boolean reaches(Vec3 feet, Vec3 eye, BlockPos at, boolean digs, BlockState want) {
        if (eye.distanceTo(Vec3.atCenterOf(at)) > HAND) {
            return false;
        }
        BlockPos in = BlockPos.containing(feet.x, feet.y + 0.01, feet.z);
        if (this.job.down) {
            // Down the well he digs right under himself, the ladder is on the wall beside him.
            return in.getX() == at.getX() && in.getZ() == at.getZ() && in.getY() >= at.getY() && in.getY() <= at.getY() + 1;
        }
        BlockPos under = in.below();
        if (digs) {
            // He may stand on a block that is changed at once, but not on one that is taken away.
            return !under.equals(at) || !want.isAir();
        }
        return !in.equals(at) && !in.above().equals(at) || want.getBlock() instanceof LadderBlock;
    }

    private BlockPos standFor(BoryaEntity who, ServerLevel world, BlockPos at, boolean digs, BlockState want) {
        if (this.job.down) {
            BlockPos here = world.getBlockState(at).isAir() ? at : at.above();
            return this.badPlaces.contains(here) ? null : here;
        }
        BlockPos best = null;
        double nearest = Double.MAX_VALUE;
        for (BlockPos m : BlockPos.betweenClosed(at.offset(-4, -5, -4), at.offset(4, 3, 4))) {
            double far = who.position().distanceToSqr(Vec3.atBottomCenterOf(m));
            if (far < nearest && !this.badPlaces.contains(m) && world.isLoaded(m) && !Terrain.wet(world, m) && Terrain.standable(world, m, who.getBbHeight())) {
                Vec3 feet = Vec3.atBottomCenterOf(m);
                if (this.reaches(feet, feet.add(0.0, who.getEyeHeight(), 0.0), at, digs, want)) {
                    nearest = far;
                    best = m.immutable();
                }
            }
        }
        return best != null ? best : this.pillar(world, at);
    }

    /** Too high from anywhere: a free cell in the air beside the building, the walker gets there on a pillar of his own. */
    private BlockPos pillar(ServerLevel world, BlockPos at) {
        for (int far = 2; far <= 3; far++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos p = at.relative(side, far).below();
                boolean open = !this.job.cells.containsKey(p) && !this.badPlaces.contains(p) && world.isLoaded(p);
                for (int down = -2; open && down <= 12 && (down <= 0 || world.getBlockState(p.below(down)).canBeReplaced()); down++) {
                    open = world.getBlockState(p.below(down)).canBeReplaced() && !this.job.cells.containsKey(p.below(down));
                }
                if (open) {
                    return p;
                }
            }
        }
        return null;
    }

    private void leave(BlockPos at) {
        this.job.left.add(at.immutable());
        this.forget();
    }

    private void skip(BlockPos at, long time) {
        if (this.tries.merge(at.immutable(), 1, Integer::sum) >= TRIES) {
            McFriend.LOGGER.info("Боря: чертёж — {} не выходит, оставляю", at.toShortString());
            this.job.left.add(at.immutable());
        } else {
            this.later.put(at.immutable(), time + LATER);
        }
        this.forget();
    }

    private void finish(BoryaEntity who, ServerLevel world) {
        Blueprint now = this.job;
        if (!this.again && !now.left.isEmpty()) {
            // What could not be reached in the middle of the work is often easy at its end.
            this.again = true;
            now.left.clear();
            this.tries.clear();
            this.later.clear();
            return;
        }
        if (now.down) {
            int top = now.bounds().y2() + 1;
            if (who.getY() < top - 0.5) {
                this.climbs(who, world, top);
                return;
            }
        }
        who.life().finished(now);
        who.life().plan = null;
        this.ended = true;
        McFriend.LOGGER.info("Боря: чертёж «{}» — готово: {} из {}, не вышло {}", now.name, now.done, now.total, now.left.size());
        if (world.getPlayerByUUID(now.whose) instanceof ServerPlayer you) {
            BoryaChat.report(you, who, now.left.isEmpty() ? "Готово! Смотри." : "Готово, только " + now.left.size() + " блоков не вышло.",
                "Боря закончил: " + now.name + ", блоков " + now.done + ", не вышло " + now.left.size());
        }
    }

    /** Up the ladder and off it. */
    private void climbs(BoryaEntity who, ServerLevel world, int top) {
        if (who.onClimbable() || !who.onGround()) {
            who.setDeltaMovement(0.0, 0.2, 0.0);
            return;
        }
        if (this.trip < 0 || who.trip() != this.trip || who.goalsMove() == null && world.getGameTime() % LOOK_EVERY == 0L) {
            BlockPos from = who.blockPosition().atY(top);
            BlockPos out = Direction.Plane.HORIZONTAL.stream().map(from::relative).filter(p -> Terrain.standable(world, p, who.getBbHeight())).findFirst().orElse(from);
            who.sendTo(out);
            this.trip = who.trip();
        }
    }

    private void halt(BoryaEntity who) {
        if (this.trip >= 0 && who.trip() == this.trip) {
            who.stop();
        }
        this.trip = -1;
    }

    private void forget() {
        this.aim = null;
        this.stand = null;
        this.place = 0;
        this.badPlaces.clear();
    }
}
