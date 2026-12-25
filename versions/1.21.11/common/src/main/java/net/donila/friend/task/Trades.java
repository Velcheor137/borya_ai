package net.donila.friend.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.life.Bargain;
import net.donila.friend.life.Life;
import net.donila.friend.life.TradeOrder;
import net.donila.friend.life.Traders;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.ReputationEventType;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

/**
 * Sells and buys for the player by the rules of the game: the stock of the villager runs out, he learns from the deal, and the player has
 * his own discount. Goes for the harvest to the chest of the farm first.
 */
public final class Trades implements Task {
    private static final double FAR = 48.0;
    private static final double CHEST_FAR = 64.0;
    private static final double HAND = 2.8;
    private static final int LOOK_EVERY = 20;
    private static final int DEAL_EVERY = 12;
    private static final int GO_LONG = 900;
    private static final int LATER = 1200;
    /** So many things he takes along. */
    private static final int LOAD = 384;
    private static final byte GLAD = 14;
    private final ToTheChest toChest = new ToTheChest();
    private final Map<UUID, Long> later = new HashMap<>();
    private TradeOrder order;
    private BlockPos chest;
    private Aim aim;
    private long lookIn;
    private boolean may;
    private long goUntil;
    private long dealIn;
    private boolean ended;

    private record Aim(AbstractVillager seller, MerchantOffer offer) {
    }

    @Override
    public String name() {
        return "торгует с жителями";
    }

    @Override
    public int rank() {
        return DoesErrand.RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок попросил";
    }

    public static boolean harvest(ItemStack stack) {
        return Treasures.harvest(stack);
    }

    /** What this order may take out of his bag. */
    public static boolean goods(TradeOrder order, ItemStack stack) {
        return order.sells && Stock.plain(stack) && (order.what.isEmpty() ? harvest(stack) : Errands.mayGive(order.what).test(stack));
    }

    /** Seeds for the farm and a little for himself stay with him. */
    private static int spare(BoryaEntity who, TradeOrder order, Container from, Predicate<ItemStack> which) {
        int all = Box.count(from, s -> goods(order, s) && which.test(s));
        ItemStack one = ItemStack.EMPTY;
        for (int slot = 0; slot < from.getContainerSize() && one.isEmpty(); slot++) {
            one = goods(order, from.getItem(slot)) && which.test(from.getItem(slot)) ? from.getItem(slot) : ItemStack.EMPTY;
        }
        boolean keeps = !one.isEmpty() && (order.what.isEmpty() || Farming.seed(one) && who.life().farm.exists());
        return Math.max(0, all - (keeps ? Math.max(0, Treasures.keeps(one)) : 0));
    }

    private static ServerPlayer you(BoryaEntity who, TradeOrder order) {
        return who.level() instanceof ServerLevel world && world.getPlayerByUUID(order.whose) instanceof ServerPlayer you && you.isAlive() ? you : null;
    }

    /** The price for this player, his discount counted in. */
    public static int price(AbstractVillager seller, MerchantOffer offer, ServerPlayer you) {
        int was = offer.getSpecialPriceDiff();
        if (seller instanceof Villager one) {
            int hero = you.hasEffect(MobEffects.HERO_OF_THE_VILLAGE) ? you.getEffect(MobEffects.HERO_OF_THE_VILLAGE).getAmplifier() : -1;
            offer.setSpecialPriceDiff(Bargain.change(one.getPlayerReputation(you), offer.getPriceMultiplier(), offer.getBaseCostA().getCount(), hero));
        }
        int price = offer.getCostA().getCount();
        offer.setSpecialPriceDiff(was);
        return price;
    }

