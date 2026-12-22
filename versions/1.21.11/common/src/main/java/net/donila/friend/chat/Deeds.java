package net.donila.friend.chat;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.settings.AiSettings;
import net.donila.friend.task.Task;
import net.donila.friend.wheel.Wheel;
import net.donila.friend.wheel.WheelShow;
import net.donila.friend.wood.Axes;
import net.donila.friend.wood.Request;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Turns a deed the model has chosen into the same button of the wheel, with the same checks. */
final class Deeds {
    private static final int HOME_RADIUS = 32;
    private static final int HERE_RADIUS = 24;
    /** Buttons that answer a question Borya has asked. */
    private static final List<String> ANSWERS = List.of(
        "дом_да", "дом_времянка", "шахта_факелы_дам", "шахта_факелы_нет", "шахта_пошли", "шахта_нет", "провожу", "не_провожу",
        "снаряжение_пока", "еда_нет", "верстак_покажу", "верстак_где_хочешь", "дрова_руками", "дрова_можно", "дрова_нельзя", "это_тебе"
    );

    /** @param said what Borya said about it, as far as it is known now */
    record Outcome(String said, String event) {
    }

    private Deeds() {
    }

    static String possible(ServerPlayer player, BoryaEntity borya) {
        List<WheelShow.Answer> buttons = Wheel.answer(player, borya, null);
        List<String> can = new ArrayList<>();
        List<String> cannot = new ArrayList<>();
        List<String> answers = new ArrayList<>();
        for (WheelShow.Answer button : buttons) {
            if (ANSWERS.contains(button.id()) && button.may()) {
                answers.add(button.id() + " («" + button.text() + "»)");
            }
        }
        for (Deed deed : Deed.values()) {
            if (deed.wheel.length == 0) {
                continue;
            }
            WheelShow.Answer button = button(buttons, deed, "");
            if (button != null) {
                if (button.may()) {
                    can.add(deed.id);
                } else {
                    cannot.add(deed.id + " (" + button.whySo() + ")");
                }
            }
        }

        (AiSettings.canSee() ? can : cannot).add(Deed.LOOK.id + (AiSettings.canSee() ? "" : " (Отсюда не разглядеть)"));
        List<String> lines = new ArrayList<>();
        lines.add("Сейчас можно: " + (can.isEmpty() ? "ничего из поручений" : String.join(", ", can)) + ".");
        if (!cannot.isEmpty()) {
            lines.add("Сейчас нельзя: " + String.join(", ", cannot) + ".");
        }
        if (!answers.isEmpty()) {
            lines.add("Боря ждёт ответа игрока. Варианты для ответить_на_вопрос: " + String.join(", ", answers) + ".");
        }
        return String.join("\n", lines);
    }

    static String remembered(ServerPlayer player, BoryaEntity borya) {
        List<String> lines = new ArrayList<>();
        for (Memories.Memory m : mine(player, borya)) {
            lines.add(line(m));
        }
        return lines.isEmpty() ? "" : "Что Боря помнит:\n" + String.join("\n", lines);
    }

    private static List<Memories.Memory> mine(ServerPlayer player, BoryaEntity borya) {
        return borya.memories().all().stream().filter(m -> m.player() == null || m.player().equals(player.getUUID())).toList();
    }

    private static String line(Memories.Memory m) {
        return "№" + m.id() + " " + m.kind().word + ": " + m.text();
    }

