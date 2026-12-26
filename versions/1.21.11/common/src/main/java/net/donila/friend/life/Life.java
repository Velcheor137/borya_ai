package net.donila.friend.life;

import java.util.UUID;
import java.util.LinkedHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.diagnostics.WorkLog;
import net.donila.friend.diary.Where;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.skills.Friendship;
import net.donila.friend.skills.SkillTiers;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.Teaching;
import net.donila.friend.task.DigsForYou;
import net.donila.friend.task.Farming;
import net.donila.friend.task.Foe;
import net.donila.friend.task.OtherWorld;
import net.donila.friend.task.Trades;
import net.donila.friend.task.Treasures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** What Borya lives with besides the work: orders for things, his own chests, places, dreams. Everything is kept in his save data. */
public final class Life {
    private static final String KEY = "Life";
    private static final double SEES = 32.0;
    private static final int FINDS = 60;
    private static final int MOST_WAIT = 5;
    private static final int NEXT_EVERY = 20;
    public final WorkLog log = new WorkLog();
    /** What he makes for the player now. */
    public CraftOrder craft;
    /** The drawing he works on, what waits for its turn, what can be put back, and the house to build another one like. */
    public Blueprint plan;
    public final Deque<CompoundTag> queue = new ArrayDeque<>();
    private final Set<Item> waiting = new HashSet<>();
    public Blueprint undo;
    public Blueprint sample;
    public Direction front = Direction.SOUTH;
    public final Places places = new Places();
    /** The place he leads the player to instead of the home. */
    public Places.Place leadTo;
    /** Little things to do, the first one first. Not saved. */
    public final Deque<Chore> chores = new ArrayDeque<>();
    public final Rescue rescue = new Rescue();
    /** The things of the player lie where it is dangerous. */
    public boolean rescueWaits;
    /** The player has called him to fish. */
    public boolean fishes;
    public final Tally tally = new Tally();
    public final Day day = new Day();
    public final Dreams dreams = new Dreams();
    public final Nature nature = new Nature();
    public final Pact pact = new Pact();
    public final Bet bet = new Bet();
    public final Gifts gifts = new Gifts();
    public final Room room = new Room();
    public final Friend friend = new Friend();
    public final Helps helps = new Helps();
    public final Arms arms = new Arms();
    public final Farm farm = new Farm();
    public final Angler angler = new Angler();
    public final Quest quest = new Quest();
    public final Traders traders = new Traders();
    public final Repair repair = new Repair();
    public final Labels labels = new Labels();
    public final Supper supper = new Supper();
    public final Bees bees = new Bees();
    private final List<Part> parts = List.of(this.places, this.rescue, this.tally, this.day, this.dreams, this.nature, this.pact, this.bet, this.gifts, this.room, this.friend,
        this.helps, new HouseLook(), new Finder(), new Signs(), this.arms, this.farm, this.angler, this.quest, this.traders, new Alarm(), new Chatter(),
        this.repair, this.supper, this.labels, this.bees);
    /** What he has been asked to hide in his own chest. */
    public String stash;
    /** What he digs for the player, and the animals he looks for. */
    public DigOrder dig;
    public HuntOrder hunt;
    /** What he is to sell or to buy. */
    public TradeOrder trade;
    /** The book he looks for at a librarian. */
    public BookOrder book;
    /** What is to be taken into the chests of the home, and when he may try again. */
    public final Set<Item> haul = new LinkedHashSet<>();
    public long haulRest;
    /** Who has asked him to put the chests of the home in order. Not saved. */
    public UUID sorts;
    /** The player has told him to look into his own chest. Not saved. */
    public boolean looksIntoChest;
    /** The day he was at his own chest last. */
    public long treasureDay = -1L;
    /** When he has asked or offered something of the kind: he does not pester. */
    private static final int A_DAY = 3;
    private static final long PAUSE = 4800L;
    private static final long LEAVES = 7L;
    private static final int FIGHTS = 200;
    private final Map<String, Long> offered = new HashMap<>();
    /** What the player has said no to, and till which day he does not ask again. */
    private final Map<String, Long> refused = new HashMap<>();
    private long offeredAt;
    private long now;
    private final Map<String, String> finds = new HashMap<>();

    /** A few proposals a day with a pause between them, and the same one not before {@code every} days have passed. Counts as made. */
    public boolean offers(long day, String topic, int every) {
        if (!this.may(day, topic, every)) {
            return false;
        }
        this.offered.put(topic, day);
        this.offeredAt = this.now;
        return true;
    }