    /** How many times this deal can be made for the order now. */
    private static int times(BoryaEntity who, TradeOrder order, AbstractVillager seller, MerchantOffer offer, ServerPlayer you) {
        int price = price(seller, offer, you);
        if (order.sells) {
            if (!offer.getResult().is(Items.EMERALD) || offer.getItemCostB().isPresent()) {
                return 0;
            }
            int limit = Bargain.times(offer.getUses(), offer.getMaxUses(), offer.getDemand(), order.all || !(seller instanceof Villager));
            return Math.min(limit, Math.min(order.left(), spare(who, order, who.bag(), offer.getItemCostA()::test)) / price);
        }
        if (order.left() <= 0 || offer.isOutOfStock() || !Traders.is(order.what, offer.getResult())) {
            return 0;
        }
        int count = Box.count(who.bag(), pays(offer.getItemCostA()::test)) / price;
        if (offer.getItemCostB().isPresent()) {
            count = Math.min(count, Box.count(who.bag(), pays(offer.getItemCostB().get()::test)) / offer.getCostB().getCount());
        }
        return Math.min(count, Math.min(offer.getMaxUses() - offer.getUses(), Math.ceilDiv(order.left(), offer.getResult().getCount())));
    }

    private static Predicate<ItemStack> pays(Predicate<ItemStack> cost) {
        return s -> Stock.plain(s) && cost.test(s);
    }

    /** Those who may be spoken to: grown up, awake and not busy with a player. */
    public static List<AbstractVillager> around(BoryaEntity who) {
        return who.level().getEntitiesOfClass(AbstractVillager.class, who.getBoundingBox().inflate(FAR, 16.0, FAR),
            one -> one.isAlive() && !one.isBaby() && !one.isSleeping() && !one.isTrading() && !one.getOffers().isEmpty());
    }

    private static boolean quiet(ServerLevel world, BlockPos at) {
        return world.getRaidAt(at) == null || world.getRaidAt(at).isOver();
    }

    /** The best deal around: when he buys, the cheapest one, when he sells, the nearest villager. */
    private Aim best(BoryaEntity who, ServerPlayer you) {
        long now = who.level().getGameTime();
        this.later.values().removeIf(to -> now >= to);
        List<Aim> all = new ArrayList<>();
        for (AbstractVillager one : around(who)) {
            if (!this.later.containsKey(one.getUUID())) {
                one.getOffers().stream().filter(offer -> times(who, this.order, one, offer, you) > 0).forEach(offer -> all.add(new Aim(one, offer)));
            }
        }
        Comparator<Aim> near = Comparator.comparingDouble(one -> who.distanceToSqr(one.seller()));
        Comparator<Aim> cheap = Comparator.comparingDouble(one -> (double)price(one.seller(), one.offer(), you) / one.offer().getResult().getCount());
        return all.stream().min(this.order.sells ? near : cheap.thenComparing(near)).orElse(null);
    }

