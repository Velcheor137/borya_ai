package net.donila.friend.chat;

import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Moment;
import net.donila.friend.life.Bet;
import net.donila.friend.life.Life;
import net.donila.friend.life.Pact;
import net.donila.friend.life.Places;
import net.donila.friend.task.Fishing;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Places with names, dreams, agreements before a fight, bets. */
final class LifeDeeds {
    private static final int LONGEST = 32;
    private static final int MOST = 500;

    private LifeDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        Reply.Call call = reply.call();
        Life life = borya.life();
        long day = Life.day(borya.level());
        return switch (deed) {
            case PLACE -> place(player, borya, reply, moment);
            case LEAD_TO -> {
                Places.Place place = find(player, borya, call);
                if (place == null) {
                    yield Deeds.refuse(player, borya, "Не знаю такого места. Покажешь?", "Не сделано: такого места Боря не помнит");
                }
                borya.leadHome(player);
                life.leadTo = place;
                yield Deeds.say(player, borya, Deeds.spoken(reply, "Пошли, отведу."), "Боря ведёт игрока к месту: " + place.name());
            }
            case FORGET_PLACE -> {
                Places.Place place = find(player, borya, call);
                yield place != null && life.places.forget(place) ? Deeds.say(player, borya, Deeds.spoken(reply, "Забыл."), "Боря забыл место: " + place.name())
                    : Deeds.refuse(player, borya, "А я такого места и не помню.", "Не сделано: такого места Боря не помнит");
            }
            case DREAM -> {
                String why = life.dreams.remember(call.text(), day);
                yield why.isEmpty() ? Deeds.say(player, borya, Deeds.spoken(reply, "Красиво. Запомню."), "Боря запомнил мечту игрока: " + call.text())
                    : Deeds.say(player, borya, Deeds.spoken(reply, "Понял."), "Мечта не записана: " + why);
            }
            case DREAM_DONE -> {
                String dream = life.dreams.close(call.text());
                if (dream.isEmpty()) {
                    yield Deeds.say(player, borya, Deeds.spoken(reply, "Ого!"), "Такой мечты в списке нет");
                }
                boolean done = !call.choice().toLowerCase(java.util.Locale.ROOT).startsWith("перед");
                if (done) {
                    borya.memories().story("Сбылась мечта игрока: " + dream, borya.level().getGameTime());
                    life.day.add("сбылась твоя мечта: " + dream, true);
                }
                yield Deeds.say(player, borya, Deeds.spoken(reply, done ? "Сбылось! Я знал." : "Ну и ладно."), (done ? "Мечта сбылась: " : "Игрок передумал: ") + dream);
            }
            case PACT -> {
                if (!life.pact.agree(call.choice(), call.text(), day)) {
                    yield Deeds.refuse(player, borya, "Не понял, как драться.", "Не сделано: уговор непонятен");
                }
                String words = life.pact.words();
                yield Deeds.say(player, borya, Deeds.spoken(reply, "Договорились."), words.isEmpty() ? "Боря дерётся как обычно" : "Уговор до утра: " + words);
            }
            case BET -> bet(player, borya, reply);
            case FISH -> {
                if (!Fishing.makesRod(borya, player)) {
                    yield Deeds.refuse(player, borya, "А удочка? Дай мне удочку. Или три палки и две нитки.", "Не сделано: удочки у Бори нет, и сделать её не из чего: нужны три палки и две нити");
                }
                if (!Fishing.hasRod(borya)) {
                    life.fishes = true;
                    yield Deeds.say(player, borya, "Сейчас удочку смастерю — и пойду.", "Боря мастерит удочку, а потом пойдёт рыбачить");
                }
                life.fishes = true;
                yield Deeds.say(player, borya, Deeds.spoken(reply, "На рыбалку? Бегу!"), deed.event);
            }
            default -> throw new IllegalArgumentException(deed.name());
        };
    }

    private static Places.Place find(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        String name = call.choice().isEmpty() ? call.place() : call.choice();
        return borya.life().places.find(name, borya.level().dimension().identifier().toString(), player.blockPosition());
    }

    private static Deeds.Outcome place(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        Reply.Call call = reply.call();
        String name = ChatText.shorten(call.choice(), LONGEST);
        BlockPos at = moment.place(call.place().isEmpty() ? Moment.PLAYER : call.place(), borya);
        if (name.isEmpty() || at == null) {
            return Deeds.refuse(player, borya, "А как это место зовут?", "Не сделано: у места нет имени");
        }
        boolean saved = borya.life().places.remember(new Places.Place(name, name, borya.level().dimension().identifier().toString(), at, Life.day(borya.level()), player.getScoreboardName()));
        return saved ? Deeds.say(player, borya, Deeds.spoken(reply, "Запомнил: " + name + "."), "Боря запомнил место: " + name)
            : Deeds.refuse(player, borya, "Не помещается в голову. Давай забудем какое-нибудь старое место.", "Не сделано: мест уже 40, сначала надо забыть лишнее");
    }

    private static Deeds.Outcome bet(ServerPlayer player, BoryaEntity borya, Reply reply) {
        Reply.Call call = reply.call();
        Bet bet = borya.life().bet;
        if (bet.goes()) {
            return Deeds.refuse(player, borya, "Мы же уже спорим!", "Не сделано: один спор уже идёт. " + bet.words(borya, player));
        }
        Bet.Kind kind = Bet.Kind.of(call.choice() + " " + call.text());
        if (kind == null) {
            return Deeds.refuse(player, borya, "На такое не спорю. Давай на руду, дрова или монстров.", "Не сделано: спорить можно только на руду, дрова и монстров");
        }
        // His own offer is answered by this.
        Confirm.clear(player.getUUID());
        if (!bet.begin(borya, player, kind, Math.min(call.number(), MOST), ChatText.shorten(call.text(), LONGEST))) {
            return new Deeds.Outcome("", "Не сделано: спор не начат, такая работа у Бори сейчас не выходит", false);
        }
        return Deeds.say(player, borya, Deeds.spoken(reply, "По рукам!"), "Боря спорит с игроком: " + kind.word + (call.number() > 0 ? ", до " + call.number() : ", двадцать минут"));
    }
}
