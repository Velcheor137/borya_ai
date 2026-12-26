package net.donila.friend.chat;

import java.util.List;
import java.util.Locale;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.errand.Marks;
import net.donila.friend.errand.Moment;
import net.donila.friend.errand.Things;
import net.donila.friend.home.OwnChests;
import net.donila.friend.life.DigOrder;
import net.donila.friend.life.Farm;
import net.donila.friend.life.HuntOrder;
import net.donila.friend.tape.FarmOrders;
import net.donila.friend.task.DigSite;
import net.donila.friend.task.DigsForYou;
import net.donila.friend.tape.Area;
import net.donila.friend.task.FarmSite;
import net.donila.friend.task.HomeChests;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** His farm, digging on request, animals: work he goes away for. */
final class WorkDeeds {
    private static final int SHOWN = 1200;
    /** A place so near to the farm that it is meant for the farm to grow. */
    private static final int WIDER = 10;
    private static final int STACK = 64;
    private static final int MOST_ANIMALS = 16;
    private static final List<String> PETS = List.of("кот", "кош", "cat", "собак", "волк", "wolf", "dog", "лошад", "horse", "попуг", "parrot");
    private static final List<String> JOKES = List.of(
        "%s? Тебе заняться нечем, да?",
        "%s. Ага. А луну с неба не принести?",
        "%s? Я кот, а не сундук с сокровищами.",
        "Сбегаю за этим. Лет через сто. %s, ну надо же.",
        "%s? Подумал. Посмеялся. Нет."
    );

