package net.donila.friend.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import net.donila.friend.errand.Gesture;
import net.donila.friend.errand.Moment;

/** Everything the model may ask Borya to do. {@code wheel} lists the wheel buttons behind the deed, first usable wins. */
public enum Deed {
    /** Chosen when there is nothing to do: without this choice the model promises a deed in words and does not call it. */
    TALK("просто_сказать", ""),
    FOLLOW("идти_за_игроком", "Боря пошёл за игроком", "иди"),
    STAY("не_ходить_за_игроком", "Боря больше не идёт за игроком", "не_ходи"),
    HOME("идти_домой", "Боря пошёл домой", "домой"),
    GUIDE("проводить_игрока_домой", "Боря ведёт игрока домой", "вести_домой"),
    STOP_GUIDE("хватит_вести", "Боря перестал вести", "хватит_вести"),
    FOOD("искать_еду", "Боря пошёл искать еду", "еды"),
    WOOD("рубить_дерево", "Боря взялся рубить", "дерево"),
    STOP_WOOD("хватит_рубить", "Боря заканчивает рубку", "дрова_хватит", "дрова_не_надо"),
    MINE("идти_в_шахту", "Боря взялся за шахту", "в_шахту"),
    STOP_MINE("хватит_копать", "Боря сворачивает шахту", "шахта_хватит", "шахта_отмена"),
    GIVE_ORE("отдать_руду", "Боря отдаёт руду", "отдай_руду"),
    GARDEN("работать_на_грядках", "Боря пошёл на грядки", "грядки"),
    ANIMALS("кормить_зверей", "Боря пошёл кормить зверей", "звери"),
    OUR_HOME("тут_наш_дом", "Боря запомнил дом", "наш_дом"),
    FORGET_HOME("забыть_дом", "Боря забыл, где дом"),
    ANSWER("ответить_на_вопрос", "Боря получил ответ"),
    GATHER("подобрать_вещи", "Боря пошёл подбирать вещи"),
    TAKE("взять_брошенное", "Боря пошёл за тем, что бросил игрок"),
    COME("подойти", "Боря подходит к игроку"),
    WAIT("ждать_здесь", "Боря ждёт на месте"),
    GO_THERE("пойти_туда", "Боря пошёл, куда показали"),
    GIVE("отдать_вещи", "Боря несёт вещи игроку"),
    TO_CHEST("отнести_в_сундук", "Боря понёс вещи в сундук"),
    PLANT("посадить_саженцы", "Боря пошёл сажать саженцы"),
    STOP_ERRAND("отменить_поручение", "Боря бросил поручение"),
    CLEARING("участок_рулетки", ""),
    SHOW("показать_где", "Боря показал, где это"),
    GESTURE("показать_жест", "Боря показал жест"),
    REMIND("напомнить", "Боря напомнит"),
    GAME("бросить_жребий", ""),
    REST("бросить_своё_дело", "Боря бросил своё дело и сегодня сам ничего не начнёт"),
    OWN_WORK("заняться_своим_делом", "Боре разрешили заниматься своими делами"),
    REMEMBER("запомнить", ""),
    FORGET("забыть", ""),
    BAN_WOOD("запретить_рубить", ""),
    SHOW_MEMORY("показать_память", "Боря показал, что помнит"),
    FORGET_TALK("забыть_разговор", ""),
    LOOK("посмотреть", ""),
    BYE("закончить_разговор", "Разговор закончен");

    public final String id;
    public final String event;
    public final String[] wheel;

    Deed(String id, String event, String... wheel) {
        this.id = id;
        this.event = event;
        this.wheel = wheel;
    }

    public static Deed of(String id) {
        for (Deed deed : values()) {
            if (deed.id.equals(id)) {
                return deed;
            }
        }
        return null;
    }

    /** One constant function: a list that changed from request to request would spoil the provider's cache. */
    public static JsonArray schema(boolean eyes) {
        JsonArray names = new JsonArray();
        for (Deed deed : values()) {
            if (deed != LOOK || eyes) {
                names.add(deed.id);
            }
        }

        JsonObject action = property("string", "Что сделать по просьбе игрока. Если просьбы нет или она невыполнима — просто_сказать.");
        action.add("enum", names);
        JsonObject properties = new JsonObject();
        properties.add("action", action);
        properties.add("number", property("integer",
            "Сколько брёвен для рубить_дерево, сколько блоков руды для идти_в_шахту, сколько вещей, через сколько минут напомнить или номер записи для забыть. Не указывай, если игрок не назвал число."));
        properties.add("choice", property("string",
            "Для рубить_дерево и запретить_рубить: порода. Для подобрать_вещи, отдать_вещи, отнести_в_сундук и посадить_саженцы: какие вещи — название из описания"
                + " или саженцы, брёвна, еда, семена, руда, инструменты, всё. Для показать_где: дом, сундук, вещь или кто. Для показать_жест: " + gestures()
                + ". Для бросить_жребий: монетка, кубик, камень, ножницы или бумага. Для идти_в_шахту: все, верх (уголь и железо), уголь, железо, золото, редстоун, лазурит или алмазы."
                + " Для участок_рулетки: пауза, продолжить или бросить. Для ответить_на_вопрос: ответ из списка в снимке. Для запретить_рубить место: см. text."));
        properties.add("text", property("string",
            "Для рубить_дерево: одно, если показали одно дерево; роща, если всю рощу; саженцы, если просят потом собрать и саженцы; можно через запятую."
                + " Для подобрать_вещи: себе, если Боря должен оставить их у себя. Для запомнить: что запомнить, одной фразой. Для напомнить: о чём. Для забыть: о чём."
                + " Для запретить_рубить: дом, здесь или везде." + (eyes ? " Для посмотреть: на что." : "")));
        JsonObject place = property("string",
            "Где это делать, если игрок назвал или показал место: рубить_дерево, подобрать_вещи, пойти_туда, отнести_в_сундук, посадить_саженцы. «Вот тут», «там», «вон те» — "
                + Moment.LOOK + ". «Около меня», «рядом со мной» — " + Moment.PLAYER + ". Место не названо — не указывай.");
        JsonArray places = new JsonArray();
        List.of(Moment.LOOK, Moment.PLAYER, Moment.BORYA, Moment.HOME).forEach(places::add);
        place.add("enum", places);
        properties.add("place", place);
        properties.add("say", property("string", "Что Боря говорит вслух: одна-две короткие фразы. Заполняй всегда."));
        JsonArray required = new JsonArray();
        required.add("action");
        required.add("say");
        JsonObject parameters = new JsonObject();
        parameters.addProperty("type", "object");
        parameters.add("properties", properties);
        parameters.add("required", required);
        JsonObject function = new JsonObject();
        function.addProperty("name", ChatApi.FUNCTION);
        function.addProperty("description", "Боря отвечает игроку и, если просят, выполняет одну просьбу.");
        function.add("parameters", parameters);
        JsonObject tool = new JsonObject();
        tool.addProperty("type", "function");
        tool.add("function", function);
        JsonArray tools = new JsonArray();
        tools.add(tool);
        return tools;
    }

    private static String gestures() {
        return Arrays.stream(Gesture.values()).map(one -> one.id).collect(Collectors.joining(", "));
    }

    private static JsonObject property(String type, String about) {
        JsonObject one = new JsonObject();
        one.addProperty("type", type);
        one.addProperty("description", about);
        return one;
    }
}
