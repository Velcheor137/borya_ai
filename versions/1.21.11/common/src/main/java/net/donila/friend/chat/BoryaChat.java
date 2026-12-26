package net.donila.friend.chat;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.donila.friend.McFriend;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Marks;
import net.donila.friend.errand.Moment;
import net.donila.friend.errand.Reminders;
import net.donila.friend.mind.Settings;
import net.donila.friend.platform.Platform;
import net.donila.friend.settings.AiSettings;
import net.donila.friend.talk.Lines;
import net.donila.friend.task.Foe;
import net.donila.friend.wheel.Wheel;
import net.donila.friend.voice.Ears;
import net.donila.friend.voice.Hearing;
import net.donila.friend.voice.ModelFiles;
import net.donila.friend.voice.Voice;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

/**
 * The talk with Borya in the ordinary chat of a single-player world, also when it is opened to friends: then everybody has to
 * call him by name, he answers one after another, and the talk is one for all, signed with names. Everything here runs on the server thread;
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
    /** Away for so long in real time, he is glad to see the player again. */
    private static final long AWAY = 3_600_000L;
    private static final List<String> GLAD = List.of("О, ты! Рад тебя видеть.", "Привет! А я тут за всем присматривал.", "Пришёл! То есть я не ждал. Почти.", "Привет-привет. Всё на месте, я проверил.");
    /** He looks around for so long in one tick, in nanoseconds. */
    private static final long LOOK_BUDGET = 3_000_000L;

    private static final Deque<Heard> heard = new ArrayDeque<>();
    private static final History history = new History();
    private static String persona = "";
    private static UUID talking;
    /** Everybody who has talked with him since the world was opened. */
    private static final Set<UUID> talked = new HashSet<>();
    /** The end of their last talk is already in this one. */
    private static final Set<UUID> recalled = new HashSet<>();
    /** He has seen them since they came into the world. */
    private static final Set<UUID> met = new HashSet<>();
    /** Whom he is thinking for now. */
    private static UUID thinker;
    private static final Quota quota = new Quota();
    private static int activeTo;
    private static int number;
    private static CompletableFuture<Reply> pending;
    private static Turn turn;
    private static Looking looking;
    private static Photo photo;
    private static int photoNotBefore;
    private static Moment moment;
    /** The question whose buttons each player already has in the chat. */
    private static final Map<UUID, String> asked = new HashMap<>();
    /** What is left of a request with several parts. */
    private static Steps steps;
    private static final int LEARNS_MOST = 3;
    private static int learned;
    /** Told once in a world that the talk is off: without it he only seems deaf. */
    private static final Set<UUID> toldOff = new HashSet<>();
    /** The line he is thinking about was said with the voice. */
    private static boolean voiced;
    /** What he says this moment answers such a line: only then his voice sounds. */
    private static boolean aloud;
    /** When each player has last said something to him. */
    private static final Map<UUID, Integer> spoken = new HashMap<>();
    /** He has been told not to chatter: till then he does not begin a talk himself. */
    private static int hushTo;
    private static final int HUSH_TICKS = 72000;
    /** The words of the player do not come through: told once until they do. */
    private static boolean toldDeaf;

    /** @param aloud said with the voice, not typed */
    private record Heard(UUID player, String line, boolean aloud) {
    }

    /** He turns to what the player shows first, and only then looks. */
    private record Turn(UUID player, UUID borya, Vec3 point, int until, Runnable then) {
    }

    /** @param then gets what he has seen */
    private record Looking(UUID player, UUID borya, LookAround look, BiConsumer<ServerPlayer, BoryaEntity> then) {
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
        Platform.get().events().playerChat((player, line) -> heard.add(new Heard(player.getUUID(), line, false)));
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
            left(player.getUUID());
        });
        Platform.get().network().s2c(PhotoAsk.TYPE, PhotoAsk.CODEC);
        Platform.get().network().s2c(LookAsk.TYPE, LookAsk.CODEC);
        Platform.get().network().c2sLarge(PhotoTaken.TYPE, PhotoTaken.CODEC, PhotoTaken.LARGEST + 64);
        Platform.get().network().onServer(PhotoTaken.TYPE, (taken, context) -> context.server().execute(() -> photoTaken(context.player(), taken)));
    }

    private static void reset() {
        cancel();
        heard.clear();
        history.clear();
        talking = null;
        talked.clear();
        recalled.clear();
        met.clear();
        Interpreter.clear();
        quota.clear();
        activeTo = 0;
        spoken.clear();
        hushTo = 0;
        photoNotBefore = 0;
        toldOff.clear();
        toldDeaf = false;
        Hearing.open(null);
        moment = null;
        asked.clear();
        steps = null;
        Confirm.clear();
    }

    /** One player has left the world, the talk with the others goes on. */
    private static void left(UUID who) {
        if (who.equals(thinker)) {
            cancel();
        }
        if (who.equals(talking)) {
            talking = null;
        }
        if (steps != null && steps.player().equals(who)) {
            steps = null;
        }
        asked.remove(who);
        met.remove(who);
        Interpreter.clear(who);
        Confirm.clear(who);
    }

    private static void cancel() {
        number++;
        thinker = null;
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
        for (int left = heard.size(); left > 0; left--) {
            Heard one = heard.poll();
            ServerPlayer player = server.getPlayerList().getPlayer(one.player());
            if (player != null && waitsTurn(player, one.line())) {
                heard.add(one);
            } else if (player != null) {
                aloud = one.aloud();
                try {
                    hear(player, one.line());
                } finally {
                    aloud = false;
                }
            }
        }

        if (server.getTickCount() % 10 == 0) {
            server.getPlayerList().getPlayers().forEach(BoryaChat::remindAndAsk);
            goOn(server);
            Hearing.open(server.getPlayerList().getPlayers().stream().filter(BoryaChat::listensTo).map(ServerPlayer::getUUID).findFirst().orElse(null));
            if (Hearing.sounds()) {
                server.getPlayerList().getPlayers().stream().filter(BoryaChat::listensTo).findFirst().ifPresent(BoryaChat::getsReady);
            }
        }
        short[] guess = Hearing.guess(System.currentTimeMillis());
        if (guess != null && server.getPlayerList().getPlayers().stream().filter(BoryaChat::listensTo).anyMatch(BoryaChat::ownEars)) {
            Ears.words(guess);
        }
        short[] phrase = Hearing.take(System.currentTimeMillis());
        if (phrase != null) {
            server.getPlayerList().getPlayers().stream().filter(BoryaChat::listensTo).findFirst().ifPresent(player -> understand(player, phrase));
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
                if (now.look().longestMicros() > LOOK_BUDGET / 1000L) {
                    McFriend.LOGGER.info("Чат: осмотр держал тик {} мкс, это «{}»", now.look().longestMicros(), now.look().slowest());
                }
                now.then().accept(player, borya);
            }
        }

        if (photo != null && server.getTickCount() >= photo.until()) {
            blind(server.getPlayerList().getPlayer(photo.player()), photo, "кадр не пришёл вовремя");
        }
    }

    /** His ears are open only for the host beside him, and only when the words can be made out. */
    private static boolean listensTo(ServerPlayer player) {
        if (!Settings.get().voice || !Settings.get().chat || !Rights.host(player) || !AI_OK.equals(status()) || !AiSettings.hears() && !Ears.knows(Interpreter.locale(player))) {
            return false;
        }
        BoryaEntity borya = Wheel.nearest2(player);
        return borya != null && hears(player, borya) && silent(borya).isEmpty();
    }

    /** The voice and the ears are fetched and loaded as soon as the player speaks near him. */
    private static void getsReady(ServerPlayer player) {
        Voice.want();
        if (Ears.knows(Interpreter.locale(player))) {
            boolean had = Ears.state() != ModelFiles.State.NONE;
            Ears.want();
            if (!had && Ears.state() == ModelFiles.State.FETCHES) {
                tell(player, "Скачиваю Боре распознавание речи, около 230 МБ, один раз. Потом он будет понимать тебя быстрее, и твой голос не будет уходить в интернет.");
            }
        }
    }

    /** The words are made out on this computer. */
    private static boolean ownEars(ServerPlayer player) {
        return Ears.ready() && Ears.knows(Interpreter.locale(player));
    }

    private static CompletableFuture<String> words(ServerPlayer player, short[] phrase) {
        if (!ownEars(player)) {
            return SpeechApi.words(AiSettings.apiKey(), Hearing.wav(phrase));
        }
        return Ears.words(phrase);
    }

    private static void understand(ServerPlayer player, short[] phrase) {
        if (!ownEars(player) && !AiSettings.hears()) {
            // The ears are not here yet, and there is nobody else to ask.
            return;
        }
        Settings settings = Settings.get();
        if (!settings.voiceTold && !ownEars(player)) {
            settings.voiceTold = true;
            settings.save();
            tell(player, "Боря слышит твой голос, когда ты рядом. Чтобы разобрать слова, сказанное уходит в DeepSeek" + (Ears.state() == ModelFiles.State.FETCHES ? ", пока не скачается распознавание" : "") + ". Выключить: Настройки Бори → Поведение → Разговор голосом. Эту фразу я никуда не отправил, скажи её ещё раз.");
            return;
        }
        MinecraftServer server = player.level().getServer();
        UUID who = player.getUUID();
        long began = System.currentTimeMillis();
        words(player, phrase).whenComplete((words, error) -> server.execute(() -> {
            ServerPlayer you = server.getPlayerList().getPlayer(who);
            if (you == null) {
                return;
            }
            if (error == null) {
                toldDeaf = false;
                McFriend.LOGGER.info("Голос: фраза {} мс, разобрал за {} мс, знаков {}", phrase.length * 1000L / Voice.RATE, System.currentTimeMillis() - began, words.length());
                said(you, words);
                return;
            }
            Throwable cause = error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
            McFriend.LOGGER.warn("Голос: слова не разобраны — {}", cause instanceof Reply.Failed ? cause.getMessage() : cause.getClass().getSimpleName());
            if (!toldDeaf) {
                toldDeaf = true;
                untold(you, "Боря не расслышал: ", cause instanceof Reply.Failed known ? known.trouble : Reply.Trouble.NETWORK);
            }
        }));
    }

    /** A line said with the voice: he answers it aloud too. */
    public static void said(ServerPlayer player, String words) {
        if (!words.isBlank()) {
            heard.add(new Heard(player.getUUID(), words, true));
        }
    }

    /** He is thinking for somebody else: this one is answered next. Only the host may stop him at once. */
    private static boolean waitsTurn(ServerPlayer player, String line) {
        if (!thinks() || player.getUUID().equals(thinker)) {
            return false;
        }
        BoryaEntity borya = Wheel.nearest2(player);
        return borya != null && meant(player, borya, line) && !(Rights.host(player) && Addressee.stop(line, borya.getName().getString()));
    }

    /**
     * Among friends a line is for him only when he is called by name, or when it is a plain answer to his question. Alone a
     * talk goes on without the name.
     */
    private static boolean meant(ServerPlayer player, BoryaEntity borya, String line) {
        if (Addressee.named(line, borya.getName().getString())) {
            return true;
        }
        MinecraftServer server = player.level().getServer();
        if (Rights.alone(server)) {
            return active(player) || Wheel.waitAnswer(borya) || Confirm.now(player.getUUID(), server.getTickCount()) != null;
        }
        return Confirm.answer(line) != null && (Confirm.now(player.getUUID(), server.getTickCount()) != null || Wheel.waitAnswer(borya) && hears(player, borya));
    }

    /** Whose request with several parts is not finished yet, or {@code null}. */
    static UUID promised() {
        return steps == null ? null : steps.player();
    }

    /** A guest asks for something while Borya works for another player. */
    public static Deeds.Outcome busy(ServerPlayer player, BoryaEntity borya, ServerPlayer other) {
        String name = other.getName().getString();
        return Deeds.refuse(player, borya, "Я занят, меня попросил " + name + ". Потом, ладно?", "Не сделано: Боря выполняет просьбу игрока " + name);
    }

    /** Into the talk; among friends with the name of the one he talks with. */
    private static void remember(ServerPlayer player, String line, String said, String event) {
        if (player == null) {
            history.add(line, said, event);
            return;
        }
        String name = Rights.alone(player.level().getServer()) ? "" : player.getName().getString();
        BoryaEntity borya = Wheel.nearest2(player);
        recall(player, borya);
        List<History.Pair> gone = history.add(player.getUUID(), name.isEmpty() || line.isEmpty() ? line : name + ": " + line, said,
            name.isEmpty() || event.isEmpty() ? event : event + " (игрок " + name + ")");
        if (borya != null) {
            gone.stream().filter(pair -> pair.who() != null && !pair.mark()).collect(Collectors.groupingBy(History.Pair::who)).forEach((who, pairs) -> digest(player.level().getServer(), borya, who, pairs));
            borya.talks().keeps(player.getUUID(), history.of(player.getUUID()));
        }
    }

    /** The end of the last talk comes back once, before anything new is said. */
    private static void recall(ServerPlayer player, BoryaEntity borya) {
        if (borya != null && recalled.add(player.getUUID())) {
            Talks.Talk talk = borya.talks().of(player.getUUID());
            history.restore(player.getUUID(), talk.tail, Talks.ago(System.currentTimeMillis() - talk.seen));
        }
    }

    /** What goes out of the talk stays as a few sentences: in the words of the model for the host, otherwise as it was said. */
    private static void digest(MinecraftServer server, BoryaEntity borya, UUID who, List<History.Pair> gone) {
        Talks.Talk talk = borya.talks().of(who);
        String plain = Talks.plain(talk.summary, gone);
        ServerPlayer player = server.getPlayerList().getPlayer(who);
        String before = talk.summary;
        // The world may be left before the model answers.
        talk.summary = plain;
        if (player == null || !asks(player)) {
            return;
        }
        List<ChatApi.Message> messages = List.of(
            new ChatApi.Message("system", "Ты ведёшь память кота Бори о разговорах с игроком. Сожми прежнюю память и новый кусок разговора в три-пять коротких предложений, вместе до 400 знаков."
                + " Оставь то, что игрок рассказал о себе и что ему важно, о чём шутили, что задумали и не закончили. Мелкие поручения, пароли, адреса и телефоны не пиши. Ответь только этими предложениями, на языке игрока."),
            new ChatApi.Message("user", (before.isEmpty() ? "" : "Прежняя память: " + before + "\n\n") + "Разговор:\n" + Talks.lines(gone)));
        ChatApi.ask(AiSettings.access(), messages, null).whenComplete((reply, error) -> server.execute(() -> {
            if (error != null) {
                McFriend.LOGGER.warn("Чат: разговор не пересказан — {}", error.getClass().getSimpleName());
            } else if (!reply.text().isEmpty()) {
                // If the player has asked to forget meanwhile, this talk is no longer kept.
                talk.summary = ChatText.shorten(reply.text(), Talks.SUMMARY);
            }
        }));
    }

    /** Whether the model may be asked for this player without a request of his. */
    private static boolean asks(ServerPlayer player) {
        return Settings.get().chat && Rights.host(player) && AI_OK.equals(status());
    }

    /** The talk is forgotten, also what was kept of the earlier ones. */
    private static void forget(ServerPlayer player, BoryaEntity borya) {
        history.forget(player.getUUID());
        borya.talks().forget(player.getUUID());
    }

    /** Only what was said about this. */
    static boolean forget(ServerPlayer player, BoryaEntity borya, String words) {
        return history.forget(player.getUUID(), words) | borya.talks().forget(player.getUUID(), words);
    }

    /** They meet after a while: he is glad, and remembers what they have not finished. */
    private static void meet(ServerPlayer player, BoryaEntity borya) {
        Talks.Talk talk = borya.talks().of(player.getUUID());
        long now = System.currentTimeMillis();
        if (met.contains(player.getUUID())) {
            talk.seen = now;
            talk.left = steps != null && steps.player().equals(player.getUUID()) ? steps.left() : "";
            return;
        }
        if (!hears(player, borya) || thinks() || Foe.nearbyDangerous(borya)) {
            return;
        }
        met.add(player.getUUID());
        long away = now - talk.seen;
        String left = talk.left;
        boolean known = talk.seen > 0L;
        recall(player, borya);
        talk.seen = now;
        if (!known || away < AWAY && left.isEmpty()) {
            return;
        }
        if (!left.isEmpty() && asks(player) && offer(player, borya, "Привет! Мы в прошлый раз не закончили: " + left + ". Продолжить?", () -> {
            steps = new Steps(player.getUUID(), left, 0, player.level().getServer().getTickCount() + Steps.TICKS);
            return "Тогда продолжаю.";
        })) {
            return;
        }
        tells(player, borya, "Игрок вернулся в мир, вы виделись " + Talks.ago(away) + ". Поздоровайся тепло, одной-двумя короткими фразами."
            + (talk.summary.isEmpty() ? "" : " Из прошлых разговоров ты помнишь: " + talk.summary + " Можешь к слову вспомнить что-то одно хорошее.")
            + (left.isEmpty() ? "" : " Вы не закончили: " + left + ".") + " Не спрашивай, где игрок был, и не упрекай, что его долго не было.",
            GLAD.get(borya.getRandom().nextInt(GLAD.size())), () -> true);
    }

    private static boolean thinks() {
        return pending != null || turn != null || looking != null || photo != null;
    }

    /** One part of the request is done, and he is free: the model begins the next one. */
    private static void goOn(MinecraftServer server) {
        if (steps == null || thinks()) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(steps.player());
        BoryaEntity borya = player == null ? null : Wheel.nearest2(player);
        if (server.getTickCount() > steps.until() || borya != null && borya.perished()) {
            steps = null;
        } else if (borya != null && silent(borya).isEmpty() && !Deeds.busy(borya) && Confirm.now(player.getUUID(), server.getTickCount()) == null
            && !Wheel.waitAnswer(borya) && AI_OK.equals(status()) && Settings.get().chat) {
            learned = 0;
            moment = Moment.of(player);
            voiced = false;
            thinker = player.getUUID();
            String line = steps.line();
            LookAround look = Surroundings.begin(borya, player, false);
            looking = new Looking(player.getUUID(), borya.getUUID(), look, (you, he) -> send(you, he, line, look, true));
        }
    }

    /** Something has not worked out: the parts that come after it make no sense any more. */
    public static void giveUpSteps(ServerPlayer player) {
        if (steps != null && steps.player().equals(player.getUUID())) {
            tell(player, "Остальное пока не делаю: " + steps.left());
            steps = null;
        }
    }

    /** An order from the window: the same deed as from the chat, only without the model. */
    public static boolean order(ServerPlayer player, Reply.Call call, Moment where) {
        BoryaEntity borya = Wheel.nearest2(player);
        String silent = borya == null ? "Боря далеко и не слышит" : silent(borya);
        Deed deed = Deed.of(call.action());
        if (!silent.isEmpty()) {
            tell(player, silent);
        } else if (deed != null && deed != Deed.TALK && deed != Deed.LOOK) {
            if (Rights.denied(player, borya, deed).isEmpty()) {
                steps = null;
            }
            Deeds.Outcome outcome = Deeds.perform(player, borya, deed, new Reply("", call, 0, 0, 0), where);
            if (talked.contains(player.getUUID())) {
                remember(player, "", outcome.said(), outcome.event());
            }
            return outcome.done();
        }
        return false;
    }

    public static ListTag orders(ServerPlayer player, BoryaEntity borya) {
        return Deeds.orders(player, borya);
    }

    public static ListTag memories(ServerPlayer player, BoryaEntity borya) {
        return Deeds.memories(player, borya);
    }

    /** What lies in his own chests, for the window. */
    public static ListTag finds(BoryaEntity borya) {
        ListTag list = new ListTag();
        CraftDeeds.finds(borya).forEach(line -> list.add(net.minecraft.nbt.StringTag.valueOf(line)));
        return list;
    }

    /** A button in the chat, or the same words typed as a command. */
    public static void pressed(ServerPlayer player, String words) {
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null) {
            tell(player, "Боря далеко и не слышит");
        } else if (words.equals(STOP)) {
            boolean mayStop = Rights.disturbs(player, borya) == null;
            Deeds.stop(player, borya, false);
            steps = mayStop ? null : steps;
        } else if (words.equals(Confirm.YES) || words.equals(Confirm.NO)) {
            confirmed(player, "", words.equals(Confirm.YES));
        } else if (words.equals(WHERE)) {
            Deeds.show(player, borya, "");
        } else if (Deeds.answers(player, borya).stream().anyMatch(answer -> answer.id().equals(words))) {
            Wheel.choice(player, borya, words, null);
        } else {
            heard.add(new Heard(player.getUUID(), borya.getName().getString() + ", " + words, false));
        }
    }

    /** @return {@code false} when he has not asked anything */
    private static boolean confirmed(ServerPlayer player, String line, boolean yes) {
        Confirm.Ask one = Confirm.now(player.getUUID(), player.level().getServer().getTickCount());
        if (one == null) {
            return false;
        }
        if (player.getUUID().equals(thinker)) {
            cancel();
        }
        begin(player);
        BoryaEntity borya = Wheel.nearest2(player);
        ServerPlayer other = yes && borya != null ? Rights.disturbs(player, borya) : null;
        Deeds.Outcome outcome = other != null ? busy(player, borya, other) : MoreDeeds.answer(player, one, yes);
        remember(player, line, outcome.said(), outcome.event());
        if (!yes || !outcome.done()) {
            giveUpSteps(player);
        }
        return true;
    }

    private static void remindAndAsk(ServerPlayer player) {
        BoryaEntity borya = Wheel.nearest2(player);
        if (borya == null || !silent(borya).isEmpty() || !Rights.host(player) && !Rights.guest(player)) {
            return;
        }
        meet(player, borya);
        Reminders.One due = borya.reminders().due(player.getUUID(), borya.level().getGameTime());
        if (due != null) {
            report(player, borya, "Ты просил напомнить: " + due.text(), "Боря напомнил: " + due.text());
        }

        boolean near = Rights.alone(player.level().getServer()) || hears(player, borya);
        List<WheelShow.Answer> answers = near && Wheel.waitAnswer(borya) ? Deeds.answers(player, borya) : List.of();
        String question = answers.stream().map(WheelShow.Answer::id).collect(Collectors.joining(" "));
        if (!question.equals(asked.getOrDefault(player.getUUID(), ""))) {
            asked.put(player.getUUID(), question);
            if (!answers.isEmpty()) {
                MutableComponent line = Component.empty();
                answers.forEach(answer -> line.append(button(Interpreter.ready(player, answer.text()), answer.id())).append(" "));
                Interpreter.send(player, line);
            }
        }
    }

    static void buttons(ServerPlayer player, String... words) {
        MutableComponent line = Component.empty();
        for (String word : words) {
            line.append(button(Interpreter.ready(player, switch (word) {
                case STOP -> "Стоп";
                case WHERE -> "Покажи где";
                case Confirm.YES -> "Да";
                case Confirm.NO -> "Нет";
                default -> word;
            }), word)).append(" ");
        }
        Interpreter.send(player, line);
    }

    private static Component button(String text, String word) {
        return Component.literal("[" + text + "]").withStyle(style -> style.withColor(ChatFormatting.GOLD).withClickEvent(new ClickEvent.RunCommand("/" + COMMAND + " " + word)));
    }

    /** He says himself how an errand has ended; the talk remembers it for the next question. */
    public static void report(ServerPlayer player, BoryaEntity borya, String said, String event) {
        speak(player, borya, said);
        if (talked.contains(player.getUUID()) && !(said.isEmpty() && event.isEmpty())) {
            remember(player, "", said, event);
            begin(player);
        }
    }

    /**
     * Something stands in his way: he tells it himself, in the words of the model. Without a model to ask, or when it is busy
     * or does not answer, there is a ready line.
     */
    public static void trouble(ServerPlayer player, BoryaEntity borya) {
        tells(player, borya, Surroundings.hitch(borya, player), borya.hitch().ready(borya.bricks()), () -> borya.hitch().reason(borya.level().getGameTime()) != null);
    }

    /**
     * A question of his own with «да» and «нет». Not while he is talking or waiting for another answer.
     *
     * @param yes does it and returns what he says then, or an empty string when he could not and has said why
     */
    public static boolean offer(ServerPlayer player, BoryaEntity borya, String question, Supplier<String> yes) {
        return offer(player, borya, question, yes, () -> {
        });
    }

    /** @param no what follows from the refusal, besides that nothing is done */
    public static boolean offer(ServerPlayer player, BoryaEntity borya, String question, Supplier<String> yes, Runnable no) {
        if (thinks() || steps != null || !silent(borya).isEmpty() || Wheel.waitAnswer(borya) || Confirm.now(player.getUUID(), player.level().getServer().getTickCount()) != null) {
            return false;
        }
        Deeds.Outcome asked = MoreDeeds.ask(player, borya, question, () -> {
            String said = yes.get();
            return said.isEmpty() ? new Deeds.Outcome("", "Игрок согласился, но Боря сейчас не может и не делает: " + question, false)
                : Deeds.say(player, borya, said, "Игрок согласился, Боря делает: " + question);
        }, () -> {
            no.run();
            return Deeds.say(player, borya, "Ладно, не буду.", "Игрок отказался, ничего не сделано");
        });
        if (talked.contains(player.getUUID())) {
            remember(player, "", asked.said(), asked.event());
            begin(player);
        }
        return true;
    }

    /** He has asked with a ready line of his own: the player may answer «да» or «нет», and the model knows what he waits for. */
    public static void waits(ServerPlayer player, BoryaEntity borya, String question, Supplier<String> yes, Supplier<String> no) {
        int now = player.level().getServer().getTickCount();
        if (!Settings.get().chat || Confirm.now(player.getUUID(), now) != null) {
            return;
        }
        Confirm.ask(new Confirm.Ask(player.getUUID(), question, () -> Deeds.say(player, borya, yes.get(), "Игрок согласился: " + question),
            () -> Deeds.say(player, borya, no.get(), "Игрок отказался: " + question), now + Confirm.TICKS));
        buttons(player, Confirm.YES, Confirm.NO);
        if (talked.contains(player.getUUID())) {
            remember(player, "", "", "Боря спросил и ждёт ответа: " + question);
        }
    }

    /** Whether he could do it now if he were asked to. */
    public static boolean may(ServerPlayer player, BoryaEntity borya, String action) {
        return Deeds.may(player, borya, Deed.of(action));
    }

    /**
     * He begins to talk himself: the mod gives the facts, the model the words. Without a model there is a ready line, and
     * for a guest as well: nobody has asked, so it must not cost the host anything.
     *
     * @param still whether it is still worth saying when the answer comes
     */
    public static void tells(ServerPlayer player, BoryaEntity borya, String fact, String ready, BooleanSupplier still) {
        if (thinks() || !Settings.get().chat || !AI_OK.equals(status()) || !silent(borya).isEmpty()
            || !Rights.host(player)) {
            report(player, borya, ready, fact);
            return;
        }

        starts(player, borya, Surroundings.self(borya, player, (ServerLevel)borya.level()),
            "[Что случилось]\n" + fact + "\nИгрок этого ещё не знает и ничего сейчас не говорил. Скажи ему об этом сам, action — просто_сказать.", reply -> {
            if (Wheel.nearest2(player) == borya && silent(borya).isEmpty() && still.getAsBoolean()) {
                report(player, borya, reply.text().isEmpty() ? ready : reply.text(), fact);
            }
        }, trouble -> report(player, borya, ready, fact));
    }

    /** Nobody has spoken: the model gets what he sees and what he is to speak about. */
    private static void starts(ServerPlayer player, BoryaEntity borya, String around, String what, java.util.function.Consumer<Reply> then, java.util.function.Consumer<Reply.Trouble> failed) {
        voiced = false;
        recall(player, borya);
        List<ChatApi.Message> messages = new ArrayList<>();
        messages.add(new ChatApi.Message("system", persona));
        history.into(messages, player.getUUID());
        messages.add(new ChatApi.Message("user", "[Что сейчас вокруг]\n" + around + tongue(player) + "\n\n" + what));
        ask(player, messages, then, failed);
    }

    /**
     * He begins a talk himself. Only in the words of the model and only with the host, who has it; when it does not answer, he
     * just keeps silent.
     *
     * @return {@code false} when it is not the time for it
     */
    public static boolean chats(ServerPlayer player, BoryaEntity borya, String idea) {
        int now = player.level().getServer().getTickCount();
        if (now < hushTo || thinks() || steps != null || active(player) || !asks(player) || !silent(borya).isEmpty() || Wheel.waitAnswer(borya) || Confirm.now(player.getUUID(), now) != null) {
            return false;
        }
        thinker = player.getUUID();
        LookAround look = Surroundings.begin(borya, player, false);
        looking = new Looking(player.getUUID(), borya.getUUID(), look, (you, he) -> starts(you, he, look.words(),
            "[Тебе захотелось поболтать]\nНичего не случилось, игрок ничего не говорил, ты сам начинаешь разговор. " + idea
                + " Одна-три фразы, без приветствия и отчёта о делах, action — просто_сказать.", reply -> {
            if (!reply.text().isEmpty() && Wheel.nearest2(you) == he && silent(he).isEmpty()) {
                begin(you);
                report(you, he, reply.text(), "Боря сам начал разговор");
            }
        }, trouble -> { }));
        return true;
    }

    /** The tick when the player has last said something to him, or zero. */
    public static int spokeAt(ServerPlayer player) {
        return spoken.getOrDefault(player.getUUID(), 0);
    }

    /** He looks with his own eyes at what the player looks at and says what he thinks. */
    public static void glance(ServerPlayer player, BoryaEntity borya, String line) {
        if (thinks() || !Settings.get().chat || !AI_OK.equals(status()) || !silent(borya).isEmpty() || !Rights.host(player)) {
            speak(player, borya, "Не разглядел.");
            return;
        }
        voiced = false;
        List<ChatApi.Message> messages = new ArrayList<>();
        messages.add(new ChatApi.Message("system", persona));
        messages.add(new ChatApi.Message("user", "[Что сейчас вокруг]\n" + Surroundings.self(borya, player, (ServerLevel)borya.level()) + "\n\n[Игрок говорит]\n" + line));
        look(player, borya, line, messages, new Reply("Дай-ка гляну.", null, 0, 0, 0));
    }

    private static String status() {
        return AiSettings.status(AiSettings.url(), AiSettings.model(), AiSettings.apiKey(), AiSettings.temperatureText(), AiSettings.tokensText(), AiSettings.timeoutText());
    }

    private static void hear(ServerPlayer player, String raw) {
        boolean guest = Rights.guest(player);
        if (!guest && !Rights.host(player)) {
            return;
        }
        if (!Settings.get().chat || guest && Settings.get().friendLines == 0) {
            if (Addressee.named(raw, "") && toldOff.add(player.getUUID())) {
                tell(player, guest ? "Хозяин мира не включил чат с Борей для друзей. Колесо и окно Бори работают."
                    : "Чат с Борей выключен. Включить: Esc → Настройки → Настройки Бори → Чат с Борей.");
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
        if (!meant(player, borya, line)) {
            return;
        }
        spoken.put(player.getUUID(), player.level().getServer().getTickCount());
        Interpreter.heard(player.getUUID(), line);
        if (aloud) {
            Interpreter.send(player, Component.literal(Interpreter.ready(player, "Ты сказал: ") + line).withStyle(ChatFormatting.GRAY));
        }

        String silent = silent(borya);
        if (!silent.isEmpty()) {
            cancel();
            tell(player, silent);
            return;
        }

        if (Addressee.stop(line, name)) {
            boolean waited = thinks() || steps != null || Confirm.now(player.getUUID(), player.level().getServer().getTickCount()) != null;
            boolean mayStop = Rights.disturbs(player, borya) == null;
            Confirm.clear(player.getUUID());
            Marks.hide(player);
            cancel();
            begin(player);
            remember(player, line, "", Deeds.stop(player, borya, waited));
            steps = mayStop ? null : steps;
            return;
        }

        Boolean yes = Confirm.answer(line);
        if (yes != null && confirmed(player, line, yes)) {
            return;
        }

        String wrong = status();
        if (!AI_OK.equals(wrong)) {
            if (guest) {
                tell(player, "Боря пока не ответит: у хозяина мира не настроена связь с моделью.");
            } else {
                player.sendSystemMessage(Component.translatable(wrong).withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        if (guest) {
            int minutes = quota.take(player.getUUID(), Settings.get().friendLines, System.currentTimeMillis());
            if (minutes > 0) {
                tell(player, "Боря наговорился: в час он отвечает другу " + Settings.get().friendLines + " раз. Снова ответит через " + minutes + " мин.");
                return;
            }
            if (!talked.contains(player.getUUID())) {
                tell(player, "Боре отвечает нейросеть, которую выбрал хозяин мира. Туда уходит то, что ты пишешь Боре, и то, что он видит вокруг.");
            }
        }

        cancel();
        begin(player);
        if (aloud) {
            // At once, while he thinks: the player knows he has been heard.
            borya.level().playSound(null, borya.getX(), borya.getY(), borya.getZ(), SoundEvents.CAT_PURREOW, SoundSource.NEUTRAL, 0.7F, 1.1F + borya.getRandom().nextFloat() * 0.2F);
        }
        voiced = aloud;
        learned = 0;
        moment = Moment.of(player);
        if (Addressee.look(line)) {
            turnTo(player, borya, () -> lookAround(player, borya, line, true));
        } else {
            lookAround(player, borya, line, false);
        }
    }

    private static void begin(ServerPlayer player) {
        talking = player.getUUID();
        talked.add(talking);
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
        thinker = player.getUUID();
        turn = new Turn(player.getUUID(), borya.getUUID(), shownPoint(player), player.level().getServer().getTickCount() + TURN_TICKS, then);
    }

    static Vec3 shownPoint(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 far = eye.add(player.getViewVector(1.0F).scale(Surroundings.FAR));
        return player.level().clip(new ClipContext(eye, far, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)).getLocation();
    }

    private static void lookAround(ServerPlayer player, BoryaEntity borya, String line, boolean shown) {
        thinker = player.getUUID();
        LookAround look = Surroundings.begin(borya, player, shown);
        looking = new Looking(player.getUUID(), borya.getUUID(), look, (you, he) -> send(you, he, line, look, false));
    }

    private static void send(ServerPlayer player, BoryaEntity borya, String line, LookAround look, boolean goesOn) {
        String now = look.words() + "\n" + Deeds.possible(player, borya) + tongue(player) + who(player);
        List<ChatApi.Message> messages = new ArrayList<>();
        messages.add(new ChatApi.Message("system", persona));
        String remembered = Deeds.remembered(player, borya);
        if (!remembered.isEmpty()) {
            messages.add(new ChatApi.Message("system", remembered));
        }
        recall(player, borya);
        history.into(messages, player.getUUID());
        messages.add(new ChatApi.Message("user", "[Что сейчас вокруг]\n" + now + (goesOn ? "\n\n[Продолжение просьбы]\n" : voiced ? "\n\n[Игрок говорит вслух]\n" : "\n\n[Игрок говорит]\n") + line));
        ask(player, messages, reply -> answered(player, goesOn ? "" : line, messages, reply));
    }

    /** For what he says himself; to a line he answers in the language of the line. */
    private static String tongue(ServerPlayer player) {
        String locale = Interpreter.locale(player);
        return locale.startsWith("ru") ? "" : "\nЯзык игры у игрока: " + locale + ".";
    }

    /** Among friends the model has to know who is talking to him now. */
    private static String who(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (Rights.alone(server)) {
            return "";
        }
        String others = server.getPlayerList().getPlayers().stream().filter(one -> one != player).map(one -> one.getName().getString() + (Rights.host(one) ? " (хозяин мира)" : ""))
            .collect(Collectors.joining(", "));
        return "\nСейчас с Борей говорит " + player.getName().getString() + (Rights.host(player) ? ", хозяин мира" : ", гость") + ", в описании это «игрок». Ещё в мире: " + others
            + ". В разговоре выше реплики подписаны именами. Отвечай тому, кто говорит сейчас.";
    }

    private static void ask(ServerPlayer player, List<ChatApi.Message> messages, java.util.function.Consumer<Reply> then) {
        ask(player, messages, then, trouble -> untold(player, "Боря не ответил: ", trouble));
    }

    private static void ask(ServerPlayer player, List<ChatApi.Message> messages, java.util.function.Consumer<Reply> then, java.util.function.Consumer<Reply.Trouble> failed) {
        MinecraftServer server = player.level().getServer();
        UUID who = player.getUUID();
        thinker = who;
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
                aloud = voiced;
                try {
                    then.accept(reply);
                } finally {
                    aloud = false;
                }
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
            // Without a deed there is nothing to go on after.
            steps = line.isEmpty() ? null : steps;
            speak(player, borya, reply.text());
            remember(player, line, reply.text(), "");
            return;
        }

        Deed deed = Deed.of(reply.call().action());
        if (deed == null) {
            McFriend.LOGGER.warn("Чат: модель назвала незнакомое действие");
            if (!reply.text().isEmpty()) {
                speak(player, borya, reply.text());
            }
            remember(player, line, reply.text(), "");
        } else if (deed == Deed.LEARN) {
            learn(player, borya, line, messages, reply);
        } else if (deed == Deed.LOOK) {
            look(player, borya, line, messages, reply);
        } else {
            // Any new deed puts an end to the old request, unless it is its next part or the talk of somebody else.
            boolean keeps = steps != null && !steps.player().equals(player.getUUID()) && (Rights.free(deed) || !Rights.denied(player, borya, deed).isEmpty());
            steps = keeps ? steps : Steps.next(line.isEmpty() ? steps : null, player.getUUID(), reply.call().then(), player.level().getServer().getTickCount());
            Deeds.Outcome outcome = Deeds.perform(player, borya, deed, reply, moment);
            if (!outcome.done()) {
                giveUpSteps(player);
            }
            if (deed == Deed.FORGET_TALK) {
                forget(player, borya);
            } else {
                remember(player, line, outcome.said(), outcome.event());
            }
            if (deed == Deed.BYE) {
                activeTo = 0;
                hushTo = player.level().getServer().getTickCount() + HUSH_TICKS;
            }
        }
    }

    /** The model has asked for facts: it gets them and answers the same line again. */
    private static void learn(ServerPlayer player, BoryaEntity borya, String line, List<ChatApi.Message> messages, Reply reply) {
        if (++learned > LEARNS_MOST) {
            speak(player, borya, "Запутался я. Спроси ещё раз.");
            remember(player, line, "Запутался я. Спроси ещё раз.", "");
            return;
        }
        List<ChatApi.Message> more = new ArrayList<>(messages);
        more.add(new ChatApi.Message("assistant", reply.text().isEmpty() ? "Сейчас вспомню." : reply.text()));
        more.add(new ChatApi.Message("user", "[Справка: " + reply.call().choice() + "]\n" + Learn.about(player, borya, reply.call())
            + "\n[Теперь ответь игроку своими словами или сделай, что он просил. Больше трёх пунктов не перечисляй.]"));
        ask(player, more, next -> answered(player, line, more, next));
    }

    private static void look(ServerPlayer player, BoryaEntity borya, String line, List<ChatApi.Message> messages, Reply reply) {
        int now = player.level().getServer().getTickCount();
        // A picture would come from the guest's own screen, and nobody has asked the guest.
        String cannot = !AiSettings.canSee() ? "смотреть на картинки ему не разрешили"
            : !Rights.host(player) ? "смотреть он умеет только для хозяина мира"
            : now < photoNotBefore ? "он только что смотрел"
            : borya.distanceTo(player) > 32.0 ? "игрок слишком далеко"
            : Foe.nearbyDangerous(borya) ? "рядом опасность"
            : borya.level().getMaxLocalRawBrightness(player.blockPosition()) < 4 && !borya.lights(player.getEyePosition()) ? "вокруг темно"
            : "";
        if (!cannot.isEmpty()) {
            speak(player, borya, "Не разглядел.");
            remember(player, line, "Не разглядел.", "Боря не смог посмотреть: " + cannot);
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
            remember(player, asked.line(), reply.text(), "Боря посмотрел своими глазами");
        });
    }

    private static void blind(ServerPlayer player, Photo asked, String why) {
        photo = null;
        BoryaEntity borya = player == null ? null : Wheel.nearest2(player);
        McFriend.LOGGER.info("Чат: посмотреть не вышло — {}", why);
        if (borya != null && silent(borya).isEmpty()) {
            speak(player, borya, "Не разглядел.");
            remember(player, asked.line(), "Не разглядел.", "Боря не смог посмотреть");
        }
    }

    /** A line of the talk: at once in the chat, with the face in its turn, and aloud when the player has asked aloud. */
    static void speak(ServerPlayer player, BoryaEntity borya, String text) {
        if (!text.isEmpty()) {
            for (ServerPlayer near : player.level().players()) {
                if (near == player || hears(near, borya)) {
                    CompletableFuture<String> words = Interpreter.words(near, text, asks(near));
                    write(near, borya, words);
                    if (aloud && near == player) {
                        voice(near, borya, words);
                    }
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
                    String text = phrase.textFor(Interpreter.locale(player));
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
        write(player, borya, CompletableFuture.completedFuture(text));
    }

    private static void write(ServerPlayer player, BoryaEntity borya, CompletableFuture<String> words) {
        String name = borya.getName().getString();
        Interpreter.send(player, words, text -> Component.literal("<" + name + "> " + text));
    }

    private static void voice(ServerPlayer player, BoryaEntity borya, CompletableFuture<String> words) {
        String locale = Interpreter.locale(player);
        if (words.isDone()) {
            Voice.say(borya, words.join(), locale);
        } else {
            words.thenAccept(text -> player.level().getServer().execute(() -> Voice.say(borya, text, locale)));
        }
    }

    static void tell(ServerPlayer player, String text) {
        if (player != null) {
            Interpreter.send(player, Interpreter.words(player, text, asks(player)), said -> Component.literal(said).withStyle(ChatFormatting.GRAY));
        }
    }

    /** The model itself does not answer, so it is not asked for the words either. */
    private static void untold(ServerPlayer player, String what, Reply.Trouble trouble) {
        Interpreter.send(player, Component.literal(Interpreter.ready(player, what) + Interpreter.ready(player, trouble.word)).withStyle(ChatFormatting.GRAY));
    }
}
