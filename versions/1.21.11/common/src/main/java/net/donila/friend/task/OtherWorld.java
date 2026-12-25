package net.donila.friend.task;

import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.move.Terrain;
import net.donila.friend.platform.Platform;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.ModEntities;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.talk.Lines;
import net.donila.friend.talk.PlayerLanguage;
import net.donila.friend.talk.Remark;


import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

public final class OtherWorld {
    static final double CAUGHT_UP = 10.0;
    static final double STEPPED_TO = 5.0;
    static final int HOLD = 1;
    private boolean homeOnFoot;
    private BlockPos whereTo;
    private boolean youReturn;
    private final Set<Long> hold3 = new HashSet<>();
    private boolean dragonVictory;
    public static boolean YOU_OUTSIDE_FOR_WALL;

    private static final String FOLLOWS = "ходить за мной";
    private static final int STEP = 10;
    /** He comes out of the portal a little after the player. */
    private static final int COMES = 40;
    private static final int LOST = 200;
    private static final int GATHERS = 1200;
    private static final double NEAR = 24.0;
    /** The player he has agreed to go to the other worlds with. Holds while he follows. */
    private UUID with;
    private int apart;
    /** Where he has already been, for the words at the first time. */
    private final Set<String> seen = new HashSet<>();

    public boolean goes() {
        return this.with != null;
    }

    public void joins(ServerPlayer you) {
        this.with = you.getUUID();
        this.apart = 0;
    }

    /** @return {@code true} when he has gone to another world, and this entity is no more */
    public boolean trip(ServerLevel here, BoryaEntity who) {
        if (this.with == null) {
            return false;
        }
        boolean top = top(here);
        if (!top && (who.getY() < here.getMinY() || who.perished() && who.isInLava())) {
            return this.saved(here, who);
        }
        if (who.tickCount % STEP != 0) {
            return false;
        }
        if (top && !who.switched(FOLLOWS)) {
            this.with = null;
            return false;
        }
        ServerPlayer you = here.getServer().getPlayerList().getPlayer(this.with);
        boolean there = you != null && you.isAlive() && !you.isSpectator();
        boolean lies = who.perished() || who.inFaint();
        if (top ? lies || !there || you.level() == here : there && you.level() == here && (!lies || you.distanceTo(who) <= NEAR)) {
            this.apart = 0;
            return false;
        }
        this.apart += STEP;
        if (there && !lies) {
            // The things of the player who has died are gathered first.
            boolean gathers = who.tasks().current() instanceof SavesThings && this.apart < GATHERS;
            return this.apart >= COMES && !gathers && this.follows(who, you);
        }
        return this.apart >= LOST && (lies || here.players().isEmpty()) && this.saved(here, who);
    }

    private boolean follows(BoryaEntity who, ServerPlayer you) {
        ServerLevel to = you.level();
        BlockPos at = Teleport.behindYou(to, who, you);
        if (at == null) {
            return false;
        }
        this.leaves(who, "идёт за тобой в другой мир");
        if (!(who.teleport(new TeleportTransition(to, new Vec3(at.getX() + 0.5, Terrain.footHeight(to, at), at.getZ() + 0.5), Vec3.ZERO, who.getYRot(), who.getXRot(), TeleportTransition.DO_NOTHING))
            instanceof BoryaEntity came)) {
            return false;
        }
        McFriend.LOGGER.info("Боря: прошёл за тобой в {}, {}", to.dimension().identifier().getPath(), at.toShortString());
        came.called(you);
        came.otherWorld().arrived(came, you);
        return true;
    }

