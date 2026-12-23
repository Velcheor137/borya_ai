package net.donila.friend.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Notice;
import net.donila.friend.drop.Drops;
import net.donila.friend.drop.Toss;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errand;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Hitch;
import net.donila.friend.errand.Things;
import net.donila.friend.mind.Settings;
import net.donila.friend.talk.PlayerLanguage;
import net.donila.friend.wood.Trees;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Goes, gathers, brings and plants what the player has asked for in the chat or in the window. */
public final class DoesErrand implements Task {
    public static final int RANK = 11;
    private static final int STUCK = 200;
    private static final int STUCK_WALKING = 400;
    /** The way to the player is worth more tries: he may be carried over, or be given blocks for a bridge. */
    private static final int STUCK_TO_YOU = 500;
    private static final int STUCK_NO_BLOCKS = 800;
    private static final int CARRIED_OVER = 300;
    private static final int FAILS = 3;
    private static final int SCARES = 3;
    /** For one lying thing: so many ticks, more for every block of the way, and so many walks that ended short of it. */
    private static final int REACH = 100;
    private static final int REACH_BLOCK = 15;
    private static final int REACH_WALKS = 2;
    private static final double REACH_NEAR = 8.0;
    private static final double SAME_PLACE = 3.0;
    private static final int THINKS = 40;
    private static final int LID = 12;
    private static final int THROW_EACH = 5;
    private static final int PLANT_EACH = 10;
    private static final int STAYS = 600;
    public static final double YOU_FAR = 64.0;
    private final Parcel feet = new Parcel();
    /** Things he could not get to and where they lay: a fallen one is worth another try. */
    private final Map<UUID, Vec3> skipped = new HashMap<>();
    private final Set<BlockPos> notHere = new HashSet<>();
    private Errand errand;
    private ItemEntity aim;
    private int aimTo;
    private int walks;
    private BlockPos spot;
    private Vec3 wayTo;
    private double nearest;
    private int nearerAt;
    private boolean sent;
    private int fails;
    private boolean hadBlocks;
    private int notBefore;
    private boolean opened;
    /** The walk to the player given up for want of blocks: with blocks he sets off again. */
    private Errand given;
    private boolean falling;
    private String brought = "";

    private enum Way {
        GOING,
        THERE,
        STUCK
    }

    @Override
    public String name() {
        return this.errand == null ? "поручение" : this.errand.kind.word;
    }

    @Override
    public int rank() {
        return RANK;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        if (who.errand() != null) {
            this.given = null;
        } else if (this.given != null && who.hitch().reason(who.level().getGameTime()) != Hitch.Reason.NO_ROAD) {
            this.given = null;
        } else if (this.given != null && who.existsThanBuilding() && you(who, this.given) instanceof ServerPlayer you) {
            Errands.walk(you, who, Errand.Kind.COME, you.blockPosition(), "О, блоки! Теперь дойду.");
            this.given = null;
        }
        this.errand = who.errand();
        return this.errand != null && !who.isSleeping() && !who.inFaint() && you(who, this.errand) != null;
    }

    @Override
    public void begin(BoryaEntity who) {
        this.skipped.clear();
        this.notHere.clear();
        this.aim = null;
        this.spot = null;
        this.wayTo = null;
        this.sent = false;
        this.hadBlocks = who.existsThanBuilding();
        this.notBefore = 0;
        this.opened = false;
        this.falling = true;
        this.brought = "";
        this.feet.reset();
    }

    @Override
    public boolean done(BoryaEntity who) {
        return who.errand() == null || who.errand() != this.errand || who.isSleeping() || you(who, this.errand) == null;
    }

    @Override
    public void end(BoryaEntity who) {
        this.shut(who);
        // While he runs from the heat his feet are not ours: a stop here used to leave him standing by the lava.
        if (!who.fleeing()) {
            who.stop();
        }
        who.hurry(false);
        who.swimming(false);
        who.building3(false);
        Gaze.release2(who, this.aim);
        Gaze.release2(who, you(who, this.errand));
        this.aim = null;
    }

    @Override
    public String doing() {
        return this.errand == null ? "" : this.errand.carrying ? "несёт тебе" : "ищет";
    }

    private static ServerPlayer you(BoryaEntity who, Errand e) {
        return who.level() instanceof ServerLevel world && world.getPlayerByUUID(e.whose) instanceof ServerPlayer you
            && !you.isSpectator() && you.isAlive() && you.distanceTo(who) <= YOU_FAR ? you : null;
    }

