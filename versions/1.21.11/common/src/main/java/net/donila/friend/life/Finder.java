package net.donila.friend.life;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.diary.Where;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;

/** Notices a village, a lake, a cave or a field of flowers where he himself is, and remembers the way. */
final class Finder implements Part {
    private static final int OFTEN = 200;
    private static final double APART = 100.0;
    private static final double OWN = 48.0;
    private static final int FLOWERS = 15;
    private static final int WAITS = 5;
    private final Deque<Places.Place> untold = new ArrayDeque<>();

    /** The kind of the place by the words about it, or an empty string. */
    static String kind(String word) {
        return word.contains("в деревне") ? "деревня" : word.contains("озер") ? "озеро" : word.contains("в пещере") ? "пещера" : "";
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || !Life.calm(who)) {
            return;
        }
        if (you != null && !this.untold.isEmpty()) {
            Places.Place place = this.untold.poll();
            BlockPos at = place.at();
            String way = ChatText.way(at.getX() - you.getX(), at.getY() - you.getY(), at.getZ() - you.getZ());
            BoryaChat.tells(you, who, "Пока игрока не было, Боря нашёл место: " + place.name() + ", " + way + ". Расскажи и предложи отвести.", "Я тут нашёл: " + place.name() + ". Это " + way + ". Отвести?", () -> true);
            return;
        }
        BlockPos at = who.blockPosition();
        HomeMemory.Home home = who.home().home();
        String kind = kind(Where.word(world, at));
        if (kind.isEmpty() && field(world, at)) {
            kind = "цветочное поле";
        }
        String dimension = world.dimension().identifier().toString();
        Places places = who.life().places;
        if (kind.isEmpty() || home != null && Math.hypot(home.x() - at.getX(), home.z() - at.getZ()) < OWN || places.near(kind, dimension, at, APART)) {
            return;
        }
        String name = kind;
        for (int n = 2; named(places.all(), name, dimension); n++) {
            name = kind + " " + n;
        }
        Places.Place place = new Places.Place(name, kind, dimension, at, Life.day(world), "");
        if (!places.remember(place)) {
            return;
        }
        who.life().day.add("нашли место: " + name, false);
        if (you != null) {
            BoryaChat.tells(you, who, "Боря заметил место: " + kind + ", вы прямо тут. Он его запомнил.", "Ого, " + kind + "! Запомню.", () -> true);
        } else if (this.untold.size() < WAITS) {
            this.untold.add(place);
        }
    }

    private static boolean named(List<Places.Place> all, String name, String world) {
        return all.stream().anyMatch(one -> one.world().equals(world) && one.name().equalsIgnoreCase(name));
    }

    private static boolean field(ServerLevel world, BlockPos at) {
        return BlockPos.betweenClosedStream(at.offset(-8, -2, -8), at.offset(8, 2, 8)).filter(p -> world.isLoaded(p) && world.getBlockState(p).is(BlockTags.FLOWERS)).limit(FLOWERS).count() >= FLOWERS;
    }
}
