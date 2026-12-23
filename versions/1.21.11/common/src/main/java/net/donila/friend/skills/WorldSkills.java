package net.donila.friend.skills;

import net.donila.friend.platform.Mc;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.donila.friend.platform.Platform;

import java.util.ArrayList;
import java.util.List;




import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

public final class WorldSkills extends SavedData {
    private static final String NAME = "mcfriend_skills";
    private static final boolean WALL = System.getProperty("fabric-api.gametest") != null;
    private static final List<String> TOOL_ON_PREP_WALL = List.of("borya.и1", "borya.и2", "borya.и3", "borya.и4", "borya.и5");
    private static final SavedDataType<WorldSkills> FACTORY = Mc.saved("mcfriend_skills", WorldSkills::newName, WorldSkills::load, WorldSkills::save);
    private static volatile WorldSkills now2 = new WorldSkills();
    volatile List<String> opens2 = List.of();
    volatile int pointsFear;
    volatile int levelNFear;
    volatile int experienceFear;
    volatile List<Integer> wallShow;
    volatile List<String> nodeShow;
    volatile Integer tierFearShow;
    volatile boolean lockFearBroke;
    volatile long livedThrough = -1L;
    volatile long clockWas = -1L;
    volatile int pointsBoryaTake;
    volatile int pointsBoryaShow;
    volatile Integer tierBoryaShow;
    volatile int pointsMine;
    volatile int levelNMine;
    volatile int experienceMine;
    volatile List<Integer> wallMineShow;
    volatile List<String> nodeMineShow;
    volatile Integer tierMineShow;
    volatile boolean pickaxeMineShow;
    volatile long inPlaceInMine;
    volatile List<String> oreLearns = List.of();
    volatile boolean firstCoal;
    volatile boolean firstIron;
    volatile boolean firstLapis;
    volatile List<String> firstOre = List.of();
    volatile boolean firstDigWait;
    volatile long windowMineOpensMs;
    volatile boolean returnWiggle;
    volatile long firstDigWaitSms;
    volatile int earnedGarden;
    volatile int earnedHerd;
    volatile Integer tierGardenShow;
    volatile Integer tierHerdShow;
    volatile long pointsGardenAfter;
    volatile long pointsHerdAfter;
    volatile boolean reactionGardenOpens;
    volatile boolean reactionHerdOpens;
    volatile int reactionGardenTier;
    volatile int reactionHerdTier;
    volatile int earnedFriend;
    volatile Integer tierFriendShow;
    volatile long friendDay = -1L;
    volatile List<String> friendToday = List.of();

    private WorldSkills() {
    }

    private static WorldSkills newName() {
        WorldSkills p = new WorldSkills();
        if (WALL) {
            p.opens2 = TOOL_ON_PREP_WALL;
        }

        return p;
    }

    public static WorldSkills get() {
        return now2;
    }

    public static void register() {
        Platform.get().events().worldLoad((server, world3) -> {
            if (world3.dimension() == Level.OVERWORLD) {
                masterN = server;
                opens(world3);
            }
        });
        Platform.get().events().serverStopped(server -> {
            now2 = new WorldSkills();
            masterN = null;
        });
        Platform.get().events().serverTickEnd(server -> BoryaProgress.tick(server.overworld()));
    }

    private static void opens(ServerLevel world3) {
        now2 = (WorldSkills)world3.getDataStorage().computeIfAbsent(FACTORY);
    }

    void changed() {
        this.setDirty();
        if (remoteClient() && this == now2) {
            SkillSync.clientChanged();
        }
    }