    /** What the order would bring in here, without going anywhere. */
    public static int earns(BoryaEntity who, TradeOrder order, ServerPlayer you) {
        if (!quiet((ServerLevel)who.level(), who.blockPosition())) {
            return 0;
        }
        Map<net.minecraft.world.item.Item, Integer> best = new HashMap<>();
        for (AbstractVillager one : around(who)) {
            for (MerchantOffer offer : one.getOffers()) {
                best.merge(offer.getBaseCostA().getItem(), times(who, order, one, offer, you) * offer.getResult().getCount(), Math::max);
            }
        }
        return best.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** The chest by the gate of his farm with something to sell, or {@code null}. */
    public static BlockPos store(BoryaEntity who, TradeOrder order) {
        if (!order.sells || order.fetched || !(who.level() instanceof ServerLevel world) || who.life().farm.plot(world) == null) {
            return null;
        }
        BlockPos at = OwnFarm.chest(world, who.life().farm, box -> Box.has(box, s -> goods(order, s)));
        return at == null || !at.closerThan(who.blockPosition(), CHEST_FAR) ? null : at;
    }

    @Override
    public boolean claims(BoryaEntity who) {
        TradeOrder now = who.life().trade;
        if (now == null || who.errand() != null || !HouseholdChests.mayWork(who) || !(who.level() instanceof ServerLevel world)) {
            return false;
        }
        ServerPlayer you = you(who, now);
        if (you == null) {
            return false;
        }
        if (now.old(Life.day(world)) && now.done == 0) {
            who.life().trade = null;
            BoryaChat.report(you, who, "До торговцев мы так и не дошли. Ладно, в другой раз.", "Поручение поторговать забыто: за три дня не встретили подходящих торговцев");
            return false;
        }
        if (this.order != now) {
            this.order = now;
            this.later.clear();
            this.lookIn = 0L;
        }
        if (world.getGameTime() >= this.lookIn || world.getGameTime() < this.lookIn - LOOK_EVERY) {
            this.lookIn = world.getGameTime() + LOOK_EVERY;
            // With something done already he has at least to report.
            this.may = now.done > 0 || quiet(world, who.blockPosition()) && (store(who, now) != null || this.best(who, you) != null);
            now.waits = !this.may;
        }
        return this.may;
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.aim = null;
        this.dealIn = 0L;
        this.chest = store(who, this.order);
        if (this.chest != null) {
            this.toChest.began2(who, this.chest);
        }
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || this.order != who.life().trade || !HouseholdChests.mayWork(who) || who.errand() != null || you(who, this.order) == null;
    }

    @Override
    public void end(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world && this.chest != null) {
            this.toChest.closes2(world);
            this.toChest.stop(who);
        }
        who.stop();
        this.chest = null;
        this.aim = null;
        this.lookIn = 0L;
    }

