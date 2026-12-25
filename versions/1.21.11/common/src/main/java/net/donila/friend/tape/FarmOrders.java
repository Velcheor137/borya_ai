package net.donila.friend.tape;

import java.util.List;
import java.util.Map;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Rights;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Marks;
import net.donila.friend.life.Farm;
import net.donila.friend.task.FarmSite;
import net.donila.friend.task.OwnFarm;
import net.donila.friend.wheel.Wheel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ComposterBlock;

/** His farm in the window of the tape: the player gives him a place for it and sees how it goes there. */
public final class FarmOrders {
    public static final String START = "farm";
    public static final String PAUSE = "farm_pause";
    public static final String RESUME = "farm_resume";
    public static final String GONE = "farm_gone";
    public static final int SMALLEST = 7;
    private static final int SHOWN = 1200;

    private FarmOrders() {
    }

    /** @return {@code false} when the order is not about the farm */
    static boolean ordered(ServerPlayer player, BoryaEntity borya, String action, List<Area.Part> parts) {
        Farm farm = borya.life().farm;
        switch (action) {
            case START -> {
                if (Area.wrong(parts).isEmpty()) {
                    start(player, borya, parts.getLast());
                }
            }
            case PAUSE -> farm.paused = farm.paused || !Rights.guest(player);
            case RESUME -> {
                farm.paused = false;
                leaves(borya);
            }
            case GONE -> {
                if (!Rights.guest(player) && farm.exists()) {
                    farm.gone();
                    BoryaChat.report(player, borya, "Ладно. Пусть стоит как есть.", "Боря больше не занимается своей фермой, грядки и забор остались");
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** From now on he is busy there and does not walk behind the player. */
    private static void leaves(BoryaEntity borya) {
        borya.flip(Wheel.FOLLOWS, false);
        borya.waitsTo(0L);
    }

    /** He makes a section he has wider and says how big it is going to be. @return why not, in Russian, or an empty string */
    public static String widens(ServerPlayer player, BoryaEntity borya, Farm.Section own, FarmSite.Found found) {
        Farm farm = borya.life().farm;
        ServerLevel world = (ServerLevel)borya.level();
        if (!farm.sections().contains(own)) {
            return "ферма уже другая, выдели ещё раз";
        }
        farm.widens(world, own, found.plot());
        leaves(borya);
        Marks.frame(player, found.at() == null ? List.of(found.plot().frame()) : List.of(found.plot().frame(), Area.Part.of(found.at(), found.at())), SHOWN);
        return "";
    }

    /** What he says about it, with what has kept him from taking everything. */
    public static String size(FarmSite.Found found) {
        Farm.Box box = found.plot().box();
        return "Будет " + box.wide() + " на " + box.deep() + "." + (found.wrong().isEmpty() ? "" : " Взял не всё: " + found.wrong() + ".");
    }

    /** @return {@code true} when he has taken the place */
    public static boolean start(ServerPlayer player, BoryaEntity borya, Area.Part part) {
        Farm farm = borya.life().farm;
        ServerLevel world = (ServerLevel)borya.level();
        boolean more = farm.plot(world) != null;
        Farm.Section own = more && Farm.able() ? farm.touched(part, Farm.GAP) : null;
        if (own != null && new Area(List.of(part)).distance(player.getX(), player.getY(), player.getZ()) <= TapeServer.NEAR) {
            FarmSite.Found found = FarmSite.wider(world, farm, own, borya.home().home(), part);
            String no = found.plot() == null ? found.wrong() : widens(player, borya, own, found);
            if (no.isEmpty()) {
                BoryaChat.report(player, borya, "Ура, расширяю ферму! " + size(found), "Игрок дал Боре ещё земли рядом с его фермой, Боря взялся её расширять. " + size(found));
                return true;
            }
            if (found.at() != null) {
                Marks.frame(player, List.of(Area.Part.of(found.at(), found.at())), SHOWN);
            }
            BoryaChat.report(player, borya, "Не расширить: " + no + "." + (found.at() == null ? "" : " Вон там, я показал."), "Ферма не расширена: " + no);
            return false;
        }
        String wrong = farm.exists() && !more ? "у меня уже есть ферма" : !Farm.able() ? "я ещё не умею, нужны навыки огорода"
            : new Area(List.of(part)).distance(player.getX(), player.getY(), player.getZ()) > TapeServer.NEAR ? "это далеко, подойди поближе"
            : Math.min(part.size(Direction.Axis.X), part.size(Direction.Axis.Z)) < SMALLEST ? "нужно место хотя бы 7 на 7" : "";
        BlockPos at = null;
        BlockPos middle = new BlockPos((part.x1() + part.x2()) / 2, part.y2(), (part.z1() + part.z2()) / 2);
        if (wrong.isEmpty() && more) {
            wrong = farm.noMore(middle);
        }
        if (wrong.isEmpty()) {
            FarmSite.Found found = FarmSite.near(world, middle, gate(player, part, middle), borya.home().home(), part, more ? farm : null);
            if (found.plot() != null) {
                if (more) {
                    farm.adds(world, found.plot(), found.room());
                } else {
                    farm.begin(world, found.plot(), found.room());
                }
                leaves(borya);
                Marks.frame(player, List.of(found.plot().frame()), SHOWN);
                BoryaChat.report(player, borya, more ? "Ещё участок! Моя ферма будет самой лучшей!" : "Ура, моя ферма! Пойду размечать.",
                    more ? "Игрок выделил Боре место под ещё один участок фермы, Боря взялся его делать" : "Игрок выделил Боре место под ферму рулеткой, Боря взялся её делать");
                return true;
            }
            wrong = found.wrong();
            at = found.at();
        }
        if (at != null) {
            Marks.frame(player, List.of(Area.Part.of(at, at)), SHOWN);
        }
        BoryaChat.report(player, borya, "Тут не выйдет: " + wrong + "." + (at == null ? "" : " Вон там, я показал."), "Ферма не начата: " + wrong);
        return false;
    }

    /** The gate looks at the player, but the wide side of the farm lies along the long side of the area. */
    private static BlockPos gate(ServerPlayer player, Area.Part part, BlockPos middle) {
        int wide = part.size(Direction.Axis.X) - part.size(Direction.Axis.Z);
        if (wide == 0) {
            return player.blockPosition();
        }
        return wide > 0 ? middle.south(player.getZ() < middle.getZ() ? -SHOWN : SHOWN) : middle.east(player.getX() < middle.getX() ? -SHOWN : SHOWN);
    }

    /** @return what the window shows, {@code null} when he has no farm in this world */
    public static CompoundTag state(ServerPlayer player, BoryaEntity borya) {
        ServerLevel world = (ServerLevel)borya.level();
        Farm farm = borya.life().farm;
        Farm.Plot plot = farm.plot(world);
        if (plot == null) {
            return null;
        }
        CompoundTag t = new CompoundTag();
        List<Farm.Plot> plots = farm.sections().stream().map(Farm.Section::plot).toList();
        t.putIntArray("parts", new Area(plots.stream().map(Farm.Plot::frame).toList()).save());
        t.putInt("stage", plot.stage());
        if (plot.wide() != null) {
            t.putInt("wide", plot.box().wide());
            t.putInt("deep", plot.box().deep());
        }
        t.putInt("sections", plots.size());
        t.putBoolean("paused", farm.paused);
        t.putBoolean("yours", !Rights.guest(player));
        int sown = 0;
        ListTag crops = new ListTag();
        for (Map.Entry<Item, int[]> one : OwnFarm.crops(world, plots).entrySet()) {
            CompoundTag crop = new CompoundTag();
            crop.putString("item", Recipes.id(new ItemStack(one.getKey())));
            crop.putInt("all", one.getValue()[0]);
            crop.putInt("ripe", one.getValue()[1]);
            crops.add(crop);
            sown += one.getValue()[0];
        }
        t.put("crops", crops);
        t.putInt("sown", sown);
        String now = borya.tasks().current() instanceof OwnFarm work ? work.now() : "";
        String waits = OwnFarm.waits(borya, world, plot);
        t.putBoolean("busy", !now.isEmpty());
        t.putString("status", !now.isEmpty() ? now : !waits.isEmpty() ? waits : !farm.lacks.isEmpty() ? "Не хватает вещей" : sown == 0 ? "Скоро начнёт" : "Ждёт урожая");
        t.putString("lacks", farm.lacks);
        ListTag did = new ListTag();
        for (Farm.Did last : farm.did) {
            CompoundTag one = new CompoundTag();
            one.putString("what", last.what());
            one.putInt("times", last.times());
            did.add(one);
        }
        t.put("did", did);
        BlockPos composter = OwnFarm.composter(world, farm);
        t.putInt("compost", composter == null ? -1 : world.getBlockState(composter).getValue(ComposterBlock.LEVEL));
        return t;
    }
}
