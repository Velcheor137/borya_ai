package net.donila.friend.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.donila.friend.platform.Mc;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.donila.friend.platform.Platform;
import net.donila.friend.McFriend;
import net.donila.friend.mind.Settings;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;

public final class OwnLoading extends SavedData {
    private static final String NAME = "mcfriend_own_loading";
    public static final SavedDataType<OwnLoading> FACTORY = Mc.saved("mcfriend_own_loading", OwnLoading::new, OwnLoading::load, OwnLoading::save);
    public static final TicketType TICKET = ticket("borya", TicketType.NO_TIMEOUT);
    private static final int WAKE = 1200;
    private static final int LOOK_WHO_WOKE = WAKE - 100;
    public static final TicketType ALARM = ticket("borya_wake", WAKE);
    private final Map<UUID, Long> where = new HashMap<>();

    private static TicketType ticket(String name, long timeout) {
        return Platform.get().registry().register(
            BuiltInRegistries.TICKET_TYPE, McFriend.id(name), new TicketType(timeout, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION)
        );
    }

    public static OwnLoading of(ServerLevel level) {
        return (OwnLoading)level.getDataStorage().computeIfAbsent(FACTORY);
    }

    public static void register() {
        Platform.get().events().serverStarted(OwnLoading::wokeHim);
        Platform.get().events().serverTickEnd(server -> {
            if (server.getTickCount() == LOOK_WHO_WOKE) {
                server.getAllLevels().forEach(OwnLoading::forgetsLost);
            }
        });
    }

    /** By now everybody woken is here: a record without its Borya only keeps an empty place loaded at every start. */
    public static void forgetsLost(ServerLevel level) {
        OwnLoading data = of(level);
        boolean gone = data.where.entrySet().removeIf(e -> {
            boolean lost = level.getEntity(e.getKey()) == null && level.areEntitiesLoaded(e.getValue());
            if (lost) {
                McFriend.LOGGER.warn("Своя прогрузка: Бори {} в куске {} нет, запись старая — забываю", e.getKey(), new ChunkPos(e.getValue()));
            }
            return lost;
        });
        if (gone) {
            data.setDirty();
        }
        if (data.where.size() > 1) {
            McFriend.LOGGER.warn("Своя прогрузка: в {} живут сразу {} Бори: {}", level.dimension().identifier(), data.where.size(), data.where.keySet());
        }
    }

    public static boolean holds(ServerLevel level, UUID id) {
        return of(level).where.containsKey(id);
    }

    /** Only for the tests: a record left by a Borya who is no more. */
    public static void leavesRecord(ServerLevel level, UUID id, ChunkPos where) {
        of(level).where.put(id, where.toLong());
    }

    private static void wokeHim(MinecraftServer server) {
        int radius = Settings.get().ownLoading();

        for (ServerLevel level : server.getAllLevels()) {
            for (Entry<UUID, Long> e : of(level).where.entrySet()) {
                ChunkPos piece3 = new ChunkPos(e.getValue());
                level.getChunkSource().addTicketWithRadius(ALARM, piece3, radius);
                McFriend.LOGGER.info("Своя прогрузка: бужу место Бори {} в {}, кусок {}", new Object[]{e.getKey(), level.dimension().identifier(), piece3});
            }
        }
    }

    static void hold(BoryaEntity borya) {
        ServerLevel level = (ServerLevel)borya.level();
        ChunkPos here = borya.chunkPosition();
        int radius = Settings.get().ownLoading();
        if (!here.equals(borya.ticketWhere) || radius != borya.ticketRadius) {
            ServerChunkCache piece2 = level.getChunkSource();
            piece2.addTicketWithRadius(TICKET, here, radius);
            if (borya.ticketWhere != null) {
                piece2.removeTicketWithRadius(TICKET, borya.ticketWhere, borya.ticketRadius);
            }

            borya.ticketWhere = here;
            borya.ticketRadius = radius;
            OwnLoading data = of(level);
            data.where.put(borya.getUUID(), here.toLong());
            data.setDirty();
        }
    }

    static void release2(BoryaEntity borya, RemovalReason whySo) {
        ServerLevel level = (ServerLevel)borya.level();
        if (borya.ticketWhere != null) {
            level.getChunkSource().removeTicketWithRadius(TICKET, borya.ticketWhere, borya.ticketRadius);
            borya.ticketWhere = null;
        }

        if (whySo != RemovalReason.UNLOADED_TO_CHUNK && whySo != RemovalReason.UNLOADED_WITH_PLAYER) {
            OwnLoading data = of(level);
            if (data.where.remove(borya.getUUID()) != null) {
                data.setDirty();
            }
        }
    }

    public CompoundTag save(CompoundTag nbt) {
        CompoundTag all = new CompoundTag();

        for (Entry<UUID, Long> e : this.where.entrySet()) {
            all.putLong(e.getKey().toString(), e.getValue());
        }

        nbt.put("borya", all);
        return nbt;
    }

    public static OwnLoading load(CompoundTag tag) {
        OwnLoading data = new OwnLoading();
        CompoundTag all = tag.getCompoundOrEmpty("borya");

        for (String key : all.keySet()) {
            try {
                data.where.put(UUID.fromString(key), all.getLongOr(key, 0L));
            } catch (IllegalArgumentException var7) {
            }
        }

        return data;
    }
}
