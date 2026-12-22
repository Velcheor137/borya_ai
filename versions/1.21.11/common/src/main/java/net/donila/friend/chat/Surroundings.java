package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.diary.When;
import net.donila.friend.diary.Where;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.Placed;
import net.donila.friend.meter.Meters;
import net.donila.friend.okno.TaskLine;
import net.donila.friend.perception.Ears;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.task.Foe;
import net.donila.friend.task.Sights;
import net.donila.friend.wood.Request;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One look around, taken when the player speaks. The game counts, the model only reads the words. */
final class Surroundings {
    private static final double NEAR = 24.0;
    static final double FAR = 48.0;
    private static final double SHOWN_CONE = Math.cos(Math.toRadians(35.0));
    private static final int BLOCKS = 8;
    private static final int BLOCK_CHECKS = 64;
    private static final int KINDS = 10;

    private Surroundings() {
    }

    static String describe(BoryaEntity who, ServerPlayer player, boolean shown) {
        ServerLevel world = (ServerLevel)who.level();
        List<String> lines = new ArrayList<>();
        lines.add("Место: " + Where.word(world, who.blockPosition()) + ". Время: " + When.word(world, who.blockPosition()) + ".");
        lines.add("Самочувствие Бори: сытость " + tenth(who, Meters.SATIETY) + ", силы " + tenth(who, Meters.ENERGY)
            + ", здоровье " + Math.round(who.getHealth()) + " из " + Math.round(who.getMaxHealth()) + ".");
        lines.add("Чем занят: " + TaskLine.from(who).lines() + ".");
        String wood = wood(who);
        if (!wood.isEmpty()) {
            lines.add(wood);
        }
        lines.add("Рубить точно по счёту: " + (OpenSkills.tool() >= WoodOrder.EXACT_TIER ? "умеет" : "не умеет") + ". Дом: "
            + (who.home().home() == null ? "нет" : "есть") + ".");
        if (Foe.nearbyDangerous(who)) {
            lines.add("Рядом опасность!");
        }
        lines.add("Игрок: " + place(who, player.position()) + ".");
        if (shown) {
            lines.add(shown(who, player));
        }
        lines.add("Боря видит: " + beings(who, creatures(who, player, NEAR)) + ".");
        add(lines, "Рядом стоят: ", blocks(who, world));
        add(lines, "Недавно поставлены: ", placed(who, world));
        add(lines, "Боря слышит: ", sounds(who));
        return String.join("\n", lines);
    }

    private static void add(List<String> lines, String title, String what) {
        if (!what.isEmpty()) {
            lines.add(title + what + ".");
        }
    }

    private static String tenth(BoryaEntity who, String meter) {
        return Math.round(who.meters().value(meter)) + " из 10";
    }

    private static String wood(BoryaEntity who) {
        Request r = who.firewood();
        if (r == null || r.oneself) {
            return "";
        }
        String goal = r.help ? "помогает игроку" : "цель " + (r.exact > 0 ? r.exact + " ровно" : String.valueOf(r.howMany));
        return "Дрова: срублено " + r.chopped + ", " + goal + (r.go2() ? "" : ", рубка закончена, брёвна ещё не у игрока") + ".";
    }

    private static List<LivingEntity> creatures(BoryaEntity who, ServerPlayer player, double far) {
        return who.level().getEntitiesOfClass(
            LivingEntity.class,
            new AABB(who.blockPosition()).inflate(far),
            e -> e != who && e != player && e.isAlive() && !e.isInvisible() && !(e instanceof Player p && p.isSpectator())
                && e.distanceTo(who) <= far && Sights.sawYouDat(who, e)
        );
    }

    private static String shown(BoryaEntity who, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        List<LivingEntity> there = creatures(who, player, FAR);
        there.removeIf(e -> !inCone(eye, look, e.getBoundingBox().getCenter()));
        String seen = beings(who, there);
        BlockPos target = BlockPos.containing(BoryaChat.shownPoint(player));
        boolean wall = there.isEmpty() && who.getEyePosition().distanceTo(target.getCenter()) <= FAR && !Sights.sawInCell(who, target);
        return "Туда, куда показывает игрок, Боря " + (wall ? "заглянуть не может, мешает преграда." : "видит: " + seen + ".");
    }

    private static boolean inCone(Vec3 eye, Vec3 look, Vec3 point) {
        Vec3 to = point.subtract(eye);
        return to.lengthSqr() < 1.0 || look.dot(to.normalize()) >= SHOWN_CONE;
    }

    private static String beings(BoryaEntity who, List<LivingEntity> seen) {
        Groups groups = new Groups(who);
        for (LivingEntity e : seen) {
            groups.add(e instanceof Player ? "игрок " + e.getName().getString() : e.getType().getDescription().getString(), e.position());
        }
        return groups.isEmpty() ? "никого" : groups.words();
    }