    private WorkDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        return switch (deed) {
            case CHECK_CHEST -> {
                if (OwnChests.of((ServerLevel)borya.level()).all().isEmpty()) {
                    yield Deeds.refuse(player, borya, "А у меня нет своего сундука. Подаришь?", "Не сделано: личного сундука у него нет");
                }
                borya.life().looksIntoChest = true;
                yield Deeds.say(player, borya, Deeds.spoken(reply, "О, гляну!"), deed.event);
            }
            case FARM -> farm(player, borya, reply, moment);
            case DIG -> dig(player, borya, reply);
            case FIND_ANIMALS -> {
                away(borya);
                borya.life().hunt = new HuntOrder(player.getUUID(), kind(reply.call().choice()), 0);
                yield Deeds.say(player, borya, Deeds.spoken(reply, "Сейчас поищу."), deed.event);
            }
            case HUNT -> hunt(player, borya, reply);
            case SORT -> sort(player, borya, reply);
            default -> throw new IllegalArgumentException(deed.name());
        };
    }

    /** He goes off alone, and nothing keeps him on the spot. */
    private static void away(BoryaEntity borya) {
        borya.flip(Wheel.FOLLOWS, false);
        borya.waitsTo(0L);
    }

    /** «Любых зверей» is no kind at all. */
    static String kind(String words) {
        String clean = words.toLowerCase(Locale.ROOT).strip();
        return clean.isEmpty() || List.of("люб", "звер", "живот", "все", "кого", "дич", "мяс").stream().anyMatch(clean::startsWith) ? "" : clean;
    }

    private static Area.Part around(Area.Part frame) {
        return new Area.Part(frame.x1() - WIDER / 2, frame.y1(), frame.z1() - WIDER / 2, frame.x2() + WIDER / 2, frame.y2(), frame.z2() + WIDER / 2);
    }

    private static Deeds.Outcome farm(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        ServerLevel world = (ServerLevel)borya.level();
        Farm farm = borya.life().farm;
        if (reply.call().choice().toLowerCase(Locale.ROOT).startsWith("брос")) {
            if (!farm.exists()) {
                return Deeds.refuse(player, borya, "Так у меня и нет фермы.", "Не сделано: фермы у него нет");
            }
            farm.gone();
            return Deeds.say(player, borya, Deeds.spoken(reply, "Ладно. Пусть стоит как есть."), "Боря больше не занимается своей фермой, грядки и забор остались");
        }
        if (!Farm.able()) {
            return Deeds.cannot(player, borya, "для своей фермы ему нужны навыки огорода и каменная мотыга, они открываются в окне навыков (клавиша K)");
        }
        boolean more = farm.plot(world) != null;
        BlockPos where = reply.call().place().isEmpty() ? moment.look() == null ? moment.player() : moment.look() : moment.place(reply.call().place(), borya);
        if (where == null) {
            return Deeds.noHome(player, borya);
        }
        boolean apart = reply.call().choice().toLowerCase(Locale.ROOT).startsWith("участ");
        Area.Part spot = Area.Part.of(where, where);
        Farm.Section own = more && !apart ? farm.touched(spot, WIDER) : null;
        // «Расширь ферму» from afar is about the farm, not about the place he stands at.
        boolean afar = own == null && more && !apart && reply.call().place().isEmpty();
        if (afar) {
            own = farm.section();
        }
        if (own != null) {
            Farm.Section section = own;
            // Right at the farm he has not said which way: a little to every side.
            Area.Part area = afar || own.plot().covers(where, 1) ? around(own.plot().frame()) : spot;
            FarmSite.Found wide = FarmSite.wider(world, farm, own, borya.home().home(), area);
            if (wide.plot() != null) {
                Marks.frame(player, List.of(wide.plot().frame()), SHOWN);
                return MoreDeeds.ask(player, borya, "Расширяю ферму вот так? " + FarmOrders.size(wide), () -> {
                    String wrong = FarmOrders.widens(player, borya, section, wide);
                    return wrong.isEmpty() ? Deeds.say(player, borya, "Ура! Ферма будет ещё больше!", "Боря взялся расширять свою ферму") : Deeds.refuse(player, borya, "Не, " + wrong + ".", "Не сделано: " + wrong);
                });
            }
            if (wide.at() != null) {
                Marks.frame(player, List.of(Area.Part.of(wide.at(), wide.at())), SHOWN);
            }
            return Deeds.refuse(player, borya, "Не расширить: " + wide.wrong() + "." + (wide.at() == null ? "" : " Вон там, я показал."), "Ферма не расширена: " + wide.wrong());
        }
        String no = more ? farm.noMore(where) : "";
        if (!no.isEmpty()) {
            return Deeds.refuse(player, borya, "Не, " + no + ".", "Не сделано: " + no + ". " + farm.words(world));
        }
        FarmSite.Found found = FarmSite.near(world, where, player.blockPosition(), borya.home().home(), null, more ? farm : null);
        if (found.plot() == null) {
            if (found.at() != null) {
                Marks.frame(player, List.of(Area.Part.of(found.at(), found.at())), SHOWN);
            }
            return Deeds.refuse(player, borya, "Тут не выйдет: " + found.wrong() + "." + (found.at() == null ? "" : " Вон там, я показал."),
                "Не сделано: для фермы нужна ровная земля, а тут " + found.wrong() + (found.at() == null ? "" : ", это место подсвечено игроку"));
        }
        Marks.frame(player, found.room() == null ? List.of(found.plot().frame()) : List.of(found.plot().frame(), found.room()), SHOWN);
        return MoreDeeds.ask(player, borya, more ? "Ещё один участок, вот тут?" : "Вот тут? Грядки, вода посередине и забор вокруг.", () -> {
            if (more && farm.plot(world) != null) {
                farm.adds(world, found.plot(), found.room());
                away(borya);
                return Deeds.say(player, borya, "Ура! Ферма будет ещё больше!", "Боря взялся делать ещё один участок своей фермы");
            }
            farm.begin(world, found.plot(), found.room());
            away(borya);
            return Deeds.say(player, borya, "Ура, моя ферма! Пойду размечать.", "Боря взялся делать свою ферму");
        });
    }

    private static Deeds.Outcome dig(ServerPlayer player, BoryaEntity borya, Reply reply) {
        String words = reply.call().choice();
        Item item = ItemNames.find(words, one -> DigSite.rare(one) || !DigSite.sources(one).isEmpty());
        if (item == null) {
            String group = Things.group(words);
            return group.equals("руда") || words.toLowerCase(Locale.ROOT).startsWith("руд") ? Deeds.refuse(player, borya, "За рудой это в шахту. Сходить?", "Не сделано: за рудой ходят в шахту, это идти_в_шахту")
                : Deeds.refuse(player, borya, "Такое не копают. Или я не понял что.", "Не сделано: «" + words + "» не накопать, это или руда (идти_в_шахту), или дерево (рубить_дерево), или вещь (сделать_вещь)");
        }
        String name = ItemNames.name(item);
        if (DigSite.rare(item)) {
            return Deeds.refuse(player, borya, String.format(JOKES.get(borya.getRandom().nextInt(JOKES.size())), name), "Боря отшутился и не пошёл: " + name + " слишком редкое, чтобы копать стаками");
        }
        if (borya.clearing() != null) {
            return Deeds.refuse(player, borya, "Я ещё участок не докопал. Сначала он.", "Не сделано: Боря занят участком рулетки");
        }
        if (borya.life().dig != null) {
            return Deeds.refuse(player, borya, "Я ещё прошлое не накопал: " + Recipes.name(borya.life().dig.item) + ".", "Не сделано: он уже копает " + Recipes.name(borya.life().dig.item));
        }
        // Stone falls out as cobblestone, and the player knows it.
        String id = item == Items.STONE ? "cobblestone" : Recipes.id(item);
        int number = reply.call().number() > 0 ? Math.min(reply.call().number(), DigOrder.MOST) : STACK;
        away(borya);
        borya.life().dig = new DigOrder(player.getUUID(), id, number, DigsForYou.count(borya, id));
        boolean ready = DigsForYou.ready(borya, DigSite.sources(item));
        return Deeds.say(player, borya, ready ? Deeds.spoken(reply, "Ладно, пойду накопаю.") : "Так, сначала кирка. Сейчас посмотрю, из чего сделать.",
            "Боря взялся накопать: " + name + " ×" + number + (ready ? "" : ", но сначала ему нужна кирка"));
    }

    private static Deeds.Outcome hunt(ServerPlayer player, BoryaEntity borya, Reply reply) {
        String kind = kind(reply.call().choice());
        if (PETS.stream().anyMatch(kind::startsWith)) {
            return Deeds.refuse(player, borya, "На таких не охочусь. Это же почти родня.", "Боря отказался: на питомцев он не охотится");
        }
        int number = Math.clamp(reply.call().number(), 1, MOST_ANIMALS);
        away(borya);
        borya.life().hunt = new HuntOrder(player.getUUID(), kind, number);
        return Deeds.say(player, borya, Deeds.spoken(reply, "На охоту? Ладно. Тихо только."), "Боря пошёл на охоту: " + (kind.isEmpty() ? "кто попадётся" : kind) + ", сколько: " + number);
    }

    private static Deeds.Outcome sort(ServerPlayer player, BoryaEntity borya, Reply reply) {
        if (borya.home().home() == null) {
            return Deeds.noHome(player, borya);
        }
        if (!HomeChests.reaches(borya)) {
            return Deeds.refuse(player, borya, "До дома далеко. Пошли туда вместе.", "Не сделано: дом дальше 96 блоков");
        }
        int number = HomeChests.all(borya, (ServerLevel)borya.level()).size();
        if (number == 0) {
            return Deeds.refuse(player, borya, "А дома и сундуков-то нет.", "Не сделано: дома нет ни одного общего сундука");
        }
        away(borya);
        borya.life().sorts = player.getUUID();
        return Deeds.say(player, borya, Deeds.spoken(reply, "Ладно, сейчас всё разложу."), "Боря пошёл разбирать сундуки дома, их " + number);
    }

    /** @return whether there was something of this to give up */
    static boolean stops(BoryaEntity borya) {
        boolean was = borya.life().dig != null || borya.life().hunt != null || borya.life().trade != null || borya.life().book != null || borya.life().sorts != null || !borya.life().haul.isEmpty() || borya.life().supper.busy();
        borya.life().supper.stops(borya);
        borya.life().dig = null;
        borya.life().hunt = null;
        borya.life().trade = null;
        borya.life().dropsBook();
        borya.life().sorts = null;
        borya.life().haul.clear();
        if (was && borya.clearing() != null && borya.clearing().quiet) {
            borya.clearing(null);
        }
        return was;
    }
}
