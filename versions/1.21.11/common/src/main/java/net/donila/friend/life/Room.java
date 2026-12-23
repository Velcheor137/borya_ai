package net.donila.friend.life;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** His own corner, three by three around the bed: a flower, a carpet, a torch, a frame with a present. One thing a day, and only after «да». */
public final class Room implements Part {
    private static final int OFTEN = 100;
    private static final int MOST = 6;
    private static final int GIFTS = 12;
    private static final double AT_HOME = 12.0;
    private static final double MOVED = 6.0;
    private static final int LONG = 2400;
    /** His own things: where they stand and what they are made of. Only these he moves. */
    private final Map<BlockPos, String> own = new LinkedHashMap<>();
    private final Set<String> gifts = new HashSet<>();
    private boolean allowed;
    private long day = -1L;

    public void gift(ItemStack stack) {
        if (this.gifts.size() < GIFTS && !stack.isDamageableItem() && !stack.has(DataComponents.FOOD)) {
            this.gifts.add(Recipes.id(stack.getItem()));
        }
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        BlockPos bed = who.bed().where();
        if (who.tickCount % OFTEN != 0 || bed == null || !world.isLoaded(bed) || !bed.closerToCenterThan(who.position(), AT_HOME) || !Life.calm(who) || !who.life().chores.isEmpty()) {
            return;
        }
        long today = Life.day(world);
        if (this.looks(who, world, you, bed, today) || today == this.day || this.own.size() >= MOST) {
            return;
        }
        Thing next = this.next(who, world, bed);
        if (next == null) {
            return;
        }
        if (this.allowed) {
            this.day = today;
            this.puts(who, world, next);
        } else if (you != null) {
            who.life().proposes(who, you, "комната", 3, "Можно я у своей кровати " + next.words() + "?", () -> {
                this.allowed = true;
                this.day = today;
                this.puts(who, world, next);
                return "Уют будет!";
            });
        }
    }

    /** @return {@code true} when something of his own has kept him busy */
    private boolean looks(BoryaEntity who, ServerLevel world, ServerPlayer you, BlockPos bed, long today) {
        for (Map.Entry<BlockPos, String> one : Map.copyOf(this.own).entrySet()) {
            BlockPos p = one.getKey();
            if (!world.isLoaded(p)) {
                continue;
            }
            if (!stands(world, p, one.getValue())) {
                this.own.remove(p);
                this.day = today;
                if (you != null) {
                    BoryaChat.report(you, who, "Эй, кто трогал мой уголок?", "Кто-то убрал украшение Бори: " + one.getValue());
                }
                return true;
            }
            if (!p.closerThan(bed, MOVED)) {
                who.life().chores.add(new Chore("забирает своё", p, 3.0, world.getGameTime() + LONG, () -> stands(world, p, one.getValue()), () -> {
                    this.own.remove(p);
                    for (String id : one.getValue().split(",")) {
                        who.stow(new ItemStack(Recipes.item(id)));
                    }
                    if (one.getValue().startsWith("item_frame")) {
                        world.getEntitiesOfClass(ItemFrame.class, new AABB(p)).forEach(ItemFrame::discard);
                    } else {
                        world.removeBlock(p, false);
                    }
                }));
                return true;
            }
        }
        return false;
    }

    private static boolean stands(ServerLevel world, BlockPos p, String things) {
        if (things.startsWith("item_frame")) {
            return !world.getEntitiesOfClass(ItemFrame.class, new AABB(p)).isEmpty();
        }
        String first = things.split(",")[0];
        String block = BuiltInRegistries.BLOCK.getKey(world.getBlockState(p).getBlock()).getPath();
        return first.equals("flower_pot") ? block.startsWith("potted_") || block.equals("flower_pot") : block.equals(first);
    }

    /** @param things ids of what it costs, with commas */
    private record Thing(String words, String things, BlockPos where, BlockState state, Direction wall) {
    }