    static Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply) {
        Reply.Call call = reply.call();
        switch (deed) {
            case REST:
                borya.rest();
                return say(player, borya, reply.text().isEmpty() ? "Ладно, бросил." : reply.text(), deed.event);
            case OWN_WORK:
                borya.restEnough();
                return say(player, borya, reply.text().isEmpty() ? "О, пойду поработаю." : reply.text(), deed.event);
            case REMEMBER:
                return remember(player, borya, call);
            case FORGET:
                return forget(player, borya, call);
            case BAN_WOOD:
                return ban(player, borya, call);
            case SHOW_MEMORY:
                List<Memories.Memory> all = mine(player, borya);
                Outcome shown = say(player, borya, all.isEmpty() ? "Пока ничего такого не запомнил." : "Вот что помню.", deed.event);
                all.forEach(m -> BoryaChat.tell(player, line(m)));
                return shown;
            case FORGET_TALK:
            case BYE:
                return say(player, borya, reply.text().isEmpty() ? "Ладно." : reply.text(), deed.event);
            case WOOD:
                return wood(player, borya, reply);
            case ANSWER:
                return ANSWERS.contains(call.choice()) ? press(player, borya, deed, call.choice(), reply.text()) : cannot(player, "непонятно, что ответить");
            default:
                WheelShow.Answer button = button(Wheel.answer(player, borya, null), deed, call.choice());
                return button == null ? cannot(player, absent(deed)) : press(player, borya, deed, button.id(), reply.text());
        }
    }

    /** The first usable button of the deed, or a grey one that explains the refusal. */
    private static WheelShow.Answer button(List<WheelShow.Answer> buttons, Deed deed, String choice) {
        WheelShow.Answer grey = null;
        for (String id : deed.wheel) {
            String exact = deed == Deed.MINE ? id + ":" + (choice.equals("верх") || choice.equals("алмазы") ? choice : "все") : id;
            for (WheelShow.Answer button : buttons) {
                if (button.id().equals(id) || button.id().equals(exact) || deed == Deed.WOOD && button.id().equals("дерево:32")) {
                    if (button.may()) {
                        return button;
                    }
                    grey = grey == null ? button : grey;
                }
            }
        }
        return grey;
    }

    private static Outcome press(ServerPlayer player, BoryaEntity borya, Deed deed, String id, String words) {
        int before = borya.bubble().accepted();
        boolean pressed = Wheel.choice(player, borya, id, null);
        boolean spoke = borya.bubble().accepted() != before;
        boolean done = pressed && done(borya, deed);
        McFriend.LOGGER.info("Чат: «{}» — {}", deed.id, done ? "сделано" : "отказ");
        if (done) {
            if (spoke) {
                return new Outcome(borya.bubble().lastAccepted(), deed.event);
            }
            // These answer a little later, from the deed itself.
            if (deed == Deed.GUIDE || deed == Deed.STOP_WOOD || deed == Deed.ANSWER || words.isEmpty()) {
                return new Outcome("", deed.event);
            }
            return say(player, borya, words, deed.event);
        }

        String why = Wheel.answer(player, borya, null).stream().filter(b -> b.id().equals(id) && !b.may()).map(WheelShow.Answer::whySo).findFirst().orElse("");
        String event = "Боря отказался" + (why.isEmpty() ? "" : ": " + why);
        return spoke ? new Outcome(borya.bubble().lastAccepted(), event) : cannot(player, why.isEmpty() ? "сейчас не получится" : why);
    }

    /** The wheel answers {@code true} for a refusal too, so the state decides. */
    private static boolean done(BoryaEntity borya, Deed deed) {
        Request wood = borya.firewood();
        return switch (deed) {
            case FOLLOW -> borya.switched("ходить за мной") || wood != null && wood.behindMe || borya.foundFood() != null
                || borya.ownMine().trip() != null && borya.ownMine().trip().behindMe;
            case WOOD -> wood != null && wood.go2() && !wood.oneself;
            case FOOD -> borya.foundFood() != null;
            default -> true;
        };
    }

    private static Outcome wood(ServerPlayer player, BoryaEntity borya, Reply reply) {
        int logs = Math.max(0, reply.call().number());
        String kind = ChatText.wood(reply.call().choice());
        Request now = borya.firewood();
        boolean busy = now != null && now.go2() && !now.oneself && !now.help;
        int total = busy ? Math.max(now.exact, now.howMany) + logs : logs;
        WheelShow.Answer button = button(Wheel.answer(player, borya, null), Deed.WOOD, "");
        if (!busy && (button == null || !button.may())) {
            return cannot(player, button == null ? absent(Deed.WOOD) : button.whySo());
        }
        if (logs > 0) {
            String objection = WoodOrder.objection(Axes.can(), Axes.tierBy(borya), total);
            if (!objection.isEmpty()) {
                return say(player, borya, objection, "Боря не взялся за точное число и ждёт решения игрока");
            }
        }
        if (busy && logs > 0) {
            now.exact = total;
            now.howMany = total;
            now.youDat = -1;
            return say(player, borya, "Хорошо, всего будет " + total + ".", "Цель рубки теперь " + total);
        }
        if (busy || button == null) {
            return press(player, borya, Deed.WOOD, "дерево", reply.text());
        }

        Outcome outcome = press(player, borya, Deed.WOOD, button.id(), reply.text());
        Request began = borya.firewood();
        if (began == null || !began.go2() || began.oneself) {
            return outcome;
        }
        began.exact = logs;
        began.species = kind;
        if (logs > 0 && began.howMany > 0) {
            began.howMany = logs;
        }
        return new Outcome(outcome.said(), Deed.WOOD.event + (logs > 0 ? ", ровно " + logs : "") + (kind.isEmpty() ? "" : ", порода: " + ChatText.woodWord(kind)));
    }

    /** «Стоп» works without the model and the network. */
    static String stop(ServerPlayer player, BoryaEntity borya, boolean waited) {
        if (borya.tasks().current() instanceof Task own && own.ownWork(borya)) {
            borya.rest();
            BoryaChat.speak(player, borya, "Ладно, бросил. Сегодня больше не буду.");
            return Deed.REST.event;
        }
        List<WheelShow.Answer> buttons = Wheel.answer(player, borya, null);
        List<Deed> stops = new ArrayList<>();
        for (Deed deed : List.of(Deed.STOP_WOOD, Deed.STOP_MINE, Deed.STOP_GUIDE)) {
            WheelShow.Answer button = button(buttons, deed, "");
            if (button != null && button.may()) {
                stops.add(deed);
            }
        }
        if (stops.isEmpty() && button(buttons, Deed.STAY, "") instanceof WheelShow.Answer stay && stay.may()) {
            stops.add(Deed.STAY);
        }

        if (stops.size() > 1) {
            BoryaChat.speak(player, borya, "Что бросить: рубку, шахту или дорогу домой?");
            return "Боря спросил, какое дело остановить";
        }
        if (stops.size() == 1) {
            Deed deed = stops.get(0);
            return press(player, borya, deed, button(buttons, deed, "").id(), deed == Deed.STAY ? "Ладно, стою." : "").event();
        }
        if (borya.foundFood() != null) {
            BoryaChat.speak(player, borya, "Я еду ищу. Позови за собой, тогда брошу.");
            return "Боря ищет еду и бросит, только если позвать его за собой";
        }
        BoryaChat.speak(player, borya, waited ? "Ладно, молчу." : "Да я и так ничего такого не делаю.");
        return "Останавливать было нечего";
    }

    private static Outcome remember(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        if (call.text().isEmpty()) {
            return cannot(player, "непонятно, что запомнить");
        }
        String text = ChatText.shorten(call.text(), Memories.LONGEST);
        return switch (borya.memories().remember(player.getUUID(), text, ChatText.wood(call.choice()), borya.level().getGameTime())) {
            case YES -> say(player, borya, "Запомнил: " + text, "Записано в память");
            case ALREADY -> say(player, borya, "Это я и так помню.", "Такая запись уже была");
            case FULL -> say(player, borya, "Больше в голову не лезет. Скажи, что забыть.", "Память полна, ничего не записано");
        };
    }

    private static Outcome forget(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        Memories.Memory gone = borya.memories().forget(call.number(), call.text().isEmpty() ? call.choice() : call.text());
        return gone == null
            ? say(player, borya, "Не пойму, что забыть. Спроси, что я помню.", "Ничего не забыто")
            : say(player, borya, "Забыл: " + gone.text(), "Запись удалена");
    }

    private static Outcome ban(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        String wood = ChatText.wood(call.choice());
        String said = call.choice().toLowerCase(java.util.Locale.ROOT);
        if (wood.isEmpty() && !said.isEmpty() && !said.startsWith("люб") && !said.startsWith("все") && !said.startsWith("дерев")) {
            return say(player, borya, "Не знаю такого дерева. Какие не трогать?", "Запрет не записан");
        }

        BlockPos where = player.blockPosition();
        int radius;
        String place;
        switch (call.text().toLowerCase(java.util.Locale.ROOT)) {
            case "дом":
                HomeMemory.Home home = borya.home().home();
                if (home == null) {
                    return say(player, borya, "А где наш дом? Я ещё не знаю.", "Запрет не записан: дома нет");
                }
                where = BlockPos.containing(home.x(), home.lower(), home.z());
                radius = HOME_RADIUS;
                place = "у дома";
                break;
            case "здесь":
                radius = HERE_RADIUS;
                place = "в этом месте";
                break;
            case "везде":
                radius = 0;
                place = "нигде";
                break;
            default:
                return say(player, borya, "Где не рубить: тут, у дома или везде?", "Запрет не записан, Боря ждёт, где он действует");
        }

        String text = "не рубить " + place + ": " + ChatText.woodWord(wood);
        borya.memories().ban(player.getUUID(), text, wood, world(borya), where.getX(), where.getZ(), radius, borya.level().getGameTime());
        return say(player, borya, "Понял, " + text + ".", "Запрет записан");
    }

    static String world(BoryaEntity borya) {
        return borya.level().dimension().identifier().toString();
    }

    private static Outcome say(ServerPlayer player, BoryaEntity borya, String text, String event) {
        BoryaChat.speak(player, borya, text);
        return new Outcome(text, event);
    }

    private static Outcome cannot(ServerPlayer player, String why) {
        BoryaChat.tell(player, "Боря не может: " + why);
        return new Outcome("", "Не сделано: " + why);
    }

    private static String absent(Deed deed) {
        return switch (deed) {
            case STAY -> "он и так не идёт за тобой, а вдали от дома его можно только отправить домой";
            case HOME -> "отправить домой можно, когда он идёт за тобой и вы дальше 100 блоков от дома";
            case GUIDE -> "дома нет, он рядом или Боря занят другим";
            case STOP_GUIDE -> "он никуда не ведёт";
            case STOP_WOOD -> "он сейчас не рубит";
            case STOP_MINE -> "он сейчас не в шахте";
            case MINE -> "сам ходить в шахту он ещё не научился, это открывается в окне навыков (клавиша K)";
            case OUR_HOME -> "рядом нет верстака, или это место уже дом";
            case GIVE_ORE -> "руду он отдаёт только в шахте";
            default -> "сейчас не получится";
        };
    }
}
