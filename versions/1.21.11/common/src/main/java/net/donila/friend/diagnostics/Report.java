package net.donila.friend.diagnostics;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.donila.friend.McFriend;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.ItemNames;
import net.donila.friend.platform.Platform;
import net.donila.friend.talk.PlayerLanguage;
import net.donila.friend.task.Task;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

/** «Сохранить отчёт»: one file to send when something is wrong. No key, no talk, no names. */
public final class Report {
    private static final DateTimeFormatter NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss");

    private Report() {
    }

    static List<String> lines(BoryaEntity borya, ServerPlayer player) {
        long now = borya.level().getGameTime();
        List<String> lines = new ArrayList<>();
        lines.add("Отчёт Бори");
        lines.add("Мир: " + borya.level().dimension().identifier() + ", день " + (borya.level().getDayTime() / 24000L + 1) + ", время суток " + borya.level().getDayTime() % 24000L);
        lines.add("Боря: " + borya.blockPosition().toShortString() + ", здоровье " + String.format(Locale.ROOT, "%.0f", borya.getHealth())
            + ", игрок от него в " + Math.round(player.distanceTo(borya)) + " блоках, выше на " + (player.getBlockY() - borya.getBlockY()));
        Task task = borya.tasks().current();
        lines.add("Занят: " + (task == null ? "ничем" : task.name() + (task.doing().isEmpty() ? "" : " — " + task.doing())));
        lines.add("Ходит за игроком: " + (borya.switched(net.donila.friend.wheel.Wheel.FOLLOWS) ? "да" : "нет") + ", блоков на мост: " + borya.bricks());
        if (borya.errand() != null) {
            lines.add("Поручение: " + borya.errand().kind.word + ", взято " + borya.errand().taken);
        }
        if (borya.clearing() != null) {
            lines.add("Участок: " + borya.clearing().dug + " из " + borya.clearing().total + ", не достал " + borya.clearing().left.size() + ", ждёт: " + borya.clearing().waits);
        }
        CraftOrder craft = borya.life().craft;
        if (craft != null) {
            lines.add("Мастерит: " + ItemNames.name(Recipes.item(craft.what)) + ", готово " + craft.made + " из " + craft.number + (craft.waits() ? ", ждёт материалы" : ""));
        }
        String refused = borya.refusals().words(now);
        if (!refused.isEmpty()) {
            lines.add("Недавно не вышло: " + refused);
        }
        lines.add("");
        lines.add("Блоки вокруг него (слева направо запад — восток, сверху вниз север — юг):");
        for (int dy = -1; dy <= 2; dy++) {
            lines.add(dy == -1 ? "под лапами" : dy == 0 ? "у лап" : dy == 1 ? "у головы" : "над головой");
            for (int dz = -2; dz <= 2; dz++) {
                StringBuilder row = new StringBuilder("  ");
                for (int dx = -2; dx <= 2; dx++) {
                    BlockState state = borya.level().getBlockState(borya.blockPosition().offset(dx, dy, dz));
                    row.append(state.isAir() ? "." : net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath()).append(' ');
                }
                lines.add(row.toString().stripTrailing());
            }
        }
        lines.add("");
        lines.add("Последние 10 минут:");
        lines.addAll(borya.life().log.words(now));
        return lines;
    }

    public static void save(BoryaEntity borya, ServerPlayer player) {
        Path file = Platform.get().gameDir().resolve("mcfriend").resolve("отчёты").resolve(LocalDateTime.now().format(NAME) + ".txt");
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines(borya, player));
        } catch (IOException e) {
            McFriend.LOGGER.warn("Отчёт не записан: {}", file, e);
            player.sendSystemMessage(Component.literal(PlayerLanguage.tr(player, "Не вышло сохранить отчёт")));
            return;
        }
        McFriend.LOGGER.info("Отчёт: {}", file);
        String path = file.toAbsolutePath().toString();
        player.sendSystemMessage(Component.literal(PlayerLanguage.tr(player, "Отчёт сохранён, нажми, чтобы скопировать путь:") + " " + path)
            .withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(path))));
    }
}
