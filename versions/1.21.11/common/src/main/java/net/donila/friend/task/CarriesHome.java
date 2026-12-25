package net.donila.friend.task;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.donila.friend.McFriend;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Notice;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.life.Life;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** What he has dug out for the player goes into the chests of the home. When they are full or there are none, he makes a chest himself. */
public final class CarriesHome implements Task {
    private static final int OFTEN = 40;
    private static final int REST = 1200;
    private static final int GO_LONG = 1200;
    private static final int LOGS = 8;
    private static final double HAND = 3.0;

    private final ToTheChest toChest = new ToTheChest();
    private final Walk walk = new Walk();
    /** The chest he goes to, or the place for a new one. */
    private BlockPos aim;
    private boolean sets;
    private boolean ended;
    private boolean may;
    private long lookIn;
    private long makeIn;

    @Override
    public String name() {
        return "несёт добычу домой";
    }

    @Override
    public int rank() {
        return ClearsArea.RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "складывает добытое в сундуки дома";
    }

    /** These things are to be taken home. @return {@code false} when there is no home near enough */
    public static boolean asks(BoryaEntity who, Collection<Item> things) {
        if (!HomeChests.reaches(who) || ClearsArea.spare(who, things) == 0) {
            return false;
        }
        who.life().haul.addAll(things);
        who.life().haulRest = 0L;
        return true;
    }

    /** The other work waits for that. */
    static boolean waits(BoryaEntity who) {
        return !who.life().haul.isEmpty() && who.level().getGameTime() >= who.life().haulRest && HomeChests.reaches(who);
    }

    @Override
    public boolean claims(BoryaEntity who) {
        long time = who.level().getGameTime();
        if (who.life().haul.isEmpty() || !(who.level() instanceof ServerLevel world)) {
            return false;
        }
        if (time < this.lookIn && time > this.lookIn - OFTEN) {
            return this.may;
        }
        this.lookIn = time + OFTEN;
        this.may = waits(who) && HouseholdChests.mayWork(who) && !who.switched(Wheel.FOLLOWS) && who.errand() == null && who.life().craft == null && this.chooses(who, world, time);
        return this.may;
    }

    private boolean chooses(BoryaEntity who, ServerLevel world, long time) {
        if (ClearsArea.spare(who, who.life().haul) == 0) {
            who.life().haul.clear();
            return false;
        }
        this.aim = HomeChests.into(who, world, who.life().haul);
        this.sets = this.aim == null;
        if (!this.sets) {
            return true;
        }
        this.aim = HomeChests.place(who, world);
        if (this.aim != null && Box.has(who.bag(), s -> s.is(Items.CHEST))) {
            return true;
        }
        boolean makes = this.aim != null && time >= this.makeIn && world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer you
            && ClearsArea.makes(who, you.getUUID(), Items.CHEST, 1);
        this.makeIn = time + REST;
        if (!makes) {
            if (this.aim != null && who.firewood() == null) {
                SeasonalWork.requestWood(who, LOGS);
            }
            who.life().haulRest = time + REST;
            String why = this.aim == null ? "дома нет места под сундук" : "сундук сделать не из чего";
            McFriend.LOGGER.info("Боря: добычу складывать некуда — {}", why);
            if (world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer you && who.life().offers(Life.day(world), "сундук дома", 1)) {
                BoryaChat.report(you, who, this.aim == null ? "Добычу дома складывать некуда, и сундук поставить негде." : "Дома сундуки полные, а на новый нет дерева. Поможешь?", "Боре некуда сложить добычу: " + why);
            }
        }
        return false;
    }

    @Override
    public void begin(BoryaEntity who) {
        this.ended = false;
        if (this.sets) {
            this.walk.begin(who, GO_LONG);
        } else {
            this.toChest.began2(who, this.aim);
        }
    }

    @Override
    public boolean done(BoryaEntity who) {
        return this.ended || who.life().haul.isEmpty() || who.switched(Wheel.FOLLOWS) || !HouseholdChests.mayWork(who);
    }

    @Override
    public void end(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world) {
            this.toChest.closes2(world);
        }
        this.toChest.stop(who);
        this.walk.stop(who);
        this.may = false;
        this.lookIn = 0L;
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world)) {
            this.ended = true;
            return;
        }
        if (this.sets) {
            if (who.getEyePosition().distanceTo(this.aim.getCenter()) <= HAND) {
                if (!Treasures.putUp(who, world, this.aim)) {
                    this.fails(who, world);
                }
                this.ended = true;
            } else if (this.walk.tick(who, this.aim, 1.0) == Walk.Result.NO) {
                this.fails(who, world);
            }
            return;
        }
        ToTheChest.Result result = this.toChest.tick(world, who, box -> {
            Map<String, Integer> put = ClearsArea.leaves(who, box, who.life().haul);
            McFriend.LOGGER.info("Боря: добыча — положил домой {}, видов {}", this.aim.toShortString(), put.size());
            if (!put.isEmpty() && world.getNearestPlayer(who, DoesErrand.YOU_FAR) instanceof ServerPlayer you) {
                Notice.send(you, Notice.Kind.CHEST, List.of(Component.literal(Treasures.words(put)), Notice.part(you, "отнёс домой")));
            }
        });
        if (result == ToTheChest.Result.READY) {
            this.ended = true;
        } else if (result == ToTheChest.Result.NOT_STEPPED_TO) {
            this.fails(who, world);
        }
    }

    private void fails(BoryaEntity who, ServerLevel world) {
        McFriend.LOGGER.info("Боря: добыча — до места {} дома не дошёл", this.aim.toShortString());
        who.life().haulRest = world.getGameTime() + REST;
        this.ended = true;
    }
}
