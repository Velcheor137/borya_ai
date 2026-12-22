package net.donila.friend.chat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.mind.Settings;
import net.donila.friend.platform.Platform;
import net.donila.friend.settings.AiSettings;
import net.donila.friend.task.Foe;
import net.donila.friend.wheel.Wheel;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * The talk with Borya in the ordinary chat of a single-player world. Everything here runs on the server thread;
 * only the request itself is in the background, and its answer comes back through {@code server.execute}.
 */
public final class BoryaChat {
    /** A talk goes on without the name for a minute after his last answer. */
    private static final int ACTIVE_TICKS = 1200;
    private static final int TURN_TICKS = 10;
    private static final int PHOTO_TICKS = 60;
    private static final int PHOTO_PAUSE = 600;
    private static final int LONGEST_LINE = 256;

    private static final Deque<Heard> heard = new ArrayDeque<>();
    private static final History history = new History();
    private static String persona = "";
    private static UUID talking;
    private static int activeTo;
    private static int number;
    private static CompletableFuture<Reply> pending;
    private static Turn turn;
    private static Photo photo;
    private static int photoNotBefore;

    private record Heard(UUID player, String line) {
    }

    /** He turns to what the player shows first, and only then looks. */
    private record Turn(UUID player, UUID borya, Vec3 point, int until, Runnable then) {
    }

    private record Photo(int number, UUID player, List<ChatApi.Message> messages, String line, String said, int until) {
    }

    private BoryaChat() {
    }

    public static void register() {
        Platform.get().events().playerChat((player, line) -> heard.add(new Heard(player.getUUID(), line)));
        Platform.get().events().serverTickEnd(BoryaChat::tick);
        Platform.get().events().serverStarting(server -> {
            reset();
            persona = Persona.load();
        });
        Platform.get().events().serverStopping(server -> reset());
        Platform.get().events().playerDisconnect((player, server) -> {
            if (player.getUUID().equals(talking)) {
                reset();
            }
        });
        Platform.get().network().s2c(PhotoAsk.TYPE, PhotoAsk.CODEC);
        Platform.get().network().c2sLarge(PhotoTaken.TYPE, PhotoTaken.CODEC, PhotoTaken.LARGEST + 64);
        Platform.get().network().onServer(PhotoTaken.TYPE, (taken, context) -> context.server().execute(() -> photoTaken(context.player(), taken)));
    }

    private static void reset() {
        cancel();
        heard.clear();
        history.clear();
        talking = null;
        activeTo = 0;
        photoNotBefore = 0;
    }

    private static void cancel() {
        number++;
        turn = null;
        photo = null;
        if (pending != null) {
            pending.cancel(true);
            pending = null;
        }
    }

    private static boolean active(ServerPlayer player) {
        return player.getUUID().equals(talking) && player.level().getServer().getTickCount() < activeTo;
    }

    private static void tick(MinecraftServer server) {
        // The player's own line is sent to the chat after the event, so the answer waits for the end of the tick.
        for (Heard one = heard.poll(); one != null; one = heard.poll()) {
            ServerPlayer player = server.getPlayerList().getPlayer(one.player());
            if (player != null) {
                hear(player, one.line());
            }
        }

        if (turn != null) {
            Turn now = turn;
            ServerPlayer player = server.getPlayerList().getPlayer(now.player());
            BoryaEntity borya = player == null ? null : Wheel.nearest2(player);
            if (borya == null || !borya.getUUID().equals(now.borya())) {
                turn = null;
            } else if (server.getTickCount() < now.until()) {
                borya.getLookControl().setLookAt(now.point().x, now.point().y, now.point().z, 30.0F, 30.0F);
            } else {
                turn = null;
                now.then().run();
            }
        }

        if (photo != null && server.getTickCount() >= photo.until()) {
            blind(server.getPlayerList().getPlayer(photo.player()), photo, "кадр не пришёл вовремя");
        }
    }

    private static void hear(ServerPlayer player, String raw) {
        if (!Settings.get().chat || !player.level().getServer().isSingleplayerOwner(player.nameAndId())) {
            return;
        }

        String line = ChatText.shorten(raw, LONGEST_LINE);
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null) {
            if (Addressee.named(line, "")) {
                tell(player, "Боря далеко и не слышит");
            }
            return;
        }

        String name = borya.getName().getString();
        if (!Addressee.named(line, name) && !active(player) && !Wheel.waitAnswer(borya)) {
            return;
        }

        String silent = silent(borya);
        if (!silent.isEmpty()) {
            cancel();
            tell(player, silent);
            return;
        }

