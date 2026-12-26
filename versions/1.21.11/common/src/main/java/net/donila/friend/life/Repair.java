package net.donila.friend.life;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.ModEntities;
import net.donila.friend.errand.Marks;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.task.OtherWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/** A creeper has blown a hole by the home: he remembers what stood there and closes it with the same blocks. */
public final class Repair implements Part {
    private static final int OFTEN = 40;
    private static final int LATER = 100;
    private static final int BY_HOME = 8;
    /** Farther off only what somebody has built counts. */
    private static final int YARD = 64;
    private static final int SHOWN = 1200;
    private static final int LONG = 2400;
    private final Map<BlockPos, BlockState> was = new LinkedHashMap<>();
    /** What stood beside the hole: it counts only if it has fallen off. */
    private final Set<BlockPos> beside = new HashSet<>();
    private String world = "";
    private long since;

    /** The game is about to take these blocks away. */
    public static void blown(ServerLevel world, List<BlockPos> cells) {
        world.getEntities(ModEntities.BORYA, BoryaEntity::isAlive).forEach(who -> who.life().repair.remembers(who, world, cells));
    }

    private void remembers(BoryaEntity who, ServerLevel in, List<BlockPos> cells) {
        HomeMemory.Home home = who.home().home();
        if (home == null || !OtherWorld.top(in)) {
            return;
        }
        double wide = BY_HOME;
        for (int i = 0; i < home.cornerX().length; i++) {
            wide = Math.max(wide, BY_HOME + Math.hypot(home.cornerX()[i] - home.x(), home.cornerZ()[i] - home.z()));
        }
        Placed placed = Placed.of(in);
        Set<BlockPos> hole = new HashSet<>();
        for (BlockPos p : cells) {
            double far = Math.hypot(p.getX() - home.x(), p.getZ() - home.z());
            if ((far <= wide || far <= YARD && placed.exists(p)) && this.keeps(in, p)) {
                hole.add(p.immutable());
            }
        }
        if (hole.isEmpty()) {
            return;
        }
        this.beside.removeAll(hole);
        for (BlockPos p : hole) {
            for (Direction side : Direction.values()) {
                // Two up: the other half of a door.
                for (int far = 1; far <= (side == Direction.UP ? 2 : 1); far++) {
                    BlockPos near = p.relative(side, far);
                    if (!hole.contains(near) && !this.was.containsKey(near) && !in.getBlockState(near).isSolid() && this.keeps(in, near)) {
                        this.beside.add(near);
                    }
                }
            }
        }
        this.world = in.dimension().identifier().toString();
        this.since = in.getGameTime();
        who.life().day.add("Крипер взорвал кусок у дома", true);
    }

    private boolean keeps(ServerLevel in, BlockPos p) {
        BlockState state = plain(in.getBlockState(p));
        if (state.isAir() || state.canBeReplaced() || state.getBlock() instanceof LiquidBlock || state.getBlock() instanceof BaseFireBlock || state.getBlock() instanceof TntBlock
            || Blueprint.costs(state) > 0 && Blueprint.materials(state).isEmpty()) {
            return false;
        }
        this.was.putIfAbsent(p.immutable(), state);
        return true;
    }

    /** What one gets for the block itself: no ripe wheat, water or lava for nothing. */
    static BlockState plain(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.getStateForAge(0);
        }
        if (state.getBlock() instanceof LayeredCauldronBlock || state.is(Blocks.LAVA_CAULDRON)) {
            return Blocks.CAULDRON.defaultBlockState();
        }
        return state.hasProperty(BlockStateProperties.WATERLOGGED) ? state.setValue(BlockStateProperties.WATERLOGGED, false) : state;
    }

    /** What is still missing. The player may have closed some of it himself. */
    private void looks(ServerLevel in) {
        this.beside.removeIf(p -> Blueprint.same(in.getBlockState(p), this.was.get(p)) && this.was.remove(p) != null);
        if (this.was.entrySet().stream().allMatch(e -> Blueprint.same(in.getBlockState(e.getKey()), e.getValue()))) {
            this.forgets();
        }
    }

    private void forgets() {
        this.was.clear();
        this.beside.clear();
    }

    /** How many blocks are to be put back here. */
    public int hole(ServerLevel in) {
        if (this.was.isEmpty() || !this.world.equals(in.dimension().identifier().toString()) || !this.was.keySet().stream().allMatch(in::isLoaded)) {
            return 0;
        }
        this.looks(in);
        return (int)this.was.entrySet().stream().filter(e -> !Blueprint.same(in.getBlockState(e.getKey()), e.getValue())).count();
    }

    private Blueprint plan(ServerPlayer you) {
        return new Blueprint(you.getUUID(), this.world, "чинит дом", this.was);
    }

    public String question(BoryaEntity who, ServerPlayer you) {
        Blueprint plan = this.plan(you);
        String lacks = TapeServer.lacks(who, plan);
        Marks.frame(you, List.of(plan.bounds()), SHOWN);
        return "Тут крипер дыру сделал. Заделать, как было? Блоков " + this.hole((ServerLevel)who.level()) + "." + (lacks.isEmpty() ? "" : " Не хватает: " + lacks + ".");
    }

    /** @return what he says */
    public String begins(BoryaEntity who, ServerPlayer you) {
        ServerLevel in = (ServerLevel)who.level();
        Blueprint plan = this.plan(you);
        BlockPos middle = plan.cells.keySet().iterator().next();
        // What the blast has left lies there still.
        who.life().chores.add(new Chore("собирает обломки", middle, 3.0, in.getGameTime() + LONG, () -> !this.rubble(in, middle, plan).isEmpty(), () -> {
            for (ItemEntity one : this.rubble(in, middle, plan)) {
                ItemStack rest = who.stow(one.getItem().copy());
                if (rest.isEmpty()) {
                    one.discard();
                } else {
                    one.setItem(rest);
                }
            }
        }));
        String said = TapeServer.plan(you, who, plan);
        this.forgets();
        return said;
    }

    private List<ItemEntity> rubble(ServerLevel in, BlockPos middle, Blueprint plan) {
        return in.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(8.0), e -> e.isAlive() && plan.cells.values().stream().anyMatch(state -> Blueprint.materials(state).contains(e.getItem().getItem())));
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel in, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || this.was.isEmpty() || you == null || in.getGameTime() - this.since < LATER || !Life.calm(who) || Life.busy(you) || this.hole(in) == 0) {
            return;
        }
        BoryaChat.offer(you, who, this.question(who, you), () -> this.hole(in) == 0 ? "О, так уже всё целое!" : this.begins(who, you), this::forgets);
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag r = new CompoundTag();
        r.put("was", Blueprint.pack(this.was));
        r.putLongArray("beside", this.beside.stream().mapToLong(BlockPos::asLong).toArray());
        r.putString("world", this.world);
        r.putLong("since", this.since);
        t.put("repair", r);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag r = t.getCompoundOrEmpty("repair");
        this.forgets();
        this.was.putAll(Blueprint.unpack(r.getListOrEmpty("was")));
        for (long at : r.getLongArray("beside").orElse(new long[0])) {
            this.beside.add(BlockPos.of(at));
        }
        this.world = r.getStringOr("world", "");
        this.since = r.getLongOr("since", 0L);
    }
}
