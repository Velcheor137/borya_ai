package net.donila.friend.life;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.donila.friend.McFriend;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** The player has died and their things lie there for five minutes: he gathers them, keeps them apart from his own and gives everything back. */
public final class Rescue implements Part {
    private static final double HEARS = 100.0;
    private static final double SPREAD = 8.0;
    private static final int LIE = 5900;
    private static final double MEETS = 5.0;
    /** The things to fetch, by the ids of the entities on the ground. */
    public final Set<UUID> items = new HashSet<>();
    /** Not his: neither worn nor spent, nor put into a chest. */
    private final List<ItemStack> kept = new ArrayList<>();
    private final Map<String, Integer> lost = new LinkedHashMap<>();
    private UUID whose;
    private String world = "";
    private BlockPos where = BlockPos.ZERO;
    private long when;
    private boolean fresh;
    private boolean told;

    public static void register() {
        Platform.get().events().livingDeath((victim, source) -> {
            if (victim instanceof ServerPlayer player && player.level() instanceof ServerLevel world) {
                world.getEntitiesOfClass(BoryaEntity.class, player.getBoundingBox().inflate(HEARS), borya -> !borya.perished()).stream()
                    .min(java.util.Comparator.comparingDouble(player::distanceToSqr)).ifPresent(borya -> borya.life().rescue.died(borya, player));
            }
        });
    }

    private void died(BoryaEntity who, ServerPlayer player) {
        this.whose = player.getUUID();
        this.world = world(who);
        this.where = player.blockPosition();
        this.when = who.level().getGameTime();
        this.fresh = true;
        this.told = false;
        who.life().day.add("ты погиб " + net.donila.friend.diary.Where.word((ServerLevel)who.level(), this.where), true);
    }

    private static String world(BoryaEntity who) {
        return who.level().dimension().identifier().toString();
    }

    public BlockPos where() {
        return this.where;
    }

    public void take(ItemEntity lying) {
        this.items.remove(lying.getUUID());
        ItemStack stack = lying.getItem();
        this.lost.computeIfPresent(stack.getHoverName().getString(), (name, n) -> n > stack.getCount() ? n - stack.getCount() : null);
        this.kept.add(stack.copy());
        lying.discard();
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel level, ServerPlayer you) {
        long now = level.getGameTime();
        if (this.fresh && now > this.when) {
            this.fresh = false;
            // With the rule that keeps the things after death nothing lies here, and there is nothing to do.
            for (ItemEntity lying : level.getEntitiesOfClass(ItemEntity.class, new AABB(this.where).inflate(SPREAD), one -> one.getAge() <= now - this.when + 2)) {
                this.items.add(lying.getUUID());
                this.lost.merge(lying.getItem().getHoverName().getString(), lying.getItem().getCount(), Integer::sum);
            }
            McFriend.LOGGER.info("Боря: ты погиб у {} — вещей на земле {}", this.where.toShortString(), this.items.size());
        }
        if (who.tickCount % 20 != 0 || this.items.isEmpty() && this.kept.isEmpty()) {
            return;
        }
        if (!this.items.isEmpty() && (now - this.when > LIE || now < this.when)) {
            this.items.clear();
        }
        if (you == null || !you.getUUID().equals(this.whose)) {
            return;
        }
        if (this.kept.isEmpty() ? this.items.isEmpty() : you.distanceTo(who) <= MEETS && this.items.isEmpty()) {
            this.gives(who, you);
        } else if (!this.told && !this.items.isEmpty() && who.life().rescueWaits) {
            this.told = true;
            BoryaChat.report(you, who, "Твои вещи вон там лежат, только туда страшно. " + way(you, this.where) + ".", "Вещи игрока лежат, но рядом враг или огонь: " + way(you, this.where));
        }
    }

    private static String way(ServerPlayer you, BlockPos at) {
        return ChatText.way(at.getX() - you.getX(), at.getY() - you.getY(), at.getZ() - you.getZ());
    }

    private void gives(BoryaEntity who, ServerPlayer you) {
        int n = this.kept.stream().mapToInt(ItemStack::getCount).sum();
        this.kept.forEach(stack -> you.getInventory().placeItemBackInInventory(stack));
        this.kept.clear();
        String gone = String.join(", ", this.lost.entrySet().stream().limit(4).map(e -> e.getKey() + (e.getValue() > 1 ? " ×" + e.getValue() : "")).toList());
        this.lost.clear();
        if (n > 0) {
            who.life().day.add("Боря собрал твои вещи", false);
            who.life().closer(who, you, "спасённые вещи", 3);
            BoryaChat.report(you, who, gone.isEmpty() ? "Держи, всё собрал. Больше так не пугай." : "Собрал почти всё. Не нашёл: " + gone + ".",
                "Боря вернул вещи после смерти игрока: " + n + (gone.isEmpty() ? "" : ", пропало: " + gone));
        }
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        if (this.kept.isEmpty() || this.whose == null) {
            return;
        }
        CompoundTag r = new CompoundTag();
        Mc.putUUID(r, "whose", this.whose);
        ListTag list = new ListTag();
        this.kept.forEach(stack -> list.add(Mc.save(stack, lookup)));
        r.put("kept", list);
        CompoundTag gone = new CompoundTag();
        this.lost.forEach(gone::putInt);
        r.put("lost", gone);
        t.put("rescue", r);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.kept.clear();
        this.lost.clear();
        this.items.clear();
        CompoundTag r = t.getCompoundOrEmpty("rescue");
        this.whose = Mc.hasUUID(r, "whose") ? Mc.getUUID(r, "whose") : null;
        r.getListOrEmpty("kept").forEach(one -> Mc.parse(lookup, one).ifPresent(this.kept::add));
        CompoundTag gone = r.getCompoundOrEmpty("lost");
        gone.keySet().forEach(name -> this.lost.put(name, gone.getIntOr(name, 1)));
    }
}
