package net.donila.friend.task;

import java.util.function.Predicate;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.talk.Lines;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

public final class Inventory {
    public static final double WITH_BUTTON = 32.0;
    public static final double WITHOUT_BUTTON = 64.0;
    public static final double YOU_NEAREST = 10.0;
    static final long TOSSED_BREAK_TIME = 1200L;
    static final long NOT_STEPPED_TO_BREAK_TIME = 2400L;
    static final int LOOK_EVERY = 40;
    private Inventory.Request request;
    private boolean warned;
    private final java.util.Map<BlockPos, Long> blockedOverflowChests = new java.util.HashMap<>();
    private long tossedPhraseIn = -4611686018427387904L;
    private long notSteppedToTo = -4611686018427387904L;
    private long lookIn = -4611686018427387904L;
    private ItemEntity nowhereAboutIt;
    private long nowhereTo;
    static final int NOWHERE_BREAK_TIME = 100;

    public Inventory.Request request() {
        return this.request;
    }

    void tookOffRequest() {
        this.request = null;
    }

    void unloaded() {
        this.warned = false;
    }

    void notSteppedTo(long now2) {
        this.notSteppedToTo = now2 + 2400L;
    }

    void chestUnreachable(BoryaEntity who, BlockPos chest, long now) {
        if (who.hasBagOverflow() && chest != null) {
            this.blockedOverflowChests.put(chest, now + NOT_STEPPED_TO_BREAK_TIME);
        } else {
            this.notSteppedTo(now);
        }
    }

    BlockPos chest(BoryaEntity who, ServerLevel world3, double far) {
        long now = world3.getGameTime();
        if (who.hasBagOverflow()) {
            this.blockedOverflowChests.values().removeIf(until -> until <= now);
            return Excess.chest(who, world3, far, pos -> !this.blockedOverflowChests.containsKey(pos));
        }
        return now < this.notSteppedToTo ? null : Excess.chest(who, world3, far);
    }

    public static Player you(BoryaEntity who) {
        return who.level().getNearestPlayer(who.getX(), who.getY(), who.getZ(), 10.0, who2 -> EntitySelector.NO_SPECTATORS.test(who2) && who2.isAlive());
    }

    public void picksUp(BoryaEntity who, AABB box, Predicate<ItemEntity> TAKE) {
        if (who.level() instanceof ServerLevel world3 && who.bag() instanceof SimpleContainer sack && Excess.packed(who)) {
            long now2 = world3.getGameTime();
            this.warned2(who, world3, now2);
            if (this.request == null || now2 - this.request.whenName() > 40L) {
                for (ItemEntity e : world3.getEntitiesOfClass(ItemEntity.class, box, ex -> ex.isAlive() && TAKE.test(ex) && !sack.canAddItem(ex.getItem()))) {
                    if (e != this.nowhereAboutIt || now2 >= this.nowhereTo) {
                        boolean gift2 = e.getOwner() instanceof Player;
                        if (gift2 || Excess.needDoes(who, e)) {
                            this.notFits(who, world3, e, gift2, now2);
                            return;
                        }
                    }
                }
            }
        }
    }

    private void notFits(BoryaEntity who, ServerLevel world3, ItemEntity e, boolean gift2, long now2) {
        boolean button = who.switched("ходить за мной");
        double far = button ? 32.0 : 64.0;
        BlockPos chest = this.chest(who, world3, far);
        String what = e.getItem().getHoverName().getString();
        if (chest == null || !button && gift2) {
            if (chest != null) {
                this.nowhereAboutIt = e;
                this.nowhereTo = now2 + 100L;
            } else {
                ItemStack threwOut = Excess.tossed(who);
                if (threwOut.isEmpty()) {
                    McFriend.LOGGER.info("Боря: инвентарь забит, {} не влезает, выкинуть нечего — лежит", what);
                    this.nowhereAboutIt = e;
                    this.nowhereTo = now2 + 100L;
                } else {
                    McFriend.LOGGER
                        .info(
                            "Боря: инвентарь забит, до сундука не дойти — выкинул {} ×{}, беру {}",
                            new Object[]{threwOut.getHoverName().getString(), threwOut.getCount(), what}
                        );
                    who.pull(e);
                    Player you = you(who);
                    if (you != null && now2 - this.tossedPhraseIn >= 1200L && !who.angry() && who.answer2(Lines.INV_TOSSED, you)) {
                        this.tossedPhraseIn = now2;
                    }
                }
            }
        } else {
            this.request = new Inventory.Request(e, now2, far, button);
            McFriend.LOGGER
                .info(
                    "Боря: инвентарь забит, {} не влезает — схожу разгрузиться в сундук {}{}",
                    new Object[]{what, chest.toShortString(), button ? " (с «Иди за мной», догоню)" : ""}
                );
        }
    }

    private void warned2(BoryaEntity who, ServerLevel world3, long now2) {
        if (!this.warned && who.switched("ходить за мной") && now2 - this.lookIn >= 40L && !who.angry()) {
            Task task2 = who.tasks().current();
            if (task2 == null || task2 instanceof Follow) {
                this.lookIn = now2;
                Player you = you(who);
                if (you != null && Excess.place(who) != 0 && this.chest(who, world3, 32.0) == null) {
                    if (who.answer2(Lines.INV_PACKED, you)) {
                        this.warned = true;
                        McFriend.LOGGER.info("Боря: инвентарь забит, дом далеко — сказал тебе, что неплохо бы домой разгрузиться");
                    }
                }
            }
        }
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("Предупредил", this.warned);
        t.putLong("ВыкинулФраза", this.tossedPhraseIn);
        t.putLong("НеДошёлДо", this.notSteppedToTo);
        return t;
    }

    public void load(CompoundTag t) {
        this.warned = t.getBooleanOr("Предупредил", false);
        this.tossedPhraseIn = t.contains("ВыкинулФраза") ? t.getLongOr("ВыкинулФраза", 0L) : -4611686018427387904L;
        this.notSteppedToTo = t.contains("НеДошёлДо") ? t.getLongOr("НеДошёлДо", 0L) : -4611686018427387904L;
    }

    public record Request(ItemEntity thing2, long whenName, double far, boolean button) {
    }
}