    static WorldSkills load(CompoundTag TAG) {
        WorldSkills p = new WorldSkills();
        p.opens2 = lines2(TAG, "открытые");
        p.pointsFear = TAG.getIntOr("очкиБоя", 0);
        p.levelNFear = TAG.getIntOr("уровеньБоя", 0);
        p.experienceFear = TAG.getIntOr("опытБоя", 0);
        p.wallShow = TAG.contains("стенкиПоказаны") ? numbers(TAG, "стенкиПоказаны") : null;
        p.nodeShow = TAG.contains("узлыПоказаны") ? lines2(TAG, "узлыПоказаны") : null;
        p.tierFearShow = TAG.contains("ступеньБояПоказана") ? TAG.getIntOr("ступеньБояПоказана", 0) : null;
        p.lockFearBroke = TAG.getBooleanOr("замокБояСломан", false);
        p.livedThrough = TAG.contains("прожито") ? TAG.getLongOr("прожито", 0L) : -1L;
        p.clockWas = TAG.contains("часыБыли") ? TAG.getLongOr("часыБыли", 0L) : -1L;
        p.pointsBoryaTake = TAG.getIntOr("очкиБориВзято", 0);
        p.pointsBoryaShow = TAG.getIntOr("очкиБориПоказано", 0);
        p.tierBoryaShow = TAG.contains("ступеньБориПоказана") ? TAG.getIntOr("ступеньБориПоказана", 0) : null;
        p.pointsMine = TAG.getIntOr("очкиШахты", 0);
        p.levelNMine = TAG.getIntOr("уровеньШахты", 0);
        p.experienceMine = TAG.getIntOr("опытШахты", 0);
        p.wallMineShow = TAG.contains("стенкиШахтыПоказаны") ? numbers(TAG, "стенкиШахтыПоказаны") : null;
        p.nodeMineShow = TAG.contains("узлыШахтыПоказаны") ? lines2(TAG, "узлыШахтыПоказаны") : null;
        p.tierMineShow = TAG.contains("ступеньШахтыПоказана") ? TAG.getIntOr("ступеньШахтыПоказана", 0) : null;
        p.pickaxeMineShow = TAG.getBooleanOr("киркаШахтыПоказана", false);
        p.inPlaceInMine = TAG.getLongOr("вместеВШахте", 0L);
        p.oreLearns = TAG.contains("рудыУчёбы") ? lines2(TAG, "рудыУчёбы") : List.of();
        p.firstCoal = TAG.getBooleanOr("первыйУголь", false);
        p.firstIron = TAG.getBooleanOr("первоеЖелезо", false);
        p.firstLapis = TAG.getBooleanOr("первыйЛазурит", false);
        p.firstOre = TAG.contains("первыеРуды") ? lines2(TAG, "первыеРуды") : List.of();
        p.firstDigWait = TAG.getBooleanOr("первоеКопаниеЖдёт", false);
        p.earnedGarden = TAG.getIntOr("заработаноСада", 0);
        p.earnedHerd = TAG.getIntOr("заработаноСтада", 0);
        p.tierGardenShow = TAG.contains("ступеньСадаПоказана") ? TAG.getIntOr("ступеньСадаПоказана", 0) : null;
        p.tierHerdShow = TAG.contains("ступеньСтадаПоказана") ? TAG.getIntOr("ступеньСтадаПоказана", 0) : null;
        p.pointsGardenAfter = TAG.getLongOr("очкоСадаПосле", 0L);
        p.pointsHerdAfter = TAG.getLongOr("очкоСтадаПосле", 0L);
        p.reactionGardenOpens = TAG.getBooleanOr("реакцияСадаОткрыт", false);
        p.reactionHerdOpens = TAG.getBooleanOr("реакцияСтадаОткрыт", false);
        p.reactionGardenTier = TAG.getIntOr("реакцияСадаСтупень", 0);
        p.reactionHerdTier = TAG.getIntOr("реакцияСтадаСтупень", 0);
        p.earnedFriend = TAG.getIntOr("заработаноДружбы", 0);
        p.tierFriendShow = TAG.contains("ступеньДружбыПоказана") ? TAG.getIntOr("ступеньДружбыПоказана", 0) : null;
        p.friendDay = TAG.getLongOr("деньДружбы", -1L);
        p.friendToday = lines2(TAG, "дружбаСегодня");
        return p;
    }

