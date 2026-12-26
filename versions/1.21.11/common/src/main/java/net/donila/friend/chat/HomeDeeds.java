package net.donila.friend.chat;

import net.donila.friend.home.OwnChests;
import java.util.Locale;
import net.donila.friend.craft.Recipes;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.life.Bees;
import net.donila.friend.life.Supper;
import net.donila.friend.task.HomeChests;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import java.util.Comparator;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Moment;
import net.donila.friend.tablet.TabletServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.Blocks;

/** What he does about the house on request. */
final class HomeDeeds {
    private static final int NEAR = 8;

    private HomeDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        return switch (deed) {
            case FIND_BOOK -> book(player, borya, reply, moment);
            case LABEL -> label(player, borya, reply);
            case REPAIR -> repair(player, borya);
            case SUPPER -> supper(player, borya, reply, moment);
            case BEES -> bees(player, borya);
            default -> throw new IllegalArgumentException(deed.name());
        };
    }

    private static Deeds.Outcome label(ServerPlayer player, BoryaEntity borya, Reply reply) {
        if (borya.home().home() == null) {
            return Deeds.noHome(player, borya);
        }
        if (!HomeChests.reaches(borya)) {
            return Deeds.refuse(player, borya, "До дома далеко. Пошли туда вместе.", "Не сделано: дом дальше 96 блоков");
        }
        if (HomeChests.all(borya, (ServerLevel)borya.level()).isEmpty() && OwnChests.of((ServerLevel)borya.level()).all().isEmpty()) {
            return Deeds.refuse(player, borya, "А дома и сундуков-то нет.", "Не сделано: дома нет ни одного сундука");
        }
        int number = borya.life().labels.begins(borya, (ServerLevel)borya.level(), player);
        if (number < 0) {
            return Deeds.refuse(player, borya, "Досок нет. Дай немного, по две на табличку.", "Не сделано: нет досок, нужно по две на табличку");
        }
        return number == 0 ? Deeds.say(player, borya, "А там уже всё подписано.", "Все сундуки дома уже подписаны")
            : Deeds.say(player, borya, Deeds.spoken(reply, "Сейчас всё подпишу."), "Боря пошёл подписывать сундуки, их " + number);
    }

    private static Deeds.Outcome repair(ServerPlayer player, BoryaEntity borya) {
        ServerLevel world = (ServerLevel)borya.level();
        if (borya.life().repair.hole(world) == 0) {
            return Deeds.refuse(player, borya, "Так всё целое. Или взорвалось без меня.", "Не сделано: взрыва у дома, который он видел, нет. Дыру можно заделать по рулетке");
        }
        return MoreDeeds.ask(player, borya, borya.life().repair.question(borya, player), () -> borya.life().repair.hole(world) == 0 ? Deeds.say(player, borya, "О, так уже всё целое!", "Чинить нечего")
            : Deeds.say(player, borya, borya.life().repair.begins(borya, player), "Боря взялся чинить дом после взрыва"));
    }

    private static Deeds.Outcome supper(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        ServerLevel world = (ServerLevel)borya.level();
        Supper supper = borya.life().supper;
        String choice = reply.call().choice().toLowerCase(Locale.ROOT).strip();
        BlockPos look = moment.look();
        if (choice.startsWith("стол") && look != null && !reply.call().place().isEmpty()) {
            supper.tableAt(world, look);
            return Deeds.say(player, borya, Deeds.spoken(reply, "Хороший стол. Тут и будем ужинать."), "Боря запомнил стол для ужина");
        }
        Item food = choice.isEmpty() || choice.startsWith("стол") || choice.startsWith("бесед") ? null : ItemNames.find(choice, item -> new ItemStack(item).has(DataComponents.FOOD));
        String dish = food == null ? "" : Recipes.id(food);
        if (!dish.isEmpty() && reply.call().text().toLowerCase(Locale.ROOT).startsWith("любим")) {
            supper.likes(player.getUUID(), dish, 3);
            return Deeds.say(player, borya, Deeds.spoken(reply, "Запомнил, буду готовить почаще."), "Боря запомнил любимое блюдо игрока: " + Recipes.name(dish));
        }
        if (!supper.hasTable(borya, world)) {
            if (borya.home().home() == null) {
                return Deeds.noHome(player, borya);
            }
            Supper.Offer offer = supper.offer(borya, player);
            return offer == null ? Deeds.refuse(player, borya, "Ровного места у дома нет. Поставь стол сам и покажи мне.", "Не сделано: у дома нет свободного ровного места. Игрок может поставить стол сам, посмотреть на него и сказать об этом")
                : MoreDeeds.ask(player, borya, offer.question(), () -> Deeds.say(player, borya, offer.yes().get(), "Боря взялся делать стол для ужинов"));
        }
        if (borya.life().craft != null || supper.busy()) {
            return Deeds.refuse(player, borya, supper.busy() ? "Так я уже готовлю!" : "Дай сперва доделаю, что мастерю.", supper.busy() ? "Боря уже занят ужином" : "Не сделано: Боря сейчас мастерит другую вещь");
        }
        if (!supper.cooks(borya, player, dish)) {
            return Deeds.refuse(player, borya, dish.isEmpty() ? "Готовить не из чего. Принеси чего-нибудь съестного." : "На это продуктов нет. Может, другое?",
                "Не сделано: " + (dish.isEmpty() ? "ни на одно блюдо нет продуктов" : "нет продуктов на " + Recipes.name(dish)) + ", надо две порции");
        }
        return Deeds.say(player, borya, Deeds.spoken(reply, "Сейчас что-нибудь сварганю. Мой руки!"), "Боря готовит ужин и позовёт к столу");
    }

    private static Deeds.Outcome bees(ServerPlayer player, BoryaEntity borya) {
        Bees.Answer answer = borya.life().bees.asked(borya, player);
        if (answer.yes() != null) {
            return MoreDeeds.ask(player, borya, answer.said(), () -> Deeds.say(player, borya, answer.yes().get(), "Боря взялся строить пасеку"));
        }
        return answer.done() ? Deeds.say(player, borya, answer.said(), "Пасека: " + answer.said()) : Deeds.refuse(player, borya, answer.said(), "Не сделано: " + answer.said());
    }

    private static Deeds.Outcome book(ServerPlayer player, BoryaEntity borya, Reply reply, Moment moment) {
        ServerLevel world = (ServerLevel)borya.level();
        Holder<Enchantment> spell = TabletServer.spell(world, reply.call().choice());
        if (spell == null) {
            return Deeds.refuse(player, borya, "А какую книгу? Такой у библиотекарей не бывает.", "Не сделано: чары «" + reply.call().choice() + "» библиотекари не продают или они не названы");
        }
        BlockPos look = moment.look();
        BlockPos from = player.blockPosition();
        BlockPos lectern = look != null && world.getBlockState(look).is(Blocks.LECTERN) ? look
            : BlockPos.betweenClosedStream(from.offset(-NEAR, -4, -NEAR), from.offset(NEAR, 4, NEAR)).filter(p -> world.getBlockState(p).is(Blocks.LECTERN))
                .map(BlockPos::immutable).min(Comparator.comparingDouble(from::distSqr)).orElse(null);
        if (lectern == null) {
            return Deeds.refuse(player, borya, "Кафедры не вижу. Поставь её возле жителя без работы.", "Не сделано: рядом с игроком нет кафедры, её ставят вплотную к жителю без работы");
        }
        int level = reply.call().number() > 0 ? reply.call().number() : spell.value().getMaxLevel();
        String wrong = TabletServer.begin(player, borya, lectern, spell.getRegisteredName(), level, most(reply.call().text()));
        return wrong.isEmpty() ? Deeds.say(player, borya, Deeds.spoken(reply, "Ладно, буду мучить кафедру, пока не выйдет."), "Боря встал у кафедры выбивать книгу: " + Enchantment.getFullname(spell, borya.life().book.level).getString()
                + (borya.life().book.most > 0 ? ", цена до " + borya.life().book.most + " изумр. включительно" : ", цена любая"))
            : Deeds.refuse(player, borya, wrong + ".", "Не сделано: " + wrong);
    }

    /** The highest price out of «не дороже 30», 0 when none is named. */
    static int most(String words) {
        String number = words.replaceFirst("^\\D*", "").replaceFirst("\\D.*$", "");
        return number.isEmpty() || number.length() > 4 ? 0 : Integer.parseInt(number);
    }
}
