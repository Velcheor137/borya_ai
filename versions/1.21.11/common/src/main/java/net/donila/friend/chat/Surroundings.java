package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.donila.friend.diary.When;
import net.donila.friend.diary.Where;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Moment;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.Placed;
import net.donila.friend.life.Quest;
import net.donila.friend.meter.Meters;
import net.donila.friend.okno.TaskLine;
import net.donila.friend.perception.Ears;
import net.donila.friend.skills.BoryaProgress;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.task.Fight;
import net.donila.friend.task.Foe;
import net.donila.friend.task.OtherWorld;
import net.donila.friend.task.Sights;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.task.ClearsArea;
import net.donila.friend.task.OwnMine;
import net.donila.friend.task.Task;
import net.donila.friend.task.Wood;
import net.donila.friend.wood.Request;
import net.donila.friend.wood.Trees;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
    private static final int CHECKS_AT_ONCE = 8;
    private static final double LYING = 16.0;
    private static final int TREES = 24;

    private Surroundings() {
    }

    static LookAround begin(BoryaEntity who, ServerPlayer player, boolean shown) {
        ServerLevel world = (ServerLevel)who.level();
        LookAround look = new LookAround();
        look.part("самочувствие", () -> self(who, player, world));
        look.part("цель", () -> Quest.facts(who, player));
        look.part("вещи при себе", () -> titled("При себе у Бори: ", things(who)));
        look.part("вещи игрока", () -> wears(player));
        look.part("блок перед игроком", () -> looksAt(player, world));
        if (shown) {
            look.part("показанное", () -> shown(who, player));
        }
        look.part("существа", () -> "Боря видит: " + beings(who, creatures(who, player, NEAR)) + ".");
        look.part("вещи на земле", () -> titled("На земле лежат: ", lying(who)));
        look.part("деревья", trees(who, world));
        look.part("блоки", new Visible(who, "Рядом стоят: ", () -> blocks(who, world)));
        look.part("поставленное", new Visible(who, "Недавно поставлены: ", () -> placed(who, world)));
        look.part("звуки", () -> titled("Боря слышит: ", sounds(who)));
        return look;
    }

    /** What the player has in the hand and on: for a joke and for advice. */
    private static String wears(ServerPlayer player) {
        String on = Stream.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET).map(player::getItemBySlot).filter(one -> !one.isEmpty())
            .map(one -> one.getHoverName().getString()).collect(Collectors.joining(", "));
        ItemStack hand = player.getMainHandItem();
        return "У игрока в руке: " + (hand.isEmpty() ? "ничего" : hand.getHoverName().getString()) + ", надето: " + (on.isEmpty() ? "ничего" : on) + ", здоровье "
            + Math.round(player.getHealth()) + " из " + Math.round(player.getMaxHealth()) + ".";
    }

    /** What stands in his way, or an empty string. */
    static String hitch(BoryaEntity who, ServerPlayer player) {
        return who.hitch().words(who.level().getGameTime(), player.getBlockY() - who.getBlockY(), who.bricks());
    }

    private static String home(BoryaEntity who, ServerLevel world) {
        HomeMemory.Home home = OtherWorld.top(world) ? who.home().home() : who.home().primaryHome();
        if (home == null) {
            return "нет";
        }
        if (!OtherWorld.top(world)) {
            return "есть, но не в этом мире, дела там ждут возвращения";
        }
        return ChatText.way(home.x() - who.getX(), HomeMemory.floor(world, home, who.getBbHeight()).getY() - who.getY(), home.z() - who.getZ()) + " от Бори";
    }

    static String self(BoryaEntity who, ServerPlayer player, ServerLevel world) {
        List<String> lines = new ArrayList<>();
        lines.add("Место: " + Where.word(world, who.blockPosition()) + ". Время: " + When.word(world, who.blockPosition()) + ".");
        lines.add("Самочувствие Бори: сытость " + tenth(who, Meters.SATIETY) + ", силы " + tenth(who, Meters.ENERGY)
            + ", здоровье " + Math.round(who.getHealth()) + " из " + Math.round(who.getMaxHealth()) + ".");
        Task task = who.tasks().current();
        String why = task == null ? "" : task.why(who);
        lines.add("Чем занят: " + TaskLine.from(who).lines() + (why.isEmpty() ? "" : " — " + why) + "."
            + (task != null && task.ownWork(who) ? " Он сам так решил, игрок не просил." : "")
            + (who.resting() ? " Игрок просил его не браться за свои дела." : ""));
        String hitch = hitch(who, player);
        if (!hitch.isEmpty()) {
            lines.add("Мешает: " + hitch + ".");
        }
        lines.add("Блоков для моста и столба: " + who.bricks() + "." + (who.hasBagOverflow() ? " Мешок полон." : "")
            + (who.handLight().isEmpty() ? "" : " В лапе у него " + who.handLight().getHoverName().getString() + ", рядом с ним светло."));
        String wood = wood(who);
        if (!wood.isEmpty()) {
            lines.add(wood);
        }
        String mine = mine(who.ownMine());
        if (!mine.isEmpty()) {
            lines.add(mine);
        }
        Clearing area = who.clearing();
        if (area != null) {
            lines.add("Участок, который игрок выделил рулеткой: " + (area.fill == null ? "Боря его раскапывает, убрано"
                : "Боря его застраивает, " + new ItemStack(area.fill).getHoverName().getString() + " при себе " + ClearsArea.blocks(who, area.fill) + ", поставлено")
                + " блоков " + area.dug + " из " + area.total + ", сейчас: " + TapeServer.status(who, area) + ".");
        }
        Blueprint plan = who.life().plan;
        if (plan != null) {
            lines.add("Работа по просьбе игрока: Боря " + plan.name + ", готово блоков " + plan.done + " из " + plan.total + ", сейчас: " + TapeServer.status(who, plan) + ".");
        }
        if (!who.life().queue.isEmpty()) {
            lines.add("Участков в очереди: " + who.life().queue.size() + ".");
        }
        lines.addAll(who.life().words(who, player));
        lines.add("Рубить точно по счёту: " + (OpenSkills.tool() >= WoodOrder.EXACT_TIER ? "умеет" : "не умеет") + ". Дом: "
            + home(who, world) + ".");
        lines.add(skills());
        if (Foe.nearbyDangerous(who)) {
            lines.add("Рядом опасность!");
        }
        String fight = Fight.words(who);
        if (!fight.isEmpty()) {
            lines.add(fight + ".");
        }
        lines.add("Игрок: " + place(who, player.position()) + ". Если смотреть от игрока, Боря "
            + side(player.position(), player.getYHeadRot(), who.position()) + ", блоков до него: " + Math.round(player.distanceTo(who)) + ".");
        lines.add(health(player));
        if (who.otherWorld().goes()) {
            lines.add(OtherWorld.top(world) ? "Боря обещал пойти с игроком через портал." : "Боря пришёл сюда с игроком через портал и вернётся вместе с ним.");
        }
        return String.join("\n", lines);
    }

    private static String health(ServerPlayer player) {
        List<String> worn = new ArrayList<>();
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND)) {
            ItemStack one = player.getItemBySlot(slot);
            if (!one.isEmpty()) {
                worn.add(one.getHoverName().getString());
            }
        }
        return "У игрока здоровье " + Math.round(player.getHealth()) + " из " + Math.round(player.getMaxHealth()) + ", сытость " + player.getFoodData().getFoodLevel()
            + " из 20. Надето и в руках: " + (worn.isEmpty() ? "ничего" : String.join(", ", worn)) + ".";
    }

    private static String titled(String title, String what) {
        return what.isEmpty() ? "" : title + what + ".";
    }

    private static String skills() {
        List<String> has = new ArrayList<>();
        List<String> lacks = new ArrayList<>();
        (OpenSkills.mine() ? has : lacks).add("«Шахта» (копать под землёй вместе с игроком)");
        (OpenSkills.mines2() ? has : lacks).add("самому ходить в шахту");
        (OpenSkills.fight() ? has : lacks).add("бой");
        (OpenSkills.garden() ? has : lacks).add("грядки");
        (OpenSkills.husbandry() ? has : lacks).add("звери");
        return "Навыки Бори: инструменты " + OpenSkills.tool() + " из 5" + (has.isEmpty() ? "" : "; есть: " + String.join(", ", has))
            + (lacks.isEmpty() ? "" : "; ещё не открыты: " + String.join(", ", lacks))
            + ". Открывает их игрок за очки в окне навыков, клавиша K. Свободных очков: " + BoryaProgress.points() + ".";
    }

    private static String things(BoryaEntity who) {
        Map<String, Integer> things = new LinkedHashMap<>();
        count(things, who.getMainHandItem());
        count(things, who.getOffhandItem());
        for (int i = 0; i < who.bag().getContainerSize(); i++) {
            count(things, who.bag().getItem(i));
        }
        return things.isEmpty() ? "ничего" : things.entrySet().stream().map(e -> e.getKey() + " — " + e.getValue()).collect(Collectors.joining("; "));
    }

    private static void count(Map<String, Integer> things, ItemStack item) {
        if (!item.isEmpty()) {
            String name = item.getHoverName().getString();
            if (item.isDamageableItem()) {
                name += " (прочность " + Math.max(1, 100 * (item.getMaxDamage() - item.getDamageValue()) / item.getMaxDamage()) + "%)";
            }
            things.merge(name, item.getCount(), Integer::sum);
        }
    }

    private static String lying(BoryaEntity who) {
        Groups groups = new Groups(who);
        for (ItemEntity item : who.level().getEntitiesOfClass(ItemEntity.class, new AABB(who.blockPosition()).inflate(LYING), e -> e.isAlive() && Sights.sawYouDat(who, e))) {
            groups.add(item.getItem().getHoverName().getString(), item.position(), item.getItem().getCount());
        }
        return groups.words();
    }

    /** The same search the wood work uses, so he never denies the trees he is about to fell. */
    private static Supplier<String> trees(BoryaEntity who, ServerLevel world) {
        Trees.Search search = new Trees.Search(who.blockPosition(), TREES);
        return () -> {
            if (!search.step2(world)) {
                return null;
            }
            Groups groups = new Groups(who);
            for (Trees.Tree tree : search.found()) {
                String kind = ChatText.wood(Wood.wood(tree));
                groups.add(kind.isEmpty() ? tree.species().getName().getString() : ChatText.woodWord(kind), tree.lower().getCenter(), 1);
            }
            return "Деревья в " + TREES + " блоках, которые можно рубить: " + (groups.isEmpty() ? "нет" : groups.words()) + ".";
        };
    }

    private static String tenth(BoryaEntity who, String meter) {
        return Math.round(who.meters().value(meter)) + " из 10";
    }

    private static String mine(OwnMine mine) {
        OwnMine.Expedition trip = mine.trip();
        if (trip == null) {
            return mine.waitRain() ? "Шахта: пойдёт, когда кончится дождь." : mine.awaitingPickaxe() ? "Шахта: сначала сделает железную кирку."
                : mine.preparing() ? "Шахта: собирает факелы в дорогу." : "";
        }
        String step = switch (trip.step2) {
            case PLACE -> "ищет место для входа";
            case DOWN -> "копает внизу";
            case UP -> "возвращается наверх";
            case FROM_GIVE -> "несёт руду";
            case AT_MET -> "руда при нём, отдаст при встрече";
        };
        return "Шахта: пошёл за рудой (" + trip.goals2.word + "), нужных блоков " + trip.all2() + " из " + trip.norm + ", сейчас " + step + ".";
    }

    private static String wood(BoryaEntity who) {
        Request r = who.firewood();
        if (r == null || r.oneself) {
            return "";
        }
        String goal = r.help ? "помогает игроку" : "цель " + (r.exact > 0 ? r.exact + " ровно" : r.single ? "одно показанное дерево" : r.area != null ? "все деревья на показанном участке" : String.valueOf(r.howMany))
            + (r.exact > 0 && r.area != null ? ", только на показанном участке" : "");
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

    /** «Это твой сундук», «открой это»: without it the model does not know what is meant. */
    private static String looksAt(ServerPlayer player, ServerLevel world) {
        BlockPos at = Moment.of(player).look();
        return at == null || at.distSqr(player.blockPosition()) > LYING * LYING ? "" : "Игрок смотрит на блок: " + world.getBlockState(at).getBlock().getName().getString() + ".";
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
            groups.add(e instanceof Player ? "игрок " + e.getName().getString() : e.getType().getDescription().getString(), e.position(), 1);
        }
        return groups.isEmpty() ? "никого" : groups.words();
    }

    private static List<BlockPos> blocks(BoryaEntity who, ServerLevel world) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos centre = who.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-BLOCKS, -4, -BLOCKS), centre.offset(BLOCKS, 5, BLOCKS))) {
            if (world.isLoaded(p) && notable(world.getBlockState(p))) {
                found.add(p.immutable());
            }
        }
        return found;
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

    private static List<BlockPos> placed(BoryaEntity who, ServerLevel world) {
        List<BlockPos> fresh = Placed.of(world).fresh(who.blockPosition(), 16, world.getGameTime() - Placed.REMEMBERS_FRESH);
        return fresh.stream().distinct().filter(p -> world.isLoaded(p) && !world.getBlockState(p).isAir()).toList();
    }

    /** Checks a few cells at a time whether he sees them: this is the slow part of the look. */
    private static final class Visible implements Supplier<String> {
        private final BoryaEntity who;
        private final String title;
        private final Supplier<List<BlockPos>> cells;
        private final Groups groups;
        private Iterator<BlockPos> left;

        private Visible(BoryaEntity who, String title, Supplier<List<BlockPos>> cells) {
            this.who = who;
            this.title = title;
            this.cells = cells;
            this.groups = new Groups(who);
        }

        @Override
        public String get() {
            if (this.left == null) {
                this.left = this.cells.get().stream().sorted(Comparator.comparingDouble(p -> p.distSqr(this.who.blockPosition()))).limit(BLOCK_CHECKS).iterator();
                return null;
            }
            for (int i = 0; i < CHECKS_AT_ONCE && this.left.hasNext(); i++) {
                BlockPos cell = this.left.next();
                if (Sights.sawInCell(this.who, cell)) {
                    this.groups.add(this.who.level().getBlockState(cell).getBlock().getName().getString(), cell.getCenter(), 1);
                }
            }
            return this.left.hasNext() ? null : titled(this.title, this.groups.words());
        }
    }

    private static String sounds(BoryaEntity who) {
        Groups groups = new Groups(who);
        who.ears().exists(who.level().getGameTime(), sound -> {
            if (sound.who2() != who) {
                groups.add(sound(sound), sound.where(), 1);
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
        return side(who.position(), who.getYHeadRot(), point);
    }

    static String side(Vec3 from, float facing, Vec3 point) {
        double toward = Math.toDegrees(Math.atan2(-(point.x - from.x), point.z - from.z));
        double turn = net.minecraft.util.Mth.wrapDegrees(toward - facing);
        return Math.abs(turn) <= 45.0 ? "впереди" : Math.abs(turn) >= 135.0 ? "сзади" : turn > 0.0 ? "справа" : "слева";
    }

    private static final class Groups {
        private final BoryaEntity who;
        private final Map<String, List<Vec3>> all = new LinkedHashMap<>();
        private final Map<String, Integer> counts = new LinkedHashMap<>();

        private Groups(BoryaEntity who) {
            this.who = who;
        }

        private void add(String name, Vec3 where, int count) {
            this.all.computeIfAbsent(name, n -> new ArrayList<>()).add(where);
            this.counts.merge(name, count, Integer::sum);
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
                    words.add(one.getKey() + " — " + this.counts.get(one.getKey()) + " (" + (scattered ? "с разных сторон" : place(this.who, nearest)) + ")");
                });
            return String.join("; ", words);
        }
    }
}
