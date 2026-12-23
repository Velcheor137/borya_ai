package net.donila.friend.life;

import java.util.function.Predicate;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.task.Treasures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

/** A hundred days together, a new home, a hard fight: he gives something of his own. Not more often than once in five days. */
public final class Gifts implements Part {
    private static final int APART = 5;
    private static final int WAITS = 2;
    private static final int OFTEN = 200;
    private static final int FAR = 16;
    private static final double NEAR = 16.0;
    private String reason = "";
    private long since;
    private long last = -APART;
    private double homeX = Double.NaN;
    private double homeZ;
    private long marked;

    static boolean anniversary(long day) {
        return day == 10L || day == 50L || day > 0L && day % 100L == 0L;
    }

    public void reason(String why, long day) {
        if (this.reason.isEmpty() && day - this.last >= APART) {
            this.reason = why;
            this.since = day;
        }
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0) {
            return;
        }
        long day = Life.day(world);
        if (anniversary(day) && this.marked != day) {
            this.marked = day;
            this.reason(day + " дней вместе", day);
        }
        HomeMemory.Home home = who.home().home();
        if (home != null && (Double.isNaN(this.homeX) || Math.hypot(home.x() - this.homeX, home.z() - this.homeZ) > 24.0)) {
            if (!Double.isNaN(this.homeX)) {
                this.reason("на новоселье", day);
            }
            this.homeX = home.x();
            this.homeZ = home.z();
        }
        if (!this.reason.isEmpty() && day - this.since > WAITS) {
            this.reason = "";
        }
        boolean eve = anniversary(day + 1L);
        if (this.reason.isEmpty() && !eve || !Life.calm(who) || !who.life().chores.isEmpty()) {
            return;
        }
        ItemStack gift = this.choose(who, you);
        if (gift.isEmpty()) {
            this.picksFlower(who, world);
        } else if (!this.reason.isEmpty() && you != null && you.distanceTo(who) <= NEAR) {
            String why = this.reason;
            this.reason = "";
            this.last = day;
            Errands.bring(you, who, gift.getItem(), 1);
            who.life().day.add("Боря сделал тебе подарок", false);
            who.life().closer(who, you, "подарок Бори", 1);
            BoryaChat.tells(you, who, "Боря дарит игроку: " + gift.getHoverName().getString() + ". Повод: " + why + ". Скажи пару тёплых слов.", Character.toUpperCase(why.charAt(0)) + why.substring(1) + ", представляешь? Держи.", () -> true);
        }
    }

    /** First the favourite wood, then what he has and the player has not, then any flower. Food for himself he keeps. */
    private ItemStack choose(BoryaEntity who, ServerPlayer you) {
        String wood = you == null ? "" : who.memories().favouriteWood(you.getUUID());
        ItemStack loved = wood.isEmpty() ? ItemStack.EMPTY : find(who, stack -> stack.is(ItemTags.SAPLINGS) && net.donila.friend.craft.Recipes.id(stack.getItem()).startsWith(wood));
        if (loved.isEmpty()) {
            loved = find(who, stack -> Treasures.loved(stack) && you != null && !you.getInventory().hasAnyMatching(own -> own.is(stack.getItem())));
        }
        return loved.isEmpty() ? find(who, stack -> stack.is(ItemTags.FLOWERS)) : loved;
    }

    private static ItemStack find(BoryaEntity who, Predicate<ItemStack> fits) {
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack stack = who.bag().getItem(slot);
            if (!stack.isEmpty() && !stack.isDamageableItem() && !stack.has(DataComponents.FOOD) && fits.test(stack)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private void picksFlower(BoryaEntity who, ServerLevel world) {
        BlockPos at = who.blockPosition();
        BlockPos.betweenClosedStream(at.offset(-FAR, -3, -FAR), at.offset(FAR, 3, FAR)).filter(p -> world.isLoaded(p) && world.getBlockState(p).is(BlockTags.SMALL_FLOWERS) && !net.donila.friend.home.Placed.of(world).exists(p))
            .map(BlockPos::immutable).min(java.util.Comparator.comparingDouble(at::distSqr)).ifPresent(flower ->
                who.life().chores.add(new Chore("ищет цветок в подарок", flower, 2.5, world.getGameTime() + 1200L, () -> world.getBlockState(flower).is(BlockTags.SMALL_FLOWERS), () -> {
                    ItemStack picked = new ItemStack(world.getBlockState(flower).getBlock());
                    world.destroyBlock(flower, false, who);
                    who.stow(picked);
                })));
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag g = new CompoundTag();
        g.putString("reason", this.reason);
        g.putLong("since", this.since);
        g.putLong("last", this.last);
        g.putLong("marked", this.marked);
        if (!Double.isNaN(this.homeX)) {
            g.putDouble("x", this.homeX);
            g.putDouble("z", this.homeZ);
        }
        t.put("gifts", g);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag g = t.getCompoundOrEmpty("gifts");
        this.reason = g.getStringOr("reason", "");
        this.since = g.getLongOr("since", 0L);
        this.last = g.getLongOr("last", -APART);
        this.marked = g.getLongOr("marked", 0L);
        this.homeX = g.getDoubleOr("x", Double.NaN);
        this.homeZ = g.getDoubleOr("z", 0.0);
    }
}
