package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.donila.friend.box.Box;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Refusals;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.skills.SkillBook;
import net.donila.friend.task.WoodenThings;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** Facts the model asks for with «узнать»: they are too long to be sent with every line. */
final class Learn {
    private static final int THINGS = 50;

    private Learn() {
    }

    static String about(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        String topic = call.choice().toLowerCase(Locale.ROOT);
        if (topic.startsWith("навык") || topic.startsWith("прокач")) {
            return skills(borya, call.text());
        }
        if (topic.startsWith("поч") || topic.startsWith("отказ")) {
            return refusals(borya);
        }
        if (topic.startsWith("сунд")) {
            return chests(player, borya);
        }
        if (topic.startsWith("рецепт") || topic.startsWith("крафт")) {
            return CraftDeeds.recipe(player, borya, call.text());
        }
        if (topic.startsWith("день") || topic.startsWith("сегодня")) {
            String day = borya.life().day.words(borya);
            return day.isEmpty() ? "День тихий, ничего особенного не было." : "Сегодня было: " + day + ". Расскажи в двух-трёх коротких фразах, сначала опасное или смешное.";
        }
        if (topic.startsWith("торг") || topic.startsWith("жител")) {
            return borya.life().traders.about(call.text(), borya.level().dimension().identifier().toString(), player.blockPosition());
        }
        if (topic.startsWith("наход")) {
            return CraftDeeds.findsWords(borya);
        }
        return abilities(player, borya);
    }

    static String skills(BoryaEntity borya, String words) {
        List<String> lines = new ArrayList<>();
        SkillBook.Node named = SkillBook.named(words);
        if (named != null) {
            lines.add(SkillBook.words(named));
        }
        for (String branch : List.of(OpenSkills.BORYA, OpenSkills.FIGHT, OpenSkills.MINE, OpenSkills.GARDEN, OpenSkills.HERD)) {
            List<String> open = new ArrayList<>();
            List<String> closed = new ArrayList<>();
            SkillBook.ALL.stream().filter(one -> one.branch().equals(branch)).forEach(one -> (SkillBook.open(one) ? open : closed).add(one.name()));
            lines.add("Ветка «" + SkillBook.branchName(branch) + "»: свободных очков " + SkillBook.points(branch) + "; открыто: " + (open.isEmpty() ? "ничего" : String.join(", ", open))
                + "; закрыто: " + (closed.isEmpty() ? "ничего" : String.join(", ", closed)) + ". " + SkillBook.earns(branch) + ".");
        }
        List<SkillBook.Node> advice = SkillBook.advice(borya.refusals().fresh(borya.level().getGameTime()).stream().map(Refusals.One::why).toList());
        if (!advice.isEmpty()) {
            lines.add("Что советовать открыть дальше:");
            advice.forEach(one -> lines.add("- " + SkillBook.words(one)));
        }
        lines.add("Открыть навык можно словами (открыть_навык, Боря переспросит) или в окне навыков, клавиша K.");
        return String.join("\n", lines);
    }

    private static String refusals(BoryaEntity borya) {
        String words = borya.refusals().words(borya.level().getGameTime());
        return words.isEmpty() ? "За последнее время отказов не было." : "Что не вышло и почему: " + words + ".";
    }

    private static String abilities(ServerPlayer player, BoryaEntity borya) {
        List<String> can = new ArrayList<>();
        List<String> cannot = new ArrayList<>();
        var buttons = Wheel.answer(player, borya, null);
        for (Deed deed : Deed.values()) {
            if (deed != Deed.TALK && deed != Deed.CONFIRM && deed != Deed.LEARN) {
                String why = Deeds.whyNot(borya, deed, buttons);
                (why.isEmpty() ? can : cannot).add(deed.id + (why.isEmpty() ? "" : " (" + why + ")"));
            }
        }
        return "Боря умеет и может сейчас: " + String.join(", ", can) + ".\nСейчас не может: " + String.join(", ", cannot) + ".";
    }

    /** The chests of the home and those near the player: he walks up to them himself anyway. */
    static Set<BlockPos> chestsNear(ServerPlayer player, BoryaEntity borya) {
        ServerLevel world = (ServerLevel)borya.level();
        Set<BlockPos> all = new LinkedHashSet<>(WoodenThings.chestHome(borya, world));
        BlockPos near = Errands.chest(world, player.blockPosition());
        if (near != null) {
            all.add(near);
        }
        return all;
    }

    private static String chests(ServerPlayer player, BoryaEntity borya) {
        Map<String, Integer> things = new LinkedHashMap<>();
        int boxes = 0;
        Set<Container> seen = new LinkedHashSet<>();
        for (BlockPos p : chestsNear(player, borya)) {
            Container box = Box.at(borya.level(), p);
            if (box == null || seen.stream().anyMatch(other -> other.getContainerSize() == box.getContainerSize() && same(other, box))) {
                continue;
            }
            seen.add(box);
            boxes++;
            for (int slot = 0; slot < box.getContainerSize(); slot++) {
                ItemStack stack = box.getItem(slot);
                if (!stack.isEmpty()) {
                    things.merge(stack.getHoverName().getString(), stack.getCount(), Integer::sum);
                }
            }
        }
        if (boxes == 0) {
            return "Сундуков дома и рядом с игроком Боря не видит.";
        }
        List<String> words = things.entrySet().stream().sorted(Map.Entry.comparingByValue(Comparator.reverseOrder())).limit(THINGS)
            .map(e -> e.getKey() + " — " + e.getValue()).toList();
        return "Сундуков дома и рядом: " + boxes + ". В них: " + (words.isEmpty() ? "пусто" : String.join(", ", words)) + (things.size() > THINGS ? " и ещё мелочи" : "") + ".";
    }

    /** Both halves of a double chest open the same box. */
    private static boolean same(Container a, Container b) {
        for (int slot = 0; slot < a.getContainerSize(); slot++) {
            if (a.getItem(slot) != b.getItem(slot) && !(a.getItem(slot).isEmpty() && b.getItem(slot).isEmpty())) {
                return false;
            }
        }
        return !a.isEmpty();
    }
}
