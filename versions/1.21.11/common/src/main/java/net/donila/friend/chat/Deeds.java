package net.donila.friend.chat;

import net.donila.friend.module.FriendModules;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errand;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Gesture;
import net.donila.friend.errand.Lot;
import net.donila.friend.errand.Marks;
import net.donila.friend.errand.Moment;
import net.donila.friend.errand.Reminders;
import net.donila.friend.errand.Things;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.OwnChests;
import net.donila.friend.life.Farm;
import net.donila.friend.life.Quest;
import net.donila.friend.module.emotecraft.BoryaGesture;
import net.donila.friend.settings.AiSettings;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.task.BuildsPlan;
import net.donila.friend.task.CarriesHome;
import net.donila.friend.task.ClearsArea;
import net.donila.friend.task.DoesErrand;
import net.donila.friend.task.Fishing;
import net.donila.friend.task.HomeChests;
import net.donila.friend.task.LeadHome;
import net.donila.friend.task.OtherWorld;
import net.donila.friend.task.OwnMine;
import net.donila.friend.task.Task;
import net.donila.friend.wheel.Wheel;
import net.donila.friend.wheel.WheelShow;
import net.donila.friend.wood.Axes;
import net.donila.friend.wood.Request;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Turns a deed the model has chosen into the same button of the wheel, with the same checks. */
final class Deeds {
    private static final int HOME_RADIUS = 32;
    private static final int HERE_RADIUS = 24;
    private static final int WAITS = 12000;
    private static final int POINTS = 40;
    private static final int REMIND_MOST = 600;
    private static final int SINGLE_RADIUS = 4;
    private static final int AREA_RADIUS = 12;
    private static final int GROVE_RADIUS = 16;
    private static final int AREA_ALL = 100000;
    /** Deeds without a button now whose reason is still worth telling. */
    private static final List<Deed> NAMED_ABSENT = List.of(Deed.HOME, Deed.GUIDE, Deed.MINE);
    /** Buttons that answer a question Borya has asked. */
    static final List<String> ANSWERS = List.of(
        "дом_да", "дом_времянка", "шахта_факелы_дам", "шахта_факелы_нет", "шахта_пошли", "шахта_сам", "шахта_нет", "провожу", "не_провожу",
        "снаряжение_пока", "еда_нет", "верстак_покажу", "верстак_где_хочешь", "дрова_руками", "дрова_можно", "дрова_нельзя", "дрова_отдай", "дрова_пусть",
        "pingwheel_ore_yes", "pingwheel_ore_no", "это_тебе"
    );

    private static final String TALKS = "Из прошлых разговоров: ";
    private static final Set<Deed> WORDLESS = EnumSet.of(Deed.TALK, Deed.BYE, Deed.SHOW, Deed.GESTURE, Deed.SHOW_MEMORY, Deed.LOOK, Deed.GAME, Deed.NEXT);

    /** For these he has to walk himself, so he gets out of the boat first. */
    private static final Set<Deed> ON_FOOT = EnumSet.of(Deed.HOME, Deed.GUIDE, Deed.WOOD, Deed.FOOD, Deed.MINE, Deed.TRAIN, Deed.GARDEN, Deed.ANIMALS, Deed.GATHER, Deed.TAKE, Deed.COME, Deed.WAIT,
        Deed.GO_THERE, Deed.TO_CHEST, Deed.PLANT, Deed.LEAD_TO, Deed.FISH, Deed.DIG, Deed.FIND_ANIMALS, Deed.HUNT, Deed.MAKE, Deed.SORT, Deed.STASH, Deed.CHECK_CHEST, Deed.FARM, Deed.REPAIR,
        Deed.SUPPER, Deed.BEES, Deed.LABEL, Deed.SELL, Deed.BUY, Deed.FIND_BOOK);
    /** After these he does not go on training alone. */
    private static final Set<Deed> BACK = EnumSet.of(Deed.COME, Deed.WAIT, Deed.REST);

    /** What is being done now, for the list of refusals. */
    private static Deed doing = Deed.TALK;
    private static BoryaEntity doer;

    /**
     * @param said what Borya said about it, as far as it is known now
     * @param done {@code false} for a refusal: then there is no sense in going on with the rest of the request
     */
    record Outcome(String said, String event, boolean done) {
        Outcome(String said, String event) {
            this(said, event, true);
        }
    }

    private Deeds() {
    }

    /** Buttons under a question of his: the same answers as in the wheel. */
    static List<WheelShow.Answer> answers(ServerPlayer player, BoryaEntity borya) {
        return Wheel.answer(player, borya, null).stream()
            .filter(b -> b.may() && ANSWERS.contains(b.id()) && !b.id().equals(Wheel.THIS_YOU_DAT)).toList();
    }

    /** What the window offers to order, with the reason when it cannot be done now. */
    static ListTag orders(ServerPlayer player, BoryaEntity borya) {
        List<WheelShow.Answer> buttons = Wheel.answer(player, borya, null);
        ListTag list = new ListTag();
        for (Deed deed : List.of(Deed.WOOD, Deed.GATHER, Deed.PLANT, Deed.TO_CHEST, Deed.SORT, Deed.MINE, Deed.FOOD, Deed.GARDEN, Deed.ANIMALS, Deed.HOME, Deed.GUIDE, Deed.OUR_HOME, Deed.FORGET_HOME)) {
            String why = whyNot(borya, deed, buttons);
            CompoundTag one = new CompoundTag();
            one.putString("id", deed.id);
            one.putString("why", why);
            list.add(one);
        }
        return list;
    }

