package net.donila.friend.skills;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.MinecraftServer;

/** Every skill in one list: what it gives, what it needs and how to earn it. The talk reads it and buys through it, by the rules of the window. */
public final class SkillBook {
    /**
     * @param st the column of the branch; everything to the right of a wall waits for enough skills to the left of it
     * @param prev the skill that must be open before, or an empty string
     */
    public record Node(String branch, String id, String name, String gives, int st, String prev) {
    }

    private static final String[] MATERIAL = {"Деревянные", "Каменные и золотые", "Железные", "Алмазные", "Незеритовые"};
    public static final List<Node> ALL = all();

    private SkillBook() {
    }

    private static List<Node> all() {
        List<Node> n = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            n.add(new Node(OpenSkills.BORYA, "и" + i, MATERIAL[i - 1] + " инструменты", "топор, лопата и мотыга из этого материала" + (i == 4 ? ", рубка точно по счёту" : ""), i, i == 1 ? "" : "и" + (i - 1)));
        }
        borya(n, "бой", "Бой", "учится драться, открывает ветку боя", "");
        borya(n, "шахта", "Шахта", "ходит с игроком в шахту, открывает ветку шахты", "");
        borya(n, "добыча", "Добыча", "сам делает себе инструменты и броню", "");
        borya(n, BoryaSkills.BED, "Грядки", "помогает на грядках, открывает ветку садовничества", "");
        borya(n, BoryaSkills.BEAST, "Звери", "разводит и стрижёт зверей, открывает ветку животноводства", "");
        borya(n, BoryaSkills.BAG_II, "Мешок II", "18 ячеек в мешке вместо 9", "");
        borya(n, BoryaSkills.BAG_III, "Мешок III", "27 ячеек в мешке вместо 18", BoryaSkills.BAG_II);
        borya(n, BoryaSkills.BUILD_I, "Строительство I", "чинит разрывы в заборах дома, до 4 блоков", "");
        borya(n, BoryaSkills.BUILD_II, "Строительство II", "чинит разрывы до 8 блоков и продолжает стены", BoryaSkills.BUILD_I);
        borya(n, BoryaSkills.FIRST_AID, "Первая помощь", "поднимает упавшего игрока, нужен мод PlayerRevive", "");
        borya(n, BoryaSkills.RETURN_ITEMS, "Вернуться за вещами", "помогает найти могилу игрока, нужен мод с могилами", "");
        fight(n, "м1", "Деревянный меч", "дерётся деревянным мечом", 1, "");
        fight(n, "м2", "Каменный меч", "дерётся каменным мечом", 2, "м1");
        fight(n, "м3", "Железный и золотой меч", "дерётся железным и золотым мечом", 3, "м2");
        fight(n, "м4", "Алмазный меч", "дерётся алмазным мечом", 4, "м3");
        fight(n, "м5", "Незеритовый меч", "дерётся незеритовым мечом", 5, "м4");
        fight(n, "б1", "Кожаная и кольчужная броня", "носит кожаную и кольчужную броню", 1, "");
        fight(n, "б2", "Железная и золотая броня", "носит железную и золотую броню", 2, "б1");
        fight(n, "б3", "Алмазная броня", "носит алмазную броню", 3, "б2");
        fight(n, "б4", "Незеритовая броня", "носит незеритовую броню", 4, "б3");
        fight(n, "лук", "Лук", "стреляет из лука", 2, "");
        fight(n, "скелеты", "Скелеты", "уворачивается от стрел", 3, "");
        fight(n, "крипер", "Крипер", "побеждает криперов", 4, "");
        fight(n, "размах", "Размашистый удар", "бьёт сразу нескольких", 2, "м1");
        fight(n, "щит", "Щит", "закрывается щитом", 3, "");
        fight(n, "прыжок", "Удар в прыжке", "бьёт сильнее в прыжке", 4, "");
        mine(n, "к1", "Деревянная кирка", "копает деревянной киркой", 1, "");
        mine(n, "к2", "Каменная и золотая кирка", "копает каменной и золотой киркой, берёт железо и лазурит", 2, "к1");
        mine(n, "к3", "Железная кирка", "копает железной киркой, берёт золото, редстоун и алмазы", 3, "к2");
        mine(n, "к4", "Алмазная кирка", "копает алмазной киркой", 4, "к3");
        mine(n, "к5", "Незеритовая кирка", "копает незеритовой киркой", 5, "к4");
        mine(n, "сам", "Сам ходит в шахту", "ходит в шахту один, сам или по просьбе", 3, "к3");
        mine(n, "удача1", "Удача I", "иногда добывает больше руды", 3, "");
        mine(n, "удача2", "Удача II", "чаще добывает больше руды", 4, "удача1");
        mine(n, "удача3", "Удача III", "ещё чаще добывает больше руды", 5, "удача2");
        mine(n, "находки", "Находки", "приносит из шахты зачарованные книги, яблоки и пластинки", 4, "сам");
        chain(n, OpenSkills.GARDEN, "Грядки, ступень ", "лучше работает на грядках");
        chain(n, OpenSkills.HERD, "Звери, ступень ", "лучше ухаживает за зверями");
        return List.copyOf(n);
    }

    private static void borya(List<Node> n, String id, String name, String gives, String prev) {
        n.add(new Node(OpenSkills.BORYA, id, name, gives, 1, prev));
    }

    private static void fight(List<Node> n, String id, String name, String gives, int st, String prev) {
        n.add(new Node(OpenSkills.FIGHT, id, name, gives, st, prev));
    }

    private static void mine(List<Node> n, String id, String name, String gives, int st, String prev) {
        n.add(new Node(OpenSkills.MINE, id, name, gives, st, prev));
    }

    private static void chain(List<Node> n, String branch, String name, String gives) {
        String prev = "";
        for (String id : BranchPerks.orderly(branch)) {
            n.add(new Node(branch, id, name + (BranchPerks.orderly(branch).indexOf(id) + 1), gives, 1, prev));
            prev = id;
        }
    }

    public static Node node(String branch, String id) {
        return ALL.stream().filter(one -> one.branch().equals(branch) && one.id().equals(id)).findFirst().orElse(null);
    }

    /** «железная кирка», «навык боя», «мешок побольше»: the open ones are looked at last. */
    public static Node named(String words) {
        String clean = plain(words);
        if (clean.isEmpty()) {
            return null;
        }
        Node best = null;
        int most = 0;
        for (Node one : ALL) {
            int alike = alike(clean, plain(one.name())) * 2 + (OpenSkills.opens(one.branch(), one.id()) ? 0 : 1);
            if (alike > most && alike > 1) {
                most = alike;
                best = one;
            }
        }
        return best;
    }

    private static String plain(String words) {
        return words == null ? "" : words.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }

    /** How many words of the name are in the request; endings do not matter. */
    private static int alike(String words, String name) {
        int n = 0;
        for (String part : name.split(" ")) {
            for (String word : words.split(" ")) {
                boolean roman = part.matches("[ivx]+");
                int stem = Math.max(3, Math.min(part.length(), word.length()) - 2);
                if (roman ? part.equals(word) : part.length() >= stem && word.length() >= stem && part.substring(0, stem).equals(word.substring(0, stem))) {
                    n++;
                    break;
                }
            }
        }
        return n;
    }

    public static boolean open(Node one) {
        return OpenSkills.opens(one.branch(), one.id());
    }

    public static int points(String branch) {
        return switch (branch) {
            case OpenSkills.FIGHT -> FightProgress.points();
            case OpenSkills.MINE -> MineProgress.points();
            case OpenSkills.GARDEN, OpenSkills.HERD -> BranchPoints.points(branch);
            default -> BoryaProgress.points();
        };
    }

    public static String branchName(String branch) {
        return switch (branch) {
            case OpenSkills.FIGHT -> "бой";
            case OpenSkills.MINE -> "шахта";
            case OpenSkills.GARDEN -> "садовничество";
            case OpenSkills.HERD -> "животноводство";
            default -> "Боря";
        };
    }

    /** What brings points of this branch. */
    public static String earns(String branch) {
        return switch (branch) {
            case OpenSkills.FIGHT -> "очки боя дают за побеждённых врагов";
            case OpenSkills.MINE -> "очки шахты дают за руду, которую Боря выкопал";
            case OpenSkills.GARDEN -> "очки дают за работу на грядках, не чаще раза в минуту";
            case OpenSkills.HERD -> "очки дают за уход за зверями, не чаще раза в минуту";
            default -> "очки Бори копятся сами, пока вы живёте вместе, каждое следующее дольше";
        };
    }

    private static boolean branchOpen(String branch) {
        return switch (branch) {
            case OpenSkills.FIGHT -> OpenSkills.fight();
            case OpenSkills.MINE -> OpenSkills.mine();
            case OpenSkills.GARDEN -> OpenSkills.garden();
            case OpenSkills.HERD -> OpenSkills.husbandry();
            default -> true;
        };
    }

    /** What stands before the skill apart from points, or an empty string. */
    public static String needs(Node one) {
        if (!branchOpen(one.branch())) {
            return "сначала навык «" + switch (one.branch()) {
                case OpenSkills.FIGHT -> "Бой";
                case OpenSkills.MINE -> "Шахта";
                case OpenSkills.GARDEN -> "Грядки";
                default -> "Звери";
            } + "»";
        }
        if (!one.prev().isEmpty() && !OpenSkills.opens(one.branch(), one.prev())) {
            return "сначала «" + node(one.branch(), one.prev()).name() + "»";
        }
        if (one.id().equals("к1")) {
            return "этому он учится сам, когда смотрит, как игрок копает киркой";
        }
        if (one.branch().equals(OpenSkills.MINE) && MineProgress.soon(one.id())) {
            return "этот навык ещё не готов в самом моде";
        }
        int[] walls = one.branch().equals(OpenSkills.FIGHT) ? FightProgress.NEED : one.branch().equals(OpenSkills.MINE) ? MineProgress.NEED : new int[0];
        for (int wall = 1; wall < one.st() && wall <= walls.length; wall++) {
            int left = walls[wall - 1] - taken(one.branch(), wall);
            if (left > 0) {
                return "сначала открыть ещё навыков этой ветки: " + left;
            }
        }
        if (one.branch().equals(OpenSkills.BORYA) && !OpenSkills.opens(one.branch(), one.id()) && !BoryaProgress.reachable(one.id())) {
            return "нужен другой мод, без него навык не работает";
        }
        return "";
    }

    private static int taken(String branch, int st) {
        return (int)ALL.stream().filter(one -> one.branch().equals(branch) && one.st() <= st && open(one)).count();
    }

    /** Why it cannot be opened now, or an empty string. */
    public static String why(Node one) {
        if (open(one)) {
            return "этот навык уже открыт";
        }
        String needs = needs(one);
        return !needs.isEmpty() ? needs : points(one.branch()) > 0 ? "" : "нет свободных очков, " + earns(one.branch());
    }

    public static boolean buy(Node one, MinecraftServer server) {
        if (!why(one).isEmpty()) {
            return false;
        }
        boolean bought = switch (one.branch()) {
            case OpenSkills.FIGHT -> FightProgress.take2(one.id());
            case OpenSkills.MINE -> MineProgress.take2(one.id());
            case OpenSkills.GARDEN, OpenSkills.HERD -> BranchPoints.take2(one.branch(), one.id(), one.prev());
            default -> BoryaProgress.take2(one.id());
        };
        if (bought) {
            HomeSkillNetwork.broadcast(server);
        }
        return bought;
    }

    /** What to open next, at most three: first what the refusals speak about, then what the points are enough for. */
    public static List<Node> advice(List<String> refusals) {
        List<Node> found = new ArrayList<>();
        for (String why : refusals) {
            for (Node one : ALL) {
                if (!open(one) && why.contains("«" + one.name() + "»") && !found.contains(one)) {
                    found.add(one);
                }
            }
        }
        for (Node one : ALL) {
            if (why(one).isEmpty() && !found.contains(one)) {
                found.add(one);
            }
        }
        for (Node one : ALL) {
            if (!open(one) && needs(one).isEmpty() && !found.contains(one)) {
                found.add(one);
            }
        }
        return found.subList(0, Math.min(3, found.size()));
    }

    /** One skill in words, for the talk. */
    public static String words(Node one) {
        String why = why(one);
        return "«" + one.name() + "» (ветка " + branchName(one.branch()) + "): " + one.gives() + ". "
            + (open(one) ? "Уже открыт." : why.isEmpty() ? "Можно открыть сейчас за 1 очко." : "Пока нельзя: " + why + ".");
    }
}