    public CompoundTag save(CompoundTag nbt) {
        ListTag opens2 = new ListTag();
        this.opens2.forEach(s -> opens2.add(StringTag.valueOf(s)));
        nbt.put("открытые", opens2);
        nbt.putInt("очкиБоя", this.pointsFear);
        nbt.putInt("уровеньБоя", this.levelNFear);
        nbt.putInt("опытБоя", this.experienceFear);
        if (this.wallShow != null) {
            ListTag wall2 = new ListTag();
            this.wallShow.forEach(i -> wall2.add(IntTag.valueOf(i)));
            nbt.put("стенкиПоказаны", wall2);
        }

        if (this.nodeShow != null) {
            ListTag node = new ListTag();
            this.nodeShow.forEach(s -> node.add(StringTag.valueOf(s)));
            nbt.put("узлыПоказаны", node);
        }

        if (this.tierFearShow != null) {
            nbt.putInt("ступеньБояПоказана", this.tierFearShow);
        }

        nbt.putBoolean("замокБояСломан", this.lockFearBroke);
        nbt.putLong("прожито", this.livedThrough);
        nbt.putLong("часыБыли", this.clockWas);
        nbt.putInt("очкиБориВзято", this.pointsBoryaTake);
        nbt.putInt("очкиБориПоказано", this.pointsBoryaShow);
        if (this.tierBoryaShow != null) {
            nbt.putInt("ступеньБориПоказана", this.tierBoryaShow);
        }

        nbt.putInt("очкиШахты", this.pointsMine);
        nbt.putInt("уровеньШахты", this.levelNMine);
        nbt.putInt("опытШахты", this.experienceMine);
        if (this.wallMineShow != null) {
            ListTag wall2 = new ListTag();
            this.wallMineShow.forEach(i -> wall2.add(IntTag.valueOf(i)));
            nbt.put("стенкиШахтыПоказаны", wall2);
        }

        if (this.nodeMineShow != null) {
            ListTag node = new ListTag();
            this.nodeMineShow.forEach(s -> node.add(StringTag.valueOf(s)));
            nbt.put("узлыШахтыПоказаны", node);
        }

        if (this.tierMineShow != null) {
            nbt.putInt("ступеньШахтыПоказана", this.tierMineShow);
        }

        nbt.putBoolean("киркаШахтыПоказана", this.pickaxeMineShow);
        nbt.putLong("вместеВШахте", this.inPlaceInMine);
        ListTag ore = new ListTag();
        this.oreLearns.forEach(s -> ore.add(StringTag.valueOf(s)));
        nbt.put("рудыУчёбы", ore);
        nbt.putBoolean("первыйУголь", this.firstCoal);
        nbt.putBoolean("первоеЖелезо", this.firstIron);
        nbt.putBoolean("первыйЛазурит", this.firstLapis);
        ListTag FIRST = new ListTag();
        this.firstOre.forEach(s -> FIRST.add(StringTag.valueOf(s)));
        nbt.put("первыеРуды", FIRST);
        nbt.putBoolean("первоеКопаниеЖдёт", this.firstDigWait);
        nbt.putInt("заработаноСада", this.earnedGarden);
        nbt.putInt("заработаноСтада", this.earnedHerd);
        if (this.tierGardenShow != null) {
            nbt.putInt("ступеньСадаПоказана", this.tierGardenShow);
        }
        if (this.tierHerdShow != null) {
            nbt.putInt("ступеньСтадаПоказана", this.tierHerdShow);
        }
        nbt.putLong("очкоСадаПосле", this.pointsGardenAfter);
        nbt.putLong("очкоСтадаПосле", this.pointsHerdAfter);
        nbt.putBoolean("реакцияСадаОткрыт", this.reactionGardenOpens);
        nbt.putBoolean("реакцияСтадаОткрыт", this.reactionHerdOpens);
        nbt.putInt("реакцияСадаСтупень", this.reactionGardenTier);
        nbt.putInt("реакцияСтадаСтупень", this.reactionHerdTier);
        nbt.putInt("заработаноДружбы", this.earnedFriend);
        if (this.tierFriendShow != null) {
            nbt.putInt("ступеньДружбыПоказана", this.tierFriendShow);
        }
        nbt.putLong("деньДружбы", this.friendDay);
        ListTag today = new ListTag();
        this.friendToday.forEach(s -> today.add(StringTag.valueOf(s)));
        nbt.put("дружбаСегодня", today);
        return nbt;
    }

    private static List<String> lines2(CompoundTag TAG, String key) {
        List<String> with = new ArrayList<>();
        ListTag list2 = TAG.getListOrEmpty(key);

        for (int i = 0; i < list2.size(); i++) {
            with.add(list2.getStringOr(i, ""));
        }

        return List.copyOf(with);
    }

    private static List<Integer> numbers(CompoundTag TAG, String key) {
        List<Integer> with = new ArrayList<>();
        ListTag list2 = TAG.getListOrEmpty(key);

        for (int i = 0; i < list2.size(); i++) {
            with.add(list2.getIntOr(i, 0));
        }

        return List.copyOf(with);
    }

    /** Сервер, на котором идёт игра в этой JVM; на клиенте выделенного сервера он всегда null. */
    private static volatile net.minecraft.server.MinecraftServer masterN;

    /** True, если эта JVM — только клиент: настоящие очки хранит удалённый сервер. */
    static boolean remoteClient() {
        return masterN == null;
    }

    static void substitute(WorldSkills n2) {
        now2 = n2;
    }

    static void resetClient() {
        now2 = new WorldSkills();
    }
}