    /** Why the deed cannot be done now, or an empty string. The window, the snapshot and the refusal in the chat say the same. */
    static String whyNot(BoryaEntity borya, Deed deed, List<WheelShow.Answer> buttons) {
        if ((deed == Deed.HOME || deed == Deed.GUIDE || deed == Deed.OUR_HOME) && !OtherWorld.top(borya.level())) {
            return "дом в другом мире, он вернётся туда вместе с тобой через портал";
        }
        if (deed.wheel.length > 0) {
            WheelShow.Answer button = button(buttons, deed);
            return button == null ? absent(deed) : button.may() ? "" : button.whySo();
        }
        return switch (deed) {
            case PLANT -> Errands.hasSapling(borya, "") ? "" : "у него нет саженцев, дай ему хоть один";
            case TO_CHEST, GIVE -> Box.has(borya.bag(), Errands.mayGive("")) ? "" : "мешок пустой";
            case FORGET_HOME -> borya.home().home() == null ? "дома и так нет" : "";
            case CLEARING -> borya.clearing() == null && borya.life().plan == null ? "участка сейчас нет" : "";
            case UNDO -> borya.life().undo == null ? "возвращать нечего" : "";
            case BUILD_SAMPLE -> borya.life().sample == null ? "образца нет, пусть игрок посмотрит на домик и попросит его запомнить" : "";
            case LEAD_TO, FORGET_PLACE -> borya.life().places.all().isEmpty() ? "ни одного места он ещё не запомнил" : "";
            case DREAM_DONE -> borya.life().dreams.words().isEmpty() ? "мечты ты ему ещё не рассказывал" : "";
            case FARM -> Farm.able() ? "" : "для своей фермы нужны навыки огорода и каменная мотыга, клавиша K";
            case STOP_ERRAND -> borya.errand() == null && !borya.life().fishes && borya.life().dig == null && borya.life().hunt == null && borya.life().trade == null && borya.life().book == null && !borya.life().supper.busy() && borya.life().sorts == null && borya.life().haul.isEmpty() && !borya.mine().self().alone(borya) ? "поручения сейчас нет" : "";
            case REPAIR -> borya.life().repair.hole((ServerLevel)borya.level()) == 0 ? "взорванного у дома он не помнит" : "";
            case LABEL, SUPPER, BEES -> borya.home().home() == null ? "дома пока нет: скажи «тут наш дом» там, где живёшь" : "";
            case SORT -> borya.home().home() == null ? "дома пока нет: скажи «тут наш дом» там, где живёшь" : HomeChests.all(borya, (ServerLevel)borya.level()).isEmpty() ? "дома нет сундуков, поставь хотя бы один" : "";
            case EMPTY_HAND -> borya.getMainHandItem().isEmpty() ? "в лапе ничего нет" : "";
            case STASH, CHECK_CHEST -> OwnChests.of((ServerLevel)borya.level()).all().isEmpty() ? "личного сундука у него нет: посмотри на сундук и скажи «это твой сундук»" : "";
            case LOOK -> AiSettings.canSee() ? "" : "Отсюда не разглядеть";
            default -> "";
        };
    }