    @Override
    public void tick(BoryaEntity who) {
        Errand e = this.errand;
        ServerPlayer you = you(who, e);
        if (you == null || !(who.level() instanceof ServerLevel world)) {
            return;
        }
        if (++e.spent > e.kind.longest) {
            this.late(who, you, e);
            return;
        }

        if (e.scares >= SCARES && (e.carrying || e.kind == Errand.Kind.COME || e.kind == Errand.Kind.GO)) {
            this.gives(who, you, e, Hitch.Reason.DANGER);
            return;
        }
        if (e.carrying) {
            this.brings(who, you, e);
            return;
        }
        switch (e.kind) {
            case GATHER, GIFT -> this.gathers(who, world, you, e);
            case COME -> {
                Gaze.eye3(who, you);
                this.arrives(who, you, this.comes(who, you), "Тут я.");
            }
            case GO -> this.arrives(who, you, this.go(who, e.place, e.place.getBottomCenter().add(0.0, 1.0, 0.0), 2.0), "Пришёл.");
            case CHEST -> this.intoChest(who, world, you, e);
            case PLANT -> this.plants(who, world, you, e);
            default -> e.carrying = true;
        }
    }

    /** Under the player's feet is not «here»: he counts as come only on the same level, and builds up to it if he can. */
    private Way comes(BoryaEntity who, ServerPlayer you) {
        boolean flies = Follow.flies(you);
        boolean level = flies || you.isInWater() || Math.abs(who.getY() - Follow.height(you)) <= 1.0;
        BlockPos beside = this.fails > 0 && !flies && who.existsThanBuilding() ? Follow.beside(who, you) : null;
        return this.go(who, beside != null ? beside : Follow.stands(you), you.position(), level ? 2.5 : -1.0, beside != null);
    }

    private Way go(BoryaEntity who, BlockPos whereTo, Vec3 target, double reach) {
        return this.go(who, whereTo, target, reach, false);
    }

    private Way go(BoryaEntity who, BlockPos whereTo, Vec3 target, double reach, boolean exact) {
        double far = who.position().distanceTo(target);
        if (far <= reach) {
            if (this.feet.go2(who)) {
                who.stop();
            }
            this.wayTo = null;
            return Way.THERE;
        }
        if (this.wayTo == null || this.wayTo.distanceTo(target) > 1.5 || far < this.nearest - 0.5) {
            this.wayTo = target;
            this.nearest = far;
            this.nearerAt = who.tickCount;
            this.sent = false;
            this.fails = 0;
        }
        boolean blocks = who.existsThanBuilding();
        if (blocks && !this.hadBlocks) {
            this.nearerAt = who.tickCount;
            this.fails = 0;
        }
        this.hadBlocks = blocks;

        Errand e = this.errand;
        boolean toYou = e.carrying || e.kind == Errand.Kind.COME;
        int waits = who.tickCount - this.nearerAt;
        int most = !toYou ? STUCK : blocks || e.carrying ? STUCK_TO_YOU : STUCK_NO_BLOCKS;
        if (waits > Math.max(most, STUCK_WALKING) || waits > most && !this.feet.go2(who)) {
            this.wayTo = null;
            who.stop();
            return Way.STUCK;
        }
        if (toYou && this.fails >= FAILS && waits > CARRIED_OVER && who.tickCount % 20 == 0
            && Teleport.towardYouDatNoRoad(who, you(who, e), "поручение")) {
            this.wayTo = null;
            return Way.GOING;
        }
        if (this.feet.timeTo(who, target, 1.5)) {
            if (this.sent && !this.feet.go2(who) && ++this.fails == FAILS && (toYou || e.kind == Errand.Kind.GO)) {
                this.cannotReach(who, e);
            }
            this.sent = true;
            who.hurry(true);
            who.swimming(true);
            who.building3(toYou || e.kind != Errand.Kind.GATHER && e.kind != Errand.Kind.PLANT);
            if (exact) {
                who.sendToExact(whereTo);
            } else {
                who.sendTo(whereTo);
            }
            this.feet.sentOff(who, target);
        }
        return Way.GOING;
    }

