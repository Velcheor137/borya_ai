package net.donila.friend.task;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.donila.friend.McFriend;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Marks;
import net.donila.friend.life.BookOrder;
import net.donila.friend.life.Traders;
import net.donila.friend.move.Terrain;
import net.donila.friend.tape.Area;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Stands by the lectern and breaks it until the librarian sells the book. By the rules of the game: a villager who has not traded yet
 * forgets his work without a lectern and thinks up new goods when he takes one again.
 */
public final class RollsBooks implements Task {
    public static final String NO_LECTERN = "Кафедры на месте нет";
    public static final String HAS_BOOK = "На кафедре лежит книга, сначала забери её";
    public static final String TRADED = "С этим библиотекарем уже торговали, товар он не сменит";
    private static final String NOBODY = "Рядом нет жителя без работы";
    private static final String NITWIT = "Рядом только бездельник в зелёном, он не работает";
    private static final String BABY = "Рядом только маленькие жители, пусть подрастут";
    private static final String OTHER_WORK = "Житель берёт другое рабочее место. Убери лишние рядом";
    private static final String NO_WAY = "Житель не может подойти к кафедре. Поставь её вплотную к нему";
    private static final String NOT_TAKEN = "Житель не берёт кафедру. Проверь, что он стоит рядом с ней";
    private static final String I_CANNOT = "Боря не может подойти к кафедре";
    private static final String HOLDS_WORK = "Житель не бросает работу. Приведи его поближе к кафедре";
    private static final String LOST = "Кафедра пропала, поставь новую";
    private static final double REACH = 4.2;
    /** As far as a villager looks for work. */
    private static final int AROUND = 48;
    /** Within this the villager is the one the player means, though he has walked off a little. */
    private static final double CLOSE = 16.0;
    private static final int WALK_LONG = 1200;
    private static final int PLACES = 4;
    private static final int BREATH = 10;
    private static final int LETS_GO = 200;
    private static final int LOOKS = 12;
    /** So long the villager may think, and longer every time: after a failure the game itself makes him wait up to twenty seconds. */
    private static final int WAIT = 200;
    private static final int MORE = 120;
    private static final int GIVES_UP = 4;
    private static final int EVENING = 12000;
    private static final int SHOWN = 1200;
    private final Walk walk = new Walk();
    private final Set<BlockPos> bad = new HashSet<>();
    private BookOrder order;
    private BlockPos stand;
    private long since;
    private long sawAt;
    private boolean breaks;

    @Override
    public String name() {
        return "выбивает книгу у библиотекаря";
    }

    @Override
    public int rank() {
        return DoesErrand.RANK;
    }

    @Override
    public String doing() {
        return this.order == null ? "" : "попыток " + this.order.tries;
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок попросил найти книгу";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        BookOrder now = who.life().book;
        return now != null && now.works() && who.level() instanceof ServerLevel world && now.world.equals(world.dimension().identifier().toString()) && world.isLoaded(now.lectern)
            // The lectern must not stay in the bag for the night.
            && (now.taken != null || world.getDayTime() % 24000L < EVENING);
    }

    @Override
    public boolean done(BoryaEntity who) {
        return who.life().book != this.order || !this.claims(who);
    }

    @Override
    public void begin(BoryaEntity who) {
        this.order = who.life().book;
        this.bad.clear();
        this.stand = null;
        this.since = who.level().getGameTime();
        this.sawAt = 0L;
        this.breaks = false;
    }

