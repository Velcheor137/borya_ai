package net.donila.friend.tape;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Marks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** The lessons that go on now: who shows what to which Borya. In memory only, a lesson lasts a minute. */
public final class Teaching {
    private static final double NEAR = 24.0;
    private static final int USUAL = 8;
    private static final int MOST = 64;
    private static final Map<BoryaEntity, Lesson> NOW = new WeakHashMap<>();

    private Teaching() {
    }

    public static void begin(BoryaEntity who, UUID player) {
        NOW.put(who, new Lesson(player, who.level().getGameTime()));
    }

    public static void end(BoryaEntity who) {
        NOW.remove(who);
    }

    public static boolean goes(BoryaEntity who) {
        return NOW.containsKey(who);
    }

    public static void placed(ServerLevel world, BlockPos at, BlockState state) {
        NOW.forEach((who, lesson) -> {
            if (who.level() == world && at.closerToCenterThan(who.position(), NEAR)) {
                lesson.placed(at, state, world.getGameTime());
                who.eyes().lookHead(at.getCenter(), 20);
            }
        });
    }

    public static void broken(ServerLevel world, BlockPos at) {
        if (!NOW.isEmpty()) {
            NOW.forEach((who, lesson) -> {
                if (who.level() == world) {
                    lesson.broken(at);
                }
            });
        }
    }

    /** Asks as soon as the player has stopped and he has understood; gives up after a minute. */
    public static void tick(BoryaEntity who) {
        Lesson lesson = NOW.get(who);
        if (lesson == null || !(who.level() instanceof ServerLevel world) || !(world.getPlayerByUUID(lesson.whose) instanceof ServerPlayer you)) {
            return;
        }
        long now = world.getGameTime();
        boolean over = now >= lesson.until || now < lesson.last;
        if (!over && (lesson.size() < Lesson.TIMES || now - lesson.last < Lesson.QUIET)) {
            return;
        }
        Lesson.Pattern pattern = lesson.pattern();
        if (pattern == null) {
            if (over) {
                NOW.remove(who);
                BoryaChat.report(you, who, "Не понял я. Ещё разок покажи, хотя бы три раза подряд.", "Боря не понял, что повторять");
            }
            return;
        }
        if (asks(you, who, pattern, USUAL)) {
            NOW.remove(who);
        }
    }

    /** «Продолжай так ещё двадцать»: @return {@code false} when he has seen nothing to go on with */
    public static boolean goesOn(ServerPlayer you, BoryaEntity who, int times) {
        Lesson lesson = NOW.get(who);
        Lesson.Pattern pattern = lesson == null ? null : lesson.pattern();
        if (pattern == null) {
            return false;
        }
        NOW.remove(who);
        return asks(you, who, pattern, times <= 0 ? USUAL : Math.min(times, MOST));
    }

    private static boolean asks(ServerPlayer you, BoryaEntity who, Lesson.Pattern pattern, int times) {
        Map<BlockPos, BlockState> cells = pattern.more(times, who.level()::getBlockState);
        boolean asked = BoryaChat.offer(you, who, "Понял! Вот так дальше, ещё " + times + "?", () -> {
            Marks.hide(you);
            return TapeServer.plan(you, who, new Blueprint(you.getUUID(), who.level().dimension().identifier().toString(), "продолжает, как показали", cells));
        });
        if (asked) {
            Marks.frame(you, cells.keySet().stream().limit(MOST).map(p -> Area.Part.of(p, p)).toList(), 1200);
        }
        return asked;
    }
}