    static ListTag memories(ServerPlayer player, BoryaEntity borya) {
        ListTag list = new ListTag();
        for (Memories.Memory m : mine(player, borya)) {
            CompoundTag one = new CompoundTag();
            one.putInt("id", m.id());
            one.putString("kind", m.kind().word);
            one.putString("text", m.text());
            list.add(one);
        }
        for (String line : borya.life().words(borya, player)) {
            CompoundTag one = new CompoundTag();
            one.putString("text", line);
            list.add(one);
        }
        return list;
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
            String why = whyNot(borya, deed, buttons);
            if (deed == Deed.BED) {
                continue;
            }
            if (!why.isEmpty()) {
                // A grey button always has its reason; of the missing ones only those that the player may need.
                if (deed.wheel.length == 0 || button(buttons, deed) != null || NAMED_ABSENT.contains(deed)) {
                    cannot.add(deed.id + " (" + why + ")");
                }
            } else if (deed.wheel.length > 0 || deed == Deed.LOOK) {
                can.add(deed.id);
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add("Сейчас можно: " + (can.isEmpty() ? "ничего из поручений" : String.join(", ", can)) + ".");
        if (!cannot.isEmpty()) {
            lines.add("Сейчас нельзя: " + String.join(", ", cannot) + ".");
        }
        if (!answers.isEmpty()) {
            lines.add("Боря ждёт ответа игрока. Варианты для ответить_на_вопрос: " + String.join(", ", answers) + ".");
        }
        Confirm.Ask asked = Confirm.now(player.getUUID(), player.level().getServer().getTickCount());
        if (asked != null) {
            lines.add("Боря спросил и ждёт " + (asked.alone() == null ? "«да» или «нет»" : "«да», «нет» или «сам» — сходить без игрока") + " (подтвердить): " + asked.question());
        }
        if (FriendModules.inBoat(borya)) {
            lines.add("Боря сидит в лодке" + (player.getVehicle() == borya.getVehicle() ? " вместе с игроком." : ", игрока в ней нет."));
        }
        String refused = borya.refusals().words(borya.level().getGameTime());
        if (!refused.isEmpty()) {
            lines.add("Недавно не вышло: " + refused + ".");
        }
        if (borya.switched(Wheel.FOLLOWS)) {
            lines.add(borya.calledBy(player) ? "Боря уже ходит за игроком следом." : "Боря сейчас ходит следом за другим игроком.");
        }
        String craft = CraftDeeds.order(borya);
        if (!craft.isEmpty()) {
            lines.add(craft);
        }
        Errand errand = borya.errand();
        if (errand != null) {
            ServerPlayer other = errand.whose.equals(player.getUUID()) ? null : player.level().getServer().getPlayerList().getPlayer(errand.whose);
            lines.add("Поручение игрока" + (other == null ? "" : " " + other.getName().getString()) + " сейчас: Боря " + errand.kind.word + (errand.what.isEmpty() ? "" : " (" + errand.what + ")") + ", взято " + errand.taken + ".");
        } else if (borya.waits()) {
            lines.add("Боря стоит и ждёт на месте, как просил игрок.");
        }
        return String.join("\n", lines);
    }

    static String remembered(ServerPlayer player, BoryaEntity borya) {
        List<String> lines = new ArrayList<>();
        for (Memories.Memory m : mine(player, borya)) {
            lines.add(line(m));
        }
        String talks = borya.talks().of(player.getUUID()).summary;
        if (!talks.isEmpty()) {
            lines.add(TALKS + talks);
        }
        return lines.isEmpty() ? "" : "Что Боря помнит:\n" + String.join("\n", lines);
    }

    private static List<Memories.Memory> mine(ServerPlayer player, BoryaEntity borya) {
        return borya.memories().all().stream().filter(m -> m.player() == null || m.player().equals(player.getUUID())).toList();
    }

    private static String line(Memories.Memory m) {
        return "№" + m.id() + " " + m.kind().word + ": " + m.text();
    }

    /** A shake of the head goes with a refusal and a nod with a yes; mere talk needs neither. */
    static Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        Outcome outcome = performs(player, borya, deed, reply, moment);
        if (!outcome.done()) {
            borya.startGesture(BoryaGesture.SHAKE);
        } else if (!WORDLESS.contains(deed)) {
            borya.startGesture(BoryaGesture.NOD);
        }
        return outcome;
    }

