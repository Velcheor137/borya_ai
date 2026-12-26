package net.donila.friend.task;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.donila.friend.McFriend;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** «Разбери сундуки дома»: goes from chest to chest, and those he has been at are put in order together. */
public final class SortsChests implements Task {
    private static final int OFTEN = 20;
    private final ToTheChest walk = new ToTheChest();
    private final List<BlockPos> ahead = new ArrayList<>();
    private final List<BlockPos> seen = new ArrayList<>();
    private List<BlockPos> all = List.of();
    private BlockPos aim;
    private long lookIn;

    @Override
    public String name() {
        return "разбирает сундуки";
    }

    @Override
    public String doing() {
        return this.seen.size() + " из " + this.all.size();
    }

    @Override
    public int rank() {
        return DoesErrand.RANK;
    }

    @Override
    public String why(BoryaEntity who) {
        return "игрок просил разобрать сундуки дома";
    }

    @Override
    public boolean claims(BoryaEntity who) {
        long time = who.level().getGameTime();
        if (who.life().sorts == null || time < this.lookIn && time > this.lookIn - OFTEN || !(who.level() instanceof ServerLevel)) {
            return false;
        }
        this.lookIn = time + OFTEN;
        return HouseholdChests.mayWork(who) && who.errand() == null;
    }

    @Override
    public void begin(BoryaEntity who) {
        // Interrupted, he begins anew: meanwhile something may have changed.
        this.all = HomeChests.all(who, (ServerLevel)who.level());
        this.ahead.clear();
        this.ahead.addAll(this.all);
        this.seen.clear();
        this.aim = null;
    }

    @Override
    public boolean done(BoryaEntity who) {
        return who.life().sorts == null || who.errand() != null || !HouseholdChests.mayWork(who);
    }

    @Override
    public void end(BoryaEntity who) {
        if (who.level() instanceof ServerLevel world) {
            this.walk.closes2(world);
        }
        this.walk.stop(who);
    }

    @Override
    public void tick(BoryaEntity who) {
        if (!(who.level() instanceof ServerLevel world)) {
            return;
        }
        if (this.aim == null) {
            this.aim = this.ahead.stream().min(Comparator.comparingDouble(p -> p.distSqr(who.blockPosition()))).orElse(null);
            if (this.aim == null) {
                this.ends(who);
                return;
            }
            this.ahead.remove(this.aim);
            this.walk.began2(who, this.aim);
        }
        BlockPos now = this.aim;
        ToTheChest.Result result = this.walk.tick(world, who, box -> {
            this.seen.add(now);
            Sorting.sort(world, this.all.stream().filter(this.seen::contains).toList());
        });
        if (result != ToTheChest.Result.GO) {
            this.aim = null;
        }
    }

    private void ends(BoryaEntity who) {
        ServerPlayer you = who.level().getServer().getPlayerList().getPlayer(who.life().sorts);
        who.life().sorts = null;
        who.life().labels.again();
        int missed = this.all.size() - this.seen.size();
        McFriend.LOGGER.info("Боря: сундуки — разобрал {} из {}", this.seen.size(), this.all.size());
        if (you == null) {
            return;
        }
        if (this.seen.isEmpty()) {
            who.refusals().add("разобрать_сундуки", "ни до одного сундука дома не дойти", who.level().getGameTime());
            BoryaChat.report(you, who, "Не могу подойти к сундукам дома: к ним нет прохода. Освободи место рядом, и я разберу.", "Боря не разобрал сундуки: ни до одного не дошёл");
        } else {
            BoryaChat.report(you, who, "Готово, всё по полочкам!" + (missed > 0 ? " Только не до всех сундуков добрался." : ""),
                "Боря разобрал сундуки дома: " + this.seen.size() + ", вещи лежат в том же порядке, что в творческом режиме" + (missed > 0 ? ", не дошёл до " + missed : ""));
        }
    }
}