    private Thing next(BoryaEntity who, ServerLevel world, BlockPos bed) {
        Map<String, Integer> bag = Stock.bag(who);
        String gift = this.gifts.stream().filter(id -> bag.getOrDefault(id, 0) > 0).findFirst().orElse("");
        for (BlockPos cell : BlockPos.betweenClosed(bed.offset(-1, 0, -1), bed.offset(1, 0, 1))) {
            BlockPos p = cell.immutable();
            if (!free(world, p)) {
                continue;
            }
            if (!gift.isEmpty() && bag.containsKey("item_frame") && !this.has("item_frame")) {
                for (Direction side : Direction.Plane.HORIZONTAL) {
                    BlockPos up = p.above();
                    if (world.getBlockState(up).isAir() && world.getBlockState(up.relative(side)).isFaceSturdy(world, up.relative(side), side.getOpposite())) {
                        return new Thing("повешу рамку с твоим подарком", "item_frame," + gift, up, null, side.getOpposite());
                    }
                }
            }
            String flower = bag.keySet().stream().filter(id -> !potted(id).isAir()).findFirst().orElse("");
            if (bag.containsKey("flower_pot") && !flower.isEmpty() && !this.has("flower_pot") && corner(world, p)) {
                return new Thing("цветок поставлю", "flower_pot," + flower, p, potted(flower), null);
            }
            String carpet = bag.keySet().stream().filter(id -> id.endsWith("_carpet")).findFirst().orElse("");
            if (!carpet.isEmpty()) {
                return new Thing("коврик постелю", carpet, p, block(carpet).defaultBlockState(), null);
            }
            if (bag.containsKey("torch") && !this.has("torch") && corner(world, p)) {
                return new Thing("факел поставлю", "torch", p, Blocks.TORCH.defaultBlockState(), null);
            }
        }
        return null;
    }

    private boolean has(String id) {
        return this.own.values().stream().anyMatch(one -> one.startsWith(id));
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(id));
    }

    private static BlockState potted(String flower) {
        return block("potted_" + flower).defaultBlockState();
    }

    /** Empty, with a floor, and not in the way of a door. */
    private static boolean free(ServerLevel world, BlockPos p) {
        return world.getBlockState(p).isAir() && world.getBlockState(p.above()).isAir() && world.getBlockState(p.below()).isFaceSturdy(world, p.below(), Direction.UP)
            && Direction.Plane.HORIZONTAL.stream().noneMatch(side -> world.getBlockState(p.relative(side)).getBlock() instanceof DoorBlock);
    }

    private static boolean corner(ServerLevel world, BlockPos p) {
        return Direction.Plane.HORIZONTAL.stream().filter(side -> !world.getBlockState(p.relative(side)).getCollisionShape(world, p.relative(side)).isEmpty()).count() >= 2;
    }

    private void puts(BoryaEntity who, ServerLevel world, Thing thing) {
        who.life().chores.add(new Chore("украшает свой уголок", thing.where(), 3.0, world.getGameTime() + LONG, () -> world.getBlockState(thing.where()).isAir(), () -> {
            Map<String, Integer> cost = new LinkedHashMap<>();
            for (String id : thing.things().split(",")) {
                cost.put(id, 1);
            }
            if (!Stock.spend(who, cost)) {
                return;
            }
            if (thing.state() != null) {
                Life.puts(who, world, thing.where(), thing.state());
            } else {
                ItemFrame frame = new ItemFrame(world, thing.where(), thing.wall());
                frame.setItem(new ItemStack(Recipes.item(thing.things().split(",")[1])), false);
                world.addFreshEntity(frame);
            }
            this.own.put(thing.where(), thing.things());
        }));
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag r = new CompoundTag();
        r.putBoolean("allowed", this.allowed);
        r.putLong("day", this.day);
        r.putString("gifts", String.join(",", this.gifts));
        CompoundTag things = new CompoundTag();
        this.own.forEach((p, id) -> things.putString(Long.toString(p.asLong()), id));
        r.put("own", things);
        t.put("room", r);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag r = t.getCompoundOrEmpty("room");
        this.allowed = r.getBooleanOr("allowed", false);
        this.day = r.getLongOr("day", -1L);
        this.gifts.clear();
        String gifts = r.getStringOr("gifts", "");
        if (!gifts.isEmpty()) {
            this.gifts.addAll(Set.of(gifts.split(",")));
        }
        this.own.clear();
        CompoundTag things = r.getCompoundOrEmpty("own");
        things.keySet().forEach(p -> this.own.put(BlockPos.of(Long.parseLong(p)), things.getStringOr(p, "")));
    }
}