    private static String blocks(BoryaEntity who, ServerLevel world) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos centre = who.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-BLOCKS, -4, -BLOCKS), centre.offset(BLOCKS, 5, BLOCKS))) {
            if (world.isLoaded(p) && notable(world.getBlockState(p))) {
                found.add(p.immutable());
            }
        }
        return visible(who, world, found);
    }

    private static boolean notable(BlockState s) {
        if (s.isAir()) {
            return false;
        }
        if (s.getBlock() instanceof BedBlock) {
            return s.getValue(BedBlock.PART) == BedPart.HEAD;
        }
        if (s.getBlock() instanceof ChestBlock) {
            return s.getValue(ChestBlock.TYPE) != ChestType.RIGHT;
        }
        return s.hasBlockEntity() || s.is(Blocks.CRAFTING_TABLE) || s.getLightEmission() >= 10 || s.getBlock() instanceof CropBlock
            || BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath().endsWith("_ore");
    }

    private static String placed(BoryaEntity who, ServerLevel world) {
        List<BlockPos> fresh = Placed.of(world).fresh(who.blockPosition(), 16, world.getGameTime() - Placed.REMEMBERS_FRESH);
        return visible(who, world, fresh.stream().distinct().filter(p -> world.isLoaded(p) && !world.getBlockState(p).isAir()).toList());
    }

    private static String visible(BoryaEntity who, ServerLevel world, List<BlockPos> cells) {
        Groups groups = new Groups(who);
        cells.stream().sorted(Comparator.comparingDouble(p -> p.distSqr(who.blockPosition()))).limit(BLOCK_CHECKS)
            .filter(p -> Sights.sawInCell(who, p))
            .forEach(p -> groups.add(world.getBlockState(p).getBlock().getName().getString(), p.getCenter()));
        return groups.words();
    }

    private static String sounds(BoryaEntity who) {
        Groups groups = new Groups(who);
        who.ears().exists(who.level().getGameTime(), sound -> {
            if (sound.who2() != who) {
                groups.add(sound(sound), sound.where());
            }
            return false;
        });
        return groups.words();
    }

    private static String sound(Ears.Sound sound) {
        if (sound.thisName(GameEvent.EXPLODE)) return "взрыв";
        if (sound.thisName(GameEvent.PRIME_FUSE)) return "шипит фитиль";
        if (sound.thisName(GameEvent.BLOCK_DESTROY)) return "что-то ломают";
        if (sound.thisName(GameEvent.BLOCK_PLACE)) return "что-то ставят";
        if (sound.thisName(GameEvent.CONTAINER_OPEN)) return "скрипнул сундук";
        if (sound.thisName(GameEvent.BLOCK_OPEN)) return "открылась дверь";
        if (sound.thisName(GameEvent.EAT)) return "кто-то жуёт";
        return "шум";
    }

    /** «впереди, недалеко»: no coordinates, the model would read them aloud. */
    static String place(BoryaEntity who, Vec3 point) {
        double far = who.position().distanceTo(point);
        return side(who, point) + ", " + (far < 5.0 ? "рядом" : far < 16.0 ? "недалеко" : "далеко");
    }

    private static String side(BoryaEntity who, Vec3 point) {
        double toward = Math.toDegrees(Math.atan2(-(point.x - who.getX()), point.z - who.getZ()));
        double turn = net.minecraft.util.Mth.wrapDegrees(toward - who.getYHeadRot());
        return Math.abs(turn) <= 45.0 ? "впереди" : Math.abs(turn) >= 135.0 ? "сзади" : turn > 0.0 ? "справа" : "слева";
    }

    private static final class Groups {
        private final BoryaEntity who;
        private final Map<String, List<Vec3>> all = new LinkedHashMap<>();

        private Groups(BoryaEntity who) {
            this.who = who;
        }

        private void add(String name, Vec3 where) {
            this.all.computeIfAbsent(name, n -> new ArrayList<>()).add(where);
        }

        private boolean isEmpty() {
            return this.all.isEmpty();
        }

        private String words() {
            List<String> words = new ArrayList<>();
            this.all.entrySet().stream()
                .sorted(Comparator.comparingDouble(one -> one.getValue().stream().mapToDouble(p -> p.distanceTo(this.who.position())).min().orElse(0.0)))
                .limit(KINDS)
                .forEach(one -> {
                    List<Vec3> where = one.getValue();
                    Vec3 nearest = where.stream().min(Comparator.comparingDouble(p -> p.distanceTo(this.who.position()))).orElseThrow();
                    boolean scattered = where.stream().map(p -> side(this.who, p)).distinct().count() > 1;
                    words.add(one.getKey() + " — " + where.size() + " (" + (scattered ? "с разных сторон" : place(this.who, nearest)) + ")");
                });
            return String.join("; ", words);
        }
    }
}
