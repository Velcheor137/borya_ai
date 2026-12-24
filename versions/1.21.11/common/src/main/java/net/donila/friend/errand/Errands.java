package net.donila.friend.errand;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.BoryaSack;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;

/** Starts errands: the chat, the window and the wheel all come here, so the rules are the same. */
public final class Errands {
    private static final int LEAVES = 1200;
    private static final int THROW_SOON = 300;
    private static final int CHEST_NEAR = 12;

    private Errands() {
    }

    /** @return why not, or an empty string when he has gone */
    public static String gather(ServerPlayer player, BoryaEntity borya, String what, int number, BlockPos place, int radius, boolean keep) {
        Errand e = new Errand(Errand.Kind.GATHER, player.getUUID());
        e.what = what;
        e.number = Math.max(0, number);
        e.place = place;
        e.radius = Math.clamp(radius, 2, Errand.FAR);
        e.keep = keep;
        if (place.distSqr(borya.blockPosition()) > Errand.FAR * Errand.FAR * 4.0) {
            return "Далеко. Подойдём поближе?";
        }
        if (borya.hasBagOverflow()) {
            return "Мешок полный. Забери у меня что-нибудь.";
        }
        boolean lies = !borya.level().getEntitiesOfClass(ItemEntity.class, new AABB(place).inflate(e.radius), e::about).isEmpty();
        if (!lies && !Things.group(what).equals("саженцы")) {
            return "Не вижу там ничего такого.";
        }
        e.waitTo = lies && !Things.group(what).equals("саженцы") ? 0L : borya.level().getGameTime() + LEAVES;
        begin(borya, e);
        return "";
    }

    /** «Держи»: whatever this player has just thrown, or throws in the next seconds. */
    public static boolean gift(ServerPlayer player, BoryaEntity borya) {
        Errand e = new Errand(Errand.Kind.GIFT, player.getUUID());
        e.place = borya.blockPosition();
        e.waitTo = borya.level().getGameTime() + THROW_SOON;
        begin(borya, e);
        return !borya.level().getEntitiesOfClass(ItemEntity.class, borya.getBoundingBox().inflate(Errand.FAR), e::about).isEmpty();
    }

    /** @param say what he answers as soon as he sees the road; the same request again does not start the walk anew */
    public static void walk(ServerPlayer player, BoryaEntity borya, Errand.Kind kind, BlockPos place, String say) {
        Errand now = borya.errand();
        boolean same = now != null && now.kind == kind && now.whose.equals(player.getUUID());
        Errand e = same ? now : new Errand(kind, player.getUUID());
        e.place = place;
        e.say = say;
        e.spent = 0;
        begin(borya, e);
    }

    /** Things he may part with: with «всё» his own tools stay with him. */
    public static Predicate<ItemStack> mayGive(String what) {
        Predicate<ItemStack> named = Things.filter(what);
        return Things.group(what).equals(Things.ALL) ? named.and(s -> BoryaSack.own2(s) < 0 || BoryaSack.block(s)) : named;
    }

    public static boolean give(ServerPlayer player, BoryaEntity borya, String what, int number) {
        Errand e = new Errand(Errand.Kind.GIVE, player.getUUID());
        e.what = what;
        e.carrying = true;
        int left = number > 0 ? number : Integer.MAX_VALUE;
        Predicate<ItemStack> fits = mayGive(what);
        for (int slot = 0; slot < borya.bag().getContainerSize() && left > 0; slot++) {
            ItemStack stack = borya.bag().getItem(slot);
            if (fits.test(stack)) {
                int part = Math.min(left, stack.getCount());
                e.add(stack.copyWithCount(part));
                left -= part;
            }
        }
        if (e.got.isEmpty()) {
            return false;
        }
        begin(borya, e);
        return true;
    }

    /** Exactly these things, even when they look like his own tools. */
    public static void bring(ServerPlayer player, BoryaEntity borya, Item item, int number) {
        bring(player, borya, new ItemStack(item), number);
    }

    public static void bring(ServerPlayer player, BoryaEntity borya, ItemStack sample, int number) {
        Errand e = new Errand(Errand.Kind.GIVE, player.getUUID());
        e.what = sample.getHoverName().getString();
        e.carrying = true;
        int left = number;
        for (int slot = 0; slot < borya.bag().getContainerSize() && left > 0; slot++) {
            ItemStack stack = borya.bag().getItem(slot);
            if (stack.is(sample.getItem()) && !stack.isDamaged() && Recipes.id(stack).equals(Recipes.id(sample))) {
                int part = Math.min(left, stack.getCount());
                e.add(stack.copyWithCount(part));
                left -= part;
            }
        }
        if (!e.got.isEmpty()) {
            begin(borya, e);
        }
    }