    @Override
    public void tick(BoryaEntity who) {
        ServerPlayer you = you(who, this.order);
        if (you == null || !(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        if (this.chest != null) {
            this.loads(who, world, you);
            return;
        }
        long now = world.getGameTime();
        if (this.aim == null || !this.fits(who, you)) {
            this.aim = quiet(world, who.blockPosition()) ? this.best(who, you) : null;
            this.goUntil = now + GO_LONG;
            if (this.aim == null) {
                this.finishes(who, you);
                return;
            }
        }
        AbstractVillager seller = this.aim.seller();
        Gaze.eye3(who, seller);
        if (who.distanceTo(seller) > HAND || !who.hasLineOfSight(seller)) {
            if (now >= this.goUntil) {
                this.later.put(seller.getUUID(), now + LATER);
                this.aim = null;
                who.stop();
            } else if (now % 10L == 0L) {
                who.sendTo(seller.blockPosition());
            }
            return;
        }
        who.stop();
        seller.getNavigation().stop();
        seller.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        seller.getLookControl().setLookAt(who);
        this.goUntil = now + GO_LONG;
        if (now >= this.dealIn) {
            this.dealIn = now + DEAL_EVERY;
            this.deals(who, world, seller, this.aim.offer(), you);
        }
    }

    private boolean fits(BoryaEntity who, ServerPlayer you) {
        AbstractVillager one = this.aim.seller();
        return one.isAlive() && !one.isSleeping() && !one.isTrading() && one.level() == who.level() && one.getOffers().contains(this.aim.offer()) && times(who, this.order, one, this.aim.offer(), you) > 0;
    }

    /** The harvest from the chest of the farm. */
    private void loads(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        int[] took = new int[1];
        ToTheChest.Result result = this.toChest.tick(world, who, box -> {
            int want = this.order.what.isEmpty() ? LOAD : Math.min(LOAD, Math.max(0, this.order.left() - Box.count(who.bag(), s -> goods(this.order, s))));
            took[0] = want == 0 ? 0 : Box.move(box, who.bag(), s -> goods(this.order, s), want);
        });
        if (took[0] > 0) {
            this.order.fetched = true;
        }
        if (result == ToTheChest.Result.GO) {
            return;
        }
        this.chest = null;
        this.order.fetched = true;
        if (this.best(who, you) == null) {
            this.ended = true;
            this.order.waits = true;
            BoryaChat.report(you, who, "Всё, товар у меня. Веди к жителям, там и поторгую.", "Боря взял из сундука фермы то, что будет продавать, и ждёт, когда игрок приведёт его к жителям");
        }
    }

    private void deals(BoryaEntity who, ServerLevel world, AbstractVillager seller, MerchantOffer offer, ServerPlayer you) {
        int price = price(seller, offer, you);
        Predicate<ItemStack> goods = this.order.sells ? s -> goods(this.order, s) && offer.getItemCostA().test(s) : pays(offer.getItemCostA()::test);
        takes(who.bag(), goods, price);
        offer.getItemCostB().ifPresent(cost -> takes(who.bag(), pays(cost::test), cost.count()));
        ItemStack got = offer.assemble();
        this.order.done += this.order.sells ? price : got.getCount();
        this.order.emeralds += this.order.sells ? got.getCount() : offer.getCostA().is(Items.EMERALD) ? price : 0;
        if (!this.order.sells) {
            this.order.got.stream().filter(s -> ItemStack.isSameItemSameComponents(s, got)).findFirst().ifPresentOrElse(s -> s.grow(got.getCount()), () -> this.order.got.add(got.copy()));
        }
        // The villager learns and remembers it as a deal of the player.
        seller.notifyTrade(offer);
        if (seller instanceof Villager one) {
            world.onReputationEvent(ReputationEventType.TRADE, you, one);
            world.broadcastEntityEvent(one, GLAD);
        }
        world.playSound(null, seller.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
        ItemStack rest = who.stow(got);
        if (!rest.isEmpty()) {
            who.spawnAtLocation(world, rest);
        }
        who.bag().setChanged();
        who.swing(InteractionHand.MAIN_HAND);
    }

    private static void takes(Container bag, Predicate<ItemStack> which, int count) {
        int left = count;
        for (int slot = 0; slot < bag.getContainerSize() && left > 0; slot++) {
            if (which.test(bag.getItem(slot))) {
                int part = Math.min(left, bag.getItem(slot).getCount());
                bag.getItem(slot).shrink(part);
                left -= part;
            }
        }
    }

    private void finishes(BoryaEntity who, ServerPlayer you) {
        TradeOrder done = this.order;
        this.ended = true;
        if (done.done == 0) {
            // Somebody was here a moment ago: the order waits for the next chance.
            done.waits = true;
            return;
        }
        who.life().trade = null;
        McFriend.LOGGER.info("Боря: торговля — {} штук {}, изумрудов {}", done.sells ? "продано" : "куплено", done.done, done.emeralds);
        if (done.sells) {
            TradeOrder rest = new TradeOrder(done.whose, true, done.what, Math.max(0, done.number - done.done), true, done.day);
            rest.fetched = true;
            boolean more = !done.all && (done.number <= 0 || done.left() > 0) && earns(who, rest, you) > 0;
            who.life().day.add("Боря продал жителям урожай, изумрудов: " + done.emeralds, false);
            BoryaChat.report(you, who, "Продал! Изумрудов: " + done.emeralds + "." + (more ? " Остальное придержал, а то завтра цены задерут." : ""),
                "Боря продал жителям вещей: " + done.done + ", выручил изумрудов: " + done.emeralds + (more ? ". Остальное придержал, чтобы жители не подняли цену; попросит игрок продать всё — продаст" : ""));
            Errands.bring(you, who, Items.EMERALD, done.emeralds);
        } else {
            String what = done.got.isEmpty() ? "что просил" : String.join(", ", done.got.stream().map(Traders::name).toList());
            who.life().day.add("Боря купил у жителей: " + what, false);
            BoryaChat.report(you, who, "Купил: " + what + ". Отдал изумрудов: " + done.emeralds + ".", "Боря купил у жителей: " + what + ", отдал изумрудов: " + done.emeralds);
            Errands.bring(you, who, done.got);
        }
    }
}
