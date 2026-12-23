package net.donila.friend.chat;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.stream.Collectors;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Moment;
import net.donila.friend.errand.Reminders;
import net.donila.friend.mind.Settings;
import net.donila.friend.platform.Platform;
import net.donila.friend.settings.AiSettings;
import net.donila.friend.talk.Lines;
import net.donila.friend.talk.PlayerLanguage;
import net.donila.friend.task.Foe;
import net.donila.friend.wheel.Wheel;
import net.donila.friend.wheel.WheelShow;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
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
    private static final double HEARD = 24.0;
    /** He looks around for so long in one tick, in nanoseconds. */
    private static final long LOOK_BUDGET = 3_000_000L;

    private static final Deque<Heard> heard = new ArrayDeque<>();
    private static final History history = new History();
    private static String persona = "";
    private static UUID talking;
    private static int activeTo;
    private static int number;
    private static CompletableFuture<Reply> pending;
    private static Turn turn;
    private static Looking looking;
    private static Photo photo;
    private static int photoNotBefore;
    private static Moment moment;
    /** The question whose buttons are already in the chat. */
    private static String asked = "";
    /** Said once in a world: without it he only seems deaf. */
    private static boolean toldOff;

    private record Heard(UUID player, String line) {
    }

    /** He turns to what the player shows first, and only then looks. */
    private record Turn(UUID player, UUID borya, Vec3 point, int until, Runnable then) {
    }

    private record Looking(UUID player, UUID borya, String line, LookAround look) {
    }

    private record Photo(int number, UUID player, List<ChatApi.Message> messages, String line, String said, int until) {
    }

    private static final String AI_OK = "mcfriend.settings.ai.ok";
    static final String STOP = "стоп";
    static final String WHERE = "где";
    static final String COMMAND = "borya";

    private BoryaChat() {
    }

    public static void register() {
        Platform.get().events().playerChat((player, line) -> heard.add(new Heard(player.getUUID(), line)));
        Platform.get().events().registerCommands((dispatcher, registry, environment) -> dispatcher.register(
            Commands.literal(COMMAND).then(Commands.argument("words", StringArgumentType.greedyString()).executes(context -> {
                ServerPlayer player = context.getSource().getPlayerOrException();
                pressed(player, StringArgumentType.getString(context, "words"));
                return 1;
            }))
        ));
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
        toldOff = false;
        moment = null;
        asked = "";
    }

    private static void cancel() {
        number++;
        turn = null;
        looking = null;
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

        if (server.getTickCount() % 10 == 0) {
            server.getPlayerList().getPlayers().forEach(BoryaChat::remindAndAsk);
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

        if (looking != null) {
            Looking now = looking;
            ServerPlayer player = server.getPlayerList().getPlayer(now.player());
            BoryaEntity borya = player == null ? null : Wheel.nearest2(player);
            if (borya == null || !borya.getUUID().equals(now.borya())) {
                looking = null;
            } else if (now.look().step(LOOK_BUDGET)) {
                looking = null;
                send(player, borya, now.line(), now.look());
            }
        }

        if (photo != null && server.getTickCount() >= photo.until()) {
            blind(server.getPlayerList().getPlayer(photo.player()), photo, "кадр не пришёл вовремя");
        }
    }

    /** An order from the window: the same deed as from the chat, only without the model. */
    public static void order(ServerPlayer player, Reply.Call call, Moment where) {
        BoryaEntity borya = Wheel.nearest2(player);
        String silent = borya == null ? "Боря далеко и не слышит" : silent(borya);
        Deed deed = Deed.of(call.action());
        if (!silent.isEmpty()) {
            tell(player, silent);
        } else if (deed != null && deed != Deed.TALK && deed != Deed.LOOK) {
            Deeds.Outcome outcome = Deeds.perform(player, borya, deed, new Reply("", call, 0, 0, 0), where);
            if (player.getUUID().equals(talking)) {
                history.add("", outcome.said(), outcome.event());
            }
        }
    }

    public static ListTag orders(ServerPlayer player, BoryaEntity borya) {
        return Deeds.orders(player, borya);
    }

    public static ListTag memories(ServerPlayer player, BoryaEntity borya) {
        return Deeds.memories(player, borya);
    }

    /** A button in the chat, or the same words typed as a command. */
    public static void pressed(ServerPlayer player, String words) {
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null) {
            tell(player, "Боря далеко и не слышит");
        } else if (words.equals(STOP)) {
            Deeds.stop(player, borya, false);
        } else if (words.equals(WHERE)) {
            Deeds.show(player, borya, "");
        } else if (Deeds.answers(player, borya).stream().anyMatch(answer -> answer.id().equals(words))) {
            Wheel.choice(player, borya, words, null);
        } else {
            heard.add(new Heard(player.getUUID(), borya.getName().getString() + ", " + words));
        }
    }

    private static void remindAndAsk(ServerPlayer player) {
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null || !silent(borya).isEmpty() || !player.level().getServer().isSingleplayerOwner(player.nameAndId())) {
            return;
        }
        Reminders.One due = borya.reminders().due(player.getUUID(), borya.level().getGameTime());
        if (due != null) {
            report(player, borya, "Ты просил напомнить: " + due.text(), "Боря напомнил: " + due.text());
        }

        List<WheelShow.Answer> answers = Wheel.waitAnswer(borya) ? Deeds.answers(player, borya) : List.of();
        String question = answers.stream().map(WheelShow.Answer::id).collect(Collectors.joining(" "));
        if (!question.equals(asked)) {
            asked = question;
            if (!answers.isEmpty()) {
                MutableComponent line = Component.empty();
                answers.forEach(answer -> line.append(button(PlayerLanguage.tr(player, answer.text()), answer.id())).append(" "));
                player.sendSystemMessage(line);
            }
        }
    }

    static void buttons(ServerPlayer player, String... words) {
        MutableComponent line = Component.empty();
        for (String word : words) {
            line.append(button(PlayerLanguage.tr(player, word.equals(STOP) ? "Стоп" : "Покажи где"), word)).append(" ");
        }
        player.sendSystemMessage(line);
    }

    private static Component button(String text, String word) {
        return Component.literal("[" + text + "]").withStyle(style -> style.withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent.RunCommand("/" + COMMAND + " " + word)));
    }

    /** He says himself how an errand has ended; the talk remembers it for the next question. */
    public static void report(ServerPlayer player, BoryaEntity borya, String said, String event) {
        speak(player, borya, said);
        if (player.getUUID().equals(talking) && !(said.isEmpty() && event.isEmpty())) {
            history.add("", said, event);
            begin(player);
        }
    }

    /**
     * Something stands in his way: he tells it himself, in the words of the model. Without a model to ask, or when it is busy
     * or does not answer, there is a ready line.
     */
    public static void trouble(ServerPlayer player, BoryaEntity borya) {
        String fact = Surroundings.hitch(borya, player);
        String ready = borya.hitch().ready(borya.bricks());
        boolean busy = pending != null || turn != null || looking != null || photo != null;
        if (busy || !Settings.get().chat || !AI_OK.equals(status()) || !silent(borya).isEmpty()
            || !player.level().getServer().isSingleplayerOwner(player.nameAndId())) {
            report(player, borya, ready, fact);
            return;
        }

        List<ChatApi.Message> messages = new ArrayList<>();
        messages.add(new ChatApi.Message("system", persona));
        history.into(messages);
        messages.add(new ChatApi.Message("user", "[Что сейчас вокруг]\n" + Surroundings.self(borya, player, (ServerLevel)borya.level())
            + "\n\n[Что случилось]\n" + fact + "\nИгрок этого ещё не знает и ничего сейчас не говорил. Скажи ему об этом сам, action — просто_сказать."));
        ask(player, messages, reply -> {
            boolean still = Wheel.nearest2(player) == borya && silent(borya).isEmpty() && borya.hitch().reason(borya.level().getGameTime()) != null;
            if (still) {
                report(player, borya, reply.text().isEmpty() ? ready : reply.text(), fact);
            }
        }, trouble -> report(player, borya, ready, fact));
    }

    private static String status() {
        return AiSettings.status(AiSettings.url(), AiSettings.model(), AiSettings.apiKey(), AiSettings.temperatureText(), AiSettings.tokensText(), AiSettings.timeoutText());
    }

    private static void hear(ServerPlayer player, String raw) {
        if (!player.level().getServer().isSingleplayerOwner(player.nameAndId())) {
            return;
        }
        if (!Settings.get().chat) {
            if (!toldOff && Addressee.named(raw, "")) {
                toldOff = true;
                tell(player, "Чат с Борей выключен. Включить: Esc → Настройки → Настройки Бори → Чат с Борей.");
            }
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
            boolean waited = pending != null || turn != null || looking != null || photo != null;
            cancel();
            begin(player);
            history.add(line, "", Deeds.stop(player, borya, waited));
            return;
        }

        String wrong = status();
        if (!AI_OK.equals(wrong)) {
            player.sendSystemMessage(Component.translatable(wrong).withStyle(ChatFormatting.GRAY));
            return;
        }

        cancel();
        begin(player);
        moment = Moment.of(player);
        if (Addressee.look(line)) {
            turnTo(player, borya, () -> lookAround(player, borya, line, true));
        } else {
            lookAround(player, borya, line, false);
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

    private static void lookAround(ServerPlayer player, BoryaEntity borya, String line, boolean shown) {
        looking = new Looking(player.getUUID(), borya.getUUID(), line, Surroundings.begin(borya, player, shown));
    }

    private static void send(ServerPlayer player, BoryaEntity borya, String line, LookAround look) {
        String now = look.words() + "\n" + Deeds.possible(player, borya);
        List<ChatApi.Message> messages = new ArrayList<>();
        messages.add(new ChatApi.Message("system", persona));
        String remembered = Deeds.remembered(player, borya);
        if (!remembered.isEmpty()) {
            messages.add(new ChatApi.Message("system", remembered));
        }
        history.into(messages);
        messages.add(new ChatApi.Message("user", "[Что сейчас вокруг]\n" + now + "\n\n[Игрок говорит]\n" + line));
        if (look.longestMicros() > LOOK_BUDGET / 1000L) {
            McFriend.LOGGER.info("Чат: осмотр держал тик {} мкс, это «{}»", look.longestMicros(), look.slowest());
        }
        ask(player, messages, reply -> answered(player, line, messages, reply));
    }

    private static void ask(ServerPlayer player, List<ChatApi.Message> messages, java.util.function.Consumer<Reply> then) {
        ask(player, messages, then, trouble -> tell(player, "Боря не ответил: " + trouble.word));
    }

    private static void ask(ServerPlayer player, List<ChatApi.Message> messages, java.util.function.Consumer<Reply> then, java.util.function.Consumer<Reply.Trouble> failed) {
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
            Reply.Trouble trouble = cause instanceof Reply.Failed known ? known.trouble : Reply.Trouble.NETWORK;
            McFriend.LOGGER.warn("Чат: запрос не удался — {}", cause instanceof Reply.Failed ? cause.getMessage() : cause.getClass().getSimpleName());
            failed.accept(trouble);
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
            Deeds.Outcome outcome = Deeds.perform(player, borya, deed, reply, moment);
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
            : borya.level().getMaxLocalRawBrightness(player.blockPosition()) < 4 && !borya.lights(player.getEyePosition()) ? "вокруг темно"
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

    /** A line of the talk: at once in the chat, with the voice and the face in their turn. */
    static void speak(ServerPlayer player, BoryaEntity borya, String text) {
        if (!text.isEmpty()) {
            for (ServerPlayer near : player.level().players()) {
                if (near == player || hears(near, borya)) {
                    write(near, borya, text);
                }
            }
            borya.bubble().talk(text);
        }
    }

    /** His own ready lines: everyone near reads them in their own language, with the talk turned off too. */
    public static void echo(BoryaEntity borya, Lines.Phrase phrase) {
        if (borya.level() instanceof ServerLevel world) {
            for (ServerPlayer player : world.players()) {
                if (hears(player, borya) || active(player) && Wheel.nearest2(player) == borya) {
                    String text = phrase.textFor(PlayerLanguage.code(player));
                    if (!text.isEmpty()) {
                        write(player, borya, text);
                    }
                }
            }
        }
    }

    private static boolean hears(ServerPlayer player, BoryaEntity borya) {
        return player.distanceTo(borya) <= HEARD;
    }

    public static void write(ServerPlayer player, BoryaEntity borya, String text) {
        player.sendSystemMessage(Component.literal("<" + borya.getName().getString() + "> " + text));
    }

    static void tell(ServerPlayer player, String text) {
        if (player != null) {
            player.sendSystemMessage(Component.literal(text).withStyle(ChatFormatting.GRAY));
        }
    }
}