    private static Outcome performs(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        Reply.Call call = reply.call();
        doing = deed;
        doer = borya;
        String denied = Rights.denied(player, borya, deed);
        if (!denied.isEmpty()) {
            ServerPlayer other = Rights.disturbs(player, borya);
            return denied.equals(Rights.FOR_ANOTHER) && other != null ? BoryaChat.busy(player, borya, other)
                : refuse(player, borya, denied.equals(Rights.HOST_DECIDES) ? "Это пусть хозяин мира решает." : "Не могу, я сейчас с другим иду.", "Не сделано: " + denied);
        }
        boolean together = player.getVehicle() == borya.getVehicle();
        if (FriendModules.inBoat(borya) && ON_FOOT.contains(deed) && !(together && deed == Deed.COME) && !FriendModules.leavesBoat(borya, !together)) {
            return refuse(player, borya, "Кругом вода! Причалим — сделаю.", "Не сделано: Боря в лодке, берега рядом нет");
        }
        if (BACK.contains(deed)) {
            borya.mine().self().calledBack(borya);
        }
        switch (deed) {
            case AREA, WEAR, TAKE_OFF, HOLD, EMPTY_HAND, LOOKS, SETTING, SKILL, BED, CONFIRM:
                return MoreDeeds.perform(player, borya, deed, reply, moment);
            case PLACE, LEAD_TO, FORGET_PLACE, DREAM, DREAM_DONE, PACT, BET, FISH:
                return LifeDeeds.perform(player, borya, deed, reply, moment);
            case UNDO, REPLACE, SAMPLE, BUILD_SAMPLE, TEACH, GO_ON_LIKE:
                return PlanDeeds.perform(player, borya, deed, reply, moment);
            case MAKE, YOUR_CHEST, NOT_YOUR_CHEST, STASH:
                return CraftDeeds.perform(player, borya, deed, reply, moment);
            case CHECK_CHEST, SORT, FARM, DIG, FIND_ANIMALS, HUNT:
                return WorkDeeds.perform(player, borya, deed, reply, moment);
            case FIND_BOOK, LABEL, REPAIR, SUPPER, BEES:
                return HomeDeeds.perform(player, borya, deed, reply, moment);
            case SELL, BUY:
                return TradeDeeds.perform(player, borya, deed, reply);
            case OTHER_WORLD:
                return otherWorld(player, borya, reply);
            case NEXT:
                return say(player, borya, Quest.says(borya, player), Quest.facts(borya, player));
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
                String talks = borya.talks().of(player.getUUID()).summary;
                Outcome shown = say(player, borya, all.isEmpty() && talks.isEmpty() ? "Пока ничего такого не запомнил." : "Вот что помню.", deed.event);
                all.forEach(m -> BoryaChat.tell(player, line(m)));
                if (!talks.isEmpty()) {
                    BoryaChat.tell(player, TALKS + talks);
                }
                return shown;
            case FORGET_TALK:
            case BYE:
                return say(player, borya, reply.text().isEmpty() ? "Ладно." : reply.text(), deed.event);
            case WOOD:
                return wood(player, borya, reply, moment);
            case MINE:
                return intoMine(player, borya, reply);
            case GATHER:
                return gather(player, borya, reply, moment);
            case TAKE:
                boolean lies = Errands.gift(player, borya);
                return say(player, borya, lies ? spoken(reply, "Иду!") : "Давай, кидай. Жду.", lies ? deed.event : "Боря ждёт, пока игрок бросит вещь");
            case COME:
                return walk(player, borya, Errand.Kind.COME, player.blockPosition(), spoken(reply, "Иду."), deed.event);
            case FOLLOW:
                if (borya.switched(Wheel.FOLLOWS) && borya.calledBy(player)) {
                    return say(player, borya, spoken(reply, "Да я и так за тобой."), "Боря и так ходит за игроком");
                }
                return pressButton(player, borya, deed, reply);
            case OUR_HOME:
                Outcome home = pressButton(player, borya, deed, reply);
                boolean asks = borya.home().question(borya.level().getGameTime()) != HomeMemory.Question.NO;
                return asks ? new Outcome(home.said(), "Боря спросил, переезд это или времянка") : home;
            case FORGET_HOME:
                if (borya.home().home() == null) {
                    return say(player, borya, "А у нас и нет дома.", "Дома и так не было");
                }
                return MoreDeeds.ask(player, borya, "Точно забыть, где наш дом?", () -> {
                    borya.home().forgets();
                    return say(player, borya, "Ладно, забыл, где наш дом.", deed.event);
                });
            case WAIT:
                borya.flip(Wheel.FOLLOWS, false);
                borya.errand(null);
                borya.waitsTo(borya.level().getGameTime() + WAITS);
                return say(player, borya, spoken(reply, "Ладно, жду тут."), deed.event);
            case GO_THERE:
                return goThere(player, borya, reply, moment);
            case GIVE:
                return Errands.give(player, borya, call.choice(), call.number())
                    ? say(player, borya, spoken(reply, "Сейчас отдам."), deed.event)
                    : refuse(player, borya, "Нет у меня такого в мешке.", "Отдавать нечего: такого в мешке нет");
            case TO_CHEST:
                return toChest(player, borya, reply, moment);
            case PLANT:
                return plant(player, borya, reply, moment);
            case STOP_ERRAND:
                String stopped = stop(player, borya, false);
                return new Outcome(borya.bubble().lastAccepted(), stopped);
            case CLEARING:
                return clearing(player, borya, reply);
            case SHOW:
                return show(player, borya, call.choice());
            case GESTURE:
                Gesture gesture = Gesture.of(call.choice());
                if (gesture == null) {
                    return cannot(player, borya, "такого жеста он не знает");
                }
                borya.askedGesture(gesture);
                return say(player, borya, reply.text(), deed.event + ": " + gesture.id);
            case REMIND:
                return remind(player, borya, call);
            case GAME:
                return game(player, borya, call);
            case ANSWER:
                return ANSWERS.contains(call.choice()) ? press(player, borya, deed, call.choice(), reply.text()) : cannot(player, borya, "непонятно, что ответить");
            default:
                return pressButton(player, borya, deed, reply);
        }
    }

    private static Outcome otherWorld(ServerPlayer player, BoryaEntity borya, Reply reply) {
        if (!OtherWorld.top(borya.level())) {
            return say(player, borya, spoken(reply, "Да я и так с тобой."), "Боря уже в другом мире вместе с игроком");
        }
        if (!borya.switched(Wheel.FOLLOWS) || !borya.calledBy(player)) {
            Outcome went = pressButton(player, borya, Deed.FOLLOW, reply);
            if (!borya.switched(Wheel.FOLLOWS)) {
                return went;
            }
            borya.otherWorld().joins(player);
            return new Outcome(went.said(), Deed.OTHER_WORLD.event);
        }
        borya.otherWorld().joins(player);
        return say(player, borya, spoken(reply, "Ладно… Страшно, но пойду. Ты первый."), Deed.OTHER_WORLD.event);
    }

    private static Outcome pressButton(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply) {
        List<WheelShow.Answer> buttons = Wheel.answer(player, borya, null);
        WheelShow.Answer button = button(buttons, deed);
        return button == null ? cannot(player, borya, whyNot(borya, deed, buttons)) : press(player, borya, deed, button.id(), reply.text());
    }

    /**
     * «Иду» waits until he sees the road. It is said at once when he already knows what is wrong and the model has read it,
     * and when something more important keeps him from going now.
     */
    private static Outcome walk(ServerPlayer player, BoryaEntity borya, Errand.Kind kind, BlockPos place, String said, String event) {
        Task now = borya.tasks().current();
        boolean atOnce = borya.hitch().reason(borya.level().getGameTime()) != null || player.distanceTo(borya) > DoesErrand.YOU_FAR
            || now != null && now.rank() > DoesErrand.RANK;
        Errands.walk(player, borya, kind, place, atOnce ? "" : said);
        return atOnce ? say(player, borya, said, event) : new Outcome("", event);
    }