    private void arrived(BoryaEntity who, ServerPlayer you) {
        World where = World.which2(who.level());
        if (this.seen.add(where.name())) {
            switch (where) {
                case HELL -> BoryaChat.tells(you, who, "Боря впервые пришёл за игроком в Ад. Ему жарко и страшно, но друга он не бросил. Скажи об этом одной-двумя короткими фразами.",
                    "Ох, ну и жара… Страшно. Но я с тобой!", () -> true);
                case EDGE -> BoryaChat.tells(you, who, "Боря впервые пришёл за игроком в Край. Вокруг пустота, он боится упасть. Скажи об этом одной-двумя короткими фразами.",
                    "Тут ни неба, ни дна… Я подальше от края, ладно?", () -> true);
                default -> BoryaChat.tells(you, who, "Боря вернулся с игроком из первого похода в другой мир. Он рад траве и небу. Скажи об этом одной короткой фразой.",
                    "Вернулись! Травка, небо… Хорошо-то как.", () -> true);
            }
        }
    }

    /** He is in trouble, and nobody is near: he comes to himself at home with everything he had. */
    private boolean saved(ServerLevel here, BoryaEntity who) {
        ServerPlayer you = here.getServer().getPlayerList().getPlayer(this.with);
        McFriend.LOGGER.info("Боря: попал в беду в {}, {} — возвращаюсь домой", here.dimension().identifier().getPath(), who.blockPosition().toShortString());
        this.with = null;
        this.leaves(who, "попал в беду в другом мире");
        if (who.switched(FOLLOWS)) {
            who.flip(FOLLOWS, false);
        }
        who.backHome(here);
        if (you != null) {
            you.displayClientMessage(Component.literal(PlayerLanguage.tr(you, "Боря попал в беду и вернулся домой. Он ждёт тебя там.")), false);
        }
        return true;
    }

    private void leaves(BoryaEntity who, String why) {
        who.tasks().interrupted(who, why);
        who.stop();
        who.stopRiding();
        who.clearFire();
        who.resetFallDistance();
        if (who.isSleeping()) {
            who.stopSleeping();
        }
        this.homeOnFoot = false;
        this.youReturn = false;
        this.apart = 0;
        this.release2(who);
    }

    public boolean homeOnFoot() {
        return this.homeOnFoot;
    }

    public BlockPos whereTo() {
        return this.whereTo;
    }

    public static boolean top(Level world3) {
        return OtherWorld.World.which2(world3) == OtherWorld.World.TOP;
    }

    public static void underKey() {
        Platform.get().events().playerChangedWorld((you, fromWhere, whereTo) -> {
            for (ServerLevel world3 : you.level().getServer().getAllLevels()) {
                if (top(world3)) {
                    for (BoryaEntity borya : world3.getEntities(ModEntities.BORYA, b -> b.isAlive() && concerns(b, you))) {
                        borya.otherWorld().youCrossed(borya, OtherWorld.World.which2(fromWhere), OtherWorld.World.which2(whereTo));
                    }
                }
            }
        });
        Platform.get().events().entityUnload(
                (who2, edge) -> {
                    if (who2 instanceof EnderDragon
                        && who2.getRemovalReason() == RemovalReason.KILLED
                        && OtherWorld.World.which2(edge) == OtherWorld.World.EDGE
                        && !edge.players().isEmpty()) {
                        for (ServerLevel world3 : edge.getServer().getAllLevels()) {
                            if (top(world3)) {
                                for (BoryaEntity borya : world3.getEntities(ModEntities.BORYA, b -> b.isAlive())) {
                                    if (borya.met().met2(Lines.MINE_DRAGON) == 0) {
                                        borya.otherWorld().dragonVictory = true;
                                        McFriend.LOGGER.info("Боря: дракон в Крае убит, пока ты там — при встрече порадуюсь");
                                    }
                                }
                            }
                        }
                    }
                }
            );
    }

    /** Somebody else has gone through the portal, and he stays with those who are here. */
    private static boolean concerns(BoryaEntity who, ServerPlayer you) {
        return who.level().players().stream().allMatch(other -> other == you) || who.switched("ходить за мной") && who.calledBy(you);
    }

