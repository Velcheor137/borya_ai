package net.donila.friend.gametest;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.donila.friend.craft.CraftOrder;
import net.donila.friend.entity.BoryaBobber;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.entity.ModEntities;
import net.donila.friend.home.OwnChests;
import net.donila.friend.skills.OpenSkills;
import net.donila.friend.skills.SkillBook;
import net.donila.friend.tape.Area;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.Clearing;
import net.donila.friend.wheel.Wheel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** Borya in a real world without a player: he digs, builds, makes things, and the test compares the blocks. */
public final class WorldTest {
    private static final int HILL = 10;

    /** The tests stand side by side, so each has its own place far enough from the others. */
    private record Spot(GameTestHelper h, int number) {
        private BlockPos at(int x, int y, int z) {
            return this.h.absolutePos(new BlockPos(x, y, z + 400 * this.number));
        }

        private void put(int x, int y, int z, Block block) {
            this.h.getLevel().setBlockAndUpdate(this.at(x, y, z), block.defaultBlockState());
        }

        private void hill() {
            ChunkPos from = new ChunkPos(this.at(-32, 0, -32));
            ChunkPos to = new ChunkPos(this.at(40, 0, 40));
            ChunkPos.rangeClosed(from, to).forEach(c -> this.h.getLevel().setChunkForced(c.x, c.z, true));
            for (BlockPos p : BlockPos.betweenClosed(-5, 0, -5, 13, HILL - 1, 13)) {
                this.put(p.getX(), p.getY(), p.getZ(), p.getY() == HILL - 1 ? Blocks.DIRT : Blocks.STONE);
            }
        }
    }

