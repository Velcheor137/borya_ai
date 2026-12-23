package net.donila.friend.chat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.errand.Marks;
import net.donila.friend.errand.Moment;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.House;
import net.donila.friend.tape.Measure;
import net.donila.friend.tape.TapeServer;
import net.donila.friend.tape.Teaching;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Works by a drawing: put it back as it was, change the blocks, a well, a house like this one, «смотри, как надо». */
final class PlanDeeds {
    private static final Pattern INSTEAD = Pattern.compile("вместо\\s+(.+)$");
    private static final int DEEPEST = 128;

    private PlanDeeds() {
    }

    static Deeds.Outcome perform(ServerPlayer player, BoryaEntity borya, Deed deed, Reply reply, Moment moment) {
        return switch (deed) {
            case UNDO -> undo(player, borya);
            case REPLACE -> replace(player, borya, reply.call(), moment);
            case SAMPLE -> sample(player, borya, moment);
            case BUILD_SAMPLE -> like(player, borya, moment);
            case TEACH -> {
                Teaching.begin(borya, player.getUUID());
                yield Deeds.say(player, borya, Deeds.spoken(reply, "Смотрю во все глаза."), deed.event);
            }
            case GO_ON_LIKE -> !Teaching.goes(borya)
                ? Deeds.refuse(player, borya, "А ты сперва покажи. Скажи «смотри, как надо» и поставь три раза.", "Не сделано: игрок ещё не показывал")
                : Teaching.goesOn(player, borya, reply.call().number()) ? new Deeds.Outcome(borya.bubble().lastAccepted(), "Боря понял, что повторять, и ждёт «да»")
                : Deeds.refuse(player, borya, "Не понял я. Ещё разок покажи.", "Не сделано: повтор не найден, нужно показать хотя бы три раза подряд");
            default -> throw new IllegalArgumentException(deed.name());
        };
    }

    private static Deeds.Outcome undo(ServerPlayer player, BoryaEntity borya) {
        Blueprint was = borya.life().undo;
        if (was == null) {
            return Deeds.refuse(player, borya, "А я ничего и не менял.", "Не сделано: возвращать нечего");
        }
        if (borya.clearing() != null || borya.life().plan != null) {
            return Deeds.refuse(player, borya, "Я ещё не закончил. Скажи бросить, тогда верну.", "Не сделано: работа на участке ещё идёт, сначала её надо бросить");
        }
        String lacks = TapeServer.lacks(borya, was);
        Marks.frame(player, List.of(was.bounds()), Confirm.TICKS);
        return MoreDeeds.ask(player, borya, "Вернуть, как было? Блоков " + was.cells.size() + "." + (lacks.isEmpty() ? "" : " Не хватает: " + lacks + "."), () -> {
            borya.life().undo = null;
            return Deeds.say(player, borya, TapeServer.plan(player, borya, was), "Боря возвращает, как было");
        });
    }

    private static Deeds.Outcome replace(ServerPlayer player, BoryaEntity borya, Reply.Call call, Moment moment) {
        String text = call.text().toLowerCase(Locale.ROOT);
        Item with = ItemNames.find(call.choice(), item -> Clearing.fits(new ItemStack(item)));
        if (with == null) {
            return Deeds.refuse(player, borya, "На что менять? Назови блок.", "Не сделано: непонятно, на какой блок менять");
        }
        Matcher instead = INSTEAD.matcher(text);
        Block from = null;
        if (instead.find()) {
            Item old = ItemNames.find(instead.group(1), item -> item instanceof BlockItem);
            from = old instanceof BlockItem block ? block.getBlock() : null;
            text = text.substring(0, instead.start());
        }
        Measure size = Measure.of(text, call.number());
        BlockPos at = moment.look();
        if (size == null || at == null) {
            return Deeds.say(player, borya, "Какой размер? Например, пол пять на пять.", "Боря ждёт размер участка");
        }
        if (from == null && instead.reset().find()) {
            return Deeds.refuse(player, borya, "Не знаю такого блока.", "Не сделано: непонятно, какой блок менять");
        }
        List<Area.Part> parts = size.parts(at, player.getDirection(), size.form() == Measure.Form.BOX);
        String wrong = Area.wrong(parts);
        if (!wrong.isEmpty()) {
            return Deeds.refuse(player, borya, wrong + ".", "Участок не взят: " + wrong);
        }
        Block old = from;
        Marks.frame(player, parts, Confirm.TICKS);
        return MoreDeeds.ask(player, borya, "Вот тут, где светится, " + (old == null ? "всё поменять на: " : "поменять " + ItemNames.name(old.asItem()) + " на: ") + ItemNames.name(with) + "?",
            () -> Deeds.say(player, borya, TapeServer.swap(player, borya, parts, old, with), "Боря взялся менять блоки"));
    }