        if (Addressee.stop(line, name)) {
            boolean waited = pending != null || turn != null || photo != null;
            cancel();
            begin(player);
            history.add(line, "", Deeds.stop(player, borya, waited));
            return;
        }

        String wrong = AiSettings.status(AiSettings.url(), AiSettings.model(), AiSettings.apiKey(), AiSettings.temperatureText(), AiSettings.tokensText(), AiSettings.timeoutText());
        if (!"mcfriend.settings.ai.ok".equals(wrong)) {
            player.sendSystemMessage(Component.translatable(wrong).withStyle(ChatFormatting.GRAY));
            return;
        }

        cancel();
        begin(player);
        if (Addressee.look(line)) {
            turnTo(player, borya, () -> send(player, line, true));
        } else {
            send(player, line, false);
        }
    }

    private static void begin(ServerPlayer player) {
        if (!player.getUUID().equals(talking)) {
            history.clear();
        }
        talking = player.getUUID();
        activeTo = player.level().getServer().getTickCount() + ACTIVE_TICKS;
    }

    /** Why he would not say a word now; the bubble drops such lines without a trace. */
    private static String silent(BoryaEntity borya) {
        if (borya.perished()) return "Боря без сознания, ему нужна помощь";
        if (borya.inFaint()) return "Боря в обмороке";
        if (borya.isSleeping()) return "Боря спит";
        if (borya.angry()) return "Боря злится и не разговаривает";
        if (borya.silentWithoutYouDat()) return "Боря ушёл домой и не слышит";
        return "";
    }

    private static void turnTo(ServerPlayer player, BoryaEntity borya, Runnable then) {
        turn = new Turn(player.getUUID(), borya.getUUID(), shownPoint(player), player.level().getServer().getTickCount() + TURN_TICKS, then);
    }

    static Vec3 shownPoint(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 far = eye.add(player.getViewVector(1.0F).scale(Surroundings.FAR));
        return player.level().clip(new ClipContext(eye, far, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation();
    }

    private static void send(ServerPlayer player, String line, boolean shown) {
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null) {
            return;
        }

        long began = System.nanoTime();
        String now = Surroundings.describe(borya, player, shown) + "\n" + Deeds.possible(player, borya);
        long spent = (System.nanoTime() - began) / 1000L;
        List<ChatApi.Message> messages = new ArrayList<>();
        messages.add(new ChatApi.Message("system", persona));
        String remembered = Deeds.remembered(player, borya);
        if (!remembered.isEmpty()) {
            messages.add(new ChatApi.Message("system", remembered));
        }
        history.into(messages);
        messages.add(new ChatApi.Message("user", "[Что сейчас вокруг]\n" + now + "\n\n[Игрок говорит]\n" + line));
        if (spent > 2000L) {
            McFriend.LOGGER.info("Чат: снимок окружения занял {} мкс", spent);
        }
        ask(player, messages, reply -> answered(player, line, messages, reply));
    }

    private static void ask(ServerPlayer player, List<ChatApi.Message> messages, java.util.function.Consumer<Reply> then) {
        MinecraftServer server = player.level().getServer();
        UUID who = player.getUUID();
        int mine = ++number;
        long began = System.currentTimeMillis();
        CompletableFuture<Reply> request = ChatApi.ask(AiSettings.access(), messages, AiSettings.wordsOnly() ? null : Deed.schema(AiSettings.canSee()));
        pending = request;
        request.whenComplete((reply, error) -> server.execute(() -> {
            if (mine != number || server.getPlayerList().getPlayer(who) == null) {
                return;
            }
            pending = null;
            if (error == null) {
                McFriend.LOGGER.info("Чат: ответ за {} мс, вход {} токенов (из кэша {}), выход {}",
                    System.currentTimeMillis() - began, reply.promptTokens(), reply.cachedTokens(), reply.answerTokens());
                then.accept(reply);
                return;
            }
            Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
            Reply.Trouble trouble = cause instanceof Reply.Failed failed ? failed.trouble : Reply.Trouble.NETWORK;
            McFriend.LOGGER.warn("Чат: запрос не удался — {}", cause instanceof Reply.Failed ? cause.getMessage() : cause.getClass().getSimpleName());
            tell(server.getPlayerList().getPlayer(who), "Боря не ответил: " + trouble.word);
        }));
    }

    private static void answered(ServerPlayer player, String line, List<ChatApi.Message> messages, Reply reply) {
        BoryaEntity borya = Wheel.nearest2(player);
        String silent = borya == null ? "Боря далеко и не слышит" : silent(borya);
        if (!silent.isEmpty()) {
            tell(player, silent);
            return;
        }

        begin(player);
        if (reply.call() == null) {
            speak(player, borya, reply.text());
            history.add(line, reply.text(), "");
            return;
        }

        Deed deed = Deed.of(reply.call().action());
        if (deed == null) {
            McFriend.LOGGER.warn("Чат: модель назвала незнакомое действие");
            if (!reply.text().isEmpty()) {
                speak(player, borya, reply.text());
            }
            history.add(line, reply.text(), "");
        } else if (deed == Deed.LOOK) {
            look(player, borya, line, messages, reply);
        } else {
            Deeds.Outcome outcome = Deeds.perform(player, borya, deed, reply);
            if (deed == Deed.FORGET_TALK) {
                history.clear();
            } else {
                history.add(line, outcome.said(), outcome.event());
            }
            if (deed == Deed.BYE) {
                activeTo = 0;
            }
        }
    }

    private static void look(ServerPlayer player, BoryaEntity borya, String line, List<ChatApi.Message> messages, Reply reply) {
        int now = player.level().getServer().getTickCount();
        String cannot = !AiSettings.canSee() ? "смотреть на картинки ему не разрешили"
            : now < photoNotBefore ? "он только что смотрел"
            : borya.distanceTo(player) > 32.0 ? "игрок слишком далеко"
            : Foe.nearbyDangerous(borya) ? "рядом опасность"
            : borya.level().getMaxLocalRawBrightness(player.blockPosition()) < 4 ? "вокруг темно"
            : "";
        if (!cannot.isEmpty()) {
            speak(player, borya, "Не разглядел.");
            history.add(line, "Не разглядел.", "Боря не смог посмотреть: " + cannot);
            return;
        }

        photoNotBefore = now + PHOTO_PAUSE;
        String said = reply.text().isEmpty() ? "Дай-ка гляну." : reply.text();
        speak(player, borya, said);
        Vec3 point = shownPoint(player);
        turnTo(player, borya, () -> {
            int mine = ++number;
            photo = new Photo(mine, player.getUUID(), messages, line, said, player.level().getServer().getTickCount() + PHOTO_TICKS);
            Platform.get().sendToPlayer(player, new PhotoAsk(mine, borya.getId(), point.x, point.y, point.z));
        });
    }

    private static void photoTaken(ServerPlayer player, PhotoTaken taken) {
        Photo asked = photo;
        if (asked == null || asked.number() != taken.number() || !asked.player().equals(player.getUUID())) {
            return;
        }
        if (taken.jpeg().length == 0) {
            blind(player, asked, "кадр не получился");
            return;
        }

        photo = null;
        List<ChatApi.Message> messages = new ArrayList<>(asked.messages());
        messages.add(new ChatApi.Message("assistant", asked.said()));
        messages.add(new ChatApi.Message("user", "[Это видит Боря своими глазами. Самого игрока на кадре нет. Ответь игроку словами, без действий.]", taken.jpeg()));
        ask(player, messages, reply -> {
            BoryaEntity borya = Wheel.nearest2(player);
            if (borya == null || !silent(borya).isEmpty() || reply.text().isEmpty()) {
                blind(player, asked, "ответа по кадру нет");
                return;
            }
            begin(player);
            speak(player, borya, reply.text());
            history.add(asked.line(), reply.text(), "Боря посмотрел своими глазами");
        });
    }

    private static void blind(ServerPlayer player, Photo asked, String why) {
        photo = null;
        BoryaEntity borya = player == null ? null : Wheel.nearest2(player);
        McFriend.LOGGER.info("Чат: посмотреть не вышло — {}", why);
        if (borya != null && silent(borya).isEmpty()) {
            speak(player, borya, "Не разглядел.");
            history.add(asked.line(), "Не разглядел.", "Боря не смог посмотреть");
        }
    }

    /** A line of the talk: at once in the chat, and in the bubble in its turn. */
    static void speak(ServerPlayer player, BoryaEntity borya, String text) {
        if (!text.isEmpty()) {
            chat(player, borya, text);
            borya.bubble().talk(text);
        }
    }

    /** His own ready lines are repeated in the chat while the talk goes on. */
    public static void echo(BoryaEntity borya, String text) {
        if (talking != null && borya.level().getServer() != null && borya.level().getServer().getPlayerList().getPlayer(talking) instanceof ServerPlayer player
            && active(player) && Wheel.nearest2(player) == borya) {
            chat(player, borya, text);
        }
    }

    private static void chat(ServerPlayer player, BoryaEntity borya, String text) {
        player.sendSystemMessage(Component.literal("<" + borya.getName().getString() + "> " + text));
    }

    static void tell(ServerPlayer player, String text) {
        if (player != null) {
            player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GRAY));
        }
    }
}