    static String spoken(Reply reply, String usual) {
        return !reply.text().isEmpty() ? reply.text() : doer == null ? usual : doer.life().nature.tone(usual, doer.getRandom());
    }

    static Outcome noHome(ServerPlayer player, BoryaEntity borya) {
        return refuse(player, borya, "А где наш дом? Я ещё не знаю.", "Не сделано: дома нет");
    }

    private static Outcome gather(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        Reply.Call call = reply.call();
        BlockPos place = moment.place(call.place(), borya);
        if (place == null) {
            return noHome(player, borya);
        }
        boolean keep = call.text().toLowerCase(java.util.Locale.ROOT).contains("себе");
        String why = Errands.gather(player, borya, call.choice(), call.number(), place,
            moment.radius() > 0 ? moment.radius() : call.place().isEmpty() ? Errand.FAR : Errand.RADIUS, keep);
        if (!why.isEmpty()) {
            return refuse(player, borya, why, "Боря не пошёл: " + why);
        }
        Outcome outcome = say(player, borya, spoken(reply, "Иду."), Deed.GATHER.event + ": " + (call.choice().isEmpty() ? Things.ALL : call.choice()));
        BoryaChat.buttons(player, BoryaChat.STOP, BoryaChat.WHERE);
        return outcome;
    }

    private static Outcome goThere(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        BlockPos place = moment.place(reply.call().place().isEmpty() ? Moment.LOOK : reply.call().place(), borya);
        if (place == null) {
            return noHome(player, borya);
        }
        borya.flip(Wheel.FOLLOWS, false);
        Marks.show(player, List.of(place));
        return walk(player, borya, Errand.Kind.GO, place, spoken(reply, "Иду туда."), Deed.GO_THERE.event);
    }

    private static Outcome toChest(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        BlockPos place = moment.place(reply.call().place(), borya);
        if (place == null) {
            return noHome(player, borya);
        }
        if (!place.closerToCenterThan(player.position(), DoesErrand.YOU_FAR)) {
            return refuse(player, borya, "Далеко. Пошли вместе, отведу.", "Не сделано: место дальше 64 блоков, туда можно только отвести игрока");
        }
        if (Errands.chest(borya.level(), place) == null) {
            Set<Item> things = new HashSet<>();
            for (int slot = 0; slot < borya.bag().getContainerSize(); slot++) {
                ItemStack one = borya.bag().getItem(slot);
                if (!one.isEmpty() && Errands.mayGive(reply.call().choice()).test(one)) {
                    things.add(one.getItem());
                }
            }
            if (CarriesHome.asks(borya, things)) {
                borya.flip(Wheel.FOLLOWS, false);
                borya.waitsTo(0L);
                return say(player, borya, "Сундука рядом нет. Отнесу домой, а надо будет — сундук сам сделаю.", "Боря понёс вещи домой, в сундук; если сундука нет, он его сделает");
            }
        }
        String why = Errands.toChest(player, borya, reply.call().choice(), reply.call().number(), place);
        return why.isEmpty() ? say(player, borya, spoken(reply, "Сейчас отнесу."), Deed.TO_CHEST.event) : refuse(player, borya, why, "Боря не понёс: " + why);
    }

    private static Outcome plant(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        BlockPos place = moment.place(reply.call().place(), borya);
        if (place == null) {
            return noHome(player, borya);
        }
        String what = reply.call().choice().isEmpty() ? "саженцы" : reply.call().choice();
        if (!Errands.hasSapling(borya, what)) {
            return refuse(player, borya, "Саженцев у меня нет. Дашь?", "Сажать нечего: саженцев нет");
        }
        Errands.plant(player, borya, what, reply.call().number(), place);
        return say(player, borya, spoken(reply, "Сейчас посажу."), Deed.PLANT.event);
    }

    /** He turns to it, points with a paw, and sparks mark the place for the player. */
    static Outcome show(ServerPlayer player, BoryaEntity borya, String what) {
        BlockPos found = find(borya, what);
        if (found == null) {
            return refuse(player, borya, "Не знаю, где это. Посмотри туда или отведи меня.", "Боря не знает, где это: место надо показать взглядом или назвать запомненное");
        }
        Vec3 point = found.getCenter();
        borya.eyes().lookHead(point, POINTS);
        borya.startGesture(BoryaGesture.POINT);
        if (what.isEmpty() && borya.errand() != null) {
            Errands.mark(player, borya);
        } else {
            Marks.show(player, List.of(found));
        }
        String side = Surroundings.side(player.position(), player.getYHeadRot(), point);
        String words = "Вон там, " + (side.equals("впереди") ? "прямо перед тобой" : side + " от тебя") + ". Блоков " + Math.round(player.position().distanceTo(point)) + ".";
        return say(player, borya, words, Deed.SHOW.event);
    }

