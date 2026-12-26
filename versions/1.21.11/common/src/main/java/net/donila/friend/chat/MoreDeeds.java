package net.donila.friend.chat;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.donila.friend.McFriend;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errand;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.errand.Marks;
import net.donila.friend.errand.Moment;
import net.donila.friend.mind.Settings;
import net.donila.friend.platform.Platform;
import net.donila.friend.settings.BoryaPreferences;
import net.donila.friend.settings.HitReactions;
import net.donila.friend.skills.SkillBook;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.Measure;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.task.CraftsForYou;
import net.donila.friend.task.Dresses;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Deeds that have no button in the wheel: areas in words, clothes, settings, skills and questions with «да» and «нет». */
final class MoreDeeds {
    private MoreDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        Reply.Call call = reply.call();
        return switch (deed) {
            case AREA -> area(player, borya, call, moment);
            case WEAR -> dressed(player, borya, deed, reply, Dresses.wear(borya, call.choice()), Looks.of(call.choice(), false));
            case TAKE_OFF -> dressed(player, borya, deed, reply, Dresses.takeOff(borya, call.choice()), Looks.of(call.choice(), true));
            case HOLD -> dressed(player, borya, deed, reply, Dresses.hold(borya, call.choice()), Map.of());
            case EMPTY_HAND -> dressed(player, borya, deed, reply, Dresses.free(borya), Map.of());
            case LOOKS -> {
                Map<String, String> look = Looks.of(call.choice() + " " + call.text(), call.text().toLowerCase(Locale.ROOT).contains("снять"));
                yield look.isEmpty()
                    ? Deeds.refuse(player, borya, "Такого у меня в шкафу нет.", "Облик не изменён: такого в гардеробе нет")
                    : looks(player, borya, reply, look);
            }
            case SETTING -> setting(player, borya, call);
            case SKILL -> skill(player, borya, call);
            case BED -> bed(player, borya, reply, moment);
            case CONFIRM -> {
                Confirm.Ask asked = Confirm.now(player.getUUID(), player.level().getServer().getTickCount());
                yield asked == null ? Deeds.say(player, borya, "Да я ни о чём и не спрашивал.", "Вопроса не было")
                    : answer(player, asked, asked.alone() != null && call.choice().toLowerCase(Locale.ROOT).startsWith(Confirm.ALONE) ? Confirm.ALONE
                        : call.choice().toLowerCase(Locale.ROOT).startsWith(Confirm.YES) ? Confirm.YES : Confirm.NO);
            }
            default -> throw new IllegalArgumentException(deed.name());
        };
    }

    /** He asks before it is done, with two buttons in the chat. */
    static Deeds.Outcome ask(ServerPlayer player, BoryaEntity borya, String question, Supplier<Deeds.Outcome> yes) {
        return ask(player, borya, question, yes, () -> Deeds.say(player, borya, "Ладно, не буду.", "Игрок отказался, ничего не сделано"));
    }

    static Deeds.Outcome ask(ServerPlayer player, BoryaEntity borya, String question, Supplier<Deeds.Outcome> yes, Supplier<Deeds.Outcome> no) {
        Confirm.ask(new Confirm.Ask(player.getUUID(), question, yes, no, player.level().getServer().getTickCount() + Confirm.TICKS));
        BoryaChat.speak(player, borya, question);
        BoryaChat.buttons(player, Confirm.YES, Confirm.NO);
        return new Deeds.Outcome(question, "Боря спросил и ждёт ответа: " + question);
    }

    static Deeds.Outcome answer(ServerPlayer player, Confirm.Ask asked, String word) {
        Confirm.clear(player.getUUID());
        Marks.hide(player);
        return (switch (word) {
            case Confirm.YES -> asked.yes();
            case Confirm.ALONE -> asked.alone();
            default -> asked.no();
        }).get();
    }

    private static Deeds.Outcome dressed(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Dresses.Result result, Map<String, String> look) {
        if (!result.why().isEmpty()) {
            // «Сними шапку» may be about the wardrobe as well.
            return look.isEmpty() ? Deeds.refuse(player, borya, "Не выйдет: " + result.why() + ".", "Не сделано: " + result.why()) : looks(player, borya, reply, look);
        }
        return Deeds.say(player, borya, Deeds.spoken(reply, "Готово."), deed.event + ": " + Errand.words(result.what()));
    }

    private static Deeds.Outcome looks(ServerPlayer player, BoryaEntity borya, Reply reply, Map<String, String> look) {
        CompoundTag t = new CompoundTag();
        look.forEach(t::putString);
        Platform.get().sendToPlayer(player, new LookAsk(t));
        return Deeds.say(player, borya, Deeds.spoken(reply, "Ну как, красиво?"), Deed.LOOKS.event);
    }

    /** Neither the key nor the address of the provider can be changed by words. */
    private static Deeds.Outcome setting(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        String what = call.choice().toLowerCase(Locale.ROOT);
        String how = call.text().toLowerCase(Locale.ROOT);
        boolean on = !how.startsWith("вы") && !how.startsWith("не") && !how.startsWith("off");
        Settings settings = Settings.get();
        String said;
        if (what.startsWith("подсказ") || what.startsWith("уведом")) {
            settings.notices = on;
            said = on ? "Буду писать, что сделал." : "Больше не буду писать, что сделал.";
        } else if (what.startsWith("цел")) {
            settings.goals = on;
            said = on ? "Буду напоминать, что дальше." : "Ладно, про цели молчу. Спросишь — скажу.";
        } else if (what.startsWith("маршрут") || what.startsWith("дорож")) {
            settings.showPaths = on;
            said = on ? "Показываю, куда иду." : "Больше не показываю дорогу.";
        } else if (what.startsWith("поясн") || what.startsWith("объясн")) {
            settings.explain = on;
            said = on ? "Буду объяснять." : "Объяснять больше не буду.";
        } else if (what.startsWith("удар") || what.startsWith("обид")) {
            HitReactions.setEnabled(on);
            said = on ? "Теперь мне снова больно." : "Ладно, на тычки не обижаюсь.";
        } else if (what.startsWith("уклад") || what.startsWith("сон")) {
            settings.lay = on;
            said = on ? "Понял, буду укладываться." : "Понял, не буду.";
        } else if (what.startsWith("слух") || what.startsWith("слыш")) {
            if (call.number() <= 0) {
                return Deeds.say(player, borya, "На сколько блоков слышать? Сейчас " + BoryaPreferences.hearingText() + ".", "Боря ждёт число блоков");
            }
            settings.hearingRange = Math.clamp(call.number(), 4, 64);
            said = "Теперь слышу на " + BoryaPreferences.hearingText() + ".";
        } else {
            return Deeds.refuse(player, borya, "Это только ты сам, в настройках.", "Не сделано: такую настройку меняют в Esc → Настройки → Настройки Бори");
        }
        settings.save();
        return Deeds.say(player, borya, said, "Настройка изменена: " + said);
    }

    private static Deeds.Outcome skill(ServerPlayer player, BoryaEntity borya, Reply.Call call) {
        SkillBook.Node node = SkillBook.named(call.choice().isEmpty() ? call.text() : call.choice());
        if (node == null) {
            List<SkillBook.Node> advice = SkillBook.advice(borya.refusals().fresh(borya.level().getGameTime()).stream().map(one -> one.why()).toList());
            node = advice.isEmpty() || !SkillBook.why(advice.get(0)).isEmpty() ? null : advice.get(0);
            if (node == null) {
                return Deeds.refuse(player, borya, "Пока открывать нечего.", "Не сделано: нет навыка, который можно открыть сейчас");
            }
        }
        SkillBook.Node chosen = node;
        String why = SkillBook.why(chosen);
        if (!why.isEmpty()) {
            return Deeds.refuse(player, borya, "«" + chosen.name() + "» пока никак: " + why + ".", "Навык не открыт: " + why);
        }
        return ask(player, borya, "Открыть «" + chosen.name() + "»? Это одно очко из " + SkillBook.points(chosen.branch()) + ".", () -> {
            boolean bought = SkillBook.buy(chosen, player.level().getServer());
            McFriend.LOGGER.info("Чат: навык {}.{} — {}", chosen.branch(), chosen.id(), bought ? "открыт" : "отказ");
            return bought ? Deeds.say(player, borya, "Ого! Теперь я и это умею.", "Открыт навык «" + chosen.name() + "»: " + chosen.gives())
                : Deeds.refuse(player, borya, "Не открылся: " + SkillBook.why(chosen) + ".", "Навык не открыт: " + SkillBook.why(chosen));
        });
    }

    private static Deeds.Outcome bed(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        BlockPos bed = moment.look() == null ? null : Wheel.bed(player, moment.look().asLong());
        if (bed == null) {
            return Deeds.refuse(player, borya, "Какая? Подойди и посмотри на неё.", "Не сделано: игрок не смотрит на кровать вблизи");
        }
        String why = Wheel.answer(player, borya, bed).stream().filter(b -> b.id().equals("кровать")).map(b -> b.may() ? "" : b.whySo()).findFirst().orElse("это и так его кровать");
        if (!why.isEmpty()) {
            return Deeds.cannot(player, borya, why);
        }
        int before = borya.bubble().accepted();
        Wheel.choice(player, borya, "кровать", bed);
        return borya.bubble().accepted() != before ? new Deeds.Outcome(borya.bubble().lastAccepted(), Deed.BED.event)
            : Deeds.say(player, borya, Deeds.spoken(reply, "Моя? Мягкая."), Deed.BED.event);
    }

    private static Deeds.Outcome area(ServerPlayer player, BoryaEntity borya, Reply.Call call, Moment moment) {
        String choice = call.choice().toLowerCase(Locale.ROOT);
        Measure size = Measure.of(call.text().isEmpty() ? call.choice() : call.text(), call.number());
        if (size == null) {
            return Deeds.say(player, borya, "А какой размер? Например, пять на пять на три.", "Боря ждёт размер участка");
        }
        boolean digs = size.form().dug() || choice.startsWith("коп") || choice.startsWith("выкоп") || choice.startsWith("раскоп") || choice.startsWith("рас") || choice.startsWith("убр")
            || choice.isEmpty() && call.text().toLowerCase(Locale.ROOT).contains("ям");
        Item block = null;
        if (!digs) {
            block = choice.isEmpty() || choice.startsWith("стро") ? plenty(borya) : block(player, borya, choice);
            if (block == null) {
                return Deeds.refuse(player, borya, "А из чего строить? Назови блок.", "Не сделано: непонятно, из какого блока строить");
            }
        }
        String word = call.place().isEmpty() ? Moment.LOOK : call.place();
        BlockPos place = moment.place(word, borya);
        if (place == null) {
            return Deeds.noHome(player, borya);
        }
        boolean solid = !player.level().getBlockState(place).getCollisionShape(player.level(), place).isEmpty();
        BlockPos at = digs ? solid ? place : place.below() : solid ? place.above() : place;
        if (size.form() == Measure.Form.SHAFT) {
            return PlanDeeds.well(player, borya, at, size.high());
        }
        List<Area.Part> parts = size.parts(at, ahead(player, moment), digs);
        String wrong = Area.wrong(parts);
        if (!wrong.isEmpty()) {
            return Deeds.refuse(player, borya, wrong + ".", "Участок не взят: " + wrong);
        }
        TapeServer.Estimate estimate = TapeServer.estimate(borya, parts, block);
        if (estimate.total() == 0) {
            return Deeds.refuse(player, borya, digs ? "А тут и копать нечего." : "А тут уже всё занято.", "Участок не взят: на этом месте нечего делать");
        }
        Marks.frame(player, parts, Confirm.TICKS);
        String id = block == null ? "" : BuiltInRegistries.ITEM.getKey(block).toString();
        String question = "Вот тут, где светится? " + capital(size.words()) + (digs ? ", копать " + estimate.total() + "." : ", " + ItemNames.name(block) + ": нужно " + estimate.total() + stacks(estimate.total()) + ", есть " + estimate.have() + "." + rest(player, borya, block, estimate.total() - estimate.have()));
        return ask(player, borya, question, () -> TapeServer.start(player, borya, parts, id)
            ? new Deeds.Outcome(borya.bubble().lastAccepted(), "Боря взял участок: " + size.words())
            : new Deeds.Outcome(borya.bubble().lastAccepted(), "Боря не взял участок", false));
    }

    private static String stacks(int blocks) {
        return blocks > 64 ? " (стаков " + (blocks + 63) / 64 + ")" : "";
    }

    /** What he can make himself of what is missing. */
    private static String rest(ServerPlayer player, BoryaEntity borya, Item block, int lacks) {
        if (lacks <= 0) {
            return "";
        }
        return CraftsForYou.plan(borya, player, Recipes.id(block), lacks, false).ready() ? " Остальное сделаю сам." : " Не хватает " + lacks + ".";
    }

    /** Away from the player: to what they were looking at, or simply where they are turned to. */
    private static Direction ahead(ServerPlayer player, Moment moment) {
        BlockPos look = moment.look();
        int x = look == null ? 0 : look.getX() - moment.player().getX();
        int z = look == null ? 0 : look.getZ() - moment.player().getZ();
        return x == 0 && z == 0 ? player.getDirection() : Direction.getApproximateNearest(x, 0, z);
    }

    /** The block the player names; of «доски» those there are the most of, or can be sawn. @return {@code null} when there is no such block */
    static Item block(ServerPlayer player, BoryaEntity borya, String words) {
        List<Item> kinds = ItemNames.kinds(words, item -> Clearing.fits(new ItemStack(item)));
        if (kinds.isEmpty()) {
            return ItemNames.find(words, item -> Clearing.fits(new ItemStack(item)));
        }
        Map<String, Integer> stock = Stock.all(borya, player, true);
        Item most = kinds.stream().max(Comparator.comparingInt(item -> stock.getOrDefault(Recipes.id(item), 0))).orElseThrow();
        return stock.containsKey(Recipes.id(most)) ? most : Recipes.item(CraftsForYou.choose(borya, player, kinds.stream().map(Recipes::id).toList(), 1, false));
    }

    /** The block he has most of. */
    private static Item plenty(BoryaEntity borya) {
        Item best = null;
        int most = 0;
        for (int slot = 0; slot < borya.bag().getContainerSize(); slot++) {
            ItemStack stack = borya.bag().getItem(slot);
            if (Clearing.fits(stack)) {
                int n = borya.bag().countItem(stack.getItem());
                if (n > most) {
                    most = n;
                    best = stack.getItem();
                }
            }
        }
        return best;
    }

    private static String capital(String text) {
        return text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
    }
}
