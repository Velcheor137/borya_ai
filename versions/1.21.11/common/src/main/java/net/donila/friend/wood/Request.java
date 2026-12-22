package net.donila.friend.wood;

import net.donila.friend.platform.Mc;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.world.phys.Vec3;

public final class Request {
    public UUID whose;
    public BlockPos fromWhere;
    public int howMany;
    public int chopped;
    public Request.Step step2 = Request.Step.AXE;
    public BlockPos tree;
    public final LongArrayList logTree = new LongArrayList();
    public boolean treeGiant;
    public boolean treeYour;
    public boolean mayYour;
    public boolean hand;
    public boolean askedAxe;
    public long waitTo = -1L;
    public boolean behindMe;
    public boolean far;
    public String throwName = "";
    public final LongOpenHashSet cannot = new LongOpenHashSet();
    public final List<BlockPos> pillar2 = new ArrayList<>();
    public final List<BlockPos> bridge = new ArrayList<>();
    public final List<BlockPos> pit = new ArrayList<>();
    public BlockPos chest;
    public int inChest;
    public boolean alreadySay;
    public int choice;
    public String question = "";
    public String answer = "";
    public boolean help;
    public boolean takeNearby;
    public boolean farWillSay;
    public boolean leave2;
    public boolean byRun;
    public boolean otherWillSay;
    public boolean sleep;
    public long waitDescentTo = -1L;
    public boolean waitDescent;
    public long notEarly = -1L;
    public boolean pillarTowardYou;
    public boolean pastYouDat;
    public boolean oneself;
    public int cube;
    public static final int ASKED = 1;
    public static final int SELF = 2;
    public boolean makesAxe;
    public int youDat = -1;
    public int oneselfMust;
    public int own;
    public int ownStick;
    public boolean shiftN;
    public int changesWas = -1;
    public Vec3 goFromWhere;
    /** Ordered in the chat: hand over exactly this many logs, zero when the number does not matter. */
    public int exact;
    /** Ordered in the chat: only this wood such as {@code oak}, empty when any will do. */
    public String species = "";
    /** Ordered with a place: only the trees standing within {@code areaRadius} of it, {@code null} when any will do. */
    public BlockPos area;
    public int areaRadius;
    /** Ordered as «this tree»: one trunk and no more. */
    public boolean single;
    /** Gather the saplings of the area before the logs are handed over. */
    public boolean saplings;
    public boolean areaSaid;
    public static final String AXE = "топор";
    public static final String YOUR = "твоё";
    public static final String CHEST = "сундук";
    public static final String HAND2 = "руками";
    public static final String MAY = "можно";
    public static final String CANNOT = "нельзя";
    public static final String GIVING = "отдай";
    public static final String LET = "пусть";

    public Request(UUID whose, BlockPos fromWhere) {
        this.whose = whose;
        this.fromWhere = fromWhere.immutable();
    }

    public boolean inArea(BlockPos lower) {
        return this.area == null || Math.hypot(lower.getX() - this.area.getX(), lower.getZ() - this.area.getZ()) <= this.areaRadius;
    }

    public boolean go2() {
        return this.step2 != Request.Step.REPORT && this.step2 != Request.Step.AT_MET && this.step2 != Request.Step.PLACE;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        Mc.putUUID(t, "who", this.whose);
        t.putLong("from", this.fromWhere.asLong());
        t.putInt("want", this.howMany);
        t.putInt("have", this.chopped);
        t.putString("step", this.step2.savedName);
        if (this.tree != null) {
            t.putLong("tree", this.tree.asLong());
        }

        t.putBoolean("yours", this.mayYour);
        t.putBoolean("hands", this.hand);
        t.putBoolean("asked", this.askedAxe);
        t.putLong("until", this.waitTo);
        t.putBoolean("follow", this.behindMe);
        t.putBoolean("far", this.far);
        t.putString("quit", this.throwName);
        t.put("no", new LongArrayTag(this.cannot.toLongArray()));
        t.put("pillar", new LongArrayTag(this.pillar2.stream().mapToLong(BlockPos::asLong).toArray()));
        t.put("bridge", new LongArrayTag(this.bridge.stream().mapToLong(BlockPos::asLong).toArray()));
        t.put("holes", new LongArrayTag(this.pit.stream().mapToLong(BlockPos::asLong).toArray()));
        if (this.chest != null) {
            t.putLong("chest", this.chest.asLong());
            t.putInt("inChest", this.inChest);
        }

        t.putBoolean("already", this.alreadySay);
        t.putInt("chosen", this.choice);
        t.putString("question", this.question);
        t.putString("answer", this.answer);
        t.putBoolean("slept", this.sleep);
        t.putBoolean("help", this.help);
        t.put("treeLogs", new LongArrayTag(this.logTree.toLongArray()));
        t.putBoolean("treeGiant", this.treeGiant);
        t.putBoolean("treeYours", this.treeYour);
        t.putBoolean("helpStarted", this.takeNearby);
        t.putBoolean("helpFarSaid", this.farWillSay);
        t.putBoolean("helpYouLeft", this.leave2);
        t.putBoolean("helpYouRan", this.byRun);
        t.putLong("waitDown", this.waitDescentTo);
        t.putBoolean("waitedDown", this.waitDescent);
        t.putLong("notBefore", this.notEarly);
        t.putBoolean("pillarToYou", this.pillarTowardYou);
        t.putBoolean("pastYou", this.pastYouDat);
        t.putBoolean("self", this.oneself);
        t.putInt("die", this.cube);
        t.putBoolean("makeAxe", this.makesAxe);
        t.putInt("yourShare", this.youDat);
        t.putInt("selfNeed", this.oneselfMust);
        t.putInt("ownLogs", this.own);
        t.putInt("ownSticks", this.ownStick);
        t.putInt("exact", this.exact);
        t.putString("species", this.species);
        if (this.area != null) {
            t.putLong("area", this.area.asLong());
            t.putInt("areaRadius", this.areaRadius);
            t.putBoolean("single", this.single);
            t.putBoolean("saplings", this.saplings);
            t.putBoolean("areaSaid", this.areaSaid);
        }

        return t;
    }