    private static BlockPos find(BoryaEntity borya, String what) {
        String word = what.toLowerCase(java.util.Locale.ROOT);
        Request wood = borya.firewood();
        if (word.isEmpty()) {
            return borya.errand() != null ? borya.errand().place : wood == null ? null : wood.tree != null ? wood.tree : wood.area;
        }
        if (word.startsWith("дом")) {
            HomeMemory.Home home = borya.home().home();
            return home == null ? null : HomeMemory.floor(borya.level(), home, borya.getBbHeight());
        }
        if (word.startsWith("сундук")) {
            return Errands.chest(borya.level(), borya.blockPosition());
        }
        return borya.level().getEntities(borya, borya.getBoundingBox().inflate(Errand.FAR), e -> e.isAlive() && !e.isInvisible() && (
                e instanceof ItemEntity lying ? Things.filter(what).test(lying.getItem())
                    : e instanceof LivingEntity && Things.named(what, e.getName().getString())
            )).stream()
            .min(Comparator.comparingDouble(borya::distanceToSqr)).map(Entity::blockPosition).orElse(null);
    }

    private static Outcome remind(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        if (call.number() <= 0 || call.number() > REMIND_MOST) {
            return say(player, borya, "Через сколько минут напомнить?", "Напоминание не записано: непонятно, когда");
        }
        String text = ChatText.shorten(call.text(), Reminders.LONGEST);
        if (text.isEmpty()) {
            return say(player, borya, "А о чём напомнить?", "Напоминание не записано: непонятно, о чём");
        }
        return borya.reminders().add(player.getUUID(), text, call.number(), borya.level().getGameTime())
            ? say(player, borya, "Напомню. Минут через " + call.number() + ".", Deed.REMIND.event + " через " + call.number() + " мин: " + text)
            : say(player, borya, "У меня уже десять напоминаний. Хватит пока.", "Напоминание не записано: их уже слишком много");
    }

    /** The game throws the dice, not the model. */
    private static Outcome game(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        String played = Lot.play(call.choice(), call.number(), borya.getRandom()::nextInt);
        if (played.isEmpty()) {
            return say(player, borya, "Монетка, кубик или камень-ножницы?", "Боря ждёт, во что играть");
        }
        borya.swing(InteractionHand.MAIN_HAND);
        return say(player, borya, played, "Выпало: " + played);
    }

    static boolean may(ServerPlayer player, BoryaEntity borya, Deed deed) {
        WheelShow.Answer button = button(Wheel.answer(player, borya, null), deed);
        return button != null && button.may();
    }