    /** He keeps trying, but the player already knows what is wrong. */
    private void cannotReach(BoryaEntity who, Errand e) {
        long now = who.level().getGameTime();
        who.hitch().met(Hitch.Reason.NO_ROAD, whereTo(e), now);
        e.say = "";
        if (who.hitch().timeToTell(now)) {
            BoryaChat.trouble(you(who, e), who);
        }
    }

    private static String whereTo(Errand e) {
        return e.kind == Errand.Kind.GO && !e.carrying ? "на показанное место" : "к игроку";
    }

    /** He gives the walk up and says why, unless he has just said it. */
    private void gives(BoryaEntity who, ServerPlayer you, Errand e, Hitch.Reason reason) {
        long now = who.level().getGameTime();
        who.hitch().met(reason, whereTo(e), now);
        boolean tell = who.hitch().timeToTell(now);
        String held = e.got.isEmpty() ? "" : " Вещи пока у меня.";
        this.fails(who, you, tell ? "" : "Нет, никак не дойду." + held,
            "Боря не дошёл и бросил поручение" + (e.got.isEmpty() ? "" : ", вещи у него: " + Errand.words(e.got)));
        if (tell) {
            BoryaChat.trouble(you, who);
        }
    }

    /** «Иду» is said when he sees the road, not when he is asked. */
    private void says(BoryaEntity who, ServerPlayer you, Errand e) {
        boolean searches = who.searchRoad();
        if (!e.say.isEmpty() && (this.feet.go2(who) && !searches || searches && e.spent >= THINKS)) {
            String said = searches ? "Сейчас, дорогу ищу." : e.say;
            e.say = "";
            BoryaChat.report(you, who, said, "");
        }
    }

    private void arrives(BoryaEntity who, ServerPlayer you, Way way, String said) {
        if (way == Way.THERE) {
            who.hitch().gone();
            who.waitsTo(who.level().getGameTime() + STAYS);
            this.finish(who, you, said, "Боря дошёл");
        } else if (way == Way.STUCK) {
            this.gives(who, you, this.errand, Hitch.Reason.NO_ROAD);
        } else {
            this.says(who, you, this.errand);
        }
    }

    private void gathers(BoryaEntity who, ServerLevel world, ServerPlayer you, Errand e) {
        if (this.aim != null && (!this.aim.isAlive() || !e.about(this.aim))) {
            this.aim = null;
        }
        if (this.aim == null && !e.enough()) {
            this.aim = this.nearest(who, world, e);
            this.wayTo = null;
            this.walks = 0;
            this.aimTo = who.tickCount + REACH + (this.aim == null ? 0 : (int)(who.distanceTo(this.aim) * REACH_BLOCK));
        }
        if (this.aim == null) {
            if (!e.enough() && world.getGameTime() < e.waitTo) {
                if (e.kind == Errand.Kind.GIFT && e.taken == 0) {
                    who.stop();
                    Gaze.eye3(who, you);
                    return;
                }
                if (e.kind == Errand.Kind.GATHER && this.leavesFall(who, world, e)) {
                    this.go(who, e.place, e.place.getBottomCenter(), 4.0);
                    return;
                }
            }
            this.gathered(who, you, e, false);
            return;
        }

        Gaze.eye3(who, this.aim);
        if (!Pickup.tookOut2(who, this.aim)) {
            boolean walked = this.sent && !this.feet.go2(who);
            if (this.go(who, this.aim.blockPosition(), this.aim.position(), 0.3) == Way.STUCK || walked && this.feet.go2(who) && who.distanceTo(this.aim) < REACH_NEAR && ++this.walks >= REACH_WALKS || who.tickCount > this.aimTo) {
                this.leaves(who, world, e);
            }
            return;
        }

        who.stop();
        if (this.aim.hasPickUpDelay()) {
            return;
        }
        ItemEntity lying = this.aim;
        ItemStack was = lying.getItem().copy();
        boolean own = e.keep || e.kind == Errand.Kind.GIFT;
        // For himself he takes it as a gift: thanks, tries the tool on. For the player he only carries it.
        boolean took = own
            ? who.pull(lying)
            : !who.hasBagOverflow() && !Drops.gather(who, lying.getBoundingBox(), who::stow, Drops.AGED.and(one -> one == lying)).isEmpty();
        this.aim = null;
        if (!took) {
            this.gathered(who, you, e, true);
            return;
        }
        if (this.skipped.remove(lying.getUUID()) != null) {
            e.unreached = this.skipped.size();
        }
        e.add(was.copyWithCount(was.getCount() - (lying.isAlive() ? lying.getItem().getCount() : 0)));
    }