    /** Not too much has been offered today, and this has not been offered lately. */
    public boolean may(long day, String topic, int every) {
        long today = this.offered.values().stream().filter(was -> was == day).count();
        return today < A_DAY && (today == 0L || this.now - this.offeredAt >= PAUSE) && this.mayOffer(day, topic, every);
    }

    /** The player does not want it: he leaves it alone for long. */
    void refused(long day, String topic, int every) {
        this.refused.put(topic, day + Math.max(LEAVES, every * 3L));
    }

    /** In a fight, wounded, asleep or with a chest open: no time for his questions. */
    static boolean busy(ServerPlayer you) {
        return you.containerMenu != you.inventoryMenu || you.isSleeping() || you.isFallFlying() || you.getHealth() < you.getMaxHealth() / 3.0F
            || you.getLastHurtByMob() != null && you.tickCount - you.getLastHurtByMobTimestamp() < FIGHTS
            || you.getLastHurtMob() != null && you.tickCount - you.getLastHurtMobTimestamp() < FIGHTS;
    }

    /** A question of his own, by the same rule. @return {@code false} when it is not the time for it */
    public boolean proposes(BoryaEntity who, ServerPlayer you, String topic, int every, String question, Supplier<String> yes) {
        long day = day(who.level());
        return this.may(day, topic, every) && !busy(you) && BoryaChat.offer(you, who, question, yes, () -> this.refused(day(who.level()), topic, every)) && this.offers(day, topic, every);
    }

    public static long day(Level world) {
        return world.getDayTime() / 24000L;
    }

    /** He has nothing to do and nobody threatens: the time for his own habits. */
    static boolean calm(BoryaEntity who) {
        return OtherWorld.top(who.level()) && free(who);
    }

    /** The same in any world. */
    static boolean free(BoryaEntity who) {
        Life life = who.life();
        return who.tasks().withoutDoes() && who.errand() == null && who.clearing() == null && life.plan == null && life.craft == null && life.dig == null && life.hunt == null && (life.book == null || !life.book.works()) && (life.trade == null || life.trade.waits) && !who.isSleeping() && !who.perished()
            && !who.inFaint() && !who.notToTalk() && !who.guidingHome() && !who.ownMine().inTrip() && !Foe.nearbyDangerous(who);
    }