    public void youCrossed(BoryaEntity who, OtherWorld.World fromWhere, OtherWorld.World whereTo) {
        if (whereTo == OtherWorld.World.TOP) {
            if (this.homeOnFoot && fromWhere != OtherWorld.World.TOP) {
                this.youReturn = true;
                McFriend.LOGGER.info("Боря: ты вернулся из {}, я иду домой — догонишь, пойду с тобой", fromWhere == OtherWorld.World.HELL ? "ада" : "Края");
            }
        } else if (fromWhere == OtherWorld.World.TOP && !this.goes()) {
            boolean button = who.switched("ходить за мной");
            boolean inPlaceInMine = who.mine().locked();
            boolean sawOff = who.conduct() != BoryaEntity.SeeOff.NO && Cramped.underGround(who.level(), who.blockPosition());
            if (button) {
                who.flip("ходить за мной", false);
            }

            BlockPos home2 = this.home2(who);
            if (whereTo == OtherWorld.World.EDGE) {
                this.homeOnFoot = false;
                this.youReturn = false;
                boolean TRANSFER = Teleport.inWorld(who, home2, "ты ушёл в Край — сразу " + (who.home().home() != null ? "домой" : "к точке появления мира"));
                McFriend.LOGGER.info("Боря: ты в Крае — кнопка {}, {}", button ? "погасла" : "не была", TRANSFER ? "перенёсся" : "перенестись не вышло");
                this.holdAtOnceNow(who);
            } else {
                if (!button && !inPlaceInMine && !sawOff) {
                    McFriend.LOGGER.info("Боря: ты ушёл в ад — живу, как жил");
                } else {
                    this.homeOnFoot = true;
                    this.whereTo = home2;
                    this.youReturn = false;
                    who.conduct(BoryaEntity.SeeOff.NO);
                    who.stop();
                    McFriend.LOGGER
                        .info(
                            "Боря: ты ушёл в ад ({}) — иду {} пешком, {}",
                            new Object[]{
                                button ? "с кнопкой" : (inPlaceInMine ? "шахта вместе" : "проводы"),
                                who.home().home() != null ? "домой" : "к точке появления",
                                home2.toShortString()
                            }
                        );
                }

                this.holdAtOnceNow(who);
            }
        }
    }

