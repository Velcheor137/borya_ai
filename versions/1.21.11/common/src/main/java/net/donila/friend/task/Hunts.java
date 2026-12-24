package net.donila.friend.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.McFriend;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Marks;
import net.donila.friend.errand.Things;
import net.donila.friend.life.HuntOrder;
import net.donila.friend.move.Terrain;
import net.donila.friend.wood.Axes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.AABB;

/** Looks for animals around, and hunts them when the player has asked. Nobody's pets and nothing from a pen. */
public final class Hunts implements Task {
    private static final int FAR = 64;
    private static final int LOOK_EVERY = 20;
    private static final int ROAMS = 4;
    private static final int ROAM = 40;
    private static final int GO_LONG = 600;
    private static final int CHASE = 600;
    private static final int LATER = 2400;
    private static final int BACK_LONG = 6000;
    private static final double NEAR = 40.0;
    private static final double HAND = 2.6;
    private static final double DROPS = 6.0;
    private static final int GATHERS = 200;
    private static final String WANTS = "охота";
    private final Walk walk = new Walk();
    private final Map<UUID, Long> later = new HashMap<>();
    private final List<ItemStack> got = new ArrayList<>();
    private HuntOrder order;
    private Animal beast;
    private BlockPos roam;
    private int roams;
    private long since;
    private long hitIn;
    private long lookIn;
    private long gathersTo;
    private BlockPos fell;
    private boolean ended;

    @Override
    public String name() {
        return this.order != null && this.order.number == 0 ? "ищет зверей" : "охотится по просьбе";
    }

    @Override
    public int rank() {
        return DoesErrand.RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок попросил";
    }

    @Override
    public String doing() {
        return this.order == null || this.order.number == 0 ? "" : this.order.killed + " из " + this.order.number;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        HuntOrder now = who.life().hunt;
        return now != null && who.errand() == null && HouseholdChests.mayWork(who) && you(who, now) != null;
    }

    private static ServerPlayer you(BoryaEntity who, HuntOrder order) {
        return who.level() instanceof ServerLevel world && world.getPlayerByUUID(order.whose) instanceof ServerPlayer you && you.isAlive() ? you : null;
    }

    /** One he may hunt or speak about: a wild grown animal, no pet and nobody's horse. */
    static boolean wild(Animal a) {
        EntityType<?> kind = a.getType();
        return a.isAlive() && !a.isBaby() && !a.hasCustomName() && !a.isLeashed() && !a.isPassenger() && !a.isVehicle()
            && (Eat.fit(a) || kind == EntityType.RABBIT || kind == EntityType.MOOSHROOM || kind == EntityType.GOAT);
    }

    private static boolean named(Animal a, String kind) {
        return kind.isEmpty() || Things.named(kind, a.getType().getDescription().getString() + " " + BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath());
    }

    private List<Animal> around(BoryaEntity who, ServerLevel world) {
        long time = world.getGameTime();
        this.later.values().removeIf(to -> time >= to);
        return world.getEntitiesOfClass(Animal.class, who.getBoundingBox().inflate(FAR, 24.0, FAR), a -> wild(a) && named(a, this.order.kind) && !this.later.containsKey(a.getUUID()))
            .stream().sorted(Comparator.comparingDouble(who::distanceToSqr)).toList();
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        if (this.order != who.life().hunt) {
            this.order = who.life().hunt;
            this.got.clear();
            this.later.clear();
            this.roams = 0;
        }
        this.beast = null;
        this.roam = null;
        this.fell = null;
        this.lookIn = 0L;
        this.walk.begin(who, BACK_LONG);
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || this.order != who.life().hunt || !this.claims(who);
    }

    @Override
    public void end(BoryaEntity who) {
        this.walk.stop(who);
        who.hurry(false);
        who.notWanted(WANTS);
        Gaze.release2(who, this.beast);
        this.beast = null;
        if (Gear.tierSword(who.getMainHandItem()) > 0 || Axes.tier(who.getMainHandItem()) > 0) {
            Dresses.free(who);
        }
    }

