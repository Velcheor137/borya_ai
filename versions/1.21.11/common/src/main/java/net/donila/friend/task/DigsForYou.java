package net.donila.friend.task;

import java.util.Set;
import java.util.stream.IntStream;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.BoryaSack;
import net.donila.friend.errand.Errands;
import net.donila.friend.life.DigOrder;
import net.donila.friend.move.Breaking;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Clearing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * «Накопай стак булыжника»: looks at his pickaxe, finds a wild place, digs there and brings what has come out. The digging itself is the
 * same work as an area of the tape.
 */
public final class DigsForYou implements Task {
    private static final String WANTS = "накопать";
    private static final int LOOK_EVERY = 20;
    private static final int PLACES = 4;
    private static final int GO_LONG = 6000;
    private static final double NEAR = 40.0;
    private final Walk walk = new Walk();
    private DigSite site;
    private long lookIn;
    private boolean may;
    private boolean ended;

    @Override
    public String name() {
        return "копает по просьбе";
    }

    @Override
    public int rank() {
        return DoesErrand.RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок попросил накопать";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        DigOrder order = who.life().dig;
        if (order == null || !(who.level() instanceof ServerLevel world) || who.errand() != null || who.life().craft != null || !HouseholdChests.mayWork(who)) {
            return false;
        }
        long time = world.getGameTime();
        if (time < this.lookIn && time > this.lookIn - LOOK_EVERY) {
            return this.may;
        }
        this.lookIn = time + LOOK_EVERY;
        this.may = this.looks(who, world, order);
        return this.may;
    }

    /** While he digs, that is the work of {@link ClearsArea}; here it is only seen to end in time. */
    private boolean looks(BoryaEntity who, ServerLevel world, DigOrder order) {
        if (who.clearing() != null && !who.clearing().quiet) {
            // An area of the tape has come up in the meantime: first that one.
            return false;
        }
        if (order.step != DigOrder.Step.DIG) {
            return order.step != DigOrder.Step.BACK || player(world, order) != null;
        }
        Item item = Recipes.item(order.item);
        who.wanted(WANTS, e -> e.getItem().is(item), world.getGameTime() + 3L * LOOK_EVERY);
        boolean digs = who.clearing() != null && who.clearing().quiet;
        boolean full = who.bag() instanceof BoryaSack sack && (sack.hasOverflow() || !sack.canAddItem(new ItemStack(item)));
        if (digs && !full && got(who, order) < order.number) {
            return false;
        }
        if (digs) {
            who.clearing(null);
        }
        order.step = got(who, order) >= order.number || full || order.places >= PLACES ? DigOrder.Step.BACK : DigOrder.Step.SEARCH;
        return order.step != DigOrder.Step.BACK || player(world, order) != null;
    }

    private static ServerPlayer player(ServerLevel world, DigOrder order) {
        return world.getPlayerByUUID(order.whose) instanceof ServerPlayer you && you.isAlive() ? you : null;
    }

    public static int count(BoryaEntity who, String id) {
        return Box.count(who.bag(), s -> Recipes.id(s).equals(id)) + (Recipes.id(who.getMainHandItem()).equals(id) ? who.getMainHandItem().getCount() : 0);
    }

    public static int got(BoryaEntity who, DigOrder order) {
        return Math.max(0, count(who, order.item) - order.had);
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        this.site = null;
        this.walk.begin(who, GO_LONG);
    }

    @Override
    public boolean done(BoryaEntity who) {
        DigOrder order = who.life().dig;
        return this.ended || order == null || order.step == DigOrder.Step.DIG || who.errand() != null || who.life().craft != null || !HouseholdChests.mayWork(who);
    }

    @Override
    public void end(BoryaEntity who) {
        this.walk.stop(who);
        this.site = null;
        this.may = false;
    }

