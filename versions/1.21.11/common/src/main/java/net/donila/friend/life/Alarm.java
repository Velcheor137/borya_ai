package net.donila.friend.life;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.phys.Vec3;

/** Warns of a raid: before it begins, at every wave, and when the last ones hide somewhere. Ready words, there is no time to think. */
final class Alarm implements Part {
    private static final int OFTEN = 20;
    private static final int FEW = 3;
    /** The wave has been going on for so long: the player does not find the rest. */
    private static final long HIDE = 600L;
    private Raid raid;
    private int wave;
    private long waveIn;
    private boolean few;
    private boolean over;
    private boolean omen;
    private boolean soon;

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (you == null || who.tickCount % OFTEN != 0 || who.inFaint() || who.perished()) {
            return;
        }
        this.omens(who, you);
        Raid now = world.getRaidAt(who.blockPosition());
        if (now != this.raid) {
            this.raid = now;
            this.wave = 0;
            this.few = false;
            this.over = now != null && now.isOver();
            if (now != null && !now.isOver()) {
                BoryaChat.report(you, who, "Набег! Сейчас разбойники полезут! Я рядом.", "На деревню начался набег разбойников, Боря предупредил игрока");
            }
        } else if (now != null) {
            this.goes(who, world, you);
        }
    }

    private void omens(BoryaEntity who, ServerPlayer you) {
        boolean bad = you.hasEffect(MobEffects.BAD_OMEN);
        boolean raid = you.hasEffect(MobEffects.RAID_OMEN);
        if (raid && !this.soon) {
            BoryaChat.report(you, who, "Чуешь? Через полминуты начнётся набег! Доставай меч.", "У игрока знамение набега, набег начнётся через полминуты");
        } else if (bad && !this.omen && !raid) {
            BoryaChat.report(you, who, "На тебе дурное знамение. Зайдёшь в деревню — будет набег. Молоко его снимает.", "У игрока дурное знамение: в деревне начнётся набег, молоко снимет");
        }
        this.omen = bad;
        this.soon = raid;
    }

    private void goes(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (this.raid.isOver()) {
            if (!this.over) {
                this.over = true;
                boolean won = this.raid.isVictory();
                BoryaChat.report(you, who, won ? "Отбились! Теперь жители сбросят тебе цены. Самое время торговать." : "Всё... Деревню не спасли.",
                    won ? "Набег отбит, у игрока скидки у жителей" : "Набег проигран");
                if (won) {
                    who.life().day.add("отбили набег на деревню", true);
                }
            }
            return;
        }
        List<Raider> alive = this.raid.getAllRaiders().stream().filter(Raider::isAlive).toList();
        long time = world.getGameTime();
        if (alive.isEmpty()) {
            return;
        }
        if (this.raid.getGroupsSpawned() > this.wave) {
            this.wave = this.raid.getGroupsSpawned();
            this.waveIn = time;
            this.few = false;
            BoryaChat.report(you, who, "Волна " + this.wave + "! Идут " + way(you, alive) + ". " + kinds(alive) + ".", "Набег, волна " + this.wave + ": " + kinds(alive));
        } else if (!this.few && alive.size() <= FEW && time - this.waveIn > HIDE) {
            this.few = true;
            BoryaChat.report(you, who, "Остались последние: " + alive.size() + ". Ищи " + way(you, alive) + ".", "От волны набега осталось разбойников: " + alive.size());
        }
    }

    private static String way(ServerPlayer you, List<Raider> all) {
        Vec3 middle = all.stream().map(Raider::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / all.size());
        return ChatText.way(middle.x - you.getX(), middle.y - you.getY(), middle.z - you.getZ());
    }

    private static String kinds(List<Raider> all) {
        Map<String, Integer> kinds = new LinkedHashMap<>();
        all.forEach(one -> kinds.merge(one.getType().getDescription().getString(), 1, Integer::sum));
        return String.join(", ", kinds.entrySet().stream().map(e -> e.getKey() + " — " + e.getValue()).toList());
    }
}
