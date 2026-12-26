package net.donila.friend.life;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Things;
import net.donila.friend.task.Foe;
import net.donila.friend.task.Threat;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** What was agreed before the fight, till the next morning, and the count after it. */
public final class Pact implements Part {
    public static final String BOW = "лук";
    public static final String SWORD = "меч";
    public static final String NEAR = "рядом";
    public static final String AWAY = "не_лезть";
    public static final String SPARE = "не_трогать";
    public static final String USUAL = "как_обычно";
    public static final String ATTACK = "нападать";
    private static final double BESIDE = 8.0;
    private static final int OVER = 5;
    private static final int HARD = 4;
    private static final float HURT = 10.0F;
    private String weapon = "";
    private boolean near;
    private boolean away;
    private boolean attack;
    private final List<String> spared = new ArrayList<>();
    private long day = -1L;
    private int quiet = -1;
    private int mine;
    private int yours;
    private float health;

    /** @return {@code false} when there is no such agreement, or it is not clear whom to spare */
    public boolean agree(String what, String whom, long today) {
        String word = what.toLowerCase(Locale.ROOT).strip().replace(' ', '_');
        switch (word) {
            case BOW, SWORD -> this.weapon = word;
            case NEAR -> this.near = true;
            case AWAY -> {
                this.away = true;
                this.attack = false;
            }
            case ATTACK -> {
                this.attack = true;
                this.away = false;
            }
            case SPARE -> {
                if (whom.isBlank()) {
                    return false;
                }
                this.spared.add(whom.strip());
            }
            case USUAL -> this.clear();
            default -> {
                return false;
            }
        }
        this.day = today;
        return true;
    }

    /** He goes out without the player: there is nobody to stay beside, and he goes there to fight. */
    public void alone() {
        this.near = false;
        this.away = false;
        this.attack = false;
    }

    private void clear() {
        this.weapon = "";
        this.near = false;
        this.away = false;
        this.attack = false;
        this.spared.clear();
    }

    /** He goes for the monsters himself and does not wait to be attacked. */
    public boolean attack() {
        return this.attack;
    }

    public boolean sword() {
        return this.weapon.equals(SWORD);
    }

    public boolean bow() {
        return this.weapon.equals(BOW);
    }

    /** Whether he may take on this one. When he himself is attacked, «не лезь» and «рядом» do not hold him. */
    public boolean allows(BoryaEntity who, Mob mob) {
        String name = mob.getName().getString() + " " + mob.getType().getDescription().getString() + " " + BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
        return this.allows(name, Threat.onPrepWhomGen(mob) == who, () -> who.level().getNearestPlayer(mob, BESIDE) != null);
    }

    boolean allows(String name, boolean onHim, java.util.function.BooleanSupplier byPlayer) {
        if (this.spared.stream().anyMatch(whom -> Things.named(whom, name))) {
            return false;
        }
        return onHim || !this.away && (!this.near || byPlayer.getAsBoolean());
    }

    public String words() {
        List<String> all = new ArrayList<>();
        if (!this.weapon.isEmpty()) {
            all.add("Боря берёт " + this.weapon);
        }
        if (this.near) {
            all.add("держится рядом с игроком");
        }
        if (this.away) {
            all.add("сам в драку не лезет");
        }
        if (this.attack) {
            all.add("рядом с игроком сам нападает на монстров");
        }
        if (!this.spared.isEmpty()) {
            all.add("не трогает: " + String.join(", ", this.spared));
        }
        return String.join(", ", all);
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % 20 != 0) {
            return;
        }
        long today = Life.day(world);
        if (today != this.day && !this.words().isEmpty()) {
            this.clear();
        }
        int kills = who.life().tally.kills;
        int your = you == null ? 0 : you.getStats().getValue(Stats.CUSTOM.get(Stats.MOB_KILLS));
        if (Foe.nearbyDangerous(who)) {
            if (this.quiet < 0) {
                this.mine = kills;
                this.yours = your;
                this.health = who.getHealth();
            }
            this.health = Math.max(this.health, who.getHealth());
            this.quiet = 0;
        } else if (this.quiet >= 0 && ++this.quiet >= OVER) {
            this.quiet = -1;
            int his = kills - this.mine;
            int yours = you == null ? 0 : Math.max(0, your - this.yours);
            if (his + yours < 2) {
                return;
            }
            boolean hard = his + yours >= HARD || this.health - who.getHealth() >= HURT;
            who.life().day.add("отбились от врагов: Боря — " + his + ", ты — " + yours, true);
            who.life().nature.moves(Nature.Trait.COURAGE, hard ? 0.2 : 0.1);
            if (hard) {
                who.life().gifts.reason("после такого боя", today);
            }
            if (you != null) {
                String shield = shield(who);
                BoryaChat.report(you, who, "Я — " + his + ", ты — " + yours + "." + (shield.isEmpty() ? his > yours ? " Учись." : "" : " " + shield), "После боя: Боря победил " + his + ", игрок " + yours + (shield.isEmpty() ? "" : ". " + shield));
            }
        }
    }

    private static String shield(BoryaEntity who) {
        ItemStack hand = who.getOffhandItem();
        return hand.is(Items.SHIELD) && hand.getDamageValue() * 5 > hand.getMaxDamage() * 4 ? "Щит вот-вот треснет." : "";
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag p = new CompoundTag();
        p.putString("weapon", this.weapon);
        p.putBoolean("near", this.near);
        p.putBoolean("away", this.away);
        p.putBoolean("attack", this.attack);
        p.putString("spared", String.join(";", this.spared));
        p.putLong("day", this.day);
        t.put("pact", p);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag p = t.getCompoundOrEmpty("pact");
        this.clear();
        this.weapon = p.getStringOr("weapon", "");
        this.near = p.getBooleanOr("near", false);
        this.away = p.getBooleanOr("away", false);
        this.attack = p.getBooleanOr("attack", false);
        String spared = p.getStringOr("spared", "");
        if (!spared.isEmpty()) {
            this.spared.addAll(List.of(spared.split(";")));
        }
        this.day = p.getLongOr("day", -1L);
    }
}
