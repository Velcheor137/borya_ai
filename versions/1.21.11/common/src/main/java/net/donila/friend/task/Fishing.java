package net.donila.friend.task;

import java.util.HashMap;
import java.util.Map;
import net.donila.friend.McFriend;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaBobber;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.ModEntities;
import net.donila.friend.errand.Errands;
import net.donila.friend.life.Angler;
import net.donila.friend.life.Life;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * Fishing together: he stands on the dry bank with his own rod and bobber, the catch is that of the game, half of it goes to the player.
 * The same when he goes alone: a smaller catch, and he keeps it.
 */
public final class Fishing implements Task {
    static final int RANK = 11;
    private static final int FAR = 16;
    private static final int OFTEN = 40;
    private static final int GO_LONG = 2400;
    private static final int FLIES = 16;
    /** The same waiting as for a player without enchantments. */
    private static final int WAIT_LEAST = 100;
    private static final int WAIT_MOST = 600;
    private static final int BITES = 20;
    private static final int ENOUGH = 12;
    private static final double TOGETHER = 12.0;
    private static final int OWN_ENOUGH = 6;
    private static final int OWN_FAR = 64;

    private final boolean own;

    private final Walk walk = new Walk();
    private final Map<Item, Integer> caught = new HashMap<>();
    private BlockPos water;
    private BlockPos bank;
    private BoryaBobber bobber;
    private long lookedIn = -OFTEN;
    private boolean there;
    private boolean ended;
    private int flies;
    private int waits;
    private int bites;
    private int total;
    private Vec3 from = Vec3.ZERO;

    public Fishing(boolean own) {
        this.own = own;
    }

    @Override
    public String name() {
        return this.own ? "рыбачит для себя" : "ловит рыбу";
    }

    @Override
    public int rank() {
        return this.own ? Treasures.RANK : RANK;
    }

    @Override
    public boolean ownWork(BoryaEntity who) {
        return this.own;
    }

    @Override
    public String doing() {
        return this.total > 0 ? "поймал " + this.total : "";
    }

    @Override
    public String why(BoryaEntity who) {
        return this.own ? "захотел рыбы, а дел никаких нет" : "игрок позвал порыбачить";
    }

    public static boolean hasRod(BoryaEntity who) {
        return who.getMainHandItem().is(Items.FISHING_ROD) || HouseholdChests.existsInSack(who, stack -> stack.is(Items.FISHING_ROD));
    }

    /** @return {@code false} when there is no rod and nothing to make it of */
    public static boolean makesRod(BoryaEntity who, ServerPlayer you) {
        return hasRod(who) || ClearsArea.makes(who, you.getUUID(), Items.FISHING_ROD, 1);
    }

