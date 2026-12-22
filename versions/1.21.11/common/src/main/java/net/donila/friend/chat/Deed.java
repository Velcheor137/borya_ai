package net.donila.friend.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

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
    STOP_MINE("хватит_копать", "Боря сворачивает шахту", "шахта_хватит", "шахта_отмена_кирки", "шахта_отмена_дождя"),
    GIVE_ORE("отдать_руду", "Боря отдаёт руду", "отдай_руду"),
    GARDEN("работать_на_грядках", "Боря пошёл на грядки", "грядки"),
    ANIMALS("кормить_зверей", "Боря пошёл кормить зверей", "звери"),
    OUR_HOME("тут_наш_дом", "Боря запомнил дом", "наш_дом"),
    ANSWER("ответить_на_вопрос", "Боря получил ответ"),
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
        properties.add("number", property("integer", "Сколько брёвен для рубить_дерево или номер записи для забыть. Не указывай, если игрок не назвал число."));
        properties.add("choice", property("string",
            "Для рубить_дерево и запретить_рубить: порода. Для идти_в_шахту: все, верх или алмазы. Для ответить_на_вопрос: ответ из списка в снимке. Для запретить_рубить место: см. text."));
        properties.add("text", property("string",
            "Для запомнить: что запомнить, одной фразой. Для забыть: о чём. Для запретить_рубить: дом, здесь или везде." + (eyes ? " Для посмотреть: на что." : "")));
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

    private static JsonObject property(String type, String about) {
        JsonObject one = new JsonObject();
        one.addProperty("type", type);
        one.addProperty("description", about);
        return one;
    }
}