    public static Request load(CompoundTag t) {
        Request r2 = new Request(Mc.getUUID(t, "who"), BlockPos.of(t.getLongOr("from", 0L)));
        r2.howMany = t.getIntOr("want", 0);
        r2.chopped = t.getIntOr("have", 0);

        try {
            r2.step2 = Request.Step.fromSavedName(t.getStringOr("step", ""));
        } catch (IllegalArgumentException trouble) {
            r2.step2 = Request.Step.SEARCH;
        }

        r2.tree = t.contains("tree") ? BlockPos.of(t.getLongOr("tree", 0L)) : null;
        r2.mayYour = t.getBooleanOr("yours", false);
        r2.hand = t.getBooleanOr("hands", false);
        r2.askedAxe = t.getBooleanOr("asked", false);
        r2.waitTo = t.getLongOr("until", 0L);
        r2.behindMe = t.getBooleanOr("follow", false);
        r2.far = t.getBooleanOr("far", false);
        r2.throwName = t.getStringOr("quit", "");

        for (long toward : t.getLongArray("no").orElse(new long[0])) {
            r2.cannot.add(toward);
        }

        for (long toward : t.getLongArray("bridge").orElse(new long[0])) {
            r2.bridge.add(BlockPos.of(toward));
        }

        for (long toward : t.getLongArray("pillar").orElse(new long[0])) {
            r2.pillar2.add(BlockPos.of(toward));
        }

        for (long toward : t.getLongArray("holes").orElse(new long[0])) {
            r2.pit.add(BlockPos.of(toward));
        }

        if (t.contains("chest")) {
            r2.chest = BlockPos.of(t.getLongOr("chest", 0L));
            r2.inChest = t.getIntOr("inChest", 0);
        }

        r2.alreadySay = t.getBooleanOr("already", false);
        r2.choice = t.getIntOr("chosen", 0);
        r2.question = t.getStringOr("question", "");
        r2.answer = t.getStringOr("answer", "");
        r2.sleep = t.getBooleanOr("slept", false);
        r2.help = t.getBooleanOr("help", false);

        for (long toward : t.getLongArray("treeLogs").orElse(new long[0])) {
            r2.logTree.add(toward);
        }

        r2.treeGiant = t.getBooleanOr("treeGiant", false);
        r2.treeYour = t.getBooleanOr("treeYours", false);
        r2.takeNearby = t.getBooleanOr("helpStarted", false);
        r2.farWillSay = t.getBooleanOr("helpFarSaid", false);
        r2.leave2 = t.getBooleanOr("helpYouLeft", false);
        r2.byRun = t.getBooleanOr("helpYouRan", false);
        r2.waitDescentTo = t.contains("waitDown") ? t.getLongOr("waitDown", 0L) : -1L;
        r2.waitDescent = t.getBooleanOr("waitedDown", false);
        r2.notEarly = t.contains("notBefore") ? t.getLongOr("notBefore", 0L) : -1L;
        r2.pillarTowardYou = t.getBooleanOr("pillarToYou", false);
        r2.pastYouDat = t.getBooleanOr("pastYou", false);
        r2.oneself = t.getBooleanOr("self", false);
        r2.cube = t.getIntOr("die", 0);
        r2.makesAxe = t.getBooleanOr("makeAxe", false);
        r2.youDat = t.contains("yourShare") ? t.getIntOr("yourShare", 0) : -1;
        r2.oneselfMust = t.getIntOr("selfNeed", 0);
        r2.own = t.getIntOr("ownLogs", 0);
        r2.ownStick = t.getIntOr("ownSticks", 0);
        r2.exact = t.getIntOr("exact", 0);
        r2.species = t.getStringOr("species", "");
        if (t.contains("area")) {
            r2.area = BlockPos.of(t.getLongOr("area", 0L));
            r2.areaRadius = t.getIntOr("areaRadius", 0);
            r2.single = t.getBooleanOr("single", false);
            r2.saplings = t.getBooleanOr("saplings", false);
            r2.areaSaid = t.getBooleanOr("areaSaid", false);
        }

        return r2;
    }

    public enum Step {
        AXE("ТОПОР"),
        SEARCH("ИСКАТЬ"),
        ASKED_QUESTION("СПРОСИТЬ"),
        GO("ИДТИ"),
        CHOPPED_WOOD("РУБИТЬ"),
        DESCENT("СПУСК"),
        FROM_GIVE("ОТДАТЬ"),
        CHEST("СУНДУК"),
        HID("ПРЯТАТЬСЯ"),
        REPORT("ДОЛОЖИТЬ"),
        AT_MET("ПРИ_ВСТРЕЧЕ"),
        PLACE("МЕСТО"),
        WAIT("ЖДАТЬ"),
        CRAFT("КРАФТ");

        public final String savedName;

        Step(String savedName) {
            this.savedName = savedName;
        }

        public static Step fromSavedName(String name) {
            for (Step value : values()) {
                if (value.savedName.equals(name)) {
                    return value;
                }
            }
            return valueOf(name);
        }
    }
}
