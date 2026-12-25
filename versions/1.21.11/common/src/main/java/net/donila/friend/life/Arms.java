package net.donila.friend.life;

import java.util.List;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.task.CraftsForYou;
import net.donila.friend.task.Foe;
import net.donila.friend.task.Gear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** After a fight with bare paws he makes himself a sword, or says what keeps him from it. */
public final class Arms implements Part {
    private static final int OFTEN = 40;
    private static final int EVERY = 2;
    private static final String TOPIC = "меч";
    private static final String FIGHT = "бой";
    private static final int FIGHT_EVERY = 3;
    /** He has just fought without a sword. */
    public boolean fist;
    /** He has just run away because he cannot fight at all. */
    public boolean ran;

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        Life life = who.life();
        if (!this.fist && !this.ran || who.tickCount % OFTEN != 0 || you == null || life.craft != null || who.errand() != null || who.isSleeping() || who.inFaint() || Foe.nearbyDangerous(who)) {
            return;
        }
        if (this.ran) {
            this.ran = false;
            if (!OpenSkills.fight() && life.offers(Life.day(world), FIGHT, FIGHT_EVERY)) {
                BoryaChat.report(you, who, "Я от них бегаю, драться-то не умею. Научи: клавиша K, ветка боя.", "Боря убежал от врага: навык боя не открыт");
            }
            return;
        }
        this.fist = false;
        if (Gear.hasSword(who)) {
            return;
        }
        int skill = Gear.swordSkill();
        for (String sword : skill >= 2 ? List.of("stone_sword", "wooden_sword") : skill == 1 ? List.of("wooden_sword") : List.<String>of()) {
            if (CraftsForYou.plan(who, you, sword, 1, false).ready()) {
                life.craft = new CraftOrder(you.getUUID(), sword, 1, CraftOrder.To.KEEP);
                BoryaChat.report(you, who, "Всё, хватит лапами махать. Сделаю себе меч.", "Боря дрался лапами и взялся сделать себе меч");
                return;
            }
        }
        long day = Life.day(world);
        if (!life.offers(day, TOPIC, EVERY)) {
            return;
        }
        if (skill == 0) {
            BoryaChat.report(you, who, "Лапами драться больно. Научи меня мечу: клавиша K, ветка боя.", "Боря дерётся лапами: навык меча не открыт");
        } else {
            BoryaChat.report(you, who, "Мне бы меч, а сделать не из чего. Дашь дерева?", "Боря дерётся лапами: на меч нет материалов");
        }
    }
}