    /** Several kinds at once, as after a hunt. @return {@code false} when none of it is in the bag any more */
    public static boolean bring(ServerPlayer player, BoryaEntity borya, List<ItemStack> things) {
        Errand e = new Errand(Errand.Kind.GIVE, player.getUUID());
        e.what = Errand.words(things);
        e.carrying = true;
        for (ItemStack one : things) {
            int has = Math.min(one.getCount(), Box.count(borya.bag(), s -> ItemStack.isSameItemSameComponents(s, one)));
            if (has > 0) {
                e.add(one.copyWithCount(has));
            }
        }
        if (!e.got.isEmpty()) {
            begin(borya, e);
        }
        return !e.got.isEmpty();
    }

    /** One cell of the bag, clicked in the window: the whole stack or a single thing. */
    public static boolean giveSlot(ServerPlayer player, BoryaEntity borya, int slot, boolean one) {
        if (slot < 0 || slot >= borya.bag().getContainerSize() || borya.bag().getItem(slot).isEmpty()) {
            return false;
        }
        Errand e = borya.errand() != null && borya.errand().kind == Errand.Kind.GIVE && borya.errand().whose.equals(player.getUUID()) ? borya.errand() : new Errand(Errand.Kind.GIVE, player.getUUID());
        ItemStack stack = borya.bag().getItem(slot);
        int held = e.got.stream().filter(s -> ItemStack.isSameItemSameComponents(s, stack)).mapToInt(ItemStack::getCount).sum();
        int free = Box.count(borya.bag(), s -> ItemStack.isSameItemSameComponents(s, stack)) - held;
        if (free <= 0) {
            return true;
        }
        e.carrying = true;
        e.add(stack.copyWithCount(Math.min(free, one ? 1 : stack.getCount())));
        begin(borya, e);
        return true;
    }

    /** @return why not, or an empty string when he has gone */
    public static String toChest(ServerPlayer player, BoryaEntity borya, String what, int number, BlockPos place) {
        if (!Box.has(borya.bag(), mayGive(what))) {
            return "Нечего нести, у меня такого нет.";
        }
        BlockPos chest = chest(borya.level(), place);
        if (chest == null) {
            return "Не вижу сундука рядом.";
        }
        Errand e = new Errand(Errand.Kind.CHEST, player.getUUID());
        e.what = what;
        e.number = Math.max(0, number);
        e.place = chest;
        begin(borya, e);
        return "";
    }

    public static BlockPos chest(Level level, BlockPos place) {
        return BlockPos.betweenClosedStream(place.offset(-CHEST_NEAR, -4, -CHEST_NEAR), place.offset(CHEST_NEAR, 4, CHEST_NEAR))
            .filter(p -> level.isLoaded(p) && level.getBlockState(p).hasBlockEntity())
            .filter(p -> level.getBlockEntity(p) instanceof ChestBlockEntity || level.getBlockEntity(p) instanceof BarrelBlockEntity)
            .filter(p -> Box.at(level, p) != null)
            .map(BlockPos::immutable)
            .min(Comparator.comparingDouble(p -> p.distSqr(place)))
            .orElse(null);
    }

    public static boolean hasSapling(BoryaEntity borya, String what) {
        return Box.has(borya.bag(), Things.filter(what).and(s -> s.getItem() instanceof BlockItem block && block.getBlock() instanceof SaplingBlock));
    }

    public static void plant(ServerPlayer player, BoryaEntity borya, String what, int number, BlockPos place) {
        Errand e = new Errand(Errand.Kind.PLANT, player.getUUID());
        e.what = what;
        e.number = Math.max(0, number);
        e.place = place;
        begin(borya, e);
    }

    private static void begin(BoryaEntity borya, Errand e) {
        borya.waitsTo(0L);
        borya.errand(e);
        McFriend.LOGGER.info("Боря: поручение «{}», число {}, место {}, радиус {}", e.kind.word, e.number, e.place.toShortString(), e.radius);
    }

    /** Sparks over what he has gone for. */
    public static void mark(ServerPlayer player, BoryaEntity borya) {
        Errand e = borya.errand();
        if (e != null) {
            List<BlockPos> lying = borya.level().getEntitiesOfClass(ItemEntity.class, borya.getBoundingBox().inflate(Errand.FAR * 2.0), e::about)
                .stream().map(one -> one.blockPosition().below()).distinct().toList();
            Marks.show(player, lying.isEmpty() ? List.of(e.place) : lying);
        }
    }
}