    @Override
    public boolean claims(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world) || world.getGameTime() - this.lookedIn < OFTEN && world.getGameTime() >= this.lookedIn) {
            return false;
        }
        this.lookedIn = world.getGameTime();
        if (who.isSleeping() || who.perished() || who.inFaint()) {
            return false;
        }
        ServerPlayer you = world.getNearestPlayer(who, 32.0) instanceof ServerPlayer near ? near : null;
        if (this.own) {
            return this.alone(world, who, you);
        }
        if (!hasRod(who)) {
            if (who.life().fishes && who.life().craft == null) {
                // The rod he was making has come to nothing.
                who.life().fishes = false;
            }
            return false;
        }
        boolean together = you != null && you.fishing != null && you.distanceTo(who) <= TOGETHER && !world.isRainingAt(who.blockPosition()) && who.tasks().withoutDoes();
        if (!who.life().fishes && !together) {
            return false;
        }
        if (!this.finds(world, who) && !(who.life().fishes && this.farther(world, who))) {
            if (who.life().fishes) {
                who.life().fishes = false;
                who.refusals().add("рыбачить", "поблизости нет открытой воды с сухим берегом", world.getGameTime());
                if (you != null) {
                    BoryaChat.report(you, who, "А где тут рыбачить? Воды не вижу.", "Боря не нашёл воды с сухим берегом в 64 блоках");
                }
            }
            return false;
        }
        return true;
    }

    /** Of his own accord: with a rod he goes, without one he makes it or asks for it. */
    private boolean alone(ServerLevel world, BoryaEntity who, ServerPlayer you) {
        Angler angler = who.life().angler;
        if (!angler.wants(who, world)) {
            return false;
        }
        if (!hasRod(who)) {
            if (you == null || !makesRod(who, you)) {
                angler.rests(who, world);
                if (you != null && who.life().offers(Life.day(world), "удочка", 3)) {
                    BoryaChat.tells(you, who, "Боре захотелось порыбачить, а удочки нет, и сделать не из чего: нужны три палки и две нити. Попроси у игрока удочку или нитки.",
                        "Порыбачить бы… Удочки нет. Дашь удочку? Или пару ниток, сам сделаю.", () -> true);
                }
            }
            return false;
        }
        if (this.farther(world, who)) {
            return true;
        }
        angler.rests(who, world);
        return false;
    }

    /** The water he remembers, or any other within a short walk. */
    private boolean farther(ServerLevel world, BoryaEntity who) {
        BlockPos known = who.life().angler.water(world, who.blockPosition());
        BlockPos dry = known != null && Shore.open(world, known) ? Shore.bank(world, known, 2.0, 4.5, who.getBbHeight()) : null;
        Shore.Spot spot = dry != null ? new Shore.Spot(known, dry) : Shore.find(world, who.blockPosition(), OWN_FAR, 4, 2.0, 4.5, who.getBbHeight());
        if (spot == null) {
            return false;
        }
        this.water = spot.water();
        this.bank = spot.bank();
        who.life().angler.knows(world, this.water);
        return true;
    }

    /** Open water without ice over it, and a dry place two to four blocks away. */
    private boolean finds(ServerLevel world, BoryaEntity who) {
        BlockPos at = who.blockPosition();
        double nearest = Double.MAX_VALUE;
        this.bank = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-FAR, -4, -FAR), at.offset(FAR, 2, FAR))) {
            if (p.distSqr(at) >= nearest || !world.isLoaded(p) || !Shore.open(world, p) || !Shore.open(world, p.north()) || !Shore.open(world, p.south()) || !Shore.open(world, p.east()) || !Shore.open(world, p.west())) {
                continue;
            }
            for (BlockPos b : BlockPos.betweenClosed(p.offset(-4, 1, -4), p.offset(4, 2, 4))) {
                double far = Math.hypot(b.getX() - p.getX(), b.getZ() - p.getZ());
                if (far >= 2.0 && far <= 4.5 && !world.getFluidState(b.below()).is(FluidTags.WATER) && net.donila.friend.move.Terrain.standable(world, b, who.getBbHeight())) {
                    nearest = p.distSqr(at);
                    this.water = p.immutable();
                    this.bank = b.immutable();
                    break;
                }
            }
        }
        return this.bank != null;
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.there = false;
        this.total = 0;
        this.caught.clear();
        this.walk.begin(who, GO_LONG);
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        if (!this.there) {
            Walk.Result result = this.walk.tick(who, this.bank, 1.0);
            if (result == Walk.Result.NO) {
                who.refusals().add("рыбачить", "до берега не дойти", world.getGameTime());
                this.ended = true;
            } else if (result == Walk.Result.THERE) {
                this.there = true;
                // By its id: the name depends on the language of the game.
                Dresses.hold(who, "fishing rod");
            }
            return;
        }
        ItemStack rod = who.getMainHandItem();
        if (!rod.is(Items.FISHING_ROD) || !Shore.open(world, this.water)) {
            this.ended = true;
            return;
        }
        Gaze.eye3(who, Vec3.atCenterOf(this.water));
        if (this.bobber == null || !this.bobber.isAlive()) {
            this.casts(who, world);
        } else if (this.flies < FLIES) {
            double part = (double)++this.flies / FLIES;
            Vec3 to = Vec3.atCenterOf(this.water).add(0.0, 0.3, 0.0);
            this.bobber.setPos(this.from.lerp(to, part).add(0.0, Math.sin(part * Math.PI) * 1.2, 0.0));
            if (this.flies == FLIES) {
                world.playSound(null, this.water, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.2F, 1.0F);
            }
        } else if (this.waits > 0) {
            // In the rain fish bites sooner, as for a player.
            this.waits -= world.isRainingAt(this.water.above()) && who.getRandom().nextInt(4) == 0 ? 2 : 1;
            if (this.waits <= 0) {
                this.bites = BITES;
                this.bobber.setPos(Vec3.atCenterOf(this.water));
                world.playSound(null, this.water, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.25F, 1.0F);
                world.sendParticles(ParticleTypes.FISHING, this.water.getX() + 0.5, this.water.getY() + 1.0, this.water.getZ() + 0.5, 8, 0.2, 0.0, 0.2, 0.1);
            }
        } else if (--this.bites <= BITES / 2) {
            this.pulls(who, world, rod);
        }
    }

    private void casts(BoryaEntity who, ServerLevel world) {
        this.bobber = ModEntities.BOBBER.create(world, EntitySpawnReason.TRIGGERED);
        this.from = BoryaBobber.rod(who, who.position());
        this.bobber.whose(who);
        this.bobber.setPos(this.from);
        world.addFreshEntity(this.bobber);
        this.flies = 0;
        this.waits = WAIT_LEAST + who.getRandom().nextInt(WAIT_MOST - WAIT_LEAST);
        who.swing(InteractionHand.MAIN_HAND);
        world.playSound(null, who.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.5F, 0.5F);
    }

    private void pulls(BoryaEntity who, ServerLevel world, ItemStack rod) {
        this.bobber.discard();
        this.bobber = null;
        who.swing(InteractionHand.MAIN_HAND);
        world.playSound(null, who.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 1.0F, 0.5F);
        LootParams params = new LootParams.Builder(world).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(this.water)).withParameter(LootContextParams.TOOL, rod)
            .withOptionalParameter(LootContextParams.THIS_ENTITY, who).create(LootContextParamSets.FISHING);
        for (ItemStack one : world.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.FISHING).getRandomItems(params)) {
            this.caught.merge(one.getItem(), one.getCount(), Integer::sum);
            this.total++;
            who.life().day.add(this.own ? "Боря сам ходил на рыбалку" : "ловили рыбу", false);
            McFriend.LOGGER.info("Боря: рыбалка — поймал {}", net.donila.friend.craft.Recipes.id(one.getItem()));
            who.stow(one);
        }
        rod.hurtAndBreak(1, who, EquipmentSlot.MAINHAND);
        if (who.hasBagOverflow() || this.total >= (this.own ? OWN_ENOUGH : ENOUGH) || world.isRainingAt(who.blockPosition()) && who.getRandom().nextInt(4) == 0) {
            this.ended = true;
        }
    }

    @Override
    public void end(BoryaEntity who) {
        this.walk.stop(who);
        if (this.bobber != null) {
            this.bobber.discard();
            this.bobber = null;
        }
        if (this.there && who.getMainHandItem().is(Items.FISHING_ROD)) {
            Dresses.free(who);
        }
        if (this.own) {
            if (this.ended && who.level() instanceof ServerLevel world) {
                who.life().angler.rests(who, world);
                this.boasts(who, world);
            }
            return;
        }
        if (this.ended || !who.life().fishes) {
            who.life().fishes = false;
            this.shares(who);
        }
    }

    private void boasts(BoryaEntity who, ServerLevel world) {
        if (this.total > 0 && world.getNearestPlayer(who, 32.0) instanceof ServerPlayer you) {
            BoryaChat.tells(you, who, "Боря сам сходил на рыбалку, поймал: " + this.total + ". Он доволен.", "Я на рыбалку сходил! Поймал " + this.total + ".", () -> true);
        }
        this.total = 0;
    }

    /** Half of the fish goes to the player, a bigger part of the most common kind. */
    private void shares(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world) || !(world.getNearestPlayer(who, 32.0) instanceof ServerPlayer you) || this.total == 0) {
            return;
        }
        boolean wet = world.isRainingAt(who.blockPosition());
        Map.Entry<Item, Integer> best = this.caught.entrySet().stream().filter(e -> new ItemStack(e.getKey()).is(ItemTags.FISHES)).max(Map.Entry.comparingByValue()).orElse(null);
        int half = best == null ? 0 : (best.getValue() + 1) / 2;
        if (half > 0) {
            Errands.bring(you, who, best.getKey(), half);
        }
        BoryaChat.tells(you, who, "Рыбалка окончена, поймано: " + this.total + (half > 0 ? ". Половину рыбы Боря несёт игроку" : ". Рыбы среди этого нет") + (wet ? ". Он промок под дождём и недоволен." : "."),
            (wet ? "Всё, я мокрый. " : "") + "Поймал " + this.total + "." + (half > 0 ? " Половина рыбы твоя." : " Рыбы нет, один хлам."), () -> true);
        this.total = 0;
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended;
    }
}