    private static BoryaEntity borya(Spot spot, BlockPos p, ItemStack... things) {
        GameTestHelper h = spot.h();
        ServerLevel world = h.getLevel();
        world.setDayTime(1000L);
        world.getServer().setDifficulty(Difficulty.PEACEFUL, true);
        SkillBook.ALL.forEach(node -> OpenSkills.opens2(node.branch(), node.id()));
        BoryaEntity borya = ModEntities.BORYA.create(world, EntitySpawnReason.COMMAND);
        borya.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.0F, 0.0F);
        world.addFreshEntity(borya);
        borya.flip(Wheel.FOLLOWS, false);
        borya.stow(new ItemStack(Items.BREAD, 16));
        for (ItemStack one : things) {
            borya.stow(one);
        }
        return borya;
    }

    /** Every test looks after the clock itself: at night he sleeps instead of working. */
    private static void day(GameTestHelper h) {
        h.onEachTick(() -> {
            if (h.getLevel().getDayTime() % 24000L > 9000L) {
                h.getLevel().setDayTime(1000L);
            }
        });
    }

    private static Area area(BlockPos from, BlockPos to) {
        return new Area(List.of(new Area.Part(Math.min(from.getX(), to.getX()), Math.min(from.getY(), to.getY()), Math.min(from.getZ(), to.getZ()),
            Math.max(from.getX(), to.getX()), Math.max(from.getY(), to.getY()), Math.max(from.getZ(), to.getZ()))));
    }

    private static Clearing work(GameTestHelper h, Area area, Item fill) {
        Clearing work = new Clearing(UUID.randomUUID(), h.getLevel().dimension().identifier().toString(), area);
        work.fill = fill;
        work.total = area.parts().stream().mapToInt(part -> (part.x2() - part.x1() + 1) * (part.y2() - part.y1() + 1) * (part.z2() - part.z1() + 1)).sum();
        return work;
    }

    private static String cobble(GameTestHelper h, BoryaEntity borya) {
        StringBuilder all = new StringBuilder();
        BlockPos.betweenClosedStream(borya.getBoundingBox().inflate(20.0)).filter(p -> h.getLevel().getBlockState(p).is(Blocks.COBBLESTONE)).limit(30).forEach(p -> all.append(p.subtract(borya.blockPosition()).toShortString()).append("; "));
        h.getLevel().getEntitiesOfClass(ItemEntity.class, borya.getBoundingBox().inflate(40.0)).forEach(e -> all.append("лежит ").append(e.getItem()).append("; "));
        return all.toString();
    }

    private static String bag(BoryaEntity borya) {
        StringBuilder all = new StringBuilder("в руке " + borya.getMainHandItem() + ", в мешке");
        for (int slot = 0; slot < borya.bag().getContainerSize(); slot++) {
            if (!borya.bag().getItem(slot).isEmpty()) {
                all.append(' ').append(slot).append(':').append(borya.bag().getItem(slot));
            }
        }
        return all.toString();
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) {
            h.fail(Component.literal(what));
        }
    }

    private static String about(BoryaEntity borya, Clearing work) {
        return "сделано " + work.dug + " из " + work.total + ", не достал " + work.left + ", ждёт «" + work.waits + "», занят: " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())
            + ", стоит " + borya.blockPosition().toShortString();
    }

    private static long solid(GameTestHelper h, Area area) {
        return area.parts().stream().flatMap(part -> BlockPos.betweenClosedStream(part.x1(), part.y1(), part.z1(), part.x2(), part.y2(), part.z2()))
            .filter(p -> !h.getLevel().getBlockState(p).getCollisionShape(h.getLevel(), p).isEmpty()).count();
    }

    @GameTest(maxTicks = 24000)
    public void digsAPitAndFillsItAgain(GameTestHelper h) {
        Spot spot = new Spot(h, 0);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(-2, HILL, 4), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_SHOVEL));
        Area pit = area(spot.at(2, HILL - 8, 2), spot.at(6, HILL - 1, 6));
        Clearing dig = work(h, pit, null);
        borya.clearing(dig);
        Clearing[] fill = new Clearing[1];
        h.onEachTick(() -> {
            if (borya.clearing() == null && fill[0] == null) {
                check(h, solid(h, pit) == 0, "яма не пустая, осталось " + solid(h, pit) + ": " + about(borya, dig));
                check(h, borya.getY() >= spot.at(0, HILL - 1, 0).getY(), "не вылез из ямы: " + about(borya, dig));
                fill[0] = work(h, pit, Items.OAK_PLANKS);
                for (int i = 0; i < 4; i++) {
                    borya.stow(new ItemStack(Items.OAK_PLANKS, 64));
                }
                borya.clearing(fill[0]);
            } else if (borya.clearing() == null) {
                check(h, solid(h, pit) == fill[0].total, "яма не засыпана, есть " + solid(h, pit) + ": " + about(borya, fill[0]));
                h.succeed();
            } else if (h.getTick() == 23990) {
                h.fail(Component.literal((fill[0] == null ? "яма: " : "засыпка: ") + about(borya, borya.clearing()) + ", " + bag(borya)));
            }
        });
    }

    @GameTest(maxTicks = 12000)
    public void buildsAWall(GameTestHelper h) {
        Spot spot = new Spot(h, 1);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.STONE_BRICKS, 64), new ItemStack(Items.COBBLESTONE, 64));
        Area wall = area(spot.at(1, HILL, 5), spot.at(7, HILL + 4, 5));
        Clearing work = work(h, wall, Items.STONE_BRICKS);
        borya.clearing(work);
        h.onEachTick(() -> {
            if (borya.clearing() == null) {
                check(h, solid(h, wall) == work.total, "стена с дырами, есть " + solid(h, wall) + ": " + about(borya, work));
                check(h, solid(h, area(spot.at(-3, HILL, 0), spot.at(11, HILL + 5, 4))) == 0, "лесенка осталась стоять");
                h.succeed();
            } else if (h.getTick() == 11990) {
                h.fail(Component.literal("стена: " + about(borya, work)));
            }
        });
    }

    @GameTest(maxTicks = 9000)
    public void makesAChestplateFromOre(GameTestHelper h) {
        Spot spot = new Spot(h, 2);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        BlockPos at = spot.at(4, HILL, 4);
        you.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        spot.put(7, HILL, 4, Blocks.CHEST);
        ChestBlockEntity chest = (ChestBlockEntity)h.getLevel().getBlockEntity(spot.at(7, HILL, 4));
        chest.setItem(0, new ItemStack(Items.RAW_IRON, 9));
        chest.setItem(1, new ItemStack(Items.COAL, 5));
        chest.setItem(2, new ItemStack(Items.COBBLESTONE, 20));
        chest.setItem(3, new ItemStack(Items.OAK_LOG, 3));
        CraftOrder order = new CraftOrder(you.getUUID(), "iron_chestplate", 1, CraftOrder.To.GIVE);
        borya.life().craft = order;
        h.onEachTick(() -> {
            boolean given = you.getInventory().hasAnyMatching(s -> s.is(Items.IRON_CHESTPLATE))
                || !h.getLevel().getEntitiesOfClass(ItemEntity.class, you.getBoundingBox().inflate(6.0), e -> e.getItem().is(Items.IRON_CHESTPLATE)).isEmpty();
            if (given) {
                check(h, chest.getItem(0).getCount() == 1, "лишнее сырьё осталось в сундуке: " + chest.getItem(0));
                check(h, order.table == null && order.oven == null, "верстак или печка остались стоять");
                you.discard();
                h.succeed();
            } else if (h.getTick() == 8990) {
                h.fail(Component.literal("нагрудник не сделан: готово " + order.made + ", ждёт " + order.waitTo + ", печка " + order.furnace + ", отказы: "
                    + borya.refusals().words(h.getLevel().getGameTime()) + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
        });
    }

    @GameTest(maxTicks = 2400)
    public void hidesHisFindsInHisOwnChest(GameTestHelper h) {
        Spot spot = new Spot(h, 3);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.AMETHYST_SHARD, 3), new ItemStack(Items.BREAD, 2));
        spot.put(5, HILL, 5, Blocks.CHEST);
        BlockPos where = spot.at(5, HILL, 5);
        OwnChests.of(h.getLevel()).add(where);
        borya.life().stash = "";
        h.succeedWhen(() -> {
            ChestBlockEntity chest = (ChestBlockEntity)h.getLevel().getBlockEntity(spot.at(5, HILL, 5));
            check(h, chest.hasAnyMatching(s -> s.is(Items.AMETHYST_SHARD)), "аметиста в его сундуке нет, живёт " + borya.tickCount + " тиков, стоит " + borya.blockPosition().toShortString() + ", сундуки " + OwnChests.of(h.getLevel()).all() + ", прячет " + borya.life().stash + ", приказ " + borya.ordered() + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name()));
            check(h, !OwnChests.of(h.getLevel()).at(where).finds().isEmpty(), "историю находки не записал");
        });
    }

    private static String about(BoryaEntity borya, Blueprint plan) {
        return "сделано " + plan.done + " из " + plan.total + ", не вышло " + plan.left + ", ждёт «" + plan.waits + "», занят: " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())
            + ", стоит " + borya.blockPosition().toShortString();
    }

    private static Blueprint plan(GameTestHelper h, Map<BlockPos, BlockState> cells) {
        Blueprint plan = new Blueprint(UUID.randomUUID(), h.getLevel().dimension().identifier().toString(), "строит", cells);
        plan.total = cells.size();
        return plan;
    }

    private static long wrong(GameTestHelper h, Map<BlockPos, BlockState> cells) {
        return cells.entrySet().stream().filter(e -> !Blueprint.same(h.getLevel().getBlockState(e.getKey()), e.getValue())).count();
    }

    @GameTest(maxTicks = 12000)
    public void changesTheFloorAndPutsItBack(GameTestHelper h) {
        Spot spot = new Spot(h, 4);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.DIAMOND_AXE), new ItemStack(Items.OAK_PLANKS, 30));
        Map<BlockPos, BlockState> floor = new LinkedHashMap<>();
        BlockPos.betweenClosed(spot.at(2, HILL - 1, 2), spot.at(6, HILL - 1, 6)).forEach(p -> floor.put(p.immutable(), Blocks.OAK_PLANKS.defaultBlockState()));
        borya.life().plan = plan(h, floor);
        Blueprint[] back = new Blueprint[1];
        h.onEachTick(() -> {
            if (borya.life().plan == null && back[0] == null) {
                check(h, wrong(h, floor) == 0, "пол не заменён, не так " + wrong(h, floor));
                check(h, borya.life().undo != null, "не запомнил, как было");
                back[0] = borya.life().undo;
                back[0].total = back[0].cells.size();
                borya.life().plan = back[0];
            } else if (borya.life().plan == null) {
                check(h, back[0].cells.keySet().stream().allMatch(p -> h.getLevel().getBlockState(p).is(Blocks.DIRT)), "земля не вернулась: " + about(borya, back[0]));
                h.succeed();
            } else if (h.getTick() == 11990) {
                h.fail(Component.literal((back[0] == null ? "замена: " : "возврат: ") + about(borya, borya.life().plan)));
            }
        });
    }

    @GameTest(maxTicks = 9000)
    public void digsAWellWithALadder(GameTestHelper h) {
        Spot spot = new Spot(h, 5);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.LADDER, 16));
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int down = 1; down <= 7; down++) {
            cells.put(spot.at(4, HILL - down, 4), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH));
        }
        Blueprint well = plan(h, cells);
        well.down = true;
        borya.life().plan = well;
        h.onEachTick(() -> {
            if (borya.life().plan == null) {
                check(h, wrong(h, cells) == 0, "лестница не до дна: " + about(borya, well));
                check(h, borya.getY() >= spot.at(0, HILL, 0).getY() - 0.6, "не вылез из колодца: " + about(borya, well));
                h.succeed();
            } else if (h.getTick() == 8990) {
                h.fail(Component.literal("колодец: " + about(borya, well)));
            }
        });
    }

    @GameTest(maxTicks = 9000)
    public void doesTheAreasOneAfterAnother(GameTestHelper h) {
        Spot spot = new Spot(h, 6);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.COBBLESTONE, 64));
        Area hole = area(spot.at(2, HILL - 1, 2), spot.at(3, HILL - 1, 3));
        Area post = area(spot.at(8, HILL, 8), spot.at(8, HILL + 1, 8));
        borya.clearing(work(h, hole, null));
        check(h, borya.life().waits(work(h, post, Items.COBBLESTONE).save()), "очередь не приняла участок");
        h.succeedWhen(() -> {
            check(h, solid(h, hole) == 0, "первый участок не выкопан");
            check(h, borya.life().queue.isEmpty() && borya.clearing() == null, "очередь не кончилась: " + borya.life().queue.size() + (borya.clearing() == null ? "" : ", " + about(borya, borya.clearing()) + ", " + bag(borya) + ", булыжник вокруг: " + cobble(h, borya)));
            check(h, solid(h, post) == 2, "второй участок не построен");
        });
    }

    @GameTest(maxTicks = 18000)
    public void buildsAHouseLikeTheSample(GameTestHelper h) {
        Spot spot = new Spot(h, 7);
        spot.hill();
        day(h);
        Map<BlockPos, BlockState> house = new LinkedHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(0, 0, 0, 3, 3, 3)) {
            boolean edge = p.getX() == 0 || p.getX() == 3 || p.getZ() == 0 || p.getZ() == 3;
            house.put(p.immutable(), (p.getY() == 3 ? Blocks.OAK_PLANKS : edge ? Blocks.COBBLESTONE : Blocks.AIR).defaultBlockState());
        }
        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        house.put(new BlockPos(1, 0, 0), door);
        house.put(new BlockPos(1, 1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        Blueprint sample = plan(h, house);
        Blueprint copy = sample.copy(UUID.randomUUID(), sample.dimension, spot.at(5, HILL, 6), Direction.NORTH, Direction.WEST);
        copy.total = copy.cells.size();
        BoryaEntity borya = borya(spot, spot.at(-2, HILL, 0), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.OAK_PLANKS, 20), new ItemStack(Items.OAK_DOOR), new ItemStack(Items.DIRT, 64));
        borya.life().plan = copy;
        h.onEachTick(() -> {
            if (borya.life().plan == null) {
                check(h, wrong(h, copy.cells) == 0, "домик не такой, не так " + wrong(h, copy.cells) + ": " + about(borya, copy));
                h.succeed();
            } else if (h.getTick() == 17990) {
                h.fail(Component.literal("домик: " + about(borya, copy)));
            }
        });
    }

    @GameTest(maxTicks = 9000)
    public void makesPlanksOfLogsForTheWall(GameTestHelper h) {
        Spot spot = new Spot(h, 8);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.OAK_LOG, 3));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        BlockPos at = spot.at(-2, HILL, -2);
        you.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        Area wall = area(spot.at(3, HILL, 5), spot.at(7, HILL + 1, 5));
        Clearing work = new Clearing(you.getUUID(), h.getLevel().dimension().identifier().toString(), wall);
        work.fill = Items.OAK_PLANKS;
        work.total = 10;
        borya.clearing(work);
        h.onEachTick(() -> {
            if (borya.clearing() == null) {
                check(h, solid(h, wall) == 10, "стена из досок не готова: " + about(borya, work));
                you.discard();
                h.succeed();
            } else if (h.getTick() == 8990) {
                h.fail(Component.literal("доски из брёвен: " + about(borya, work) + ", мастерит " + (borya.life().craft == null ? "ничего" : borya.life().craft.made)));
            }
        });
    }

    @GameTest(maxTicks = 3000)
    public void savesTheThingsOfTheDeadPlayer(GameTestHelper h) {
        Spot spot = new Spot(h, 9);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        you.setGameMode(GameType.SURVIVAL);
        BlockPos at = spot.at(9, HILL, 9);
        you.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        you.getInventory().add(new ItemStack(Items.IRON_PICKAXE));
        you.getInventory().add(new ItemStack(Items.BREAD, 7));
        h.runAfterDelay(100, () -> you.kill(h.getLevel()));
        h.onEachTick(() -> {
            boolean picked = h.getTick() > 200 && borya.life().rescue.items.isEmpty();
            if (picked) {
                check(h, h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(12.0)).isEmpty(), "вещи игрока остались лежать");
                check(h, borya.getMainHandItem().isEmpty() || !borya.getMainHandItem().is(Items.IRON_PICKAXE), "взял чужую кирку в руку");
                CompoundTag saved = new CompoundTag();
                borya.life().save(saved, h.getLevel().registryAccess());
                String kept = saved.getCompoundOrEmpty("Life").getCompoundOrEmpty("rescue").getListOrEmpty("kept").toString();
                check(h, kept.contains("iron_pickaxe") && kept.contains("bread"), "на хранении не всё: " + kept);
                you.discard();
                h.succeed();
            } else if (h.getTick() == 2990) {
                h.fail(Component.literal("вещи не собраны, осталось " + borya.life().rescue.items.size() + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
        });
    }

    @GameTest(maxTicks = 6000)
    public void catchesFishWithHisOwnRod(GameTestHelper h) {
        Spot spot = new Spot(h, 10);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(3, HILL - 2, 3, 10, HILL - 1, 10)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        BoryaEntity borya = borya(spot, spot.at(-1, HILL, -1), rod);
        borya.life().fishes = true;
        boolean[] cast = new boolean[1];
        h.succeedWhen(() -> {
            cast[0] |= !h.getLevel().getEntitiesOfClass(BoryaBobber.class, borya.getBoundingBox().inflate(16.0)).isEmpty();
            check(h, cast[0], "поплавка не было, занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name()) + ", отказы: " + borya.refusals().words(h.getLevel().getGameTime()) + ", " + bag(borya) + ", стоит " + borya.blockPosition().toShortString() + ", зовут " + borya.life().fishes);
            check(h, borya.tasks().current() != null && borya.tasks().current().doing().startsWith("поймал"), "ничего не поймал");
        });
    }
}