    @Override
    public void tick(BoryaEntity who) {
        ServerPlayer you = you(who, this.order);
        if (you == null || !(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        long time = world.getGameTime();
        if (this.order.back) {
            this.brings(who, you);
        } else if (this.fell != null) {
            this.gathers(who, world, time);
        } else if (this.beast != null) {
            this.chases(who, world, time);
        } else {
            this.looks(who, world, you, time);
        }
    }

    private void looks(BoryaEntity who, ServerLevel world, ServerPlayer you, long time) {
        if (time >= this.lookIn) {
            this.lookIn = time + LOOK_EVERY;
            List<Animal> all = this.around(who, world);
            if (this.order.number == 0 && !all.isEmpty()) {
                this.tells(who, you, all);
                return;
            }
            for (Animal a : all) {
                if (Eat.pen2(world, a.blockPosition())) {
                    this.later.put(a.getUUID(), time + LATER);
                } else {
                    this.beast = a;
                    this.since = time;
                    this.roam = null;
                    this.hitIn = time;
                    this.arms(who);
                    return;
                }
            }
        }
        this.roams(who, world, you);
    }

    /** Nobody in sight: a few walks to all sides, and he gives it up. */
    private void roams(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (this.roam == null) {
            if (this.roams >= ROAMS) {
                this.order.back = this.order.killed > 0;
                if (!this.order.back) {
                    who.life().hunt = null;
                    this.ended = true;
                    BoryaChat.report(you, who, "Обошёл всё вокруг. Никого.", "Боря искал зверей и никого не нашёл");
                }
                return;
            }
            double turn = Math.PI / 2.0 * this.roams++;
            int x = you.getBlockX() + (int)(Math.cos(turn) * ROAM);
            int z = you.getBlockZ() + (int)(Math.sin(turn) * ROAM);
            BlockPos at = world.hasChunk(x >> 4, z >> 4) ? new BlockPos(x, world.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, x, z), z) : null;
            if (at != null && !Terrain.wet(world, at.below())) {
                this.roam = at;
                this.walk.begin(who, GO_LONG);
            }
            return;
        }
        if (this.walk.tick(who, this.roam, 4.0) != Walk.Result.GO) {
            this.roam = null;
        }
    }

    private void tells(BoryaEntity who, ServerPlayer you, List<Animal> all) {
        Map<String, List<Animal>> kinds = new LinkedHashMap<>();
        all.forEach(a -> kinds.computeIfAbsent(a.getType().getDescription().getString(), key -> new ArrayList<>()).add(a));
        List<String> lines = new ArrayList<>();
        kinds.forEach((name, them) -> {
            BlockPos at = them.get(0).blockPosition();
            lines.add(name + " — " + them.size() + ", " + ChatText.way(at.getX() - you.getX(), at.getY() - you.getY(), at.getZ() - you.getZ()));
        });
        String words = String.join("; ", lines);
        Marks.show(you, kinds.values().stream().map(them -> them.get(0).blockPosition()).toList());
        who.life().hunt = null;
        this.ended = true;
        BoryaChat.tells(you, who, "Игрок просил найти зверей. Боря нашёл (сторона и расстояние от игрока до ближайшего): " + words + ". Расскажи.", "Нашёл! " + words + ".", () -> true);
    }

    private void arms(BoryaEntity who) {
        if (!Gear.bestSword(who).isEmpty()) {
            who.gear().tookOutSword(who, null);
        } else if (!Axes.best2(who).isEmpty()) {
            Dresses.hold(who, "axe");
        }
    }

    private void chases(BoryaEntity who, ServerLevel world, long time) {
        Animal a = this.beast;
        if (!a.isAlive()) {
            if (a.getLastHurtByMob() == who) {
                this.order.killed++;
                this.fell = a.blockPosition();
                this.gathersTo = time + GATHERS;
                McFriend.LOGGER.info("Боря: охота по просьбе — {} {} из {}", BuiltInRegistries.ENTITY_TYPE.getKey(a.getType()).getPath(), this.order.killed, this.order.number);
            }
            this.beast = null;
            return;
        }
        if (time - this.since > CHASE || a.isInWater() && who.distanceTo(a) > HAND || !wild(a)) {
            this.later.put(a.getUUID(), time + LATER);
            this.beast = null;
            this.walk.stop(who);
            return;
        }
        Gaze.eye3(who, a);
        if (who.distanceTo(a) <= HAND && who.hasLineOfSight(a)) {
            who.stop();
            if (time >= this.hitIn) {
                this.hitIn = time + Eat.HIT_EACH;
                Eat.strikes(who, a);
            }
        } else if ((time - this.since) % 10L == 0L) {
            who.hurry(true);
            who.sendTo(a.blockPosition());
        }
    }

    /** What has fallen from the animal, and only that. */
    private void gathers(BoryaEntity who, ServerLevel world, long time) {
        ItemEntity near = time >= this.gathersTo ? null
            : world.getEntitiesOfClass(ItemEntity.class, new AABB(this.fell).inflate(DROPS), e -> e.isAlive() && e.getOwner() == null && (Eat.withHunt(e.getItem()) || hide(e.getItem())))
                .stream().min(Comparator.comparingDouble(who::distanceToSqr)).orElse(null);
        // The drops appear a little later than the animal falls.
        if (near == null && time < this.gathersTo && time > this.gathersTo - GATHERS + 30L || time >= this.gathersTo) {
            this.fell = null;
            this.order.back = this.order.killed >= this.order.number || who.hasBagOverflow();
            this.walk.begin(who, BACK_LONG);
            return;
        }
        if (near == null) {
            return;
        }
        if (who.distanceTo(near) <= 1.8) {
            ItemStack what = near.getItem().copy();
            if (who.pull(near)) {
                this.got.stream().filter(s -> ItemStack.isSameItemSameComponents(s, what)).findFirst().ifPresentOrElse(s -> s.grow(what.getCount()), () -> this.got.add(what));
            }
        } else if (time % 10L == 0L) {
            who.sendTo(near.blockPosition());
        }
    }

    private static boolean hide(ItemStack s) {
        return s.is(Items.RABBIT_HIDE) || s.is(Items.RABBIT_FOOT);
    }

    private void brings(BoryaEntity who, ServerPlayer you) {
        Walk.Result way = this.walk.tick(who, you.blockPosition(), NEAR);
        if (way == Walk.Result.GO) {
            return;
        }
        int killed = this.order.killed;
        who.life().hunt = null;
        this.ended = true;
        who.life().day.add("Боря ходил на охоту, добыл: " + killed, false);
        if (way == Walk.Result.NO || !Errands.bring(you, who, this.got)) {
            BoryaChat.report(you, who, "Поохотился, добыл: " + killed + "." + (this.got.isEmpty() ? " Только ничего не выпало." : " Мясо у меня, подойди."), "Боря поохотился, добыто зверей: " + killed);
        }
        this.got.clear();
    }
}