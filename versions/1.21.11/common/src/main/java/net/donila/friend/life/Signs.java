package net.donila.friend.life;

import java.util.List;
import java.util.Map;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.task.Task;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;

/** «Ушёл за железом. Рыбу не трогай»: a sign by the door when he goes away alone and there is nobody to tell. */
final class Signs implements Part {
    static final int LINE = 15;
    private static final int OFTEN = 20;
    private static final double BY_DOOR = 6.0;
    private static final double BACK = 8.0;
    private static final int PLANKS = 2;
    /** What he goes away for, by the name of the class of his task. */
    private static final Map<String, String> GOALS = Map.of("HimselfIntoMine", "за железом", "Berries", "за едой", "ForSaplings", "за саженцами", "Wood", "за дровами", "Mines", "за рудой");
    private BlockPos sign;
    private String world = "";
    private String goal = "";
    private long since;

    static List<String> text(String goal, long day) {
        return List.of(cut("Ушёл " + goal), day % 2L == 0L ? "Рыбу не трогай" : "Скоро вернусь", "", "Боря");
    }

    private static String cut(String line) {
        return line.length() <= LINE ? line : line.substring(0, LINE);
    }

    private static String goal(BoryaEntity who) {
        Task task = who.tasks().current();
        return task == null ? "" : GOALS.getOrDefault(task.getClass().getSimpleName(), "");
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel level, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0) {
            return;
        }
        String now = goal(who);
        if (this.sign != null && level.dimension().identifier().toString().equals(this.world)) {
            this.back(who, level, you, now);
        }
        HomeMemory.Home home = who.home().home();
        if (now.isEmpty() || you != null || home == null || this.sign != null && now.equals(this.goal) || Math.hypot(home.x() - who.getX(), home.z() - who.getZ()) > 24.0) {
            return;
        }
        if (this.sign == null) {
            BlockPos place = place(level, who.blockPosition());
            String planks = Stock.bag(who).entrySet().stream().filter(e -> e.getKey().endsWith("_planks") && e.getValue() >= PLANKS).map(Map.Entry::getKey).findFirst().orElse(null);
            if (place == null || planks == null || !Stock.spend(who, Map.of(planks, PLANKS))) {
                return;
            }
            Vec look = new Vec(who.getX() - place.getX() - 0.5, who.getZ() - place.getZ() - 0.5);
            float turn = (float)Math.toDegrees(Math.atan2(-look.x(), look.z()));
            Life.puts(who, level, place, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, RotationSegment.convertToSegment(turn)));
            this.sign = place;
            this.world = level.dimension().identifier().toString();
        }
        this.goal = now;
        this.since = level.getGameTime();
        if (level.getBlockEntity(this.sign) instanceof SignBlockEntity board) {
            List<String> lines = text(now, Life.day(level));
            SignText text = new SignText();
            for (int i = 0; i < lines.size(); i++) {
                text = text.setMessage(i, Component.literal(lines.get(i)));
            }
            board.setText(text, true);
            board.setWaxed(true);
            board.setChanged();
            level.sendBlockUpdated(this.sign, level.getBlockState(this.sign), level.getBlockState(this.sign), 3);
        }
    }

    private record Vec(double x, double z) {
    }

    /** He takes the sign away when he is back; a broken one he forgets. */
    private void back(BoryaEntity who, ServerLevel level, ServerPlayer you, String now) {
        if (!level.isLoaded(this.sign)) {
            return;
        }
        if (!level.getBlockState(this.sign).is(Blocks.OAK_SIGN)) {
            this.sign = null;
            return;
        }
        if (!now.isEmpty() || !this.sign.closerToCenterThan(who.position(), BACK) || level.getGameTime() - this.since < 200L) {
            return;
        }
        level.removeBlock(this.sign, false);
        this.sign = null;
        if (you != null && level.getGameTime() - this.since > 24000L) {
            BoryaChat.tells(you, who, "Боря ходил " + this.goal + " и задержался больше чем на день. Скажи, что вернулся и почему так долго.", "Вернулся! Долго я. Зато целый.", () -> true);
        }
    }

    private static BlockPos place(ServerLevel level, BlockPos from) {
        BlockPos door = BlockPos.betweenClosedStream(from.offset(-6, -2, -6), from.offset(6, 2, 6))
            .filter(p -> level.getBlockState(p).getBlock() instanceof DoorBlock && level.getBlockState(p.below()).isSolid() && p.closerToCenterThan(from.getCenter(), BY_DOOR))
            .map(BlockPos::immutable).findFirst().orElse(null);
        if (door == null) {
            return null;
        }
        Direction ahead = level.getBlockState(door).getValue(DoorBlock.FACING);
        for (Direction out : List.of(ahead.getOpposite(), ahead)) {
            for (Direction side : List.of(ahead.getClockWise(), ahead.getCounterClockWise())) {
                BlockPos p = door.relative(out).relative(side);
                BlockState state = level.getBlockState(p);
                if (state.isAir() && level.getBlockState(p.above()).isAir() && Blocks.OAK_SIGN.defaultBlockState().canSurvive(level, p) && level.canSeeSky(p)) {
                    return p;
                }
            }
        }
        return null;
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        if (this.sign != null) {
            CompoundTag s = new CompoundTag();
            s.putLong("at", this.sign.asLong());
            s.putString("world", this.world);
            s.putString("goal", this.goal);
            s.putLong("since", this.since);
            t.put("sign", s);
        }
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag s = t.getCompoundOrEmpty("sign");
        this.sign = s.contains("at") ? BlockPos.of(s.getLongOr("at", 0L)) : null;
        this.world = s.getStringOr("world", "");
        this.goal = s.getStringOr("goal", "");
        this.since = s.getLongOr("since", 0L);
    }
}