    /** Whatever lies beside the thing he cannot get to is out of his reach as well. */
    private void leaves(BoryaEntity who, ServerLevel world, Errand e) {
        Vec3 there = this.aim.position();
        for (ItemEntity one : world.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(there, SAME_PLACE * 2.0, SAME_PLACE, SAME_PLACE * 2.0), e::about)) {
            if (one == this.aim || Math.abs(one.getY() - who.getY()) > 1.0) {
                this.skipped.put(one.getUUID(), one.position());
            }
        }
        who.stop();
        this.wayTo = null;
        this.aim = null;
        e.unreached = this.skipped.size();
    }

    private boolean skips(ItemEntity one) {
        Vec3 was = this.skipped.get(one.getUUID());
        return was != null && was.distanceTo(one.position()) < 1.0;
    }

    private ItemEntity nearest(BoryaEntity who, ServerLevel world, Errand e) {
        Vec3 centre = e.kind == Errand.Kind.GIFT ? who.position() : e.place.getCenter();
        double far = e.kind == Errand.Kind.GIFT ? Errand.FAR : e.radius + 1.0;
        ItemEntity best = null;
        for (ItemEntity one : world.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(centre, far * 2.0, far * 2.0, far * 2.0), e::about)) {
            if (!this.skips(one) && !one.isInLava() && (best == null || one.distanceToSqr(who) < best.distanceToSqr(who))) {
                best = one;
            }
        }
        return best;
    }

    /** Leaves without a trunk still drop saplings, so it is worth waiting under them. */
    private boolean leavesFall(BoryaEntity who, ServerLevel world, Errand e) {
        if (who.tickCount % 40 == 0) {
            int r = Math.min(e.radius, 8);
            this.falling = false;
            for (BlockPos p : BlockPos.betweenClosed(e.place.offset(-r, -2, -r), e.place.offset(r, 12, r))) {
                BlockState s = world.isLoaded(p) ? world.getBlockState(p) : null;
                if (s != null && Trees.aliveLeaf(s) && s.hasProperty(LeavesBlock.DISTANCE) && s.getValue(LeavesBlock.DISTANCE) == LeavesBlock.DECAY_DISTANCE) {
                    this.falling = true;
                    break;
                }
            }
        }
        return this.falling;
    }

    private void gathered(BoryaEntity who, ServerPlayer you, Errand e, boolean full) {
        String missed = (full ? " В мешок больше не лезет." : "") + (e.unreached > 0 ? " До остального не долезу." : "");
        if (e.got.isEmpty()) {
            boolean gift = e.kind == Errand.Kind.GIFT;
            this.fails(who, you, full ? "Мешок полный. Забери у меня что-нибудь." : e.unreached > 0 ? "Вижу, но не долезу." : gift ? "Не вижу, что ты бросил. Кинь ещё раз." : "Поискал, ничего такого нет.",
                full ? "Боря ничего не взял: мешок полный" : "Боря ничего не поднял");
        } else if (e.keep || e.kind == Errand.Kind.GIFT) {
            String words = Errand.words(e.got);
            if (e.kind == Errand.Kind.GATHER) {
                this.told(who, you, Notice.Kind.GATHER, words, "оставил себе", missed(e, full), "Боря взял: " + words);
                return;
            }
            // The gear says itself that he cannot use the thing and gives it back.
            if (who.gear().back() == null) {
                this.finish(who, you, "Взял: " + words + "." + missed, "Боря взял: " + words);
            } else {
                this.finish(who, you, "", "Боря взял посмотреть: " + words);
            }
        } else {
            e.carrying = true;
            this.brought = missed(e, full);
        }
    }

    private void brings(BoryaEntity who, ServerPlayer you, Errand e) {
        Gaze.eye3(who, you);
        if (!e.got.isEmpty()) {
            Way way = this.go(who, you.blockPosition(), you.position(), 3.0);
            if (way == Way.STUCK) {
                this.gives(who, you, e, Hitch.Reason.NO_ROAD);
            }
            if (way != Way.THERE || who.tickCount < this.notBefore) {
                return;
            }
            who.hitch().gone();
            String words = Errand.words(e.got);
            int given = 0;
            for (ItemStack one : e.got) {
                int left = one.getCount();
                while (left > 0) {
                    ItemStack part = Toss.take(who.bag(), one, Math.min(left, one.getMaxStackSize()));
                    if (part.isEmpty()) {
                        break;
                    }
                    left -= part.getCount();
                    given += part.getCount();
                    Toss.underFeet(who, part, you.position());
                }
            }
            e.got.clear();
            this.notBefore = who.tickCount + THROW_EACH;
            if (given == 0) {
                this.finish(who, you, "Ой. А вещей-то уже нет.", "Отдавать оказалось нечего");
            } else if (e.kind == Errand.Kind.GATHER) {
                this.told(who, you, Notice.Kind.GATHER, words, "отдал тебе", this.brought, "Боря отдал игроку: " + words);
            } else {
                this.finish(who, you, "Держи: " + words + ".", "Боря отдал игроку: " + words);
            }
            return;
        }
        this.finish(who, you, "", "");
    }

    private void intoChest(BoryaEntity who, ServerLevel world, ServerPlayer you, Errand e) {
        Container box = Box.at(world, e.place);
        if (box == null) {
            this.fails(who, you, "А сундука-то нет.", "Сундука на месте не оказалось");
            return;
        }
        Gaze.eye3(who, e.place.getCenter());
        if (!this.opened) {
            Way way = this.go(who, e.place, e.place.getCenter(), 2.6);
            if (way == Way.STUCK) {
                this.fails(who, you, "До сундука не дойти.", "Боря не дошёл до сундука");
            } else if (way == Way.THERE) {
                this.opened = true;
                this.notBefore = who.tickCount + LID;
                Box.open(world, e.place);
                who.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }
        if (who.tickCount < this.notBefore) {
            return;
        }

        Predicate<ItemStack> fits = Errands.mayGive(e.what);
        List<ItemStack> before = held(who.bag(), fits);
        int moved = Box.move(who.bag(), box, fits, e.number > 0 ? e.number : Integer.MAX_VALUE);
        List<ItemStack> after = held(who.bag(), fits);
        List<ItemStack> put = new ArrayList<>();
        for (ItemStack one : before) {
            int left = after.stream().filter(a -> ItemStack.isSameItemSameComponents(a, one)).mapToInt(ItemStack::getCount).sum();
            if (one.getCount() > left) {
                put.add(one.copyWithCount(one.getCount() - left));
            }
        }
        String words = Errand.words(put);
        if (moved == 0) {
            this.fails(who, you, "В сундук ничего не влезло.", "В сундук ничего не влезло");
        } else {
            this.told(who, you, Notice.Kind.CHEST, words, "положил в сундук", "", "Боря положил в сундук: " + words);
        }
    }

    private static List<ItemStack> held(Container bag, Predicate<ItemStack> fits) {
        List<ItemStack> all = new ArrayList<>();
        for (int slot = 0; slot < bag.getContainerSize(); slot++) {
            ItemStack stack = bag.getItem(slot);
            if (!stack.isEmpty() && fits.test(stack)) {
                ItemStack same = all.stream().filter(a -> ItemStack.isSameItemSameComponents(a, stack)).findFirst().orElse(null);
                if (same == null) {
                    all.add(stack.copy());
                } else {
                    same.grow(stack.getCount());
                }
            }
        }
        return all;
    }

    private void shut(BoryaEntity who) {
        if (this.opened) {
            this.opened = false;
            Box.close(who.level(), this.errand.place);
        }
    }

    private void plants(BoryaEntity who, ServerLevel world, ServerPlayer you, Errand e) {
        if (who.tickCount < this.notBefore) {
            return;
        }
        ItemStack sapling = e.enough() ? ItemStack.EMPTY : sapling(who, e.what);
        if (sapling.isEmpty()) {
            this.planted(who, you, e, "");
            return;
        }
        BlockState tree = ((BlockItem)sapling.getItem()).getBlock().defaultBlockState();
        if (this.spot == null || !fits(world, this.spot, tree)) {
            this.spot = this.spot(who, world, e, tree);
            this.wayTo = null;
        }
        if (this.spot == null) {
            this.planted(who, you, e, "больше места нет");
            return;
        }

        Gaze.eye3(who, this.spot.getCenter());
        Way way = this.go(who, this.spot, this.spot.getBottomCenter(), 2.5);
        if (way == Way.STUCK) {
            this.notHere.add(this.spot);
            this.spot = null;
        } else if (way == Way.THERE) {
            world.setBlock(this.spot, tree, 3);
            world.playSound(null, this.spot, tree.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 0.8F, 1.0F);
            who.swing(InteractionHand.MAIN_HAND);
            sapling.shrink(1);
            who.bag().setChanged();
            e.taken++;
            this.spot = null;
            this.notBefore = who.tickCount + PLANT_EACH;
        }
    }

    private void planted(BoryaEntity who, ServerPlayer you, Errand e, String more) {
        if (e.taken == 0) {
            this.fails(who, you, more.isEmpty() ? "Саженцев-то у меня и нет." : "Тут сажать негде.", "Боря ничего не посадил");
        } else {
            this.told(who, you, Notice.Kind.PLANT, String.format(Locale.ROOT, PlayerLanguage.tr(you, "саженцы ×%s"), e.taken), "", more, "Боря посадил саженцев: " + e.taken);
        }
    }

    static ItemStack sapling(BoryaEntity who, String what) {
        Predicate<ItemStack> fits = Things.filter(what);
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack stack = who.bag().getItem(slot);
            if (stack.getItem() instanceof BlockItem block && block.getBlock() instanceof SaplingBlock && fits.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private BlockPos spot(BoryaEntity who, ServerLevel world, Errand e, BlockState tree) {
        int r = Math.min(e.radius, 8);
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(e.place.offset(-r, -3, -r), e.place.offset(r, 3, r))) {
            if ((best == null || p.distSqr(e.place) < best.distSqr(e.place)) && !this.notHere.contains(p) && world.isLoaded(p) && fits(world, p, tree)) {
                best = p.immutable();
            }
        }
        return best;
    }

    /** Free ground with open sky and three cells to the next tree, so that everything grows and he can walk between. */
    private static boolean fits(ServerLevel world, BlockPos p, BlockState tree) {
        if (!world.getBlockState(p).isAir() || !tree.canSurvive(world, p) || !world.canSeeSky(p)
            || !world.getEntitiesOfClass(LivingEntity.class, new AABB(p)).isEmpty()) {
            return false;
        }
        for (BlockPos near : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 2, 3))) {
            BlockState s = world.getBlockState(near);
            if (Trees.log(s) || s.getBlock() instanceof SaplingBlock) {
                return false;
            }
        }
        return true;
    }

    private void late(BoryaEntity who, ServerPlayer you, Errand e) {
        if (e.kind == Errand.Kind.GATHER && !e.carrying && !e.keep && !e.got.isEmpty()) {
            e.carrying = true;
            e.spent = e.kind.longest / 2;
            return;
        }
        this.fails(who, you, e.got.isEmpty() ? "Долго вожусь, не выходит." : "Долго вожусь. Вещи пока у меня.", "Боря не успел и бросил поручение");
    }

    private static String missed(Errand e, boolean full) {
        return full ? "мешок полон" : e.unreached > 0 ? "до остального не добраться" : "";
    }

    /** The work is done: the player gets one line about it, and Borya does not repeat it aloud. */
    private void told(BoryaEntity who, ServerPlayer you, Notice.Kind kind, String what, String where, String more, String event) {
        List<Component> parts = new ArrayList<>(List.of(Component.literal(what)));
        for (String part : List.of(where, more)) {
            if (!part.isEmpty()) {
                parts.add(Notice.part(you, part));
            }
        }
        Notice.send(you, kind, parts);
        this.finish(who, you, Settings.get().notices ? "" : "Готово.", event);
    }

    /** It has not worked out: the reason is kept for «почему?», and the rest of the request is dropped. */
    private void fails(BoryaEntity who, ServerPlayer you, String said, String event) {
        this.given = this.errand.kind == Errand.Kind.COME && who.hitch().reason(who.level().getGameTime()) == Hitch.Reason.NO_ROAD && !who.existsThanBuilding() ? this.errand : null;
        who.refusals().add(this.errand.kind.word, event, who.level().getGameTime());
        this.finish(who, you, said, event);
        BoryaChat.giveUpSteps(you);
    }

    private void finish(BoryaEntity who, ServerPlayer you, String said, String event) {
        McFriend.LOGGER.info("Боря: поручение «{}» кончено, взято {}, не достал {}", this.errand.kind.word, this.errand.taken, this.errand.unreached);
        this.shut(who);
        who.errand(null);
        BoryaChat.report(you, who, said, event);
    }
}
