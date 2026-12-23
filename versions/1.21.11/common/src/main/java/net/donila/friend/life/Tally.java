package net.donila.friend.life;

import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** What Borya has done with his own paws, counted by the mod: the model only tells about it. */
public final class Tally implements Part {
    public int logs;
    public int ores;
    public int kills;
    public int laid;

    public static boolean ore(Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getPath().endsWith("_ore");
    }

    public void broke(BlockState state) {
        if (state.is(BlockTags.LOGS)) {
            this.logs++;
        } else if (ore(state.getBlock())) {
            this.ores++;
        }
    }

    /** The player's own count from the statistics of the game; a block that was put and broken again does not count. */
    public static int player(ServerPlayer player, Bet.Kind kind) {
        if (kind == Bet.Kind.MOBS) {
            return player.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS));
        }
        int n = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (kind == Bet.Kind.WOOD ? block.defaultBlockState().is(BlockTags.LOGS) : ore(block)) {
                n += Math.max(0, player.getStats().getValue(Stats.BLOCK_MINED.get(block)) - player.getStats().getValue(Stats.ITEM_USED.get(block.asItem())));
            }
        }
        return n;
    }

    public int borya(Bet.Kind kind) {
        return kind == Bet.Kind.MOBS ? this.kills : kind == Bet.Kind.WOOD ? this.logs : this.ores;
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        t.putIntArray("tally", new int[] {this.logs, this.ores, this.kills, this.laid});
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        int[] n = t.getIntArray("tally").orElse(new int[0]);
        if (n.length == 4) {
            this.logs = n[0];
            this.ores = n[1];
            this.kills = n[2];
            this.laid = n[3];
        }
    }
}