    private void holdAtOnceNow(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world3) {
            this.hold(world3, who);
        }
    }

    private BlockPos home2(BoryaEntity who) {
        HomeMemory.Home home = who.home().home();
        return home != null ? BlockPos.containing(home.x(), home.lower(), home.z()) : who.level().getRespawnData().pos();
    }

    public void tick(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world3) {
            if (who.tickCount % 10 == 0 && this.homeOnFoot) {
                this.roadHome(world3, who);
            }

            if (who.tickCount % 20 == 0) {
                this.hold(world3, who);
                this.gladVictory(world3, who);
            }
        }
    }

    private void gladVictory(ServerLevel world3, BoryaEntity who) {
        if (this.dragonVictory) {
            if (who.met().met2(Lines.MINE_DRAGON) > 0) {
                this.dragonVictory = false;
            } else if (!who.isSleeping() && !who.inFaint()) {
                Player you = world3.getNearestPlayer(who, 10.0);
                if (you != null && !you.isSpectator() && you.isAlive() && who.hasLineOfSight(you)) {
                    if (Remark.say2(who, Lines.MINE_DRAGON, null)) {
                        who.met().met(Lines.MINE_DRAGON);
                        this.dragonVictory = false;
                        McFriend.LOGGER.info("Боря: ты вернулся из Края с победой — радуюсь");
                    }
                }
            }
        }
    }

    private void roadHome(ServerLevel world3, BoryaEntity who) {
        if (this.whereTo == null) {
            this.homeOnFoot = false;
        } else {
            double dx = this.whereTo.getX() + 0.5 - who.getX();
            double dz = this.whereTo.getZ() + 0.5 - who.getZ();
            if (Math.sqrt(dx * dx + dz * dz) <= 5.0) {
                this.homeOnFoot = false;
                this.youReturn = false;
                who.stop();
                McFriend.LOGGER.info("Боря: дошёл {} пешком", who.home().home() != null ? "домой" : "до точки появления");
            } else if (this.youReturn) {
                Player you = world3.getNearestPlayer(who, 10.0);
                if (you != null && !you.isSpectator() && you.isAlive() && who.hasLineOfSight(you)) {
                    this.homeOnFoot = false;
                    this.youReturn = false;
                    who.stop();
                    who.called(you);
                    who.flip("ходить за мной", true);
                    boolean willSay = Remark.say2(who, Lines.MINE_RETURN, null);
                    McFriend.LOGGER.info("Боря: ты догнал меня по дороге домой — снова «иди за мной»{}", willSay ? ", рад" : "");
                }
            }
        }
    }

    private void hold(ServerLevel world3, BoryaEntity who) {
        boolean must = this.homeOnFoot;

        for (ServerPlayer player : world3.getServer().getPlayerList().getPlayers()) {
            if (!top(player.level())) {
                must = true;
            }
        }

        if (YOU_OUTSIDE_FOR_WALL) {
            must = true;
        }

        Set<Long> piece2 = new HashSet<>();
        if (must && top(world3)) {
            ChunkPos ts = who.chunkPosition();

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    piece2.add(ChunkPos.asLong(ts.x + dx, ts.z + dz));
                }
            }
        }

        for (long toward : piece2) {
            if (!this.hold3.contains(toward) && !world3.getForceLoadedChunks().contains(toward)) {
                world3.setChunkForced(ChunkPos.getX(toward), ChunkPos.getZ(toward), true);
                this.hold3.add(toward);
            }
        }

        for (long toward : Set.copyOf(this.hold3)) {
            if (!piece2.contains(toward)) {
                world3.setChunkForced(ChunkPos.getX(toward), ChunkPos.getZ(toward), false);
                this.hold3.remove(toward);
            }
        }
    }

    public void release2(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world3) {
            for (long toward : this.hold3) {
                world3.setChunkForced(ChunkPos.getX(toward), ChunkPos.getZ(toward), false);
            }

            this.hold3.clear();
        }
    }

    public int hold2() {
        return this.hold3.size();
    }

    public void save(CompoundTag tag) {
        CompoundTag my2 = new CompoundTag();
        if (this.with != null) {
            my2.putString("с кем", this.with.toString());
        }
        my2.putString("был", String.join(",", this.seen));
        my2.putBoolean("домойПешком", this.homeOnFoot);
        my2.putBoolean("тыВернулся", this.youReturn);
        my2.putBoolean("драконПобеждён", this.dragonVictory);
        if (this.whereTo != null) {
            my2.putLong("куда", this.whereTo.asLong());
        }

        my2.putLongArray("держу", this.hold3.stream().mapToLong(Long::longValue).toArray());
        tag.put("mcfriend_другой_мир", my2);
    }

    public void load(CompoundTag tag) {
        if (tag.contains("mcfriend_другой_мир")) {
            CompoundTag my2 = tag.getCompoundOrEmpty("mcfriend_другой_мир");
            this.homeOnFoot = my2.getBooleanOr("домойПешком", false);
            this.youReturn = my2.getBooleanOr("тыВернулся", false);
            this.dragonVictory = my2.getBooleanOr("драконПобеждён", false);
            String with = my2.getStringOr("с кем", "");
            this.with = with.isEmpty() ? null : UUID.fromString(with);
            this.seen.clear();
            this.seen.addAll(List.of(my2.getStringOr("был", "").split(",")));
            this.whereTo = my2.contains("куда") ? BlockPos.of(my2.getLongOr("куда", 0L)) : null;
            this.hold3.clear();

            for (long toward : my2.getLongArray("держу").orElse(new long[0])) {
                this.hold3.add(toward);
            }
        }
    }

    public enum World {
        TOP,
        HELL,
        EDGE;

        public static OtherWorld.World which2(Level world3) {
            return world3.dimensionTypeRegistration().is(BuiltinDimensionTypes.NETHER)
                ? HELL
                : (world3.dimensionTypeRegistration().is(BuiltinDimensionTypes.END) ? EDGE : TOP);
        }
    }
}