    /** Puts a block like a player does it, with the sound and the paw. */
    static void puts(BoryaEntity who, ServerLevel world, BlockPos at, BlockState state) {
        world.setBlock(at, state, 3);
        world.playSound(null, at, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
        who.swing(InteractionHand.MAIN_HAND);
    }

    /** What the model has to know about his life besides the work. */
    public List<String> words(BoryaEntity who, ServerPlayer player) {
        ServerLevel world = (ServerLevel)who.level();
        List<String> lines = new ArrayList<>();
        line(lines, "Места, которые Боря помнит (сторона и расстояние от игрока): ", this.places.words(world.dimension().identifier().toString(), player.blockPosition()));
        line(lines, "Характер Бори: ", this.nature.words());
        line(lines, "", this.farm.words(world));
        line(lines, "", this.dig == null ? "" : "По просьбе игрока Боря копает: " + Recipes.name(this.dig.item) + ", есть " + DigsForYou.got(who, this.dig) + " из " + this.dig.number);
        line(lines, "", this.hunt == null ? "" : this.hunt.number == 0 ? "По просьбе игрока Боря ищет зверей" : "По просьбе игрока Боря охотится, добыл " + this.hunt.killed + " из " + this.hunt.number);
        line(lines, "", this.trade == null ? "" : "По просьбе игрока Боря " + (this.trade.sells ? "продаст: " + (this.trade.what.isEmpty() ? "лишний урожай" : this.trade.what) : "купит: " + this.trade.what) + (this.trade.waits ? ", когда рядом будут жители" : ""));
        line(lines, "", this.book == null ? "" : this.book.words());
        line(lines, "", this.supper.words(player.getUUID()));
        int hole = this.repair.hole(world);
        line(lines, "", hole == 0 ? "" : "Крипер сделал у дома дыру, Боря помнит, что там стояло, блоков " + hole);
        line(lines, "", this.traders.words());
        line(lines, "Уговор на бой до утра: ", this.pact.words());
        line(lines, "", this.bet.words(who, player));
        line(lines, "", this.friend.words(world));
        line(lines, "Дружба с игроком: ", "ступень " + SkillTiers.tier(Friendship.BRANCH) + " из 5, растёт сама от подарков, вечеров вместе, споров, боёв рядом и спасённых вещей, каждое раз в день");
        line(lines, "Мечты игрока: ", String.join("; ", this.dreams.words()));
        return lines;
    }

    /** Something done together: the friendship grows, and at the next step he says so. */
    public void closer(BoryaEntity who, ServerPlayer you, String what, int points) {
        if (Friendship.grows(day(who.level()), what, points)) {
            this.nature.moves(Nature.Trait.GRUMBLE, -0.1);
            int tier = SkillTiers.tier(Friendship.BRANCH);
            who.showLevelN();
            BoryaChat.tells(you, who, "Дружба Бори с игроком стала крепче, ступень " + tier + " из 5. Последнее, что помогло: " + what + ". Порадуйся одной короткой фразой.", "А мы с тобой теперь друзья покрепче!", () -> true);
        }
    }

    private static void line(List<String> lines, String title, String text) {
        if (!text.isEmpty()) {
            lines.add(title + text + ".");
        }
    }

    public boolean mayOffer(long day, String topic, int every) {
        Long was = this.offered.get(topic);
        long until = this.refused.getOrDefault(topic, 0L);
        // The clock of the world may be set back, then the old days mean nothing.
        boolean leaves = day < until && until - day <= Math.max(LEAVES, every * 3L);
        return !leaves && (was == null || day - was >= every || day < was);
    }

    /** Remembers where a treasure was found, for the story in his chest. */
    public void found(BoryaEntity who, ItemStack what) {
        if (Treasures.loved(what) && who.level() instanceof ServerLevel world && this.finds.size() < FINDS) {
            this.finds.put(what.getHoverName().getString(), Where.word(world, who.blockPosition()));
        }
    }

    public String foundAt(String what, String unknown) {
        String place = this.finds.remove(what);
        return place == null ? unknown : place;
    }

    /** Every tick, whatever he does. */
    public void tick(BoryaEntity who) {
        Teaching.tick(who);
        if (who.level() instanceof ServerLevel world) {
            this.now = world.getGameTime();
            ServerPlayer you = world.getNearestPlayer(who.getX(), who.getY(), who.getZ(), SEES, one -> one.isAlive() && !one.isSpectator()) instanceof ServerPlayer near ? near : null;
            for (Part part : this.parts) {
                part.tick(who, world, you);
            }
        }
        if (who.tickCount % NEXT_EVERY == 0 && who.clearing() == null && this.plan == null && !this.queue.isEmpty()) {
            CompoundTag next = this.queue.poll();
            this.counts();
            if (next.contains("cells")) {
                this.plan = Blueprint.load(next);
            } else {
                who.clearing(Clearing.load(next));
            }
        }
    }

    /** Busy with what the player has given him: he does not run after the player then. */
    public boolean works(BoryaEntity who) {
        return this.plan != null && !this.plan.paused && this.plan.waits.isEmpty()
            || who.clearing() != null && !who.clearing().paused && who.clearing().waits.isEmpty()
            || this.plan == null && who.clearing() == null && !this.queue.isEmpty();
    }

    /** @return {@code false} when there are too many of them already */
    public boolean waits(CompoundTag work) {
        boolean taken = this.queue.size() < MOST_WAIT && this.queue.add(work);
        this.counts();
        return taken;
    }

    /** What the works in the queue are to be built of: he does not spend it before their turn. */
    private void counts() {
        this.waiting.clear();
        for (CompoundTag work : this.queue) {
            Blueprint next = work.contains("cells") ? Blueprint.load(work) : null;
            Clearing area = next == null ? Clearing.load(work) : null;
            if (next != null) {
                next.cells.values().stream().distinct().forEach(state -> this.waiting.addAll(Blueprint.materials(state)));
            } else if (area != null && area.fill != null) {
                this.waiting.add(area.fill);
            }
        }
    }

    /** The player does not need the book any more: the lectern goes back to its place first. */
    public void dropsBook() {
        if (this.book != null && this.book.taken != null) {
            this.book.ends = true;
            this.book.paused = false;
            this.book.found = null;
        } else {
            this.book = null;
        }
    }

    public void finished(Clearing work) {
        this.over(work.fill != null, work.dug);
        if (!work.was.isEmpty()) {
            this.undo = new Blueprint(work.whose, work.dimension, "возвращает, как было", work.was);
        }
    }

    private void over(boolean built, int blocks) {
        if (blocks > 0) {
            this.day.add(built ? "Боря построил участок, блоков " + blocks : "Боря раскопал участок, блоков " + blocks, false);
        }
        if (built) {
            this.tally.laid += blocks;
            this.helps.built(blocks);
        }
    }

    public void finished(Blueprint work) {
        this.over(true, work.done);
        if (!work.was.isEmpty()) {
            this.undo = new Blueprint(work.whose, work.dimension, "возвращает, как было", work.was);
        }
    }

    /** Blocks for the work he has now: neither for bridges nor for throwing away. */
    public boolean keeps(ItemStack stack) {
        return this.trade != null && Trades.goods(this.trade, stack) || this.book != null && this.book.taken != null && stack.is(Items.LECTERN) || this.haul.contains(stack.getItem()) || this.farm.exists() && (Farming.seed(stack) || stack.is(Items.BONE_MEAL)) || this.dig != null && Recipes.id(stack).equals(this.dig.item) || this.waiting.contains(stack.getItem()) || this.craft != null && this.craft.reserved.contains(Recipes.id(stack))
            || this.plan != null && this.plan.cells.values().stream().anyMatch(state -> !state.isAir() && Blueprint.materials(state).contains(stack.getItem()));
    }

    public void save(CompoundTag nbt, HolderLookup.Provider lookup) {
        CompoundTag t = new CompoundTag();
        this.parts.forEach(part -> part.save(t, lookup));
        if (this.plan != null) {
            t.put("plan", this.plan.save());
        }
        if (this.undo != null) {
            t.put("undo", this.undo.save());
        }
        if (this.sample != null) {
            t.put("sample", this.sample.save());
            t.putInt("front", this.front.get2DDataValue());
        }
        ListTag waiting = new ListTag();
        waiting.addAll(this.queue);
        t.put("queue", waiting);
        if (this.craft != null) {
            t.put("craft", this.craft.save());
        }
        if (this.stash != null) {
            t.putString("stash", this.stash);
        }
        if (this.dig != null) {
            t.put("dig", this.dig.save());
        }
        if (this.trade != null) {
            t.put("trade", this.trade.save());
        }
        if (this.book != null) {
            t.put("book", this.book.save());
        }
        ListTag haul = new ListTag();
        this.haul.forEach(item -> haul.add(StringTag.valueOf(Recipes.id(new ItemStack(item)))));
        t.put("haul", haul);
        t.putLong("treasureDay", this.treasureDay);
        CompoundTag asked = new CompoundTag();
        this.offered.forEach(asked::putLong);
        t.put("offered", asked);
        CompoundTag no = new CompoundTag();
        this.refused.forEach(no::putLong);
        t.put("refused", no);
        CompoundTag found = new CompoundTag();
        this.finds.forEach(found::putString);
        t.put("finds", found);
        nbt.put(KEY, t);
    }

    public void load(CompoundTag nbt, HolderLookup.Provider lookup) {
        CompoundTag t = nbt.getCompoundOrEmpty(KEY);
        this.parts.forEach(part -> part.load(t, lookup));
        this.craft = t.contains("craft") ? CraftOrder.load(t.getCompoundOrEmpty("craft")) : null;
        this.plan = t.contains("plan") ? Blueprint.load(t.getCompoundOrEmpty("plan")) : null;
        this.undo = t.contains("undo") ? Blueprint.load(t.getCompoundOrEmpty("undo")) : null;
        this.sample = t.contains("sample") ? Blueprint.load(t.getCompoundOrEmpty("sample")) : null;
        this.front = Direction.from2DDataValue(t.getIntOr("front", 0));
        this.queue.clear();
        t.getListOrEmpty("queue").compoundStream().forEach(this.queue::add);
        this.counts();
        this.stash = t.contains("stash") ? t.getStringOr("stash", "") : null;
        this.dig = t.contains("dig") ? DigOrder.load(t.getCompoundOrEmpty("dig")) : null;
        this.trade = t.contains("trade") ? TradeOrder.load(t.getCompoundOrEmpty("trade")) : null;
        this.book = t.contains("book") ? BookOrder.load(t.getCompoundOrEmpty("book")) : null;
        this.haul.clear();
        ListTag haul = t.getListOrEmpty("haul");
        for (int i = 0; i < haul.size(); i++) {
            this.haul.add(Recipes.item(haul.getStringOr(i, "")));
        }
        this.treasureDay = t.getLongOr("treasureDay", -1L);
        this.offered.clear();
        CompoundTag asked = t.getCompoundOrEmpty("offered");
        new HashSet<>(asked.keySet()).forEach(topic -> this.offered.put(topic, asked.getLongOr(topic, 0L)));
        this.refused.clear();
        CompoundTag no = t.getCompoundOrEmpty("refused");
        no.keySet().forEach(topic -> this.refused.put(topic, no.getLongOr(topic, 0L)));
        this.finds.clear();
        CompoundTag found = t.getCompoundOrEmpty("finds");
        found.keySet().forEach(what -> this.finds.put(what, found.getStringOr(what, "")));
    }
}
