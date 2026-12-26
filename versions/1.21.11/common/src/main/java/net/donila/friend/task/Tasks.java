package net.donila.friend.task;

import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.donila.friend.McFriend;
import net.donila.friend.diagnostics.StuckGuard;
import net.donila.friend.module.FriendModules;
import net.donila.friend.module.recovery.RecoveryTask;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Hitch;
import net.donila.friend.move.Terrain;
import net.donila.friend.talk.Lines;
import net.donila.friend.talk.Remark;
import net.donila.friend.nodes.built.Built;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public final class Tasks {
    private static final int BROKEN_TICKS = 600;
    static final Set<String> OFF = Set.of("Поесть");
    private final List<Task> all;
    /** What he does in the other worlds: goes along, fights, eats and does what he is asked. The household and the bed wait at home. */
    private static final Set<Class<? extends Task>> ABROAD = Set.of(Fallen.class, Faint.class, GoesOut.class, Fight.class, Foe.class, WalledIn.class, GivesWay.class, Listens.class,
        LooksOver.class, Received.class, BringBack.class, Tool.class, HoldsValuable.class, Eat.class, DoesErrand.class, SavesThings.class, CraftsForYou.class, DoesChore.class, DigsForYou.class,
        Gestures.class, Follow.class, Boom.class, Ashore.class, WaitsHere.class, Fear.class, Pickup.class, Grumble.class, Tell.class, Hide.class, Dismantle.class, ClearsArea.class, BuildsPlan.class,
        NothingToDo.class);
    private final DeliverCarcass carcasses = new DeliverCarcass();
    private final Task rod;
    private Task current;
    private Task pushesOut;
    private int broken;
    /** The last tick the player's big work could go on. */
    private int givenAt = -GIVEN_FOR;
    private static final int ASIDE = 80;
    /** A short stop of the big work is not a reason to run to his own garden. */
    private static final int GIVEN_FOR = 60;
    /** From this rank on a task finds its way back by itself: orders, errands and dangers come first anyway. */
    private static final int ERRANDS = 10;
    private static final int TORN_FOR = 2400;
    private static final int ASIDE_TRIES = 24;
    private final StuckGuard stuck = new StuckGuard();
    /** The work something more important has torn him away from, and when. */
    private Task torn;
    private int tornAt;
    /** Till then he thinks up no new work: he has just finished one and is lazy. */
    private int restsTo;
    private final Idle boatIdle = new Idle(true, 50.0F);
    private int boatTalkIn = -1;

    private Tasks(List<Task> tasks) {
        this.all = new ArrayList<>(tasks);
        this.all.add(0, this.carcasses);
        this.all.sort(Comparator.comparingInt(Task::rank).reversed());
        this.rod = tasks.stream().filter(task -> task instanceof Fishing && task.rank() == Treasures.RANK).findFirst().orElseThrow();
    }

    public static void registerIntegrations() {
        FogRetreat.register();
    }

    public static Tasks forBorya(HomeBuilding building) {
        List<Task> tasks = new ArrayList<>(
            List.of(
                new Fallen(),
                new Faint(),
                new GoesOut(),
                new Fight(),
                new Foe(),
                new WalledIn(),
                new LeadHome(),
                new RecoveryTask(),
                new MinePrep(),
                building,
                new Unload(),
                new WalkHome(),
                new FogRetreat(),
                new LearnsToDig(),
                new PickaxeGrief(),
                new NewPickaxe(),
                new OreForYou(),
                new AfterSleep(),
                new GivesWay(),
                new Flower(),
                new ShowsOre(),
                new PicksUpOre(),
                new Mines(),
                new Listens(),
                new GivesOre(),
                new LooksOver(),
                new PlaysWithCrystals(),
                new Berries(),
                new HoldsFish(),
                new ForGift(),
                new Received(),
                new BringBack(),
                new Tool(),
                new HoldsValuable(),
                new Eat(),
                new DoesErrand(),
                new SavesThings(),
                new CraftsForYou(),
                new DoesChore(),
                new Fishing(false),
                new DigsForYou(),
                new Hunts(),
                new Trades(),
                new RollsBooks(),
                new SortsChests(),
                new Gestures(),
                new AsksForPiece(),
                new AsksIntoMine(),
                new AsksByDay(),
                new AsksByNight(),
                new Follow(),
                new Boom(),
                new Ashore(),
                new WaitsHere(),
                new Fear(),
                new Sleep(),
                new Pickup(),
                new BedCarry(),
                new Grumble(),
                new Tell(),
                new Hide(),
                new TrainsAlone(),
                new Wood(),
                new HimselfIntoMine(),
                new Afar(),
                new Dismantle(),
                new Unloading(),
                new OreIntoChest(),
                new ForSaplings(),
                new PlantsGrove(),
                new SaplingsIntoChest(),
                new OwnFarm(),
                new Farming(),
                new Husbandry(),
                new CarriesHome(),
                new ClearsArea(),
                new BuildsPlan(),
                new DigsStone(),
                new Blocks(),
                new Treasures(),
                new Fishing(true),
                new MakesThings(),
                new HomeIdle(),
                new AtEntrance(),
                new NothingToDo()
            )
        );

        for (Task drawn : Built.all()) {
            if (!OFF.contains(drawn.name())) {
                tasks.add(drawn);
            }
        }

        return new Tasks(tasks);
    }

    public boolean withoutDoes() {
        return this.current == null
            || this.current instanceof Follow
            || this.current instanceof NothingToDo
            || this.current instanceof HomeIdle
            || this.current instanceof AtEntrance
            || this.current instanceof Blocks;
    }

    public boolean standsBehindByYou(BoryaEntity who) {
        return this.current instanceof Follow behind && behind.standsNearby(who);
    }

    public boolean leadInTunnel(BoryaEntity who) {
        return this.current instanceof Follow behind && behind.leadInTunnel(who);
    }

    public boolean behindByYou() {
        return this.current instanceof Follow;
    }

    public boolean reservesCarcass(net.minecraft.world.item.ItemStack stack) {
        return this.carcasses.reserves(stack);
    }

    public void saveCarcasses(net.minecraft.nbt.CompoundTag tag) {
        this.carcasses.save(tag);
    }

    public void loadCarcasses(net.minecraft.nbt.CompoundTag tag) {
        this.carcasses.load(tag);
    }

    public Player boatCompanion() {
        return this.current instanceof Follow follow ? follow.boatCompanion() : null;
    }

    public Task current() {
        return this.current;
    }

    Fight fight() {
        return (Fight)this.all.stream().filter(Fight.class::isInstance).findFirst().orElseThrow();
    }

    public Task pushesOut() {
        return this.pushesOut;
    }

    public String fromWhere() {
        if (this.current == null) {
            return null;
        }

        String where = this.current.fromWhere();
        return where != null ? where : this.current.getClass().getSimpleName() + ".claims";
    }

    public String now() {
        if (this.current == null) {
            return "—";
        }

        String doing = this.current.doing();
        return doing.isEmpty() ? this.current.name() : this.current.name() + " · " + doing;
    }

    public void tick(BoryaEntity who) {
        this.watches(who);
        if (this.broken > 0) {
            this.broken--;
        } else {
            try {
                if (FriendModules.ridingWithPlayer(who)) {
                    this.stepInBoat(who);
                } else {
                    this.boatTalkIn = -1;
                    this.step(who);
                }
            } catch (RuntimeException fault) {
                this.fault(who, fault);
            }
        }
    }

    private void stepInBoat(BoryaEntity who) {
        if (this.boatTalkIn < 0) {
            this.boatIdle.halt();
            this.boatTalkIn = 40;
        }
        if (this.current instanceof Eat && ((Eat)this.current).eatingInPlace()) {
            if (this.current.done(who)) {
                this.drop(who, "закончил есть в лодке", false);
            } else {
                ((Eat)this.current).eatInPlace(who);
            }
            return;
        }

        this.drop(who, "едет в лодке", true);
        for (Task task : this.all) {
            if (task instanceof Eat && task.claims(who)) {
                this.current = task;
                task.begin(who);
                ((Eat)task).eatInPlace(who);
                return;
            }
        }

        if (who.inFaint() || who.isSleeping() || who.bubble().say()) return;
        this.boatIdle.tick(who, false);
        if (--this.boatTalkIn > 0) return;

        this.boatTalkIn = 20;
        if (!who.angry() && !who.enemy().alert()
                && who.getVehicle() != null
                && who.getVehicle().getPassengers().stream().anyMatch(passenger -> passenger instanceof Player)
                && Remark.say2(who, Lines.THOUGHT, null)) {
            this.boatTalkIn = 3600;
        }
    }

    /** Half a minute on one spot although he wants to walk: he steps aside and tries again from there. */
    private void watches(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world) || !this.stuck.stuck(who.getX(), who.getY(), who.getZ(),
                who.goalsMove() != null && !who.isSleeping() && !who.inFaint() && !who.ordered() && !who.getsOut())) {
            return;
        }
        long now = world.getGameTime();
        String what = this.current == null ? "без дела" : "«" + this.current.name() + "»";
        BlockState ahead = world.getBlockState(BlockPos.containing(who.getEyePosition().add(who.getForward())));
        String words = "застрял у " + who.blockPosition().toShortString() + ", " + what + ", перед ним " + BuiltInRegistries.BLOCK.getKey(ahead.getBlock()).getPath();
        McFriend.LOGGER.warn("Боря: {}", words);
        who.life().log.add(now, words);
        who.hitch().met(Hitch.Reason.NO_ROAD, "туда, куда шёл", now);
        this.drop(who, "застрял, пробует другой путь", true);
        who.stop();
        for (int i = 0; i < ASIDE_TRIES; i++) {
            BlockPos side = who.blockPosition().offset(who.getRandom().nextInt(9) - 4, who.getRandom().nextInt(3) - 1, who.getRandom().nextInt(9) - 4);
            if (side.distManhattan(who.blockPosition()) > 1 && Terrain.standable(world, side, who.getBbHeight()) && who.sendTo(side)) {
                // Works wait until he is there.
                this.broken = ASIDE;
                return;
            }
        }
    }

    private static boolean mayHere(BoryaEntity who, Task task) {
        return OtherWorld.top(who.level()) || ABROAD.contains(task.getClass());
    }

    private void step(BoryaEntity who) {
        if (who.ordered()) {
            this.drop(who, "приказ человека", true);
        } else if (who.fleeing()) {
            if (this.current instanceof DoesErrand && who.errand() != null) {
                who.errand().scares++;
            }
            this.drop(who, "жар — отходит", true);
        } else if (who.getsOut()) {
            this.drop(who, "застрял — выбирается", true);
        } else {
            Task ended = null;
            if (this.current != null && this.current.done(who)) {
                ended = this.current;
                boolean own = ended.ownWork(who);
                this.drop(who, "кончилось само", false);
                who.freed();
                if (own || ended instanceof DoesErrand || ended instanceof CraftsForYou || ended instanceof DigsForYou) {
                    who.life().nature.worked();
                }
                if (own) {
                    this.restsTo = who.tickCount + who.life().nature.rest();
                }
            }
            if (this.current != null && this.current.ownWork(who) && !this.current.hold2(who) && this.given(who)) {
                this.drop(who, "ждёт работа от игрока", true);
            }

            for (Task task : this.inOrder(who)) {
                if (this.current != null && task.rank() <= this.current.rank()) {
                    break;
                }

                if (task != ended && mayHere(who, task) && !(task.ownWork(who) && (who.resting() || who.tickCount < this.restsTo || this.given(who))) && task.claims(who)) {
                    if (this.current != null && this.current.hold2(who) && task.rank() < 60) {
                        break;
                    }

                    this.pushesOut = task;

                    try {
                        this.drop(who, "важнее «" + task.name() + "»", true);
                    } finally {
                        this.pushesOut = null;
                    }

                    this.current = task;
                    if (task == this.torn) {
                        this.torn = null;
                    }
                    McFriend.LOGGER.info("Боря: взялся за «{}»", task.name());
                    who.life().log.add(who.level().getGameTime(), "взялся за «" + task.name() + "» у " + who.blockPosition().toShortString());
                    task.begin(who);
                    break;
                }
            }

            if (this.current != null) {
                this.current.tick(who);
            }
        }
    }

    /** The area or the building the player has asked for can go on now, so his own works wait. */
    private boolean given(BoryaEntity who) {
        for (Task task : this.all) {
            if ((task instanceof ClearsArea || task instanceof BuildsPlan || task instanceof CarriesHome) && task.claims(who)) {
                this.givenAt = who.tickCount;
            }
        }
        return who.tickCount - this.givenAt < GIVEN_FOR;
    }

    /** The tasks in their order, but the work he was torn away from goes before the others of the same weight. */
    private List<Task> inOrder(BoryaEntity who) {
        // A lazy one would rather sit with a rod than carry stone.
        List<Task> usual = who.life().nature.lazy() ? resumed(this.all, this.rod) : this.all;
        if (this.torn == null || this.torn == this.current) {
            return usual;
        }
        if (who.tickCount - this.tornAt > TORN_FOR) {
            this.torn = null;
            return usual;
        }
        return resumed(usual, this.torn);
    }

    static List<Task> resumed(List<Task> all, Task torn) {
        List<Task> order = new ArrayList<>(all);
        order.remove(torn);
        int i = 0;
        while (i < order.size() && order.get(i).rank() > torn.rank()) {
            i++;
        }
        order.add(i, torn);
        return order;
    }

    public void interrupted(BoryaEntity who, String why) {
        try {
            this.drop(who, why, true);
        } catch (RuntimeException fault) {
            this.fault(who, fault);
        }
    }

    private void drop(BoryaEntity who, String why, boolean interrupted) {
        if (this.current != null) {
            Task was = this.current;
            this.current = null;
            if (interrupted && was.rank() > 0 && was.rank() < ERRANDS) {
                this.torn = was;
                this.tornAt = who.tickCount;
            }
            McFriend.LOGGER.info("Боря: бросил «{}» — {}", was.name(), why);
            who.life().log.add(who.level().getGameTime(), "бросил «" + was.name() + "» — " + why);
            if (interrupted && (!(was instanceof Foe) || !(this.pushesOut instanceof Fight))) {
                who.bubble().breakOff(was);
            }

            was.end(who);
        }
    }

    private void fault(BoryaEntity who, RuntimeException fault) {
        Task was = this.current;
        this.current = null;
        this.broken = 600;
        McFriend.LOGGER.error("Боря: ДЕЛО УПАЛО{} — дела стоят {} с", new Object[]{was == null ? "" : " в «" + was.name() + "»", 30, fault});
        if (was != null) {
            who.bubble().breakOff(was);

            try {
                was.end(who);
            } catch (RuntimeException again) {
                McFriend.LOGGER.error("Боря: и убрать за делом не вышло", again);
            }
        }
    }
}