    private static Deeds.Outcome sample(ServerPlayer player, BoryaEntity borya, Moment moment) {
        Map<BlockPos, BlockState> house = moment.look() == null ? null : House.at((ServerLevel)borya.level(), moment.look());
        if (house == null) {
            return Deeds.refuse(player, borya, "Не пойму, где тут домик. Посмотри прямо на него или выдели рулеткой.",
                "Не сделано: рядом со взглядом нет постройки игрока или она больше 24 блоков. Её можно выделить рулеткой, режим «Образец»");
        }
        Marks.frame(player, List.of(Blueprint.bounds(house.keySet())), Confirm.TICKS);
        return MoreDeeds.ask(player, borya, "Вот этот запомнить? Блоков " + house.values().stream().filter(state -> !state.isAir()).count() + ".",
            () -> Deeds.say(player, borya, TapeServer.sample(player, borya, house), "Боря запомнил образец"));
    }

    private static Deeds.Outcome like(ServerPlayer player, BoryaEntity borya, Moment moment) {
        Blueprint sample = borya.life().sample;
        if (sample == null) {
            return Deeds.refuse(player, borya, "Какой такой? Посмотри на домик и скажи: запомни его.", "Не сделано: образца нет. Игрок должен посмотреть на домик и попросить запомнить его");
        }
        BlockPos at = moment.look();
        if (at == null) {
            return Deeds.refuse(player, borya, "Покажи, где ставить.", "Не сделано: место не показано");
        }
        BlockPos base = borya.level().getBlockState(at).canBeReplaced() ? at : at.above();
        Area.Part box = sample.bounds();
        int away = Math.max(box.size(Direction.Axis.X), box.size(Direction.Axis.Z)) / 2;
        Blueprint copy = sample.copy(player.getUUID(), borya.level().dimension().identifier().toString(), base.relative(player.getDirection(), away), borya.life().front, player.getDirection().getOpposite());
        String lacks = TapeServer.lacks(borya, copy);
        Marks.frame(player, List.of(copy.bounds()), Confirm.TICKS);
        return MoreDeeds.ask(player, borya, "Тут строить? Блоков " + copy.cells.values().stream().filter(state -> !state.isAir()).count() + "." + (lacks.isEmpty() ? " Всё есть." : " Не хватает: " + lacks + "."),
            () -> Deeds.say(player, borya, TapeServer.plan(player, borya, copy), "Боря взялся строить по образцу"));
    }

    /** One block wide and with a ladder on the wall, so that he and the player get out again. */
    static Deeds.Outcome well(ServerPlayer player, BoryaEntity borya, BlockPos top, int deep) {
        ServerLevel world = (ServerLevel)borya.level();
        int depth = Math.min(Math.min(deep, DEEPEST), top.getY() - world.getMinY() - 5);
        Direction wall = Direction.Plane.HORIZONTAL.stream().max(java.util.Comparator.comparingInt(side -> {
            int solid = 0;
            for (int down = 0; down < depth; down++) {
                BlockPos beside = top.below(down).relative(side.getOpposite());
                solid += world.getBlockState(beside).isFaceSturdy(world, beside, side) ? 1 : 0;
            }
            return solid;
        })).orElse(Direction.NORTH);
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int down = 0; down < depth; down++) {
            cells.put(top.below(down), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, wall));
        }
        if (cells.isEmpty()) {
            return Deeds.refuse(player, borya, "Глубже тут некуда.", "Не сделано: ниже уже дно мира");
        }
        Blueprint well = new Blueprint(player.getUUID(), world.dimension().identifier().toString(), "копает колодец", cells);
        well.down = true;
        String lacks = TapeServer.lacks(borya, well);
        Marks.frame(player, List.of(well.bounds()), Confirm.TICKS);
        return MoreDeeds.ask(player, borya, "Вот тут, в один блок, глубина " + depth + ", с лестницей по стенке?" + (lacks.isEmpty() ? "" : " Не хватает: " + lacks + ". Палки есть — сделаю сам."),
            () -> Deeds.say(player, borya, TapeServer.plan(player, borya, well), "Боря взялся копать колодец с лестницей"));
    }
}