    /** The first usable button of the deed, or a grey one that explains the refusal. */
    private static WheelShow.Answer button(List<WheelShow.Answer> buttons, Deed deed) {
        WheelShow.Answer grey = null;
        for (String id : deed.wheel) {
            String exact = deed == Deed.MINE ? id + ":все" : id;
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

    /** The wheel knows three kinds of trips, in words the player may ask for any ore and any number. */
    private static Outcome intoMine(ServerPlayer player, BoryaEntity borya, Reply reply) {
        WheelShow.Answer button = button(Wheel.answer(player, borya, null), Deed.MINE);
        if (button == null || !button.may()) {
            return cannot(player, borya, button == null ? absent(Deed.MINE) : button.whySo());
        }
        OwnMine.Goal goal = OwnMine.Goal.of(reply.call().choice());
        if (!OwnMine.skilled(goal)) {
            return cannot(player, borya, "для этой руды нужен навык кирки получше, он открывается в окне навыков (клавиша K)");
        }
        int number = Math.clamp(reply.call().number(), 0, OwnMine.MOST);
        int before = borya.bubble().accepted();
        borya.waitsTo(0L);
        Wheel.inMineBegan(player, borya, goal, number);
        boolean went = borya.ownMine().inTrip() || borya.ownMine().preparing();
        McFriend.LOGGER.info("Чат: «{}» — {}, {} ({})", Deed.MINE.id, went ? "сделано" : "отказ", goal.word, number);
        String event = went ? Deed.MINE.event + ": " + goal.word + (number > 0 ? ", блоков " + number : "") : "Боря отказался: его кирка эту руду не возьмёт";
        return borya.bubble().accepted() != before ? new Outcome(borya.bubble().lastAccepted(), event) : say(player, borya, spoken(reply, "Сейчас схожу."), event);
    }

    static Outcome press(ServerPlayer player, BoryaEntity borya, Deed deed, String id, String words) {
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
        if (spoke) {
            refused(borya, why.isEmpty() ? borya.bubble().lastAccepted() : why);
            return new Outcome(borya.bubble().lastAccepted(), event, false);
        }
        return cannot(player, borya, why.isEmpty() ? occupied(borya) : why);
    }

    /** For a refusal without a reason of its own: what keeps him now. */
    private static String occupied(BoryaEntity borya) {
        return borya.tasks().withoutDoes() ? "сейчас не получится, попроси ещё раз через минуту" : "сейчас он занят: " + borya.tasks().current().name() + ". Скажи «Боря, стоп» и попроси снова";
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

    /** The place and what to do there, for a request that has already begun too. */
    private static void area(Request order, Reply.Call call, BlockPos place, int radius) {
        String how = call.text().toLowerCase(java.util.Locale.ROOT);
        order.area = place;
        order.areaRadius = radius > 0 ? radius : how.contains("одн") ? SINGLE_RADIUS : how.contains("рощ") ? GROVE_RADIUS : AREA_RADIUS;
        order.single = how.contains("одн");
        order.saplings = how.contains("сажен");
        order.areaSaid = false;
        order.far = false;
        if (order.howMany > 0 && call.number() <= 0) {
            order.howMany = AREA_ALL;
        }
    }

    private static Outcome wood(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        String how = reply.call().text().toLowerCase(java.util.Locale.ROOT);
        // «This tree» and «that grove» are shown with the look even when the model has left the place out.
        String word = reply.call().place();
        if (word.isEmpty()) {
            word = how.contains("одн") || how.contains("рощ") ? Moment.LOOK : how.contains("сажен") ? Moment.PLAYER : "";
        }
        BlockPos place = word.isEmpty() ? null : moment.place(word, borya);
        if (!word.isEmpty() && place == null) {
            return noHome(player, borya);
        }
        int logs = Math.max(0, reply.call().number());
        String kind = ChatText.wood(reply.call().choice());
        Request now = borya.firewood();
        boolean busy = now != null && now.go2() && !now.oneself && !now.help;
        int total = busy ? Math.max(now.exact, now.howMany) + logs : logs;
        WheelShow.Answer button = button(Wheel.answer(player, borya, null), Deed.WOOD);
        if (!busy && (button == null || !button.may())) {
            return cannot(player, borya, button == null ? absent(Deed.WOOD) : button.whySo());
        }
        if (logs > 0) {
            String objection = WoodOrder.objection(Axes.can(), Axes.tierBy(borya), total);
            if (!objection.isEmpty()) {
                return refuse(player, borya, objection, "Боря не взялся за точное число и ждёт решения игрока");
            }
        }
        if (busy && logs > 0) {
            now.exact = total;
            now.howMany = total;
            now.youDat = -1;
            if (place != null) {
                area(now, reply.call(), place, moment.radius());
            }
            return say(player, borya, "Хорошо, всего будет " + total + ".", "Цель рубки теперь " + total);
        }
        if (busy && place != null) {
            area(now, reply.call(), place, moment.radius());
            return say(player, borya, "Хорошо, это дерево добью и туда.", "Боря дорубит дерево и перейдёт на показанный участок");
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
        if (place != null) {
            area(began, reply.call(), place, moment.radius());
        }
        BoryaChat.buttons(player, BoryaChat.STOP, BoryaChat.WHERE);
        return new Outcome(outcome.said(), Deed.WOOD.event + (logs > 0 ? ", ровно " + logs : "") + (kind.isEmpty() ? "" : ", порода: " + ChatText.woodWord(kind))
            + (place == null ? "" : ", только на показанном месте"));
    }

    /** The area is chosen with the tape, here the work can only be stopped, begun again or given up. */
    private static Outcome clearing(ServerPlayer player, BoryaEntity borya, Reply reply) {
        String choice = reply.call().choice().toLowerCase(java.util.Locale.ROOT);
        String action = choice.startsWith("прод") ? TapeServer.RESUME : choice.startsWith("брос") ? TapeServer.CANCEL : TapeServer.PAUSE;
        if (!TapeServer.change(player, borya, action)) {
            return cannot(player, borya, "участка сейчас нет. Покажи место и скажи размер или выдели рулеткой");
        }
        return switch (action) {
            case TapeServer.RESUME -> say(player, borya, spoken(reply, "Ладно, продолжаю."), "Боря продолжит работу на участке");
            case TapeServer.CANCEL -> say(player, borya, spoken(reply, "Ладно, бросил участок."), "Боря бросил участок");
            default -> say(player, borya, spoken(reply, "Ладно, пока перерыв."), "Работа на участке на паузе");
        };
    }

    /** Some deed for the player is still going on, so the next one has to wait. */
    static boolean busy(BoryaEntity borya) {
        Request wood = borya.firewood();
        return borya.errand() != null || borya.life().dig != null || borya.life().hunt != null || borya.life().trade != null && !borya.life().trade.waits || borya.life().craft != null && !borya.life().craft.waits() || borya.life().stash != null || wood != null && wood.go2() && !wood.oneself || borya.ownMine().inTrip() || borya.ownMine().preparing()
            || borya.clearing() != null && !borya.clearing().paused || borya.life().plan != null && !borya.life().plan.paused || borya.foundFood() != null || borya.tasks().current() instanceof LeadHome;
    }

    /** «Стоп» works without the model and the network. */
    static String stop(ServerPlayer player, BoryaEntity borya, boolean waited) {
        ServerPlayer other = Rights.disturbs(player, borya);
        if (other != null) {
            return BoryaChat.busy(player, borya, other).event();
        }
        borya.hitch().gone();
        borya.life().bet.rests();
        if (borya.errand() != null) {
            Errand left = borya.errand();
            borya.errand(null);
            boolean holds = !left.got.isEmpty() && left.kind != Errand.Kind.GIFT;
            BoryaChat.speak(player, borya, holds ? "Ладно, бросил. Что собрал — у меня." : "Ладно, бросил.");
            return Deed.STOP_ERRAND.event;
        }
        borya.life().chores.clear();
        if (borya.mine().self().calledBack(borya)) {
            BoryaChat.speak(player, borya, "Ладно, хватит на сегодня.");
            return Deed.STOP_TRAIN.event;
        }
        if (WorkDeeds.stops(borya)) {
            BoryaChat.speak(player, borya, "Ладно, бросил. Что добыл — у меня.");
            return Deed.STOP_ERRAND.event;
        }
        if (borya.life().fishes || borya.tasks().current() instanceof Fishing) {
            borya.life().fishes = false;
            borya.tasks().interrupted(borya, "игрок попросил");
            BoryaChat.speak(player, borya, "Ладно, сматываю удочку.");
            return "Боря закончил рыбачить";
        }
        if (CraftDeeds.mayReplace(player, borya) && CraftDeeds.cancel(borya)) {
            BoryaChat.speak(player, borya, "Ладно, не делаю. Материалы у меня.");
            return "Боря бросил мастерить, материалы у него";
        }
        if (borya.waits()) {
            borya.waitsTo(0L);
            BoryaChat.speak(player, borya, "Ладно, больше не жду.");
            return "Боря больше не ждёт на месте";
        }
        if ((borya.tasks().current() instanceof ClearsArea || borya.tasks().current() instanceof BuildsPlan) && TapeServer.change(player, borya, TapeServer.PAUSE)) {
            BoryaChat.speak(player, borya, "Ладно, участок подождёт. Продолжить можно в рулетке.");
            return "Работа на участке на паузе";
        }
        if (borya.tasks().current() instanceof Task own && own.ownWork(borya)) {
            borya.rest();
            BoryaChat.speak(player, borya, "Ладно, бросил. Сегодня больше не буду.");
            return Deed.REST.event;
        }
        List<WheelShow.Answer> buttons = Wheel.answer(player, borya, null);
        List<Deed> stops = new ArrayList<>();
        for (Deed deed : List.of(Deed.STOP_WOOD, Deed.STOP_MINE, Deed.STOP_GUIDE)) {
            WheelShow.Answer button = button(buttons, deed);
            if (button != null && button.may()) {
                stops.add(deed);
            }
        }
        if (stops.isEmpty() && button(buttons, Deed.STAY) instanceof WheelShow.Answer stay && stay.may()) {
            stops.add(Deed.STAY);
        }

        if (stops.size() > 1) {
            BoryaChat.speak(player, borya, "Что бросить: рубку, шахту или дорогу домой?");
            return "Боря спросил, какое дело остановить";
        }
        if (stops.size() == 1) {
            Deed deed = stops.get(0);
            return press(player, borya, deed, button(buttons, deed).id(), deed == Deed.STAY ? "Ладно, стою." : "").event();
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
            return cannot(player, borya, "непонятно, что запомнить");
        }
        String text = ChatText.shorten(call.text(), Memories.LONGEST);
        return switch (borya.memories().remember(player.getUUID(), text, ChatText.wood(call.choice()), borya.level().getGameTime())) {
            case YES -> say(player, borya, "Запомнил: " + text, "Записано в память");
            case ALREADY -> say(player, borya, "Это я и так помню.", "Такая запись уже была");
            case FULL -> say(player, borya, "Больше в голову не лезет. Скажи, что забыть.", "Память полна, ничего не записано");
        };
    }

    private static Outcome forget(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        Memories.Memory gone = borya.memories().forget(call.number(), call.text().isEmpty() ? call.choice() : call.text(),
            m -> !Rights.guest(player) || m.player() == null || m.player().equals(player.getUUID()));
        boolean talked = BoryaChat.forget(player, borya, call.text().isEmpty() ? call.choice() : call.text());
        return gone != null ? say(player, borya, "Забыл: " + gone.text(), "Запись удалена")
            : talked ? say(player, borya, "Всё, об этом больше не помню.", "Боря забыл, что об этом говорили")
            : say(player, borya, "Не пойму, что забыть. Спроси, что я помню.", "Ничего не забыто");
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

    /** He says no: the reason stays in the list of refusals. */
    static Outcome refuse(ServerPlayer player, BoryaEntity borya, String text, String event) {
        refused(borya, event.replaceFirst("^[^:]*: ", ""));
        BoryaChat.speak(player, borya, text);
        return new Outcome(text, event, false);
    }

    private static void refused(BoryaEntity borya, String why) {
        borya.refusals().add(doing.id, why, borya.level().getGameTime());
    }

    static Outcome say(ServerPlayer player, BoryaEntity borya, String text, String event) {
        BoryaChat.speak(player, borya, text);
        return new Outcome(text, event);
    }

    static Outcome cannot(ServerPlayer player, BoryaEntity borya, String why) {
        refused(borya, why);
        BoryaChat.tell(player, "Боря не может: " + why);
        return new Outcome("", "Не сделано: " + why, false);
    }

    private static String absent(Deed deed) {
        return switch (deed) {
            case STAY -> "он и так не идёт за тобой, а вдали от дома его можно только отправить домой";
            case HOME -> "дома нет: скажи ему «тут наш дом» там, где живёшь";
            case GUIDE -> "дома нет, он рядом или Боря занят другим";
            case STOP_GUIDE -> "он никуда не ведёт";
            case STOP_WOOD -> "он сейчас не рубит";
            case STOP_MINE -> "он сейчас не в шахте";
            case TRAIN -> "навык боя не открыт, он открывается в окне навыков (клавиша K)";
            case STOP_TRAIN -> "он сейчас не тренируется";
            case LEAVE_BOAT -> "он не в лодке";
            case MINE -> "сам ходить в шахту он ещё не научился, это открывается в окне навыков (клавиша K)";
            case OUR_HOME -> "это место уже дом, или тут не обычный мир";
            case GIVE_ORE -> "руду он отдаёт только в шахте";
            default -> "сейчас не получится";
        };
    }
}
