package net.donila.friend.life;

import net.donila.friend.chat.BoryaChat;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Errands;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.settings.AiSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

/** Offers help himself, but always asks first; after a big building he offers to have a look at it. */
public final class Helps implements Part {
    private static final int OFTEN = 200;
    private static final int EVERY = 4;
    private static final int SAPLINGS = 4;
    private static final int BIG = 50;
    private static final double NEAR = 12.0;
    /** Something big has just been built. */
    private boolean built;

    public void built(int blocks) {
        this.built |= blocks >= BIG;
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || you == null || you.distanceTo(who) > NEAR || !Life.calm(who)) {
            return;
        }
        if (this.built) {
            this.built = false;
            if (AiSettings.canSee()) {
                who.life().proposes(who, you, "мнение", 1, "Большое дело сделали. Посмотри туда, и я гляну: ровно вышло?", () -> {
                    BoryaChat.glance(you, who, "Боря, посмотри на то, что мы построили. Скажи честно: что вышло хорошо, а что криво?");
                    return "";
                });
            }
            return;
        }
        HomeMemory.Home home = who.home().home();
        long time = world.getDayTime() % 24000L;
        if (home == null || time > 9000L || Math.hypot(home.x() - who.getX(), home.z() - who.getZ()) > 32.0) {
            return;
        }
        int saplings = 0;
        for (int slot = 0; slot < who.bag().getContainerSize(); slot++) {
            ItemStack stack = who.bag().getItem(slot);
            saplings += stack.is(ItemTags.SAPLINGS) ? stack.getCount() : 0;
        }
        if (saplings >= SAPLINGS) {
            BlockPos place = who.blockPosition();
            who.life().proposes(who, you, "саженцы", EVERY, "У меня саженцев полно. Посадить тут?", () -> {
                Errands.plant(you, who, "саженцы", 0, place);
                return "Пошёл сажать.";
            });
        }
    }
}