    @Override
    public void end(BoryaEntity who) {
        this.walk.stop(who);
        if (this.order != null) {
            who.level().destroyBlockProgress(who.getId(), this.order.lectern, -1);
            this.order.step = "";
        }
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world) || this.order == null) {
            return;
        }
        long time = world.getGameTime();
        BlockPos at = this.order.lectern;
        if (!this.comes(who, world, at)) {
            // The villager gets his time from when Borya is there.
            this.since = time;
            return;
        }
        Gaze.eye3(who, Vec3.atCenterOf(at));
        if (this.order.taken != null) {
            this.putsBack(who, world, at, time);
            return;
        }
        BlockState now = world.getBlockState(at);
        if (!now.is(Blocks.LECTERN)) {
            this.stops(who, NO_LECTERN);
            return;
        }
        if (now.getValue(LecternBlock.HAS_BOOK)) {
            this.stops(who, HAS_BOOK);
            return;
        }
        if (this.breaks) {
            this.takes(who, world, at, now, time);
            return;
        }
        Villager worker = worker(world, at);
        if (worker != null) {
            this.looks(who, world, worker, time);
        } else {
            this.sawAt = 0L;
            this.waits(who, world, at, time);
        }
    }

    /** Where the player has put him he stays; from farther off he chooses a place that is not in the way of the villager. */
    private boolean comes(BoryaEntity who, ServerLevel world, BlockPos at) {
        if (who.onGround() && who.getEyePosition().distanceTo(Vec3.atCenterOf(at)) <= REACH && !who.blockPosition().equals(at)) {
            this.walk.stop(who);
            this.stand = null;
            return true;
        }
        this.order.step = "Идёт к кафедре";
        if (this.stand == null) {
            this.stand = this.bad.size() >= PLACES ? null : this.place(who, world, at);
            if (this.stand == null) {
                this.stops(who, I_CANNOT);
                return false;
            }
            this.walk.begin(who, WALK_LONG);
        }
        Walk.Result result = this.walk.tick(who, this.stand, 0.8);
        if (result != Walk.Result.GO) {
            this.bad.add(this.stand);
            this.stand = null;
        }
        return false;
    }

    private BlockPos place(BoryaEntity who, ServerLevel world, BlockPos at) {
        List<Villager> all = villagers(world, at, 6.0);
        return BlockPos.betweenClosedStream(at.offset(-3, -2, -3), at.offset(3, 1, 3)).map(BlockPos::immutable)
            .filter(p -> !this.bad.contains(p) && !p.equals(at) && Terrain.standable(world, p, who.getBbHeight()) && !Terrain.wet(world, p)
                && Vec3.atBottomCenterOf(p).add(0.0, who.getEyeHeight(), 0.0).distanceTo(Vec3.atCenterOf(at)) <= REACH - 0.6
                && all.stream().noneMatch(one -> one.blockPosition().distManhattan(p) <= 1))
            .min(Comparator.comparingDouble((BlockPos p) -> p.distManhattan(at) <= 1 ? 1.0 : 0.0).thenComparingDouble(p -> p.distSqr(who.blockPosition()))).orElse(null);
    }

    private static List<Villager> villagers(ServerLevel world, BlockPos at, double far) {
        return world.getEntitiesOfClass(Villager.class, new AABB(at).inflate(far), LivingEntity::isAlive);
    }

    /** The librarian this lectern belongs to. */
    private static Villager worker(ServerLevel world, BlockPos at) {
        GlobalPos here = GlobalPos.of(world.dimension(), at);
        return villagers(world, at, AROUND).stream()
            .filter(one -> one.getVillagerData().profession().is(VillagerProfession.LIBRARIAN) && one.getBrain().getMemory(MemoryModuleType.JOB_SITE).filter(here::equals).isPresent())
            .findFirst().orElse(null);
    }

    private void looks(BoryaEntity who, ServerLevel world, Villager worker, long time) {
        this.order.step = "Смотрит, что продаёт житель";
        this.order.stuck = 0;
        this.order.villager = worker.getUUID();
        Gaze.eye3(who, worker.getEyePosition());
        if (this.sawAt == 0L) {
            this.sawAt = time;
        }
        if (time - this.sawAt < LOOKS || worker.isTrading()) {
            return;
        }
        BookOrder.Offer book = book(worker);
        boolean fits = book != null && this.order.fits(book) && !this.order.skips;
        if (fits) {
            this.finds(who, world, worker, book);
        } else if (worker.getVillagerXp() > 0 || worker.getVillagerData().level() > 1) {
            this.stops(who, TRADED);
        } else {
            this.order.skips = false;
            this.order.missed(book);
            this.breaks = true;
        }
    }

    /** The book the villager sells, or {@code null}. */
    static BookOrder.Offer book(Villager worker) {
        for (MerchantOffer offer : worker.getOffers()) {
            ItemStack stack = offer.getResult();
            if (stack.is(Items.ENCHANTED_BOOK)) {
                for (var one : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
                    return new BookOrder.Offer(one.getKey().getRegisteredName(), one.getIntValue(), offer.getBaseCostA().getCount());
                }
            }
        }
        return null;
    }

    private void finds(BoryaEntity who, ServerLevel world, Villager worker, BookOrder.Offer book) {
        this.order.found = book;
        who.life().traders.look(world, worker);
        who.life().day.add("Боря выбил у библиотекаря нужную книгу, попыток " + this.order.tries, false);
        McFriend.LOGGER.info("Боря: книга — нашёл {} {} за {}, попыток {}", book.spell(), book.level(), book.price(), this.order.tries);
        ServerPlayer you = this.you(world);
        if (you != null) {
            String name = worker.getOffers().stream().map(MerchantOffer::getResult).filter(s -> s.is(Items.ENCHANTED_BOOK)).map(Traders::name).findFirst().orElse("");
            Marks.frame(you, List.of(Area.Part.of(worker.blockPosition(), worker.blockPosition().above())), SHOWN);
            BoryaChat.report(you, who, "Есть! " + name + " за " + book.price() + " изумр. Купи одну сразу, тогда он её не забудет.",
                "Боря нашёл у библиотекаря нужную книгу: " + name + ", цена " + book.price() + ", попыток " + this.order.tries + ". Чтобы житель не сменил товар, игроку надо купить у него хоть что-нибудь, а кафедру не ломать");
        }
    }

    /** Nobody has taken the lectern yet. */
    private void waits(BoryaEntity who, ServerLevel world, BlockPos at, long time) {
        this.order.step = "Ждёт, пока житель возьмёт кафедру";
        List<Villager> ready = villagers(world, at, AROUND).stream().filter(RollsBooks::free).toList();
        if (!ready.isEmpty() && ready.stream().allMatch(RollsBooks::away)) {
            // Asleep or by the bell he does not go to work: it is not the lectern's fault.
            this.order.step = "Ждёт, пока житель освободится";
            this.since = time;
            return;
        }
        if (time - this.since < WAIT + (long)MORE * this.order.stuck) {
            return;
        }
        String why = ready.isEmpty() ? nobody(world, at) : "";
        if (!why.isEmpty() || ++this.order.stuck > GIVES_UP) {
            this.stops(who, why.isEmpty() ? why(world, at, ready) : why);
            return;
        }
        // A villager who has lost his way holds the place for a minute: a broken lectern frees it.
        McFriend.LOGGER.info("Боря: книга — кафедру никто не взял, ставлю заново, раз {}", this.order.stuck);
        this.breaks = true;
    }

    /** May become a librarian: grown up, not a nitwit and without work. */
    private static boolean free(Villager one) {
        return !one.isBaby() && one.getVillagerData().profession().is(VillagerProfession.NONE);
    }

    private static boolean away(Villager one) {
        return one.isSleeping() || one.getBrain().getActiveNonCoreActivity().filter(now -> now == Activity.REST || now == Activity.MEET || now == Activity.PANIC || now == Activity.HIDE).isPresent();
    }

    private static String nobody(ServerLevel world, BlockPos at) {
        List<Villager> near = villagers(world, at, AROUND);
        List<Villager> close = near.stream().filter(one -> one.blockPosition().closerThan(at, CLOSE)).toList();
        if (close.stream().anyMatch(one -> one.getVillagerData().profession().is(VillagerProfession.LIBRARIAN) && (one.getVillagerXp() > 0 || one.getVillagerData().level() > 1))) {
            return TRADED;
        }
        if (close.stream().anyMatch(one -> !one.isBaby() && !one.getVillagerData().profession().is(VillagerProfession.NITWIT) && one.getVillagerXp() == 0)) {
            return OTHER_WORK;
        }
        return near.stream().anyMatch(one -> one.getVillagerData().profession().is(VillagerProfession.NITWIT)) ? NITWIT : near.stream().anyMatch(Villager::isBaby) ? BABY : NOBODY;
    }

    private static String why(ServerLevel world, BlockPos at, List<Villager> ready) {
        boolean way = ready.stream().anyMatch(one -> {
            Path path = one.getNavigation().createPath(at, 1);
            return path != null && path.canReach();
        });
        if (!way) {
            return NO_WAY;
        }
        return world.getPoiManager().findAll(kind -> kind.is(PoiTypeTags.ACQUIRABLE_JOB_SITE), p -> !p.equals(at), at, AROUND, PoiManager.Occupancy.HAS_SPACE).findAny().isPresent() ? OTHER_WORK : NOT_TAKEN;
    }

    private void takes(BoryaEntity who, ServerLevel world, BlockPos at, BlockState now, long time) {
        this.order.step = "Ломает кафедру";
        if (!Burrow.diggingOut(who, world, at, this)) {
            return;
        }
        this.breaks = false;
        this.sawAt = 0L;
        this.since = time;
        this.order.taken = now;
        for (ItemEntity one : world.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(1.5), e -> e.getItem().is(Items.LECTERN))) {
            ItemStack rest = who.stow(one.getItem().copy());
            if (rest.isEmpty()) {
                one.discard();
            } else {
                one.setItem(rest);
            }
        }
    }

    private void putsBack(BoryaEntity who, ServerLevel world, BlockPos at, long time) {
        Villager his = this.order.villager != null && world.getEntity(this.order.villager) instanceof Villager one && one.isAlive() ? one : null;
        boolean keeps = his != null && his.getVillagerData().profession().is(VillagerProfession.LIBRARIAN) && !this.order.ends;
        this.order.step = keeps ? "Ждёт, пока житель забудет работу" : "Ставит кафедру";
        if (time - this.since < (keeps ? LETS_GO : BREATH)) {
            return;
        }
        List<LivingEntity> inside = world.getEntitiesOfClass(LivingEntity.class, new AABB(at), one -> !one.isSpectator());
        if (!inside.isEmpty()) {
            // Somebody has stepped into the empty place.
            inside.stream().filter(one -> one instanceof Villager).forEach(one -> one.push((one.getX() - at.getX() - 0.5) * 0.3 + 0.02, 0.0, (one.getZ() - at.getZ() - 0.5) * 0.3 + 0.02));
            return;
        }
        if (!world.getBlockState(at).canBeReplaced() || !Stock.spend(who, Map.of(Recipes.id(Items.LECTERN), 1))) {
            this.order.taken = null;
            this.stops(who, LOST);
            return;
        }
        BlockState state = this.order.taken;
        world.setBlock(at, state, 3);
        world.playSound(null, at, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        world.gameEvent(GameEvent.BLOCK_PLACE, at, GameEvent.Context.of(who, state));
        who.swing(InteractionHand.MAIN_HAND);
        this.order.taken = null;
        this.since = time;
        if (this.order.ends) {
            who.life().book = null;
        } else if (keeps) {
            this.stops(who, HOLDS_WORK);
        }
    }

    private ServerPlayer you(ServerLevel world) {
        return world.getServer().getPlayerList().getPlayer(this.order.whose);
    }

    private void stops(BoryaEntity who, String why) {
        this.order.paused = true;
        this.order.trouble = why;
        this.order.stuck = 0;
        McFriend.LOGGER.info("Боря: книга — остановился: {}, попыток {}", why, this.order.tries);
        if (this.order.ends && this.order.taken == null) {
            who.life().book = null;
        }
        ServerPlayer you = this.you((ServerLevel)who.level());
        if (you != null) {
            BoryaChat.report(you, who, why + ".", "Боря остановил поиск книги: " + why + ". Продолжить можно в планшете");
        }
    }
}