    @Override
    public void tick(BoryaEntity who) {
        DigOrder order = who.life().dig;
        if (order == null || !(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        switch (order.step) {
            case TOOL -> this.tool(who, world, order);
            case SEARCH -> this.searches(who, world, order);
            case BACK -> this.brings(who, world, order);
            default -> this.ended = true;
        }
    }

    /** @return whether nothing more is needed to dig this out */
    public static boolean ready(BoryaEntity who, Set<Block> blocks) {
        return blocks.stream().map(Block::defaultBlockState).anyMatch(s -> Breaking.withMines(s, Burrow.bestFor(who, s)));
    }

    /** First of all he looks at his pickaxe: is there one, and will it last. */
    private void tool(BoryaEntity who, ServerLevel world, DigOrder order) {
        Set<Block> blocks = DigSite.sources(Recipes.item(order.item));
        BlockState sample = blocks.iterator().next().defaultBlockState();
        boolean ready = ready(who, blocks);
        ItemStack best = Burrow.bestFor(who, sample);
        boolean lasts = !sample.requiresCorrectToolForDrops() || !best.isDamageableItem() || best.getMaxDamage() - best.getDamageValue() >= order.number + order.number / 2
            || WoodenThings.my(who, WoodenThings.Thing.PICKAXE).size() > 1;
        if (!ready || !lasts) {
            for (Item pick : new Item[] {Items.STONE_PICKAXE, Items.WOODEN_PICKAXE}) {
                boolean fits = Breaking.withMines(sample, new ItemStack(pick)) && BoryaSack.alongStrength(new ItemStack(pick));
                if (fits && ClearsArea.makes(who, order.whose, pick, 1)) {
                    McFriend.LOGGER.info("Боря: накопать {} — сначала кирка", order.item);
                    this.ended = true;
                    return;
                }
            }
        }
        if (!ready) {
            this.fails(who, world, "Кирки нет, и сделать не из чего. Дашь кирку?", "нет подходящей кирки");
            return;
        }
        order.step = DigOrder.Step.SEARCH;
    }

    private void searches(BoryaEntity who, ServerLevel world, DigOrder order) {
        if (this.site == null) {
            ServerPlayer you = player(world, order);
            this.site = new DigSite(who.blockPosition(), you == null ? who.blockPosition() : you.blockPosition(), Recipes.item(order.item), order.number - got(who, order), who.home().home());
        }
        if (!this.site.looks(world)) {
            return;
        }
        Area area = this.site.area(world);
        this.site = null;
        if (area == null) {
            if (got(who, order) > 0) {
                order.step = DigOrder.Step.BACK;
            } else {
                this.fails(who, world, "Обыскался. Нет тут такого рядом: " + Recipes.name(order.item) + ".", "в 128 блоках такого на поверхности нет: " + Recipes.name(order.item));
            }
            return;
        }
        Clearing dig = new Clearing(order.whose, world.dimension().identifier().toString(), area);
        dig.total = (int)IntStream.rangeClosed(area.bottom(), area.top()).mapToLong(y -> area.layer(y).stream().filter(p -> ClearsArea.digs(world, p)).count()).sum();
        dig.quiet = true;
        who.clearing(dig);
        order.places++;
        order.step = DigOrder.Step.DIG;
        McFriend.LOGGER.info("Боря: накопать {} — копаю у {}, блоков {}", order.item, area.layer(area.top()).get(0).toShortString(), dig.total);
    }

    private void brings(BoryaEntity who, ServerLevel world, DigOrder order) {
        ServerPlayer you = player(world, order);
        if (you == null) {
            this.ended = true;
            return;
        }
        int got = Math.min(got(who, order), order.number);
        if (got == 0) {
            this.fails(who, world, "Копал-копал, а ничего не накопал.", "ничего не набралось");
            return;
        }
        Walk.Result way = this.walk.tick(who, you.blockPosition(), NEAR);
        if (way == Walk.Result.GO) {
            return;
        }
        who.life().dig = null;
        this.ended = true;
        String words = Recipes.name(order.item) + " ×" + got;
        if (way == Walk.Result.NO) {
            BoryaChat.report(you, who, "Накопал: " + words + ". А до тебя не дойти, подойди сам.", "Боря накопал " + words + ", но дороги к игроку нет, вещи у него");
        } else {
            who.life().day.add("Боря накопал тебе: " + words, false);
            Errands.bring(you, who, Recipes.item(order.item), got);
        }
    }

    private void fails(BoryaEntity who, ServerLevel world, String said, String why) {
        ServerPlayer you = player(world, who.life().dig);
        who.life().dig = null;
        who.refusals().add("накопать_блоков", why, world.getGameTime());
        this.ended = true;
        if (you != null) {
            BoryaChat.report(you, who, said, "Боря не накопал: " + why);
            BoryaChat.giveUpSteps(you);
        }
    }
}