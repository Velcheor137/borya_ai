package net.donila.friend.life;

import java.util.List;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.task.Foe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/** Now and then he starts a talk himself, for no reason but a good mood. Left without an answer, he does it ever more rarely. */
final class Chatter implements Part {
    private static final int OFTEN = 100;
    private static final int FIRST = 4800;
    static final int LEAST = 8400;
    static final int MORE = 8400;
    static final int UNANSWERED = 2;
    private static final double NEAR = 16.0;
    static final List<String> IDEAS = List.of(
        "Скажи что-нибудь забавное о том, что сейчас видно вокруг: придумай, что об этом думают мобы, блоки или погода.",
        "Похвастайся небылицей о своём кошачьем подвиге, с неожиданной концовкой.",
        "Объяви новый кошачий закон, который только что придумал, и с важным видом объясни, зачем он нужен.",
        "По-дружески подколи игрока: по тому, что у него в руках, чем он занят или где вы стоите.",
        "Предложи затею на ближайшие полчаса, которая подходит к времени дня, месту и вещам игрока, и разожги его.",
        "Вспомни вслух хорошее или смешное из ваших разговоров выше или из описания. Там ничего нет — общих воспоминаний не выдумывай, а порадуйся, что вы вместе.",
        "Поделись одной хитростью об игре, в которой уверен полностью и которая пригодится там, где вы сейчас. Управление и кнопки не объясняй.",
        "Задай игроку неожиданный смешной вопрос про мир Minecraft и сразу скажи свой ответ.",
        "Заспорь о пустяке: выбери моба, блок или еду и горячо докажи, что оно лучше или хуже всех.",
        "Ты просто очень доволен жизнью. Скажи, чем именно, так, чтобы и игроку стало веселее.");
    private long next;
    private long talkedAt;
    private int unanswered;
    private int last = -1;

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0) {
            return;
        }
        long now = world.getServer().getTickCount();
        if (this.next == 0L) {
            this.next = now + FIRST;
        }
        if (now < this.next || you == null || you.distanceTo(who) > NEAR || Life.busy(you) || Foe.nearbyDangerous(who)) {
            return;
        }
        RandomSource random = who.getRandom();
        int idea = other(this.last, random);
        if (!BoryaChat.chats(you, who, IDEAS.get(idea))) {
            return;
        }
        this.unanswered = this.talkedAt == 0L || BoryaChat.spokeAt(you) > this.talkedAt ? 0 : Math.min(this.unanswered + 1, UNANSWERED);
        this.talkedAt = now;
        this.last = idea;
        this.next = now + pause(this.unanswered, random);
    }

    /** From seven to fourteen minutes, and twice as long after each time nobody has answered. */
    static int pause(int unanswered, RandomSource random) {
        return LEAST + random.nextInt(MORE) << unanswered;
    }

    /** Any idea but the last one. */
    static int other(int last, RandomSource random) {
        int idea = random.nextInt(last < 0 ? IDEAS.size() : IDEAS.size() - 1);
        return last >= 0 && idea >= last ? idea + 1 : idea;
    }
}
