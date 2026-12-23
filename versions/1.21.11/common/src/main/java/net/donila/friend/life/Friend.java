package net.donila.friend.life;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.craft.Recipes;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Gesture;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.platform.Mc;
import net.donila.friend.platform.Platform;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;

/** A cat or a dog tamed by the player that Borya calls his friend. In the game it stays the player's: only his own record changes. */
public final class Friend implements Part {
    private static final List<String> NAMES = List.of("Пуговка", "Фасоль", "Тишка", "Батон", "Морковка", "Кекс");
    private static final int OFTEN = 100;
    private static final double SEES = 12.0;
    private static final double BESIDE = 24.0;
    private static final int JEALOUS = 5;
    private UUID who;
    private String name = "";
    private String kind = "";
    private long fed = -1L;
    private long grief = -1L;
    private int strokes;

    public static void register() {
        Platform.get().events().useEntity((player, level, hand, target, hit) -> {
            if (!level.isClientSide() && target instanceof TamableAnimal animal && hand == net.minecraft.world.InteractionHand.MAIN_HAND) {
                level.getEntitiesOfClass(BoryaEntity.class, player.getBoundingBox().inflate(SEES)).forEach(borya -> borya.life().friend.stroked(animal.getUUID()));
            }
            return InteractionResult.PASS;
        });
        Platform.get().events().livingDeath((victim, source) -> {
            if (victim instanceof TamableAnimal animal && animal.level() instanceof ServerLevel world) {
                world.getAllEntities().forEach(one -> {
                    if (one instanceof BoryaEntity borya) {
                        borya.life().friend.died(borya, world, animal.getUUID());
                    }
                });
            }
        });
    }

    private void stroked(UUID animal) {
        if (animal.equals(this.who)) {
            this.strokes++;
        }
    }

    private void died(BoryaEntity borya, ServerLevel world, UUID animal) {
        if (!animal.equals(this.who)) {
            return;
        }
        this.who = null;
        this.grief = Life.day(world);
        borya.memories().story("У Бори был друг, " + this.kind + " " + this.name + ". Погиб", world.getGameTime());
        borya.life().day.add("погиб друг Бори, " + this.name, true);
        if (world.getNearestPlayer(borya, 32.0) instanceof ServerPlayer you) {
            BoryaChat.tells(you, borya, "Только что погиб друг Бори, " + this.kind + " " + this.name + ". Боря очень расстроен. Без шуток.", this.name + "… Не хочу говорить.", () -> true);
        }
    }

    public String words(ServerLevel world) {
        if (this.who != null) {
            return "Друг Бори: " + this.kind + " " + this.name;
        }
        return this.grief >= 0L && Life.day(world) - this.grief <= 1L ? "Боря горюет: погиб его друг " + this.name : "";
    }

    @Override
    public void tick(BoryaEntity borya, ServerLevel world, ServerPlayer you) {
        if (borya.tickCount % OFTEN != 0 || !Life.calm(borya)) {
            return;
        }
        long day = Life.day(world);
        if (this.who == null) {
            this.meets(borya, world, you, day);
            return;
        }
        // Not loaded or lost: he simply waits, that is not a death.
        if (!(world.getEntity(this.who) instanceof TamableAnimal animal) || !animal.isAlive() || animal.distanceTo(borya) > BESIDE) {
            return;
        }
        if (day != this.fed) {
            Map<String, Integer> bag = Stock.bag(borya);
            String food = bag.keySet().stream().filter(id -> animal.isFood(new ItemStack(Recipes.item(id)))).findFirst().orElse("");
            if (!food.isEmpty() && borya.life().chores.isEmpty()) {
                this.fed = day;
                this.strokes = 0;
                borya.life().chores.add(new Chore("кормит друга", animal.blockPosition(), 3.5, world.getGameTime() + 600L, animal::isAlive, () -> {
                    if (Stock.spend(borya, Map.of(food, 1))) {
                        animal.heal(2.0F);
                        world.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, animal.getX(), animal.getY() + 0.8, animal.getZ(), 4, 0.3, 0.2, 0.3, 0.0);
                        borya.askedGesture(Gesture.SIT);
                    }
                }));
            }
        }
        HomeMemory.Home home = borya.home().home();
        boolean atHome = home != null && Math.hypot(home.x() - borya.getX(), home.z() - borya.getZ()) <= BESIDE;
        // Only near the house: never into a fight, a mine or to lava.
        if (atHome && !animal.isOrderedToSit() && !animal.isLeashed() && animal.distanceTo(borya) > 4.0) {
            animal.getNavigation().moveTo(borya, 1.0);
        }
        if (this.strokes >= JEALOUS && you != null && borya.life().may(day, "ревность", 3)) {
            this.strokes = 0;
            borya.life().offers(day, "ревность", 3);
            borya.eyes().lookHead(you.getEyePosition(), 60);
            BoryaChat.report(you, borya, "Гладишь и гладишь. А меня?", "Боря ревнует: игрок гладит " + this.name + " чаще, чем его");
        }
    }

    private void meets(BoryaEntity borya, ServerLevel world, ServerPlayer you, long day) {
        if (you == null || this.grief >= 0L && day - this.grief < 10L) {
            return;
        }
        world.getEntitiesOfClass(TamableAnimal.class, borya.getBoundingBox().inflate(SEES), one -> one.isTame() && one.isOwnedBy(you)).stream().findFirst().ifPresent(animal -> {
            String kind = animal.getType().getDescription().getString().toLowerCase(java.util.Locale.ROOT);
            String name = animal.hasCustomName() ? animal.getCustomName().getString() : NAMES.get(Math.floorMod(animal.getUUID().hashCode(), NAMES.size()));
            borya.life().proposes(borya, you, "друг", 5, "Это " + kind + "? Можно, это будет мой друг? Назову " + name + ".", () -> {
                this.who = animal.getUUID();
                this.kind = kind;
                this.name = name;
                this.grief = -1L;
                borya.memories().story("У Бори появился друг, " + kind + " " + name, world.getGameTime());
                return name + ", привет! Я Боря.";
            });
        });
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag f = new CompoundTag();
        if (this.who != null) {
            Mc.putUUID(f, "who", this.who);
        }
        f.putString("name", this.name);
        f.putString("kind", this.kind);
        f.putLong("fed", this.fed);
        f.putLong("grief", this.grief);
        t.put("friend", f);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        CompoundTag f = t.getCompoundOrEmpty("friend");
        this.who = Mc.hasUUID(f, "who") ? Mc.getUUID(f, "who") : null;
        this.name = f.getStringOr("name", "");
        this.kind = f.getStringOr("kind", "");
        this.fed = f.getLongOr("fed", -1L);
        this.grief = f.getLongOr("grief", -1L);
    }
}
