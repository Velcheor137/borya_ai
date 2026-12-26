package net.donila.friend.gametest;

import net.minecraft.world.entity.vehicle.boat.Boat;
import net.donila.friend.talk.PlayerLanguage;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.donila.friend.life.BookOrder;
import net.donila.friend.task.RollsBooks;
import java.util.Optional;
import net.minecraft.util.ProblemReporter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.advancements.AdvancementHolder;
import java.util.LinkedHashMap;
import net.minecraft.network.chat.PlayerChatMessage;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.donila.friend.home.Zones;
import net.donila.friend.life.Quest;
import net.donila.friend.mind.Settings;
import net.donila.friend.errand.Moment;
import net.donila.friend.chat.Rights;
import net.donila.friend.chat.Reply;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.task.ClearsArea;
import net.donila.friend.task.Enemies;
import net.donila.friend.task.HomeChests;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.Executors;
import java.util.concurrent.CopyOnWriteArrayList;
import java.nio.charset.StandardCharsets;
import java.net.InetSocketAddress;
import java.net.InetAddress;
import java.io.UncheckedIOException;
import java.io.IOException;
import com.sun.net.httpserver.HttpServer;
import com.google.gson.JsonParser;
import com.google.gson.JsonObject;
import com.google.gson.Gson;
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
import net.donila.friend.task.DigSite;
import net.donila.friend.tape.Blueprint;
import net.donila.friend.tape.Clearing;
import net.donila.friend.tape.FarmOrders;
import net.donila.friend.task.Fight;
import net.donila.friend.task.FarmSite;
import net.donila.friend.task.OwnFarm;
import net.donila.friend.box.Box;
import net.donila.friend.chat.Talks;
import net.donila.friend.home.Placed;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.donila.friend.wheel.Wheel;
import net.donila.friend.errand.Errand;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.donila.friend.okno.WorldAroundBorya;
import net.donila.friend.okno.BoryaWindowWorld;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import java.util.HashMap;
import net.donila.friend.move.Thinker;
import net.donila.friend.move.Route;
import java.util.Set;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.donila.friend.home.HomeMemory;
import net.donila.friend.home.HomeGuess;
import java.util.ArrayList;
import net.donila.friend.skills.Friendship;
import net.donila.friend.life.Farm;
import net.donila.friend.life.DigOrder;
import net.donila.friend.life.HuntOrder;
import net.donila.friend.life.Fence;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.OwnLoading;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import net.donila.friend.errand.Errands;
import net.donila.friend.errand.Hitch;
import net.donila.friend.task.GivesWay;
import net.minecraft.world.InteractionHand;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Borya in a real world without a player: he digs, builds, makes things, and the test compares the blocks. The tests of one
 * environment run at once, the environments one after another: too many together overload the server, and the night is for all.
 */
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

    private static String batch = "";

    /** The first test of a batch sends away the Boryas and the players left by the one before. */
    private static void batch(GameTestHelper h, String name) {
        if (!batch.equals(name)) {
            batch = name;
            List<BoryaEntity> old = new ArrayList<>();
            h.getLevel().getAllEntities().forEach(e -> {
                if (e instanceof BoryaEntity borya) {
                    old.add(borya);
                }
            });
            old.forEach(BoryaEntity::discard);
            goAway(h.getLevel(), one -> true);
        }
    }

    /** An idle Borya goes to the nearest player however far, so nobody may stay. The search by place misses those whose chunk is not ready yet. */
    private static void goAway(ServerLevel world, Predicate<ServerPlayer> which) {
        List.copyOf(world.getServer().getPlayerList().getPlayers()).stream().filter(one -> one.level() == world && which.test(one)).forEach(ServerPlayer::discard);
    }

    /** The Boryas of finished tests would still walk and look for roads, and that slows down those that come after. */
    private static void succeed(Spot spot) {
        ServerLevel world = spot.h().getLevel();
        AABB all = new AABB(spot.at(0, 0, 0)).inflate(150.0);
        world.getEntitiesOfClass(BoryaEntity.class, all).forEach(BoryaEntity::discard);
        goAway(world, one -> all.contains(one.position()));
        ChunkPos.rangeClosed(new ChunkPos(spot.at(-32, 0, -32)), new ChunkPos(spot.at(40, 0, 40))).forEach(c -> world.setChunkForced(c.x, c.z, false));
        spot.h().succeed();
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

    /** Every test looks after the clock and the weather itself: at night he sleeps instead of working, and hides from the rain. */
    private static void day(GameTestHelper h) {
        h.onEachTick(() -> {
            if (h.getLevel().getLevelData().isRaining()) {
                h.getLevel().setWeatherParameters(24000, 0, false, false);
            }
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
        batch(h, "default");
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
        batch(h, "default");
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

    @GameTest(maxTicks = 9000, environment = "mcfriend-gametest:craft")
    public void makesAChestplateFromOre(GameTestHelper h) {
        batch(h, "craft");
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
                succeed(spot);
            } else if (h.getTick() == 8990) {
                h.fail(Component.literal("нагрудник не сделан: готово " + order.made + ", ждёт " + order.waitTo + ", печка " + order.furnace + ", отказы: "
                    + borya.refusals().words(h.getLevel().getGameTime()) + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
        });
    }

    @GameTest(maxTicks = 2400)
    public void hidesHisFindsInHisOwnChest(GameTestHelper h) {
        batch(h, "default");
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
        batch(h, "default");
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
        batch(h, "default");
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
        batch(h, "default");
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
        batch(h, "default");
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

    @GameTest(maxTicks = 9000, environment = "mcfriend-gametest:craft")
    public void makesPlanksOfLogsForTheWall(GameTestHelper h) {
        batch(h, "craft");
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
                succeed(spot);
            } else if (h.getTick() == 8990) {
                h.fail(Component.literal("доски из брёвен: " + about(borya, work) + ", мастерит " + (borya.life().craft == null ? "ничего" : borya.life().craft.made)));
            }
        });
    }

    @GameTest(maxTicks = 3000, environment = "mcfriend-gametest:death")
    public void savesTheThingsOfTheDeadPlayer(GameTestHelper h) {
        batch(h, "death");
        Spot spot = new Spot(h, 9);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        you.setGameMode(GameType.SURVIVAL);
        // In the middle of the hill: the things fly several blocks apart, and none may fall over its edge.
        BlockPos at = spot.at(4, HILL, 4);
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
                succeed(spot);
            } else if (h.getTick() == 2990) {
                h.fail(Component.literal("вещи не собраны, осталось " + borya.life().rescue.items.size() + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
        });
    }

    @GameTest(maxTicks = 6000)
    public void catchesFishWithHisOwnRod(GameTestHelper h) {
        batch(h, "default");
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

    private static void crop(Spot spot, int x, int y, int z) {
        spot.put(x, y, z, Blocks.FARMLAND);
        spot.h().getLevel().setBlockAndUpdate(spot.at(x, y + 1, z), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
    }

    private static boolean ripe(Spot spot, int x, int y, int z) {
        BlockState now = spot.h().getLevel().getBlockState(spot.at(x, y, z));
        return now.is(Blocks.WHEAT) && now.getValue(CropBlock.AGE) == 7;
    }

    private static ServerPlayer player(Spot spot, int x, int y, int z) {
        ServerPlayer you = spot.h().makeMockServerPlayerInLevel();
        BlockPos at = spot.at(x, y, z);
        you.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return you;
    }

    private static String busy(BoryaEntity borya) {
        return "занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().now()) + ", стоит " + borya.blockPosition().toShortString();
    }

    @GameTest(maxTicks = 1800, environment = "mcfriend-gametest:nature")
    public void leavesTheCropHeCannotReach(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 11);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, 0, HILL, 4);
        crop(spot, 1, HILL + 4, 1);
        crop(spot, 9, HILL - 1, 9);
        h.onEachTick(() -> {
            if (!ripe(spot, 9, HILL, 9)) {
                check(h, ripe(spot, 1, HILL + 5, 1), "до верхней грядки всё-таки дошёл, проверка ничего не проверяет");
                succeed(spot);
            } else if (h.getTick() == 1790) {
                h.fail(Component.literal("до нижней грядки не добрался: " + busy(borya)));
            }
        });
    }

    @GameTest(maxTicks = 5000, environment = "mcfriend-gametest:nature")
    public void doesTheAreaBeforeHisOwnGarden(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 12);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.DIAMOND_PICKAXE));
        ServerPlayer you = player(spot, 0, HILL, 4);
        for (int z = 0; z < 4; z++) {
            crop(spot, 2, HILL - 1, z);
        }
        Clearing work = work(h, area(spot.at(8, HILL - 2, 8), spot.at(11, HILL - 1, 11)), null);
        borya.clearing(work);
        boolean[] dug = new boolean[1];
        h.onEachTick(() -> {
            long left = java.util.stream.IntStream.range(0, 4).filter(z -> ripe(spot, 2, HILL, z)).count();
            if (borya.clearing() == null && !dug[0]) {
                check(h, left == 4, "ушёл с участка на свои грядки, целых осталось " + left);
                dug[0] = true;
            } else if (dug[0] && left == 0) {
                succeed(spot);
            } else if (h.getTick() == 4990) {
                h.fail(Component.literal((dug[0] ? "к грядкам не вернулся: " : "участок не готов: ") + about(borya, work)));
            }
        });
    }

    private static void lies(Spot spot, int x, int y, int z, ItemStack what) {
        BlockPos at = spot.at(x, y, z);
        ItemEntity one = new ItemEntity(spot.h().getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, what);
        one.setDeltaMovement(0.0, 0.0, 0.0);
        spot.h().getLevel().addFreshEntity(one);
    }

    @GameTest(maxTicks = 1300, environment = "mcfriend-gametest:nature")
    public void leavesTheSaplingsHeCannotReach(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 13);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, -2, HILL, 0);
        for (int x = 2; x <= 4; x++) {
            spot.put(x, HILL + 6, 3, Blocks.GLASS);
            lies(spot, x, HILL + 7, 3, new ItemStack(Items.OAK_SAPLING));
        }
        lies(spot, 10, HILL, 10, new ItemStack(Items.BIRCH_SAPLING));
        Errand gather = new Errand(Errand.Kind.GATHER, you.getUUID());
        gather.what = "саженцы";
        gather.place = spot.at(5, HILL, 5);
        borya.errand(gather);
        h.onEachTick(() -> {
            if (borya.errand() == null) {
                check(h, gather.taken == 1, "саженец с земли не взял, взято " + gather.taken);
                check(h, gather.unreached == 3, "не сказал, что до трёх не достать: " + gather.unreached);
                succeed(spot);
            } else if (h.getTick() == 1290) {
                h.fail(Component.literal("возится до сих пор, взято " + gather.taken + ", не достал " + gather.unreached + ", " + busy(borya)));
            }
        });
    }

    @GameTest(maxTicks = 2400, environment = "mcfriend-gametest:nature")
    public void makesHisSwordAfterFistFight(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 14);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, -2, HILL, 0);
        borya.life().arms.fist = true;
        h.onEachTick(() -> {
            if (h.getTick() == 100) {
                check(h, !borya.life().arms.fist && borya.life().craft == null, "без дерева взялся за меч");
                borya.stow(new ItemStack(Items.OAK_LOG, 4));
                borya.life().arms.fist = true;
            } else if (h.getTick() > 100 && borya.bag().hasAnyMatching(s -> s.is(ItemTags.SWORDS))) {
                succeed(spot);
            } else if (h.getTick() == 2390) {
                h.fail(Component.literal("меча нет: " + busy(borya) + ", " + bag(borya)));
            }
        });
    }

    /** The first look through the window goes in parts, and what is buried stays hidden. */
    @GameTest(maxTicks = 200, environment = "mcfriend-gametest:nature")
    public void windowWorldComesInParts(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 15);
        spot.hill();
        BlockPos buried = spot.at(3, HILL - 3, 3);
        h.getLevel().setBlockAndUpdate(buried, Blocks.DIAMOND_BLOCK.defaultBlockState());
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        WorldAroundBorya.Sent sent = new WorldAroundBorya.Sent();
        Map<Long, BoryaWindowWorld.Piece> got = new HashMap<>();
        h.onEachTick(() -> {
            BoryaWindowWorld part = WorldAroundBorya.what(sent, borya);
            if (part != null) {
                check(h, part.piece2().size() <= 75 / WorldAroundBorya.TURNS, "за один тик ушло кусков: " + part.piece2().size());
                part.piece2().forEach(p -> got.put(p.where(), p));
            }
            if (h.getTick() == 60) {
                long where = SectionPos.asLong(buried);
                BlockPos here = borya.blockPosition();
                check(h, got.containsKey(SectionPos.asLong(here)) && got.containsKey(where), "пришло кусков " + got.size());
                BoryaWindowWorld.Piece raw = WorldAroundBorya.tookOff(h.getLevel(), h.getLevel().getChunkAt(buried), where);
                check(h, !java.util.Arrays.equals(raw.block2(), got.get(where).block2()), "зарытый алмаз виден в окне");
                succeed(spot);
            }
        });
    }

    /** The goal is walled in, so the search is a long one: he gets the part of the road that leads nearer. */
    @GameTest(maxTicks = 400, environment = "mcfriend-gametest:nature")
    public void setsOffAlongPartOfLongRoad(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 16);
        spot.hill();
        BlockPos.betweenClosed(-24, HILL - 1, -10, 38, HILL - 1, 39).forEach(p -> spot.put(p.getX(), p.getY(), p.getZ(), Blocks.BEDROCK));
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        BlockPos from = borya.blockPosition();
        BlockPos goal = spot.at(4, HILL + 3, 34);
        for (BlockPos p : BlockPos.betweenClosed(goal.offset(-2, -2, -2), goal.offset(2, 3, 2))) {
            h.getLevel().setBlockAndUpdate(p, Blocks.BEDROCK.defaultBlockState());
        }
        h.getLevel().setBlockAndUpdate(goal, Blocks.AIR.defaultBlockState());
        h.getLevel().setBlockAndUpdate(goal.above(), Blocks.AIR.defaultBlockState());
        Set<BlockPos> no = Set.of();
        Thinker whole = Thinker.start(h.getLevel(), from, goal, borya.body(), 0.0, false, no, Set.of(), no, no, no, 0.0);
        Thinker part = Thinker.start(h.getLevel(), from, goal, borya.body(), 0.0, false, no, Set.of(), no, no, no, 1.0);
        h.onEachTick(() -> {
            if (whole.ready() && part.ready()) {
                Route road = part.answer();
                check(h, !whole.answer().reached() && !road.reached(), "до замурованной цели нашлась дорога");
                check(h, !road.isEmpty() && road.visited() < whole.answer().visited(), "часть дороги: " + road.size() + " ходов, клеток " + road.visited() + " из " + whole.answer().visited());
                BlockPos end = road.target(road.size() - 1);
                check(h, end.distSqr(goal) < from.distSqr(goal), "часть дороги не приближает");
                succeed(spot);
            }
        });
    }

    /** A villager who has been driven out of the bed does not get it back. */
    @GameTest(maxTicks = 1600, environment = "mcfriend-gametest:night")
    public void keepsHisBedFromTheVillager(GameTestHelper h) {
        batch(h, "night");
        Spot spot = new Spot(h, 17);
        spot.hill();
        BlockPos head = spot.at(4, HILL, 4);
        h.getLevel().setBlockAndUpdate(head.south(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT));
        h.getLevel().setBlockAndUpdate(head, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.HEAD));
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        borya.bed().assigned2(borya, head);
        Villager villager = EntityType.VILLAGER.create(h.getLevel(), EntitySpawnReason.COMMAND);
        villager.snapTo(head.getX() + 0.5, head.getY(), head.getZ() + 0.5, 0.0F, 0.0F);
        h.getLevel().addFreshEntity(villager);
        PoiManager places = h.getLevel().getPoiManager();
        places.take(type -> type.is(PoiTypes.HOME), (type, p) -> p.equals(head), head, 1);
        villager.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(h.getLevel().dimension(), head));
        villager.startSleeping(head);
        int[] slept = {0};
        h.onEachTick(() -> {
            h.getLevel().setDayTime(15000L);
            boolean his = villager.getBrain().getMemory(MemoryModuleType.HOME).filter(home -> home.pos().equals(head)).isPresent();
            slept[0] = borya.isSleeping() && !his ? slept[0] + 1 : 0;
            if (slept[0] == 300) {
                check(h, places.getInRange(type -> type.is(PoiTypes.HOME), head, 1, PoiManager.Occupancy.HAS_SPACE).findAny().isEmpty(), "кровать свободна для жителей");
                succeed(spot);
            } else if (h.getTick() == 1590) {
                h.fail(Component.literal("не спит: " + busy(borya) + ", кровать у жителя: " + his));
            }
        });
    }

    /** A home whose corners are lost has no place inside: the search ends at once and does not eat all the memory. */
    @GameTest(maxTicks = 20, environment = "mcfriend-gametest:home")
    public void aHomeWithoutCornersIsNotSearched(GameTestHelper h) {
        batch(h, "home");
        check(h, HomeGuess.place2(h.getLevel(), new Zones.Zone(new double[0], new double[0], -48, -44, 0), 1.3).isEmpty(), "нашёл место в доме без углов");
        h.succeed();
    }

    /** Called away every few seconds, he still takes his own building down. */
    @GameTest(maxTicks = 2400, environment = "mcfriend-gametest:home")
    public void takesDownHisBuildingInSpiteOfInterruptions(GameTestHelper h) {
        batch(h, "home");
        Spot spot = new Spot(h, 18);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        BlockPos at = borya.blockPosition();
        borya.home().setDown2(new HomeMemory.Home(at.getX() + 0.5, at.getZ() + 0.5, at.getY(), at.getY() + 4, new float[0], new float[0], HomeGuess.Tier.HOME, 1.0, false, 0L, null));
        List<BlockPos> built = new ArrayList<>();
        BlockPos.betweenClosed(4, HILL, 4, 6, HILL + 1, 4).forEach(p -> built.add(spot.at(p.getX(), p.getY(), p.getZ())));
        built.forEach(p -> {
            h.getLevel().setBlockAndUpdate(p, Blocks.COBBLESTONE.defaultBlockState());
            borya.building2().placed(p);
        });
        ServerPlayer you = player(spot, -4, HILL, -4);
        h.onEachTick(() -> {
            if (h.getTick() % 100 == 0) {
                borya.flip(Wheel.FOLLOWS, h.getTick() % 200 == 100);
            }
            long left = built.stream().filter(p -> h.getLevel().getBlockState(p).is(Blocks.COBBLESTONE)).count();
            if (left == 0) {
                succeed(spot);
            } else if (h.getTick() == 2390) {
                h.fail(Component.literal("осталось блоков " + left + " из " + built.size() + ": " + busy(borya)));
            }
        });
    }

    /** What they do together counts once a day, and is kept with the other skills. */
    @GameTest(maxTicks = 20, environment = "mcfriend-gametest:home")
    public void friendshipGrowsOnceADay(GameTestHelper h) {
        batch(h, "home");
        int was = Friendship.earned();
        long day = 100000L;
        Friendship.grows(day, "вечер вместе", 2);
        Friendship.grows(day, "вечер вместе", 2);
        check(h, Friendship.earned() == was + 2, "за один день дважды: " + (Friendship.earned() - was));
        Friendship.grows(day + 1L, "вечер вместе", 2);
        check(h, Friendship.earned() == was + 4, "на другой день не выросла");
        h.succeed();
    }

    /** Two cells are missing in the fence: he sees the hole and puts his own posts there. */
    @GameTest(maxTicks = 100, environment = "mcfriend-gametest:home")
    public void mendsTheHoleInTheFence(GameTestHelper h) {
        batch(h, "home");
        Spot spot = new Spot(h, 19);
        spot.hill();
        for (int x : new int[] {1, 2, 5, 6}) {
            spot.put(x, HILL, 4, Blocks.OAK_FENCE);
        }
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.SPRUCE_FENCE, 2));
        List<BlockPos> hole = Fence.hole(h.getLevel(), spot.at(3, HILL, 4));
        check(h, hole.equals(List.of(spot.at(3, HILL, 4), spot.at(4, HILL, 4))), "дыра: " + hole);
        check(h, Fence.hole(h.getLevel(), spot.at(7, HILL, 4)).isEmpty(), "край забора принял за дыру");
        String fence = Fence.material(borya, 2);
        check(h, fence.equals("spruce_fence"), "забор для починки: " + fence);
        Fence.mends(borya, h.getLevel(), hole, fence);
        check(h, h.getLevel().getBlockState(hole.get(0)).is(Blocks.SPRUCE_FENCE) && h.getLevel().getBlockState(hole.get(1)).is(Blocks.SPRUCE_FENCE), "дыра осталась");
        check(h, Fence.hole(h.getLevel(), spot.at(3, HILL, 4)).isEmpty() && Fence.material(borya, 1).isEmpty(), "забор не потрачен");
        succeed(spot);
    }

    private void crafts(GameTestHelper h, int number, String what, int count, Consumer<Spot> set, ItemStack[] things, Predicate<ItemStack> wanted, BiConsumer<Spot, ChestBlockEntity> after) {
        Spot spot = new Spot(h, number);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        BlockPos at = spot.at(4, HILL, 4);
        you.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        spot.put(7, HILL, 4, Blocks.CHEST);
        set.accept(spot);
        ChestBlockEntity chest = (ChestBlockEntity)h.getLevel().getBlockEntity(spot.at(7, HILL, 4));
        for (int i = 0; i < things.length; i++) {
            chest.setItem(i, things[i]);
        }
        CraftOrder order = new CraftOrder(you.getUUID(), what, count, CraftOrder.To.GIVE);
        order.precious = true;
        borya.life().craft = order;
        h.onEachTick(() -> {
            int got = 0;
            for (int slot = 0; slot < you.getInventory().getContainerSize(); slot++) {
                got += wanted.test(you.getInventory().getItem(slot)) ? you.getInventory().getItem(slot).getCount() : 0;
            }
            got += h.getLevel().getEntitiesOfClass(ItemEntity.class, you.getBoundingBox().inflate(6.0), e -> wanted.test(e.getItem())).stream().mapToInt(e -> e.getItem().getCount()).sum();
            if (got >= count) {
                after.accept(spot, chest);
                check(h, order.table == null && order.oven == null && order.stands.isEmpty(), "что-то своё оставил стоять: " + order.stands);
                succeed(spot);
            } else if (h.getTick() == 5990) {
                h.fail(Component.literal(what + " не сделано: готово " + order.made + ", ждёт " + order.waitTo + ", варится " + order.furnace + " " + order.hot + ", отказы: "
                    + borya.refusals().words(h.getLevel().getGameTime()) + ", " + bag(borya) + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
        });
    }

    @GameTest(maxTicks = 6000, environment = "mcfriend-gametest:craft")
    public void brewsPotionFromBottles(GameTestHelper h) {
        batch(h, "craft");
        this.crafts(h, 20, "splash_potion:swiftness", 2, spot -> spot.put(-4, HILL - 1, 3, Blocks.WATER),
            new ItemStack[] {new ItemStack(Items.GLASS_BOTTLE, 3), new ItemStack(Items.NETHER_WART, 2), new ItemStack(Items.SUGAR, 2), new ItemStack(Items.GUNPOWDER, 2),
                new ItemStack(Items.BLAZE_ROD, 2), new ItemStack(Items.COBBLESTONE, 3), new ItemStack(Items.CRAFTING_TABLE)},
            s -> Recipes.id(s).equals("splash_potion:swiftness"),
            (spot, chest) -> check(h, BlockPos.betweenClosedStream(spot.at(-6, HILL - 1, -6), spot.at(10, HILL + 2, 10)).noneMatch(p -> h.getLevel().getBlockState(p).is(Blocks.BREWING_STAND)), "зельеварка осталась стоять"));
    }

    @GameTest(maxTicks = 6000, environment = "mcfriend-gametest:craft")
    public void cutsStairsOnTheStonecutter(GameTestHelper h) {
        batch(h, "craft");
        // Four stairs from four stones: on the table the same take six.
        this.crafts(h, 21, "stone_stairs", 4, spot -> spot.put(-3, HILL, 3, Blocks.STONECUTTER), new ItemStack[] {new ItemStack(Items.STONE, 4)}, s -> s.is(Items.STONE_STAIRS), (spot, chest) -> {
        });
    }

    @GameTest(maxTicks = 6000, environment = "mcfriend-gametest:craft")
    public void cooksMeatInTheSmoker(GameTestHelper h) {
        batch(h, "craft");
        this.crafts(h, 22, "cooked_beef", 3, spot -> spot.put(-3, HILL, 3, Blocks.SMOKER), new ItemStack[] {new ItemStack(Items.BEEF, 3), new ItemStack(Items.COAL, 1)}, s -> s.is(Items.COOKED_BEEF),
            (spot, chest) -> check(h, h.getLevel().getBlockState(spot.at(-3, HILL, 3)).is(Blocks.SMOKER), "коптильни больше нет"));
    }

    @GameTest(maxTicks = 6000, environment = "mcfriend-gametest:craft")
    public void upgradesTheSwordToNetherite(GameTestHelper h) {
        batch(h, "craft");
        this.crafts(h, 23, "netherite_sword", 1, spot -> {
        }, new ItemStack[] {new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.NETHERITE_INGOT), new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE), new ItemStack(Items.SMITHING_TABLE)},
            s -> s.is(Items.NETHERITE_SWORD), (spot, chest) -> {
            });
    }

    /** He stands on the floor beside a thin block of his own cell, and the road starts from there and not from the top of the block. */
    @GameTest(maxTicks = 300, environment = "mcfriend-gametest:home")
    public void stepsOffBesideFence(GameTestHelper h) {
        stepsOff(h, 80, Blocks.OAK_FENCE.defaultBlockState(), 0.05);
    }

    @GameTest(maxTicks = 300, environment = "mcfriend-gametest:home")
    public void stepsOffBesideTrapdoor(GameTestHelper h) {
        stepsOff(h, 81, Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.NORTH).setValue(TrapDoorBlock.OPEN, true), 0.45);
    }

    private static void stepsOff(GameTestHelper h, int number, BlockState thin, double z) {
        batch(h, "home");
        Spot spot = new Spot(h, number);
        spot.hill();
        day(h);
        BlockPos at = spot.at(0, HILL, 0);
        h.getLevel().setBlockAndUpdate(at, thin);
        BoryaEntity borya = borya(spot, at);
        borya.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + z, 0.0F, 0.0F);
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        BlockPos goal = spot.at(6, HILL, 3);
        h.runAfterDelay(20, () -> {
            check(h, borya.blockPosition().equals(at) && borya.getY() == at.getY(), "сдвинулся раньше времени: " + borya.position().subtract(Vec3.atLowerCornerOf(at)));
            Errands.walk(you, borya, Errand.Kind.COME, goal, "Иду.");
        });
        h.onEachTick(() -> {
            you.snapTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5);
            // While the player looks at him he is not carried over.
            you.lookAt(EntityAnchorArgument.Anchor.EYES, borya.getEyePosition());
            if (borya.distanceTo(you) < 3.0) {
                succeed(spot);
            } else if (h.getTick() == 290) {
                h.fail(Component.literal("не вышел, стоит " + borya.position().subtract(Vec3.atLowerCornerOf(at)) + ", дорогу ведёт от " + borya.whereStands().subtract(at).toShortString()));
            }
        });
    }

    /** The player is up on a ledge, he has nothing to build with: he gives it up, and with blocks sets off by himself. */
    @GameTest(maxTicks = 4000, environment = "mcfriend-gametest:home")
    public void comesWhenHeGetsBlocks(GameTestHelper h) {
        batch(h, "home");
        Spot spot = new Spot(h, 24);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        for (int y = HILL; y < HILL + 4; y++) {
            for (int x = 6; x <= 8; x++) {
                for (int z = 6; z <= 8; z++) {
                    spot.put(x, y, z, Blocks.STONE);
                }
            }
        }
        BlockPos top = spot.at(6, HILL + 4, 6);
        boolean[] gave = new boolean[1];
        Errands.walk(you, borya, Errand.Kind.COME, top, "Иду.");
        h.onEachTick(() -> {
            you.snapTo(top.getX() + 0.5, top.getY(), top.getZ() + 0.5);
            // While the player looks at him he is not carried over.
            you.lookAt(EntityAnchorArgument.Anchor.EYES, borya.getEyePosition());
            if (!gave[0] && borya.errand() == null) {
                check(h, borya.getY() < top.getY() - 1.0, "поднялся без блоков, проверять нечего");
                gave[0] = true;
                borya.stow(new ItemStack(Items.COBBLESTONE, 16));
            } else if (gave[0] && borya.distanceTo(you) < 3.0 && Math.abs(borya.getY() - you.getY()) <= 1.0) {
                succeed(spot);
            } else if (h.getTick() == 3990) {
                h.fail(Component.literal("не пришёл, блоки " + (gave[0] ? "дали" : "не понадобились") + ", блоков " + borya.bricks() + ", стоит " + borya.blockPosition().subtract(top).toShortString()
                    + ", поручение " + (borya.errand() == null ? "нет" : borya.errand().kind) + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
        });
    }

    @GameTest(maxTicks = 600, environment = "mcfriend-gametest:home")
    public void clickWithShiftGivesAndCalls(GameTestHelper h) {
        batch(h, "home");
        Spot spot = new Spot(h, 25);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = h.makeMockServerPlayerInLevel();
        you.setGameMode(GameType.SURVIVAL);
        BlockPos at = spot.at(2, HILL, 0);
        you.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        you.setShiftKeyDown(true);
        you.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.runAfterDelay(20, () -> {
            you.interactOn(borya, InteractionHand.MAIN_HAND);
            check(h, borya.switched(Wheel.FOLLOWS), "пустой рукой не позвал за собой");
            you.interactOn(borya, InteractionHand.MAIN_HAND);
            check(h, !borya.switched(Wheel.FOLLOWS) && borya.waits(), "вторым щелчком не оставил ждать");
            you.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_CARROT, 5));
            you.interactOn(borya, InteractionHand.MAIN_HAND);
            check(h, you.getMainHandItem().isEmpty(), "вещь осталась в руке");
            h.succeedWhen(() -> {
                check(h, borya.bag().countItem(Items.GOLDEN_CARROT) == 5, "не взял морковь, " + bag(borya));
                succeed(spot);
            });
        });
    }

    /** A model that thinks for half a second and answers what the test wants. */
    private static HttpServer model(List<String> asked, AtomicInteger atOnce, AtomicInteger most) {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.setExecutor(Executors.newCachedThreadPool(run -> {
                Thread thread = new Thread(run, "test model");
                thread.setDaemon(true);
                return thread;
            }));
            server.createContext("/", exchange -> {
                most.accumulateAndGet(atOnce.incrementAndGet(), Math::max);
                String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                asked.add(body);
                JsonObject json = JsonParser.parseString(body).getAsJsonObject();
                String line = json.getAsJsonArray("messages").asList().getLast().getAsJsonObject().get("content").getAsString();
                JsonObject words = new JsonObject();
                words.addProperty("action", line.endsWith("за мной") ? "идти_за_игроком" : "просто_сказать");
                words.addProperty("say", "Привет!");
                JsonObject function = new JsonObject();
                function.add("name", json.getAsJsonArray("tools").get(0).getAsJsonObject().getAsJsonObject("function").get("name"));
                function.addProperty("arguments", words.toString());
                try {
                    Thread.sleep(500L);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                atOnce.decrementAndGet();
                byte[] answer = ("{\"choices\":[{\"message\":{\"tool_calls\":[{\"type\":\"function\",\"function\":" + function + "}]}}]}").getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, answer.length);
                exchange.getResponseBody().write(answer);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void says(ServerPlayer who, String line) {
        ServerMessageEvents.CHAT_MESSAGE.invoker().onChatMessage(PlayerChatMessage.unsigned(who.getUUID(), line), who, null);
    }

    @GameTest(maxTicks = 1200, environment = "mcfriend-gametest:friends")
    public void hostAndFriendShareBorya(GameTestHelper h) {
        batch(h, "friends");
        Spot spot = new Spot(h, 26);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_HOE));
        ServerPlayer host = player(spot, 1, HILL, 1);
        ServerPlayer friend = player(spot, 11, HILL, 11);
        List<String> asked = new CopyOnWriteArrayList<>();
        AtomicInteger atOnce = new AtomicInteger();
        AtomicInteger most = new AtomicInteger();
        HttpServer model = model(asked, atOnce, most);
        Settings settings = Settings.get();
        Settings before = new Gson().fromJson(new Gson().toJson(settings), Settings.class);
        settings.provider = "";
        settings.enabled = true;
        settings.chat = true;
        settings.wordsOnlyModel = "";
        settings.friendLines = 1;
        settings.url = "http://127.0.0.1:" + model.getAddress().getPort() + "/v1/chat/completions";
        Rights.testHost = host.getUUID();
        Runnable end = () -> {
            Rights.testHost = null;
            settings.chat = before.chat;
            settings.enabled = before.enabled;
            settings.provider = before.provider;
            settings.wordsOnlyModel = before.wordsOnlyModel;
            settings.friendLines = before.friendLines;
            settings.url = before.url;
            model.stop(0);
        };
        h.runAfterDelay(80, () -> {
            // The host stands beside him and the friend far away: he must go past the nearest player.
            borya.stop();
            borya.snapTo(spot.at(0, HILL, 0).getX() + 0.5, spot.at(0, HILL, 0).getY(), spot.at(0, HILL, 0).getZ() + 0.5);
            says(host, "Боря, привет");
            says(friend, "Боря, иди за мной");
            says(friend, "ребята, пошли копать");
        });
        boolean[] came = new boolean[1];
        h.onEachTick(() -> {
            // Until his own question about armour is answered he goes with nobody.
            if (borya.gear().wait2()) {
                borya.gear().forNowSo(borya, host);
            }
            if (h.getTick() == 1190) {
                end.run();
                h.fail(Component.literal("запросов " + asked.size() + ", идёт следом " + borya.switched(Wheel.FOLLOWS) + ", за другом " + borya.calledBy(friend)
                    + ", кнопка " + Wheel.answer(friend, borya, null).stream().filter(one -> one.id().equals("иди")).findFirst().orElse(null) + ", до друга " + borya.distanceTo(friend) + ", занят " + (borya.tasks().current() == null ? "ничем" : borya.tasks().current().name())));
            }
            if (came[0] || !borya.switched(Wheel.FOLLOWS) || borya.distanceTo(friend) > 5.0F) {
                return;
            }
            came[0] = true;
            try {
                check(h, asked.size() == 2 && most.get() == 1, "запросов " + asked.size() + ", сразу " + most.get());
                check(h, asked.get(0).contains("хозяин мира, в описании") && asked.get(1).contains("гость, в описании"), "модель не знает, кто говорит");
                check(h, asked.get(1).contains(": Боря, привет"), "в разговоре нет реплики хозяина с именем");
                check(h, asked.stream().noneMatch(one -> one.contains("ребята")), "чужой разговор ушёл модели");
                check(h, borya.calledBy(friend) && !borya.calledBy(host), "не помнит, кто позвал");

                Errands.walk(host, borya, Errand.Kind.COME, host.blockPosition(), "");
                BoryaChat.pressed(friend, "стоп");
                check(h, borya.errand() != null, "гость отменил поручение хозяина");
                Errands.gift(host, borya);
                BoryaChat.order(friend, new Reply.Call("ждать_здесь", 0, "", "", ""), Moment.of(friend));
                check(h, borya.errand() != null && !borya.waits(), "гость забрал Борю посреди поручения");
                check(h, Wheel.answer(friend, borya, null).stream().noneMatch(one -> one.may() && (one.id().equals("наш_дом") || one.id().equals("дерево"))), "гостю доступны чужие кнопки");
                BoryaChat.pressed(host, "стоп");
                check(h, borya.errand() == null, "хозяин не смог остановить");
                BoryaChat.order(host, new Reply.Call("ждать_здесь", 0, "", "", ""), Moment.of(host));
                check(h, borya.waits() && !borya.switched(Wheel.FOLLOWS), "хозяин не смог оставить ждать");
                says(friend, "Боря, как дела");
            } catch (RuntimeException e) {
                end.run();
                throw e;
            }
            h.runAfterDelay(30, () -> {
                end.run();
                check(h, asked.size() == 2, "ответил сверх предела");
                succeed(spot);
            });
        });
    }

    private static final String WORK = "mcfriend-gametest:work";

    /** A player left behind would draw to himself the Boryas of the tests that come after. */
    private static void leaves(Spot spot) {
        AABB all = new AABB(spot.at(0, 0, 0)).inflate(150.0);
        goAway(spot.h().getLevel(), one -> all.contains(one.position()));
        spot.h().getLevel().getEntitiesOfClass(BoryaEntity.class, all).forEach(BoryaEntity::discard);
    }

    @GameTest(maxTicks = 12000, environment = WORK)
    public void buildsHisFarmWithWaterAndFence(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 40);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(-3, HILL - 1, 8, -1, HILL - 1, 11)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.BUCKET), new ItemStack(Items.OAK_TRAPDOOR), new ItemStack(Items.OAK_FENCE, 45), new ItemStack(Items.OAK_FENCE_GATE),
            new ItemStack(Items.STONE_HOE), new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.WHEAT_SEEDS, 48), new ItemStack(Items.MELON_SEEDS, 4), new ItemStack(Items.TORCH, 8));
        player(spot, 0, HILL, -3);
        Farm farm = borya.life().farm;
        farm.begin(h.getLevel(), new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1));
        h.succeedWhen(() -> {
            ServerLevel world = h.getLevel();
            Farm.Plot plot = farm.plot(world);
            String now = "ступень " + plot.stage() + ", " + busy(borya) + ", не хватает «" + farm.lacks + "», " + bag(borya);
            BlockState water = world.getBlockState(plot.water());
            check(h, world.getFluidState(plot.water()).isSource() && water.is(Blocks.OAK_TRAPDOOR), "воды под люком нет: " + water + ", " + now);
            int melons = 0;
            for (BlockPos g : plot.cells()) {
                int x = plot.x(g);
                int z = plot.z(g);
                BlockState up = world.getBlockState(g.above());
                if (plot.fence(x, z)) {
                    check(h, up.is(plot.gate(x, z) ? Blocks.OAK_FENCE_GATE : Blocks.OAK_FENCE), "забора нет в " + x + ", " + z + ": " + up + ", " + now);
                } else if (plot.lane(x, z) && z != 0) {
                    check(h, world.getBlockState(g).is(Blocks.DIRT_PATH), "дорожки нет в " + x + ", " + z + ", " + now);
                } else if (plot.bed(x, z) && !up.is(Blocks.WHEAT)) {
                    boolean room = up.isAir() && Farm.fruitPlace(x);
                    check(h, up.is(Blocks.MELON_STEM) || room, "не посажено в " + x + ", " + z + ": " + up + ", " + now);
                    melons += up.is(Blocks.MELON_STEM) ? 1 : 0;
                }
            }
            check(h, melons == 4, "арбузов " + melons + ", " + now);
            check(h, world.getEntitiesOfClass(ItemEntity.class, plot.frame().box().inflate(2.0)).isEmpty(), "на грядках что-то валяется");
            check(h, world.getBlockState(spot.at(-2, HILL - 1, 9)).is(Blocks.WATER), "вычерпал пруд");
            if (plot.stage() == 1) {
                // As if a day had passed: now it may become bigger.
                farm.grownDay = -1L;
            }
            check(h, plot.stage() == 2, "не расширил, " + now);
            leaves(spot);
        });
    }

    /** A bare hill with a pond, and in its middle what is left of a farm: beds, a crop, a path, earth laid by the player, the old water and a step. */
    private static void oldFarm(Spot spot) {
        ServerLevel world = spot.h().getLevel();
        for (BlockPos p : BlockPos.betweenClosed(-3, HILL - 1, 8, -1, HILL - 1, 11)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        for (int x = 2; x <= 6; x++) {
            for (int z = 1; z <= 6; z++) {
                spot.put(x, HILL - 1, z, z == 6 ? Blocks.DIRT_PATH : Blocks.FARMLAND);
            }
        }
        spot.put(3, HILL, 3, Blocks.WHEAT);
        spot.put(5, HILL - 1, 2, Blocks.WATER);
        for (int z = 0; z <= 6; z++) {
            spot.put(8, HILL, z, Blocks.DIRT);
            Placed.of(world).noteDown(spot.at(8, HILL, z));
            Placed.of(world).noteDown(spot.at(1, HILL - 1, z));
        }
        spot.put(1, HILL - 1, 5, Blocks.AIR);
        spot.put(1, HILL - 1, 6, Blocks.AIR);
    }

    /** The player only shows the place: the water he fetches himself, and the earth for the holes too. */
    @GameTest(maxTicks = 12000, environment = WORK)
    public void startsHisFarmWhereAnOldOneWas(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 48);
        spot.hill();
        day(h);
        oldFarm(spot);
        BoryaEntity borya = borya(spot, spot.at(-1, HILL, 0), new ItemStack(Items.BUCKET), new ItemStack(Items.OAK_TRAPDOOR), new ItemStack(Items.OAK_FENCE, 45), new ItemStack(Items.OAK_FENCE_GATE),
            new ItemStack(Items.STONE_HOE), new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.WHEAT_SEEDS, 24));
        ServerPlayer you = player(spot, 5, HILL, -3);
        check(h, FarmOrders.start(you, borya, Area.Part.of(spot.at(1, HILL - 1, 0), spot.at(8, HILL - 1, 7))), "не взял место старой фермы");
        Farm farm = borya.life().farm;
        check(h, !borya.switched(Wheel.FOLLOWS), "остался ходить за игроком");
        h.succeedWhen(() -> {
            ServerLevel world = h.getLevel();
            Farm.Plot plot = farm.plot(world);
            String now = busy(borya) + ", не хватает «" + farm.lacks + "», дела " + farm.did + ", " + bag(borya);
            check(h, plot.stage() == 1 && plot.inside(farm.room()), "вышел за участок, " + now);
            check(h, world.getFluidState(plot.water()).isSource() && world.getBlockState(plot.water()).is(Blocks.OAK_TRAPDOOR), "воды под люком нет, " + now);
            for (BlockPos g : plot.cells()) {
                int x = plot.x(g);
                int z = plot.z(g);
                BlockState up = world.getBlockState(g.above());
                if (plot.fence(x, z)) {
                    check(h, up.is(plot.gate(x, z) ? Blocks.OAK_FENCE_GATE : Blocks.OAK_FENCE), "забора нет в " + x + ", " + z + ": " + up + ", " + now);
                } else if (plot.bed(x, z)) {
                    check(h, up.is(Blocks.WHEAT), "не посажено в " + x + ", " + z + ": " + up + ", " + now);
                }
            }
            check(h, !plot.covers(borya.blockPosition(), 0), "заперся на ферме, " + now);
            CompoundTag shown = FarmOrders.state(you, borya);
            check(h, shown.getIntOr("sown", 0) == 20 && !shown.getStringOr("status", "").isEmpty() && !shown.getListOrEmpty("did").isEmpty(), "в окне не то: " + shown);
            leaves(spot);
        });
    }

    @GameTest(maxTicks = 100, environment = WORK)
    public void saysWhatIsInTheWayOfTheFarm(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 49);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, 4, HILL, -3);
        Farm farm = borya.life().farm;
        BlockPos middle = spot.at(4, HILL - 1, 4);
        Area.Part place = Area.Part.of(spot.at(1, HILL - 1, 1), spot.at(7, HILL - 1, 7));
        check(h, !FarmOrders.start(you, borya, Area.Part.of(spot.at(1, HILL - 1, 1), spot.at(6, HILL - 1, 7))) && !farm.exists(), "взял место шириной в шесть");
        spot.put(4, HILL, 4, Blocks.BARREL);
        Placed.of(h.getLevel()).noteDown(middle.above());
        FarmSite.Found found = FarmSite.near(h.getLevel(), middle, you.blockPosition(), null, place);
        check(h, found.plot() == null && middle.above().equals(found.at()) && !found.wrong().isEmpty(), "не нашёл помеху: " + found);
        check(h, !FarmOrders.start(you, borya, place) && !farm.exists(), "взялся строить поверх бочки");
        spot.put(4, HILL, 4, Blocks.AIR);
        Placed.of(h.getLevel()).tookOff(middle.above());
        check(h, FarmOrders.start(you, borya, place) && farm.plot(h.getLevel()).inside(place), "не взял свободное место");
        check(h, !FarmOrders.start(you, borya, place), "взял вторую ферму");
        farm.paused = true;
        check(h, !OwnFarm.waits(borya, h.getLevel(), farm.plot(h.getLevel())).isEmpty(), "пауза не держит");
        succeed(spot);
    }

    private static void readyFarm(ServerLevel world, Farm.Plot plot) {
        for (BlockPos g : plot.cells()) {
            int x = plot.x(g);
            int z = plot.z(g);
            if (plot.fence(x, z)) {
                world.setBlockAndUpdate(g.above(), (plot.gate(x, z) ? Blocks.OAK_FENCE_GATE : Blocks.OAK_FENCE).defaultBlockState());
            } else if (plot.bed(x, z)) {
                world.setBlockAndUpdate(g, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
                world.setBlockAndUpdate(g.above(), Blocks.WHEAT.defaultBlockState());
            } else {
                world.setBlockAndUpdate(g, x == 0 && z == 0 ? Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.WATERLOGGED, true)
                    : Blocks.DIRT_PATH.defaultBlockState());
            }
        }
    }

    @GameTest(maxTicks = 1200, environment = WORK)
    public void leavesHisFarmThroughTheGate(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 51);
        spot.hill();
        day(h);
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(h.getLevel(), plot);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 5));
        player(spot, 5, HILL, -3);
        BlockPos out = spot.at(5, HILL, -2);
        boolean[] was = new boolean[1];
        h.onEachTick(() -> {
            was[0] |= !plot.covers(borya.blockPosition(), 0);
            if (was[0]) {
                succeed(spot);
            } else if (h.getTick() % 40 == 0) {
                borya.sendTo(out);
            } else if (h.getTick() == 1190) {
                leaves(spot);
                h.fail(Component.literal("не вышел через калитку: " + busy(borya)));
            }
        });
    }

    /** A home of five by five on the hill, in the corner far from the works. */
    private static void home(Spot spot, BoryaEntity borya) {
        BlockPos a = spot.at(-5, HILL, -5);
        BlockPos b = spot.at(0, HILL, 0);
        borya.home().setDown2(new HomeMemory.Home((a.getX() + b.getX()) / 2.0, (a.getZ() + b.getZ()) / 2.0, a.getY(), a.getY() + 3,
            new float[] {a.getX(), b.getX(), b.getX(), a.getX()}, new float[] {a.getZ(), a.getZ(), b.getZ(), b.getZ()}, HomeGuess.Tier.HOME, 1.0, false, 0L, null));
    }

    private static int inside(BoryaEntity borya, ServerLevel world, Item item) {
        return HomeChests.all(borya, world).stream().mapToInt(p -> Box.count(Box.at(world, p), s -> s.is(item))).sum();
    }

    /** There is no chest anywhere: he makes one at home and brings there what he has dug out. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void carriesTheLootHomeIntoAChestHeMakes(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 52);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        Area pit = area(spot.at(6, HILL - 2, 6), spot.at(9, HILL - 1, 9));
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 4), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIRT, 64),
            new ItemStack(Items.OAK_PLANKS, 16), new ItemStack(Items.CRAFTING_TABLE));
        player(spot, 2, HILL, 2);
        home(spot, borya);
        borya.clearing(work(h, pit, null));
        h.succeedWhen(() -> {
            String now = busy(borya) + ", нести " + borya.life().haul + ", сундуки " + HomeChests.all(borya, world) + ", " + bag(borya);
            check(h, borya.clearing() == null && solid(h, pit) == 0, "не докопал, " + now);
            check(h, HomeChests.all(borya, world).size() == 1, "сундука дома нет, " + now);
            check(h, inside(borya, world, Items.COBBLESTONE) >= 14 && inside(borya, world, Items.DIRT) >= 14, "не донёс: камня " + inside(borya, world, Items.COBBLESTONE) + ", земли " + inside(borya, world, Items.DIRT) + ", " + now);
            check(h, Box.count(borya.bag(), s -> s.is(Items.COBBLESTONE)) >= 60 && borya.life().haul.isEmpty(), "отдал и свой запас или не закончил, " + now);
            leaves(spot);
        });
    }

    /** Oak is not needed: a chest of birch and spruce together, and a door of the wood that is brought. */
    @GameTest(maxTicks = 4000, environment = WORK)
    public void makesThingsOfAnyWood(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 56);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.BIRCH_LOG), new ItemStack(Items.SPRUCE_LOG), new ItemStack(Items.CRAFTING_TABLE));
        ServerPlayer you = player(spot, 2, HILL, 2);
        borya.life().craft = new CraftOrder(you.getUUID(), "chest", 1, CraftOrder.To.KEEP);
        boolean[] asked = new boolean[2];
        h.succeedWhen(() -> {
            String now = busy(borya) + ", " + bag(borya);
            if (!asked[0]) {
                check(h, borya.life().craft == null && Box.has(borya.bag(), s -> s.is(Items.CHEST)), "сундука из берёзы и ели нет, " + now);
                CraftOrder door = new CraftOrder(you.getUUID(), "oak_door", 1, CraftOrder.To.KEEP);
                door.kinds.addAll(List.of("oak_door", "birch_door"));
                borya.life().craft = door;
                asked[0] = true;
            }
            if (!asked[1]) {
                check(h, borya.life().craft != null && borya.life().craft.waits(), "не ждёт дерева, " + now);
                borya.stow(new ItemStack(Items.BIRCH_LOG, 2));
                asked[1] = true;
            }
            check(h, borya.life().craft == null && Box.has(borya.bag(), s -> s.is(Items.BIRCH_DOOR)), "двери из берёзы нет, " + now);
            leaves(spot);
        });
    }

    /** With a full bag he goes home in the middle of the work and then comes back to it. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void emptiesTheFullBagAtHomeAndDigsOn(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 55);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        spot.put(-3, HILL, -3, Blocks.CHEST);
        Area pit = area(spot.at(6, HILL - 3, 6), spot.at(9, HILL - 1, 9));
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 4), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIRT, 64));
        player(spot, 2, HILL, 2);
        home(spot, borya);
        Clearing work = work(h, pit, null);
        borya.clearing(work);
        boolean[] early = new boolean[2];
        h.succeedWhen(() -> {
            if (!early[1] && work.dug >= 5) {
                early[1] = true;
                for (int i = 0; i < 40 && ClearsArea.roomIn(borya.bag()); i++) {
                    borya.stow(new ItemStack(Items.SNOWBALL, 16));
                }
            }
            int home = inside(borya, world, Items.COBBLESTONE) + inside(borya, world, Items.DIRT);
            early[0] |= borya.clearing() != null && home > 0;
            String now = "вырыл " + work.dug + ", дома " + home + ", нести " + borya.life().haul + ", " + busy(borya) + ", " + bag(borya);
            check(h, early[0], "посреди работы домой не сходил, " + now);
            check(h, borya.clearing() == null && solid(h, pit) == 0, "не докопал, " + now);
            leaves(spot);
        });
    }

    @GameTest(maxTicks = 3000, environment = WORK)
    public void sortsTheChestsOfTheHome(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 53);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        for (int x : new int[] {-5, -3}) {
            spot.put(x, HILL, -4, Blocks.CHEST);
        }
        spot.put(-1, HILL, -4, Blocks.BARREL);
        // Not for him: his own secret one, a part of a machine, and one outside.
        spot.put(-5, HILL, -1, Blocks.CHEST);
        OwnChests.of(world).add(spot.at(-5, HILL, -1));
        spot.put(-3, HILL, -1, Blocks.CHEST);
        spot.put(-2, HILL, -1, Blocks.HOPPER);
        spot.put(6, HILL, 6, Blocks.CHEST);
        List<BlockPos> alien = List.of(spot.at(-5, HILL, -1), spot.at(-3, HILL, -1), spot.at(6, HILL, 6));
        alien.forEach(p -> Box.inside(world, p).setItem(5, new ItemStack(Items.APPLE, 3)));
        List<BlockPos> chests = List.of(spot.at(-5, HILL, -4), spot.at(-3, HILL, -4), spot.at(-1, HILL, -4));
        List<Item> things = List.of(Items.BREAD, Items.OAK_PLANKS, Items.IRON_PICKAXE, Items.COBBLESTONE, Items.APPLE, Items.IRON_AXE);
        for (int i = 0; i < 18; i++) {
            Item item = things.get(i % things.size());
            Box.at(world, chests.get(i % 3)).setItem(20 - i, new ItemStack(item, item.getDefaultMaxStackSize() == 1 ? 1 : 10));
        }
        ItemStack named = new ItemStack(Items.IRON_PICKAXE);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Любимая"));
        Box.at(world, chests.get(1)).setItem(26, named);
        BoryaEntity borya = borya(spot, spot.at(-2, HILL, -2));
        ServerPlayer you = player(spot, 3, HILL, 3);
        home(spot, borya);
        check(h, HomeChests.all(borya, world).equals(chests), "не те сундуки: " + HomeChests.all(borya, world));
        borya.life().sorts = you.getUUID();
        h.onEachTick(() -> {
            if (borya.life().sorts != null) {
                if (h.getTick() == 2990) {
                    leaves(spot);
                    h.fail(Component.literal("не закончил: " + busy(borya)));
                }
                return;
            }
            List<String> lie = new ArrayList<>();
            for (BlockPos p : chests) {
                Container box = Box.at(world, p);
                StringBuilder line = new StringBuilder();
                for (int slot = 0; slot < box.getContainerSize(); slot++) {
                    if (!box.getItem(slot).isEmpty()) {
                        line.append(Recipes.id(box.getItem(slot))).append(box.getItem(slot).getCount()).append(' ');
                    }
                }
                lie.add(line.toString().strip());
            }
            check(h, lie.get(0).equals("oak_planks30 cobblestone30"), "строительное не в первом: " + lie);
            check(h, lie.get(1).startsWith("iron_") && lie.get(1).split(" ").length == 7, "инструменты не во втором: " + lie);
            check(h, lie.get(2).equals("apple30 bread30"), "еда не в третьем: " + lie);
            check(h, Box.count(Box.at(world, chests.get(1)), s -> s.has(DataComponents.CUSTOM_NAME)) == 1, "потерял названную кирку: " + lie);
            check(h, alien.stream().allMatch(p -> Box.inside(world, p).getItem(5).getCount() == 3), "тронул чужой сундук");
            succeed(spot);
        });
    }

    @GameTest(maxTicks = 6000, environment = WORK)
    public void putsTheHarvestIntoAChestByTheGate(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 54);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, plot);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 0), new ItemStack(Items.OAK_PLANKS, 16), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.STONE_HOE), new ItemStack(Items.WHEAT, 64));
        player(spot, 0, HILL, 0);
        Farm farm = borya.life().farm;
        farm.begin(world, plot, plot.frame());
        h.succeedWhen(() -> {
            BlockPos chest = OwnFarm.chest(world, farm, box -> true);
            String now = busy(borya) + ", дела " + farm.did + ", " + bag(borya);
            check(h, chest != null, "сундука у калитки нет, " + now);
            check(h, Box.count(Box.at(world, chest), s -> s.is(Items.WHEAT)) >= 50, "урожай не сложил, " + now);
            check(h, !plot.covers(chest, 0), "поставил сундук на грядки");
            leaves(spot);
        });
    }

    @GameTest(maxTicks = 6000, environment = WORK)
    public void feedsTheBedsWithSpareSeeds(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 50);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, plot);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 0), new ItemStack(Items.OAK_PLANKS, 16), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.STONE_HOE), new ItemStack(Items.WHEAT_SEEDS, 64), new ItemStack(Items.CARROT, 40));
        player(spot, 0, HILL, 0);
        Farm farm = borya.life().farm;
        farm.begin(world, plot, plot.frame());
        h.succeedWhen(() -> {
            String now = busy(borya) + ", не хватает «" + farm.lacks + "», дела " + farm.did + ", " + bag(borya);
            check(h, OwnFarm.composter(world, farm) != null, "компостницы нет, " + now);
            check(h, farm.did.stream().anyMatch(did -> did.what().equals("Подкармливает посадки")), "не подкормил, " + now);
            check(h, Box.count(borya.bag(), s -> s.is(Items.WHEAT_SEEDS)) >= 16, "не оставил семян, " + now);
            check(h, Box.count(borya.bag(), s -> s.is(Items.CARROT)) >= 36, "пустил на компост еду, " + now);
            check(h, plot.cells().stream().filter(g -> plot.bed(plot.x(g), plot.z(g))).allMatch(g -> world.getBlockState(g).is(Blocks.FARMLAND)), "потоптал грядки, " + now);
            leaves(spot);
        });
    }

    @GameTest(maxTicks = 4000, environment = WORK)
    public void sowsOnlyOnHisOwnFarm(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 57);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, plot);
        BlockPos bare = plot.at(1, 1).above();
        world.setBlockAndUpdate(bare, Blocks.AIR.defaultBlockState());
        // Old beds beside the farm: a ripe crop, empty cells and a trampled one in the middle.
        BlockPos trampled = spot.at(0, HILL - 1, -3);
        List<BlockPos> old = BlockPos.betweenClosedStream(trampled.offset(-1, 0, -1), trampled.offset(1, 0, 1)).map(BlockPos::immutable).filter(p -> !p.equals(trampled)).toList();
        BlockState wet = Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7);
        old.forEach(p -> world.setBlockAndUpdate(p, wet));
        BlockPos ripe = old.get(0).above();
        world.setBlockAndUpdate(ripe, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 0), new ItemStack(Items.STONE_HOE), new ItemStack(Items.WHEAT_SEEDS, 16));
        player(spot, 2, HILL, -1);
        borya.life().farm.begin(world, plot, plot.frame());
        long[] asked = new long[1];
        h.onEachTick(() -> {
            String now = busy(borya) + ", дела " + borya.life().farm.did + ", " + bag(borya);
            if (asked[0] == 0) {
                check(h, old.stream().allMatch(p -> p.above().equals(ripe) || world.getBlockState(p.above()).isAir()), "посеял мимо фермы, " + now);
                check(h, world.getBlockState(trampled).is(Blocks.DIRT), "вскопал мимо фермы, " + now);
                check(h, world.getBlockState(ripe).is(Blocks.WHEAT), "собрал чужую грядку и не засеял, " + now);
                if (h.getTick() >= 1200 && world.getBlockState(bare).is(Blocks.WHEAT)) {
                    asked[0] = h.getTick();
                    old.forEach(p -> world.setBlockAndUpdate(p, wet));
                    borya.askedBed(1200);
                }
            } else if (old.stream().anyMatch(p -> !p.above().equals(ripe) && !world.getBlockState(p.above()).isAir())) {
                // Asked by the player he does help with the other beds.
                succeed(spot);
                return;
            }
            if (h.getTick() == 3990) {
                leaves(spot);
                h.fail(Component.literal((asked[0] == 0 ? "свою ферму не засеял, " : "по просьбе не помог, ") + now));
            }
        });
    }

    @GameTest(maxTicks = 8000, environment = WORK)
    public void adornsHisFarmOnce(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 58);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, plot);
        List<BlockPos> wild = List.of(spot.at(-4, HILL, -4), spot.at(-3, HILL, 10), spot.at(11, HILL, 11));
        wild.forEach(p -> world.setBlockAndUpdate(p, Blocks.POPPY.defaultBlockState()));
        BlockPos planted = spot.at(12, HILL, -4);
        world.setBlockAndUpdate(planted, Blocks.DANDELION.defaultBlockState());
        Placed.of(world).noteDown(planted);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, -1), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.STONE_HOE), new ItemStack(Items.STONE_SHOVEL),
            new ItemStack(Items.WHEAT, 20), new ItemStack(Items.OAK_FENCE, 2), new ItemStack(Items.CARVED_PUMPKIN), new ItemStack(Items.LANTERN), new ItemStack(Items.TORCH, 3), new ItemStack(Items.COAL, 4), new ItemStack(Items.STICK, 4));
        player(spot, 0, HILL, 0);
        Farm farm = borya.life().farm;
        farm.begin(world, plot, plot.frame());
        BlockPos corner = plot.at(plot.right(), -plot.end() - 1).above();
        BlockPos lamp = plot.at(1, -plot.end()).above(2);
        long[] taken = new long[1];
        h.succeedWhen(() -> {
            String now = busy(borya) + ", не хватает «" + farm.lacks + "», дела " + farm.did + ", " + bag(borya);
            if (taken[0] == 0) {
                check(h, world.getBlockState(corner).is(Blocks.OAK_FENCE) && world.getBlockState(corner.above()).is(Blocks.HAY_BLOCK) && world.getBlockState(corner.above(2)).is(Blocks.CARVED_PUMPKIN), "пугала нет, " + now);
                check(h, world.getBlockState(lamp).is(Blocks.LANTERN), "фонаря у калитки нет, " + now);
                check(h, plot.cells().stream().filter(g -> plot.light(plot.x(g), plot.z(g))).allMatch(g -> world.getBlockState(g.above(2)).is(Blocks.TORCH)), "факелы не на всех столбах, " + now);
                check(h, world.getBlockState(plot.at(0, -plot.end() - 1)).is(Blocks.DIRT_PATH), "дорожки к калитке нет, " + now);
                long flowers = BlockPos.betweenClosedStream(plot.frame().box().inflate(1.0)).filter(p -> world.getBlockState(p).is(Blocks.POPPY)).count();
                check(h, flowers == wild.size() && wild.stream().allMatch(p -> world.getBlockState(p).isAir()), "цветов у забора " + flowers + ", " + now);
                check(h, world.getBlockState(planted).is(Blocks.DANDELION), "сорвал цветок игрока");
                // The player does not like it there.
                world.setBlockAndUpdate(lamp, Blocks.AIR.defaultBlockState());
                world.setBlockAndUpdate(corner.above(2), Blocks.AIR.defaultBlockState());
                borya.stow(new ItemStack(Items.LANTERN, 2));
                borya.stow(new ItemStack(Items.CARVED_PUMPKIN));
                taken[0] = h.getTick();
            }
            check(h, world.getBlockState(lamp).isAir() && world.getBlockState(corner.above(2)).isAir(), "поставил убранное обратно, " + now);
            check(h, h.getTick() > taken[0] + 600, "ждём");
            leaves(spot);
        });
    }

    /** All is sown and there is nowhere to grow: he asks for one more place, and after «да» makes it too. */
    @GameTest(maxTicks = 16000, environment = WORK)
    public void asksForOneMoreSectionAndMakesIt(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 59);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(-16, HILL - 3, -16, 24, HILL - 1, 24)) {
            spot.put(p.getX(), p.getY(), p.getZ(), p.getY() == HILL - 1 ? Blocks.DIRT : Blocks.STONE);
        }
        for (BlockPos p : BlockPos.betweenClosed(-3, HILL - 1, -8, -1, HILL - 1, -6)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        ServerLevel world = h.getLevel();
        Farm.Plot first = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, first);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, -1), new ItemStack(Items.BUCKET), new ItemStack(Items.OAK_TRAPDOOR), new ItemStack(Items.OAK_FENCE, 45), new ItemStack(Items.OAK_FENCE_GATE),
            new ItemStack(Items.STONE_HOE), new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.WHEAT_SEEDS, 48));
        ServerPlayer you = player(spot, 1, HILL, -2);
        Farm farm = borya.life().farm;
        farm.begin(world, first, first.frame());
        h.onEachTick(() -> {
            if (farm.sections().size() == 1 && h.getTick() % 40 == 0 && farm.full) {
                BoryaChat.pressed(you, "да");
            }
        });
        h.succeedWhen(() -> {
            String now = busy(borya) + ", участков " + farm.sections().size() + ", полна " + farm.full + ", не хватает «" + farm.lacks + "», дела " + farm.did + ", " + bag(borya);
            check(h, farm.sections().size() == 2, "второго участка нет, " + now);
            Farm.Plot second = farm.sections().get(1).plot();
            check(h, !second.frame().beside(first.frame(), 2), "залез на первый участок: " + second + ", " + now);
            check(h, world.getFluidState(second.water()).isSource() && world.getBlockState(second.water()).is(Blocks.OAK_TRAPDOOR), "воды на втором нет, " + now);
            for (BlockPos g : new Farm.Plot(second.water(), second.gate(), 1).cells()) {
                if (second.bed(second.x(g), second.z(g))) {
                    check(h, world.getBlockState(g.above()).is(Blocks.WHEAT), "на втором не посажено, " + now);
                }
            }
            check(h, FarmOrders.state(you, borya).getIntOr("sections", 0) == 2, "окно не знает о втором участке");
            leaves(spot);
        });
    }

    /** A villager who does not lose his work, on a hill with a fence around it. */
    private static Villager villager(Spot spot, int x, int z, ResourceKey<VillagerProfession> job, MerchantOffer... offers) {
        ServerLevel world = spot.h().getLevel();
        for (int i = -5; i <= 13; i++) {
            spot.put(i, HILL, -5, Blocks.OAK_FENCE);
            spot.put(i, HILL, 13, Blocks.OAK_FENCE);
            spot.put(-5, HILL, i, Blocks.OAK_FENCE);
            spot.put(13, HILL, i, Blocks.OAK_FENCE);
        }
        Villager one = EntityType.VILLAGER.create(world, EntitySpawnReason.COMMAND);
        BlockPos at = spot.at(x, HILL, z);
        one.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        one.setVillagerData(one.getVillagerData().withProfession(world.registryAccess(), job).withLevel(2));
        one.setVillagerXp(20);
        MerchantOffers all = new MerchantOffers();
        all.addAll(List.of(offers));
        one.setOffers(all);
        world.addFreshEntity(one);
        return one;
    }

    private static int has(ServerPlayer you, Item what) {
        return you.getInventory().countItem(what) + you.level().getEntitiesOfClass(ItemEntity.class, you.getBoundingBox().inflate(6.0), e -> e.getItem().is(what)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** He takes the harvest out of the chest of his farm and sells as much as does not raise the price; the emeralds are the player's. */
    @GameTest(maxTicks = 4000, environment = WORK)
    public void sellsTheHarvestOfHisFarm(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 65);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        MerchantOffer wheat = new MerchantOffer(new ItemCost(Items.WHEAT, 20), new ItemStack(Items.EMERALD), 16, 2, 0.05F);
        Villager farmer = villager(spot, 10, 10, VillagerProfession.FARMER, new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(Items.BREAD, 6), 16, 1, 0.05F), wheat);
        BoryaEntity borya = borya(spot, spot.at(1, HILL, -3), new ItemStack(Items.WHEAT, 20), new ItemStack(Items.WHEAT_SEEDS, 20));
        ServerPlayer you = player(spot, 0, HILL, 0);
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        borya.life().farm.begin(world, plot, plot.frame());
        borya.life().farm.paused = true;
        BlockPos store = plot.at(1, -plot.end() - 1).above();
        world.setBlockAndUpdate(store, Blocks.CHEST.defaultBlockState());
        Container chest = Box.at(world, store);
        for (int slot = 0; slot < 3; slot++) {
            chest.setItem(slot, new ItemStack(Items.WHEAT, 64));
        }
        h.runAfterDelay(40, () -> BoryaChat.order(you, new Reply.Call("продать_жителям", 0, "", "", ""), Moment.of(you)));
        h.succeedWhen(() -> {
            String now = busy(borya) + ", сделок " + wheat.getUses() + ", у игрока изумрудов " + has(you, Items.EMERALD) + ", сказал «" + borya.bubble().lastAccepted() + "», " + bag(borya);
            check(h, wheat.getUses() == 8, "продал не столько: " + now);
            check(h, has(you, Items.EMERALD) == 8, "изумруды не у игрока: " + now);
            check(h, Box.count(borya.bag(), s -> s.is(Items.WHEAT)) == 52 && Box.count(chest, s -> s.is(Items.WHEAT)) == 0, "пшеница не сходится: " + now);
            check(h, borya.life().trade == null && farmer.getPlayerReputation(you) > 0, "житель сделку не запомнил: " + now);
            check(h, borya.life().traders.all().size() == 1, "торговца не запомнил: " + now);
            leaves(spot);
        });
    }

    /** Without the money he says how much it takes; then he buys from the cheaper of two. */
    @GameTest(maxTicks = 3000, environment = WORK)
    public void buysTheBookWhereItIsCheaper(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 66);
        spot.hill();
        day(h);
        ItemStack mending = EnchantmentHelper.createBook(new EnchantmentInstance(h.getLevel().registryAccess().getOrThrow(Enchantments.MENDING), 1));
        ItemStack thorns = EnchantmentHelper.createBook(new EnchantmentInstance(h.getLevel().registryAccess().getOrThrow(Enchantments.THORNS), 1));
        Optional<ItemCost> book = Optional.of(new ItemCost(Items.BOOK));
        MerchantOffer dear = new MerchantOffer(new ItemCost(Items.EMERALD, 30), book, mending.copy(), 12, 1, 0.2F);
        MerchantOffer cheap = new MerchantOffer(new ItemCost(Items.EMERALD, 12), book, mending.copy(), 12, 1, 0.2F);
        MerchantOffer other = new MerchantOffer(new ItemCost(Items.EMERALD, 5), book, thorns, 12, 1, 0.2F);
        villager(spot, 4, 4, VillagerProfession.LIBRARIAN, dear);
        villager(spot, 10, 10, VillagerProfession.LIBRARIAN, other, cheap);
        BoryaEntity borya = borya(spot, spot.at(1, HILL, 1), new ItemStack(Items.EMERALD, 2));
        ServerPlayer you = player(spot, 0, HILL, 0);
        Reply.Call buys = new Reply.Call("купить_у_жителя", 0, "enchanted_book:mending", "", "");
        h.runAfterDelay(100, () -> {
            BoryaChat.order(you, buys, Moment.of(you));
            String said = borya.bubble().lastAccepted();
            check(h, said.contains("— 10") && said.contains("— 1,") && borya.life().trade == null, "сказал: " + said);
            borya.stow(new ItemStack(Items.EMERALD, 33));
            borya.stow(new ItemStack(Items.BOOK, 2));
        });
        h.runAfterDelay(200, () -> BoryaChat.order(you, buys, Moment.of(you)));
        h.succeedWhen(() -> {
            String now = busy(borya) + ", сказал «" + borya.bubble().lastAccepted() + "», " + bag(borya);
            check(h, cheap.getUses() == 1 && dear.getUses() == 0 && other.getUses() == 0, "купил не там: " + now);
            check(h, has(you, Items.ENCHANTED_BOOK) == 1, "книга не у игрока: " + now);
            check(h, Box.count(borya.bag(), s -> s.is(Items.EMERALD)) == 23 && Box.count(borya.bag(), s -> s.is(Items.BOOK)) == 1, "отдал не столько: " + now);
            leaves(spot);
        });
    }

    /** A real raid: he warns before it, when it begins and at the first wave. */
    @GameTest(maxTicks = 2400, environment = "mcfriend-gametest:raid")
    public void warnsOfTheRaid(GameTestHelper h) {
        batch(h, "raid");
        Spot spot = new Spot(h, 67);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        BoryaEntity borya = borya(spot, spot.at(2, HILL, 2));
        ServerPlayer you = player(spot, 3, HILL, 3);
        you.setInvulnerable(true);
        borya.setInvulnerable(true);
        world.getServer().setDifficulty(Difficulty.EASY, true);
        spot.put(4, HILL, 6, Blocks.BELL);
        BlockPos bell = spot.at(4, HILL, 6);
        world.getPoiManager().take(type -> type.is(PoiTypes.MEETING), (type, p) -> p.equals(bell), bell, 1);
        List<String> said = new ArrayList<>();
        h.onEachTick(() -> {
            String now = borya.bubble().lastAccepted();
            if (now != null && !said.contains(now)) {
                said.add(now);
            }
        });
        h.runAfterDelay(60, () -> you.addEffect(new MobEffectInstance(MobEffects.RAID_OMEN, 600)));
        h.runAfterDelay(140, () -> check(h, world.getRaids().createOrExtendRaid(you, bell) != null, "набег не начался"));
        h.succeedWhen(() -> {
            String all = String.join(" | ", said) + "; набег " + world.getRaidAt(bell);
            check(h, all.contains("полминуты"), "до набега не предупредил: " + all);
            check(h, all.contains("Набег!"), "о начале не сказал: " + all);
            check(h, all.contains("Волна 1! Идут на"), "о волне не сказал: " + all);
            Raid raid = world.getRaidAt(bell);
            Set.copyOf(raid.getAllRaiders()).forEach(Entity::discard);
            raid.stop();
            world.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            leaves(spot);
        });
    }

    /** The player marks a strip right by the fence: the same farm gets wider, up to what is in the way, with water for the new beds. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void makesHisFarmWiderWhereThePlayerMarks(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 64);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(-16, HILL - 3, -16, 24, HILL - 1, 24)) {
            spot.put(p.getX(), p.getY(), p.getZ(), p.getY() == HILL - 1 ? Blocks.DIRT : Blocks.STONE);
        }
        for (BlockPos p : BlockPos.betweenClosed(-3, HILL - 1, -8, -1, HILL - 1, -6)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        spot.put(14, HILL - 1, 4, Blocks.COBBLESTONE);
        ServerLevel world = h.getLevel();
        Farm.Plot first = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, first);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, -1), new ItemStack(Items.BUCKET), new ItemStack(Items.OAK_TRAPDOOR), new ItemStack(Items.OAK_FENCE, 32),
            new ItemStack(Items.STONE_HOE), new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.WHEAT_SEEDS, 48), new ItemStack(Items.TORCH, 16));
        ServerPlayer you = player(spot, 1, HILL, -2);
        Farm farm = borya.life().farm;
        farm.begin(world, first, first.frame());
        BlockPos poppy = first.at(first.right() + 1, 0).above();
        world.setBlockAndUpdate(poppy, Blocks.POPPY.defaultBlockState());
        Placed.of(world).noteDown(poppy);
        check(h, !FarmOrders.start(you, borya, Area.Part.of(spot.at(10, HILL, 1), spot.at(18, HILL, 7))), "убрал бы цветок игрока");
        farm.adorned.add(poppy.asLong());
        check(h, FarmOrders.start(you, borya, Area.Part.of(spot.at(10, HILL, 1), spot.at(18, HILL, 7))), "не взялся расширять: " + borya.bubble().lastAccepted());
        Farm.Plot wide = farm.section().plot();
        check(h, farm.sections().size() == 1 && wide.box().equals(new Farm.Box(-1, 9, -3, 3)), "расширил не так: " + wide);
        h.succeedWhen(() -> {
            String now = busy(borya) + ", не хватает «" + farm.lacks + "», дела " + farm.did + ", " + bag(borya);
            for (BlockPos g : wide.cells()) {
                int x = wide.x(g);
                int z = wide.z(g);
                BlockState up = world.getBlockState(g.above());
                String where = x + ", " + z + ": " + up + ", " + now;
                if (wide.fence(x, z)) {
                    check(h, up.is(wide.gate(x, z) ? BlockTags.FENCE_GATES : BlockTags.WOODEN_FENCES), "забора нет " + where);
                } else if (wide.bed(x, z)) {
                    check(h, up.is(Blocks.WHEAT), "не посажено " + where);
                } else if (wide.spring(x, z)) {
                    check(h, world.getFluidState(g).isSource() && world.getBlockState(g).is(Blocks.OAK_TRAPDOOR), "воды под люком нет " + where);
                } else {
                    check(h, world.getBlockState(g).is(Blocks.DIRT_PATH) && up.isAir(), "дорожки нет " + where);
                }
            }
            check(h, FarmOrders.state(you, borya).getIntOr("wide", 0) == 11, "окно не знает размера");
            leaves(spot);
        });
    }

    /** A room in another world, and the player in it. */
    private static BlockPos crosses(ServerPlayer you, ServerLevel to, BlockPos at, Block floor) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                to.getChunk((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            }
        }
        BlockPos.betweenClosed(at.offset(-9, -1, -9), at.offset(9, 6, 9)).forEach(p -> to.setBlock(p, (p.getY() < at.getY() ? floor : Blocks.AIR).defaultBlockState(), 2));
        you.teleportTo(to, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, Set.of(), 0.0F, 0.0F, true);
        return at;
    }

    private static BoryaEntity boryaIn(ServerLevel world, UUID id) {
        return world.getEntity(id) instanceof BoryaEntity borya && borya.isAlive() ? borya : null;
    }

    /** Called, he goes to the Nether after the player with his bag, keeps it through a reload, leaves the piglins alone and comes back. */
    @GameTest(maxTicks = 2400, environment = WORK)
    public void goesToTheNetherAndBack(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 61);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        ServerLevel hell = world.getServer().getLevel(Level.NETHER);
        BoryaEntity borya = borya(spot, spot.at(2, HILL, 2), new ItemStack(Items.DIAMOND, 7));
        UUID id = borya.getUUID();
        home(spot, borya);
        ServerPlayer you = player(spot, 3, HILL, 3);
        BlockPos back = you.blockPosition();
        int[] step = new int[2];
        h.runAfterDelay(20, () -> BoryaChat.order(you, new Reply.Call("пойти_в_другой_мир", 0, "", "", ""), Moment.of(you)));
        h.runAfterDelay(40, () -> {
            check(h, borya.otherWorld().goes() && borya.switched(Wheel.FOLLOWS), "не согласился, " + busy(borya));
            crosses(you, hell, new BlockPos(back.getX() >> 3, 70, back.getZ() >> 3), Blocks.NETHERRACK);
        });
        h.succeedWhen(() -> {
            BoryaEntity there = boryaIn(hell, id);
            BoryaEntity here = boryaIn(world, id);
            check(h, there == null || here == null, "Борь стало двое");
            if (step[0] == 0 && there != null) {
                check(h, there.distanceTo(you) < 12.0, "вышел далеко от игрока: " + there.distanceTo(you));
                check(h, Box.count(there.bag(), s -> s.is(Items.DIAMOND)) == 7, "мешок не доехал: " + bag(there));
                check(h, there.home().primaryHome() != null, "забыл дом");
                Piglin piglin = EntityType.PIGLIN.create(hell, EntitySpawnReason.COMMAND);
                check(h, !Enemies.angry(piglin), "мирный пиглин для него враг");
                hell.getServer().overworld().setDayTime(15000L);
                TagValueOutput saved = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, hell.registryAccess());
                there.saveWithoutId(saved);
                there.discard();
                BoryaEntity again = ModEntities.BORYA.create(hell, EntitySpawnReason.LOAD);
                again.load(TagValueInput.create(ProblemReporter.DISCARDING, hell.registryAccess(), saved.buildResult()));
                hell.addFreshEntity(again);
                step[0] = 1;
            } else if (step[0] == 1 && there != null && ++step[1] > 200) {
                // A night has passed over him in the Nether, he neither lies down nor runs home.
                check(h, !there.isSleeping() && there.home().home() == null && there.tasks().behindByYou(), "в Аду занят не тем, " + busy(there));
                world.setDayTime(1000L);
                you.teleportTo(world, back.getX() + 0.5, back.getY(), back.getZ() + 0.5, Set.of(), 0.0F, 0.0F, true);
                step[0] = 2;
            }
            check(h, step[0] == 2 && here != null, "этап " + step[0] + ", в Аду " + (there == null ? "нет" : busy(there)) + ", дома " + (here == null ? "нет" : busy(here)));
            check(h, Box.count(here.bag(), s -> s.is(Items.DIAMOND)) == 7 && here.home().home() != null && here.distanceTo(you) < 12.0, "вернулся не целиком: " + bag(here));
            leaves(spot);
        });
    }

    /** Unconscious in the Nether: while the player is near he waits for help, left alone he comes to himself at home. */
    @GameTest(maxTicks = 1800, environment = WORK)
    public void isNotLeftUnconsciousInTheNether(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 63);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        ServerLevel hell = world.getServer().getLevel(Level.NETHER);
        BoryaEntity borya = borya(spot, spot.at(2, HILL, 2), new ItemStack(Items.DIAMOND, 7));
        UUID id = borya.getUUID();
        home(spot, borya);
        ServerPlayer you = player(spot, 3, HILL, 3);
        BlockPos room = new BlockPos(5000, 70, 5000);
        h.runAfterDelay(20, () -> BoryaChat.order(you, new Reply.Call("пойти_в_другой_мир", 0, "", "", ""), Moment.of(you)));
        h.runAfterDelay(40, () -> crosses(you, hell, room, Blocks.NETHERRACK));
        int[] step = new int[2];
        h.succeedWhen(() -> {
            BoryaEntity there = boryaIn(hell, id);
            BoryaEntity here = boryaIn(world, id);
            if (step[0] == 0 && there != null) {
                there.die(hell.damageSources().generic());
                step[0] = 1;
            } else if (step[0] == 1) {
                check(h, there != null || step[1] == 0, "ушёл домой, хотя игрок рядом");
                if (++step[1] > 260) {
                    crosses(you, hell, room.offset(60, 0, 0), Blocks.NETHERRACK);
                    step[0] = 2;
                }
            }
            check(h, step[0] == 2 && there == null && here != null, "этап " + step[0] + ", в Аду " + (there == null ? "нет" : busy(there)) + ", дома " + (here == null ? "нет" : busy(here)));
            check(h, here.perished() && Box.count(here.bag(), s -> s.is(Items.DIAMOND)) == 7, "вернулся не целиком: " + bag(here));
            you.discard();
            leaves(spot);
        });
    }

    /** Not called, he stays; and whoever falls off the End is at home with his bag, not lost. */
    @GameTest(maxTicks = 1800, environment = WORK)
    public void comesHomeFromTheVoid(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 62);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        ServerLevel edge = world.getServer().getLevel(Level.END);
        BoryaEntity borya = borya(spot, spot.at(2, HILL, 2), new ItemStack(Items.DIAMOND, 7));
        UUID id = borya.getUUID();
        home(spot, borya);
        ServerPlayer you = player(spot, 3, HILL, 3);
        BlockPos back = you.blockPosition();
        BlockPos island = new BlockPos(3000, 70, 3000);
        borya.called(you);
        borya.flip(Wheel.FOLLOWS, true);
        crosses(you, edge, island, Blocks.END_STONE);
        int[] step = new int[1];
        h.runAfterDelay(150, () -> {
            check(h, boryaIn(world, id) != null && boryaIn(edge, id) == null, "ушёл в Край без зова");
            you.teleportTo(world, back.getX() + 0.5, back.getY(), back.getZ() + 0.5, Set.of(), 0.0F, 0.0F, true);
        });
        h.runAfterDelay(200, () -> BoryaChat.order(you, new Reply.Call("пойти_в_другой_мир", 0, "", "", ""), Moment.of(you)));
        h.runAfterDelay(220, () -> crosses(you, edge, island, Blocks.END_STONE));
        h.succeedWhen(() -> {
            BoryaEntity there = boryaIn(edge, id);
            BoryaEntity here = boryaIn(world, id);
            if (step[0] == 0 && there != null) {
                there.teleportTo(island.getX() + 0.5, -5.0, island.getZ() + 0.5);
                step[0] = 1;
            }
            check(h, step[0] == 1 && there == null && here != null, "этап " + step[0] + ", в Крае " + (there == null ? "нет" : busy(there)) + ", дома " + (here == null ? "нет" : busy(here)));
            check(h, !here.otherWorld().goes() && !here.switched(Wheel.FOLLOWS) && Box.count(here.bag(), s -> s.is(Items.DIAMOND)) == 7, "вернулся не целиком: " + bag(here));
            you.discard();
            leaves(spot);
        });
    }

    /** He counts what the player and the chests of the home have, not the helmet he wears, and speaks himself when the player gets further. */
    @GameTest(maxTicks = 1200, environment = WORK)
    public void knowsTheNextGoalOfTheGame(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 60);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        BoryaEntity borya = borya(spot, spot.at(2, HILL, 2));
        borya.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
        home(spot, borya);
        spot.put(-3, HILL, -3, Blocks.CHEST);
        Container chest = Box.at(world, spot.at(-3, HILL, -3));
        chest.setItem(0, new ItemStack(Items.OBSIDIAN, 6));
        chest.setItem(1, new ItemStack(Items.BREAD, 20));
        ServerPlayer you = player(spot, 3, HILL, 3);
        you.getInventory().add(new ItemStack(Items.DIAMOND_PICKAXE));
        String facts = Quest.facts(borya, you);
        check(h, facts.contains("портал в Ад") && facts.contains("обсидиан — 4") && facts.contains("огниво") && facts.contains("золотое") && !facts.contains("еда"), facts);
        h.runAfterDelay(40, () -> {
            BoryaChat.order(you, new Reply.Call("что_дальше", 0, "", "", ""), Moment.of(you));
            String said = borya.bubble().lastAccepted();
            check(h, said.contains("обсидиан — 4"), "сказал: " + said);
        });
        h.runAfterDelay(300, () -> {
            AdvancementHolder nether = world.getServer().getAdvancements().get(Identifier.withDefaultNamespace("story/enter_the_nether"));
            nether.value().criteria().keySet().forEach(one -> you.getAdvancements().award(nether, one));
        });
        h.succeedWhen(() -> {
            String last = borya.bubble().lastAccepted();
            check(h, last != null && last.contains("стержни ифритов — 6"), "о новой цели не сказал: " + last + ", " + busy(borya));
            leaves(spot);
        });
    }

    @GameTest(maxTicks = 600, environment = WORK)
    public void doesNotTrampleTheBeds(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 41);
        spot.hill();
        BlockPos bed = spot.at(2, HILL - 1, 2);
        // Wet: dry ground without a crop turns into dirt by itself.
        BlockState wet = Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7);
        h.getLevel().setBlockAndUpdate(bed, wet);
        BoryaEntity borya = borya(spot, spot.at(2, HILL + 2, 2));
        player(spot, 6, HILL, 6);
        int[] falls = new int[1];
        h.onEachTick(() -> {
            check(h, h.getLevel().getBlockState(bed).is(Blocks.FARMLAND), "грядку вытоптал на падении " + falls[0]);
            if (h.getTick() % 40 == 39 && borya.onGround()) {
                if (++falls[0] == 10) {
                    succeed(spot);
                    return;
                }
                h.getLevel().setBlockAndUpdate(bed, wet);
                borya.snapTo(bed.getX() + 0.5, bed.getY() + 3.0, bed.getZ() + 0.5);
            }
        });
    }

    @GameTest(maxTicks = 2400, environment = WORK)
    public void takesWhatThePlayerPutIntoHisChest(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 42);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        // His own player beside him: otherwise he runs after the player of another test.
        player(spot, 3, HILL, 3);
        borya.bag().clearContent();
        borya.stow(new ItemStack(Items.STONE_PICKAXE));
        BlockPos where = spot.at(8, HILL, 8);
        spot.put(8, HILL, 8, Blocks.CHEST);
        OwnChests own = OwnChests.of(h.getLevel());
        own.add(where);
        ChestBlockEntity chest = (ChestBlockEntity)h.getLevel().getBlockEntity(where);
        chest.setItem(0, new ItemStack(Items.COOKED_BEEF, 20));
        chest.setItem(1, new ItemStack(Items.COBBLESTONE, 64));
        chest.setItem(2, new ItemStack(Items.IRON_PICKAXE));
        chest.setItem(3, new ItemStack(Items.WOODEN_PICKAXE));
        h.succeedWhen(() -> {
            String now = busy(borya) + ", " + bag(borya);
            check(h, !own.at(where).content().isEmpty(), "в сундук не заглянул: " + now);
            check(h, chest.countItem(Items.COOKED_BEEF) == 4, "еду не взял или взял всю, осталось " + chest.countItem(Items.COOKED_BEEF) + ": " + now);
            check(h, chest.countItem(Items.COBBLESTONE) == 0, "блоки не взял: " + now);
            check(h, chest.countItem(Items.IRON_PICKAXE) == 0, "кирку получше не взял: " + now);
            check(h, chest.countItem(Items.WOODEN_PICKAXE) == 1, "взял кирку похуже: " + now);
            check(h, own.at(where).content().getOrDefault("cobblestone", 0) == 0 && !own.at(where).content().isEmpty(), "не запомнил, что осталось: " + own.at(where).content());
            leaves(spot);
        });
    }

    @GameTest(maxTicks = 9000, environment = WORK)
    public void bringsCobblestoneWhenAsked(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 43);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.STONE_PICKAXE), new ItemStack(Items.COBBLESTONE, 5));
        ServerPlayer you = player(spot, -4, HILL, -4);
        borya.life().dig = new DigOrder(you.getUUID(), "cobblestone", 20, 5);
        h.onEachTick(() -> {
            int got = you.getInventory().countItem(Items.COBBLESTONE)
                + h.getLevel().getEntitiesOfClass(ItemEntity.class, you.getBoundingBox().inflate(5.0), e -> e.getItem().is(Items.COBBLESTONE)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            if (borya.life().dig == null && got >= 20) {
                check(h, borya.clearing() == null, "работа осталась висеть");
                succeed(spot);
            } else if (h.getTick() == 8990) {
                leaves(spot);
                h.fail(Component.literal("не принёс, у игрока " + got + ", просьба " + (borya.life().dig == null ? "снята" : borya.life().dig.step) + ", отказы: " + borya.refusals().words(h.getLevel().getGameTime())
                    + ", " + (borya.clearing() == null ? busy(borya) : about(borya, borya.clearing())) + ", " + bag(borya)));
            }
        });
    }

    @GameTest(maxTicks = 20, environment = WORK)
    public void knowsWhatCanBeDug(GameTestHelper h) {
        batch(h, "work");
        for (Item item : List.of(Items.SAND, Items.GRAVEL, Items.ANDESITE, Items.CLAY_BALL, Items.DEEPSLATE, Items.TERRACOTTA)) {
            check(h, !DigSite.sources(item).isEmpty(), "не знает, где копать " + item);
        }
        for (Item item : List.of(Items.OAK_PLANKS, Items.OAK_LEAVES, Items.CHEST, Items.WHITE_WOOL)) {
            check(h, DigSite.sources(item).isEmpty(), "собрался копать " + item);
        }
        h.succeed();
    }

    private static Animal cow(Spot spot, int x, int z, String name) {
        Animal cow = EntityType.COW.create(spot.h().getLevel(), EntitySpawnReason.COMMAND);
        BlockPos at = spot.at(x, HILL, z);
        cow.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.0F, 0.0F);
        if (name != null) {
            cow.setCustomName(Component.literal(name));
        }
        spot.h().getLevel().addFreshEntity(cow);
        return cow;
    }

    @GameTest(maxTicks = 3000, environment = WORK)
    public void huntsTheWildCowAndNotTheNamedOne(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 44);
        spot.hill();
        day(h);
        // Wide enough that the cow is not knocked down from the hill together with the meat.
        for (BlockPos p : BlockPos.betweenClosed(-20, HILL - 1, -20, 30, HILL - 1, 30)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.DIRT);
        }
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.STONE_SWORD));
        ServerPlayer you = player(spot, -3, HILL, -3);
        Animal pet = cow(spot, 2, 2, "Зорька");
        Animal wild = cow(spot, 8, 8, null);
        borya.life().hunt = new HuntOrder(you.getUUID(), "cow", 1);
        h.onEachTick(() -> {
            check(h, pet.isAlive() && pet.getHealth() == pet.getMaxHealth(), "тронул чужую корову");
            int beef = you.getInventory().countItem(Items.BEEF)
                + h.getLevel().getEntitiesOfClass(ItemEntity.class, you.getBoundingBox().inflate(5.0), e -> e.getItem().is(Items.BEEF)).size();
            if (!wild.isAlive() && borya.life().hunt == null && beef > 0) {
                succeed(spot);
            } else if (h.getTick() == 2990) {
                leaves(spot);
                h.fail(Component.literal("охота не вышла: корова " + (wild.isAlive() ? "жива" : "убита") + ", мяса у игрока " + beef + ", просьба " + (borya.life().hunt == null ? "снята" : "ждёт") + ", "
                    + busy(borya) + ", " + bag(borya)));
            }
        });
    }

    /** The blocks right under the lowest stairs have stayed behind, and now they are above him and in the way. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void digsWhatIsLeftUnderTheStairs(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 47);
        spot.hill();
        day(h);
        BlockPos top = spot.at(0, HILL, 0);
        Area pit = area(spot.at(2, HILL - 8, 2), spot.at(6, HILL - 1, 6));
        Clearing dig = work(h, pit, null);
        dig.plan(pit.plan(p -> p.getY() >= top.getY(), spot.at(-2, HILL, 4)));
        Set<BlockPos> steps = dig.plan().steps();
        for (int y = pit.bottom(); y <= pit.top(); y++) {
            for (BlockPos c : pit.layer(y)) {
                if (!steps.contains(c) && (y > pit.bottom() + 2 || !steps.contains(c.above()))) {
                    h.getLevel().setBlockAndUpdate(c, Blocks.AIR.defaultBlockState());
                }
            }
        }
        BoryaEntity borya = borya(spot, spot.at(4, HILL - 8, 4), new ItemStack(Items.DIAMOND_PICKAXE), new ItemStack(Items.DIAMOND_SHOVEL));
        player(spot, -4, HILL, -4);
        borya.clearing(dig);
        h.onEachTick(() -> {
            if (borya.clearing() == null) {
                check(h, solid(h, pit) == 0, "под ступеньками осталось " + solid(h, pit) + ": " + about(borya, dig));
                check(h, borya.getY() >= top.getY() - 1.0, "не вылез из ямы: " + about(borya, dig));
                succeed(spot);
            } else if (h.getTick() == 8990) {
                leaves(spot);
                h.fail(Component.literal("не докопал: " + about(borya, dig) + ", " + bag(borya)));
            }
        });
    }

    @GameTest(maxTicks = 4000, environment = WORK)
    public void goesFarToTheWater(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 46);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(-26, HILL - 2, -4, 41, HILL - 1, 10)) {
            boolean pond = p.getY() == HILL - 1 && p.getX() >= 34 && p.getX() <= 39 && p.getZ() >= 0 && p.getZ() <= 5;
            spot.put(p.getX(), p.getY(), p.getZ(), pond ? Blocks.WATER : Blocks.DIRT);
        }
        BoryaEntity borya = borya(spot, spot.at(-24, HILL, 2), new ItemStack(Items.FISHING_ROD));
        player(spot, -24, HILL, 4);
        borya.life().fishes = true;
        h.onEachTick(() -> {
            if (!h.getLevel().getEntitiesOfClass(BoryaBobber.class, borya.getBoundingBox().inflate(16.0)).isEmpty()) {
                check(h, borya.getX() > spot.at(28, 0, 0).getX(), "забросил удочку не у того пруда: " + busy(borya));
                succeed(spot);
            } else if (h.getTick() == 3990) {
                leaves(spot);
                h.fail(Component.literal("до дальней воды не дошёл: " + busy(borya) + ", отказы: " + borya.refusals().words(h.getLevel().getGameTime())));
            }
        });
    }

    @GameTest(maxTicks = 6000, environment = WORK)
    public void goesFishingOfHisOwnAccord(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 45);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(6, HILL - 2, 6, 11, HILL - 1, 11)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        BoryaEntity borya = borya(spot, spot.at(-3, HILL, -3), new ItemStack(Items.CRAFTING_TABLE), new ItemStack(Items.STICK, 3), new ItemStack(Items.STRING, 2));
        player(spot, -4, HILL, -4);
        borya.life().angler.soon(h.getLevel());
        h.onEachTick(() -> {
            boolean fishes = borya.tasks().current() != null && borya.tasks().current().name().equals("рыбачит для себя");
            if (fishes && !h.getLevel().getEntitiesOfClass(BoryaBobber.class, borya.getBoundingBox().inflate(16.0)).isEmpty()) {
                succeed(spot);
            } else if (h.getTick() == 5990) {
                leaves(spot);
                h.fail(Component.literal("сам рыбачить не пошёл: " + busy(borya) + ", мастерит " + (borya.life().craft != null) + ", " + bag(borya)));
            }
        });
    }

    /** He has been asked along to fight: he goes for a monster that does nothing to him, though one he cannot manage stands near, and the player walks on. */
    @GameTest(maxTicks = 900, environment = "mcfriend-gametest:fight")
    public void attacksHimselfWhenHeWasAskedToFight(GameTestHelper h) {
        batch(h, "fight");
        Spot spot = new Spot(h, 68);
        spot.hill();
        ServerLevel world = h.getLevel();
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.IRON_SWORD));
        ServerPlayer you = player(spot, 1, HILL, 1);
        OpenSkills.closesBranch("fight");
        world.getServer().setDifficulty(Difficulty.NORMAL, true);
        world.setDayTime(14000L);
        Mob zombie = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
        Mob skeleton = EntityType.SKELETON.create(world, EntitySpawnReason.COMMAND);
        BlockPos[] at = {spot.at(9, HILL, 3), spot.at(4, HILL, 12)};
        for (Mob m : List.of(zombie, skeleton)) {
            BlockPos p = at[m == zombie ? 0 : 1];
            m.setNoAi(true);
            m.setPersistenceRequired();
            m.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 90.0F, 0.0F);
            world.addFreshEntity(m);
        }
        Runnable end = () -> {
            world.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            SkillBook.ALL.forEach(node -> OpenSkills.opens2(node.branch(), node.id()));
        };
        h.onEachTick(() -> {
            if (h.getTick() == 200) {
                boolean left = zombie.getHealth() == zombie.getMaxHealth();
                BoryaChat.order(you, new Reply.Call("уговор_боя", 0, "нападать", "", ""), Moment.of(you));
                check(h, left && borya.life().pact.attack(), "полез в драку без уговора или уговор не принят");
                BlockPos on = spot.at(5, HILL, 3);
                you.snapTo(on.getX() + 0.5, on.getY(), on.getZ() + 0.5);
            } else if (h.getTick() > 200 && !zombie.isAlive()) {
                check(h, skeleton.isAlive(), "полез на скелета без навыка");
                end.run();
                succeed(spot);
            } else if (h.getTick() == 890) {
                end.run();
                h.fail(Component.literal("сам не напал: " + busy(borya) + ", у зомби " + zombie.getHealth() + ", " + Fight.words(borya)));
            }
        });
    }

    /** The yard of the home reaches over the place by the farm: that is no wall, the player gives it. */
    @GameTest(maxTicks = 6000, environment = WORK)
    public void makesHisFarmWiderInTheYard(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 69);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(-16, HILL - 3, -16, 24, HILL - 1, 24)) {
            spot.put(p.getX(), p.getY(), p.getZ(), p.getY() == HILL - 1 ? Blocks.DIRT : Blocks.STONE);
        }
        ServerLevel world = h.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(-3, HILL - 1, -8, -1, HILL - 1, -6)) {
            spot.put(p.getX(), p.getY(), p.getZ(), Blocks.WATER);
        }
        BlockPos wall = spot.at(14, HILL, 4);
        world.setBlockAndUpdate(wall, Blocks.OAK_PLANKS.defaultBlockState());
        Placed.of(world).noteDown(wall);
        Farm.Plot first = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, first);
        BoryaEntity borya = borya(spot, spot.at(4, HILL, -1), new ItemStack(Items.BUCKET), new ItemStack(Items.OAK_TRAPDOOR), new ItemStack(Items.OAK_FENCE, 32),
            new ItemStack(Items.STONE_HOE), new ItemStack(Items.STONE_SHOVEL), new ItemStack(Items.WHEAT_SEEDS, 48), new ItemStack(Items.TORCH, 16));
        BlockPos a = spot.at(-2, HILL, -4);
        BlockPos b = spot.at(20, HILL, 12);
        borya.home().setDown2(new HomeMemory.Home((a.getX() + b.getX()) / 2.0, (a.getZ() + b.getZ()) / 2.0, a.getY(), a.getY() + 3,
            new float[] {a.getX(), b.getX(), b.getX(), a.getX()}, new float[] {a.getZ(), a.getZ(), b.getZ(), b.getZ()}, HomeGuess.Tier.HOME, 1.0, false, 0L, null));
        ServerPlayer you = player(spot, 1, HILL, -2);
        Farm farm = borya.life().farm;
        farm.begin(world, first, first.frame());
        check(h, FarmOrders.start(you, borya, Area.Part.of(spot.at(10, HILL, 1), spot.at(18, HILL, 7))), "не взялся расширять во дворе: " + borya.bubble().lastAccepted());
        Farm.Plot wide = farm.section().plot();
        check(h, wide.box().right() == 9, "дом не остановил забор: " + wide);
        h.succeedWhen(() -> {
            long sown = wide.cells().stream().filter(g -> !first.covers(g, 0) && world.getBlockState(g.above()).is(Blocks.WHEAT)).count();
            check(h, sown >= 6 && world.getBlockState(wall).is(Blocks.OAK_PLANKS), "новых грядок засеяно " + sown + ", " + busy(borya) + ", не хватает «" + farm.lacks + "», " + bag(borya));
            leaves(spot);
        });
    }

    /** «Спорим!» to his own offer, without his name and without a model, and he goes to work. */
    @GameTest(maxTicks = 1500, environment = "mcfriend-gametest:bet")
    public void setsToWorkWhenThePlayerTakesTheBet(GameTestHelper h) {
        batch(h, "bet");
        Spot spot = new Spot(h, 70);
        spot.hill();
        for (int x : new int[] {8, 11}) {
            BlockPos.betweenClosed(x - 1, HILL + 4, 7, x + 1, HILL + 6, 9).forEach(p -> spot.put(p.getX(), p.getY(), p.getZ(), Blocks.OAK_LEAVES));
            BlockPos.betweenClosed(x, HILL, 8, x, HILL + 5, 8).forEach(p -> spot.put(p.getX(), p.getY(), p.getZ(), Blocks.OAK_LOG));
        }
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_SWORD), new ItemStack(Items.IRON_PICKAXE),
            new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_HOE));
        ServerPlayer you = player(spot, 2, HILL, 2);
        borya.life().tally.logs = 1;
        Settings settings = Settings.get();
        boolean chat = settings.chat;
        settings.chat = true;
        Rights.testHost = you.getUUID();
        Runnable end = () -> {
            settings.chat = chat;
            Rights.testHost = null;
        };
        boolean[] said = new boolean[1];
        h.onEachTick(() -> {
            if (borya.gear().wait2()) {
                borya.gear().forNowSo(borya, you);
            }
            if (!said[0] && borya.bubble().lastAccepted().startsWith("Спорим на рыбку")) {
                said[0] = true;
                says(you, "Ну давай, спорим!");
            } else if (said[0] && borya.life().bet.goes()) {
                end.run();
                check(h, borya.firewood() != null && borya.firewood().go2(), "спорит, а рубить не пошёл: " + busy(borya));
                succeed(spot);
            } else if (h.getTick() == 1490) {
                end.run();
                h.fail(Component.literal("спор не начался, предложил " + said[0] + ", кнопки " + Wheel.answer(you, borya, null) + ", время " + h.getLevel().getDayTime() + ", " + busy(borya) + ", говорит «" + borya.bubble().lastAccepted() + "»"));
            }
        });
    }

    /** The earth he digs for his farm goes into the farm, though the area he fills waits for earth too. */
    @GameTest(maxTicks = 1500, environment = "mcfriend-gametest:work")
    public void keepsTheEarthOfTheFarmForTheFarm(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 72);
        spot.hill();
        day(h);
        for (BlockPos p : BlockPos.betweenClosed(-16, HILL - 3, -16, 24, HILL - 1, 24)) {
            spot.put(p.getX(), p.getY(), p.getZ(), p.getY() == HILL - 1 ? Blocks.DIRT : Blocks.STONE);
        }
        ServerLevel world = h.getLevel();
        Farm.Plot plot = new Farm.Plot(spot.at(4, HILL - 1, 4), Direction.NORTH, 1);
        readyFarm(world, plot);
        List<BlockPos> holes = plot.cells().stream().filter(g -> plot.lane(plot.x(g), plot.z(g)) && !plot.spring(plot.x(g), plot.z(g))).limit(3).toList();
        holes.forEach(g -> world.setBlockAndUpdate(g, Blocks.AIR.defaultBlockState()));
        BoryaEntity borya = borya(spot, spot.at(4, HILL, -1), new ItemStack(Items.STONE_SHOVEL));
        player(spot, 1, HILL, -2);
        borya.life().farm.begin(world, plot, plot.frame());
        Clearing work = work(h, new Area(List.of(Area.Part.of(spot.at(-3, HILL, -4), spot.at(-1, HILL, -2)))), Items.DIRT);
        borya.clearing(work);
        h.succeedWhen(() -> {
            long left = holes.stream().filter(g -> world.getBlockState(g).canBeReplaced()).count();
            check(h, holes.size() == 3 && left == 0, "ям на ферме осталось " + left + " из " + holes.size() + ", " + busy(borya) + ", " + about(borya, work) + ", " + bag(borya));
            check(h, work.dug <= 1, "землю фермы унёс на участок: " + work.dug);
            leaves(spot);
        });
    }

    /** He is told to go where he already stands: he has come, and does not count the place as one without a road. */
    @GameTest(maxTicks = 200, environment = "mcfriend-gametest:nature")
    public void standsWhereHeIsSent(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 73);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        h.runAfterDelay(40, () -> {
            BlockPos at = borya.blockPosition();
            BlockState under = h.getLevel().getBlockState(at.below());
            borya.sendTo(at);
            h.runAfterDelay(60, () -> {
                check(h, !borya.noRoadTo(at), "своя клетка считается местом без дороги");
                check(h, borya.goalsMove() == null || !borya.goalsMove().equals(at), "всё ещё идёт туда, где стоит");
                check(h, h.getLevel().getBlockState(at.below()) == under, "изменил землю под собой");
                succeed(spot);
            });
        });
    }

    /** In the rain he waits under the roof and knows why; when it ends he comes. */
    @GameTest(maxTicks = 2400, environment = "mcfriend-gametest:rain")
    public void waitsForTheEndOfTheRain(GameTestHelper h) {
        batch(h, "rain");
        Spot spot = new Spot(h, 74);
        spot.hill();
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                spot.put(x, HILL + 3, z, Blocks.OAK_PLANKS);
            }
        }
        ServerPlayer you = player(spot, 9, HILL, 0);
        boolean[] knows = new boolean[1];
        int[] wet = new int[1];
        h.onEachTick(() -> {
            long now = h.getTick();
            h.getLevel().setDayTime(1000L);
            if (now == 1) {
                h.getLevel().setWeatherParameters(0, 24000, true, false);
            } else if (now == 160) {
                borya.flip(Wheel.FOLLOWS, true);
            } else if (now > 160 && now < 700) {
                wet[0] += h.getLevel().isRainingAt(borya.blockPosition()) ? 1 : 0;
                knows[0] |= borya.hitch().reason(h.getLevel().getGameTime()) == Hitch.Reason.RAIN;
            } else if (now == 700) {
                h.getLevel().setWeatherParameters(24000, 0, false, false);
                check(h, wet[0] < 40, "мок под дождём тиков " + wet[0] + ", " + busy(borya));
                check(h, knows[0], "не знает, что его держит дождь, " + busy(borya));
            } else if (now > 800 && borya.distanceTo(you) < 6.0F) {
                succeed(spot);
            } else if (now == 2390) {
                h.fail(Component.literal("дождь кончился, а он не пришёл: до игрока " + borya.distanceTo(you) + ", " + busy(borya)));
            }
        });
    }

    /** The record of a Borya who is no longer there goes, the living one keeps his. */
    @GameTest(maxTicks = 200, environment = "mcfriend-gametest:nature")
    public void forgetsTheRecordOfTheLostBorya(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 75);
        spot.hill();
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        UUID lost = UUID.randomUUID();
        h.runAfterDelay(60, () -> {
            OwnLoading.leavesRecord(h.getLevel(), lost, borya.chunkPosition());
            OwnLoading.leavesRecord(h.getLevel(), borya.getUUID(), borya.chunkPosition());
            OwnLoading.forgetsLost(h.getLevel());
            check(h, !OwnLoading.holds(h.getLevel(), lost), "запись о пропавшем осталась");
            check(h, OwnLoading.holds(h.getLevel(), borya.getUUID()) && borya.isAlive(), "потерял живого");
            succeed(spot);
        });
    }

    /** Somebody works beside him: he steps aside, but not at every block. */
    @GameTest(maxTicks = 500, environment = "mcfriend-gametest:nature")
    public void doesNotStepAsideAtEveryBlock(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 76);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, 2, HILL, 2);
        borya.flip(Wheel.FOLLOWS, true);
        int[] times = new int[1];
        boolean[] was = new boolean[1];
        h.onEachTick(() -> {
            if (h.getTick() > 60 && h.getTick() % 10 == 0) {
                borya.brokeNearby(borya.blockPosition().relative(Direction.EAST));
            }
            boolean gives = borya.tasks().current() instanceof GivesWay;
            times[0] += gives && !was[0] ? 1 : 0;
            was[0] = gives;
            if (h.getTick() == 460) {
                check(h, times[0] <= 4, "за 20 секунд отступил раз: " + times[0]);
                check(h, borya.distanceTo(you) < 12.0F, "ушёл от игрока на " + borya.distanceTo(you));
                succeed(spot);
            }
        });
    }

    /** He gathers the beds that are ripe, and does not run back for a single one. */
    @GameTest(maxTicks = 2400, environment = "mcfriend-gametest:nature")
    public void doesNotRunForASingleBed(GameTestHelper h) {
        batch(h, "nature");
        Spot spot = new Spot(h, 77);
        spot.hill();
        day(h);
        borya(spot, spot.at(0, HILL, 0));
        player(spot, 0, HILL, 4);
        for (int x = 3; x < 7; x++) {
            crop(spot, x, HILL - 1, 6);
        }
        long[] done = new long[1];
        h.onEachTick(() -> {
            if (done[0] == 0L) {
                if (IntStream.range(3, 7).noneMatch(x -> ripe(spot, x, HILL, 6))) {
                    done[0] = h.getTick();
                } else if (h.getTick() == 1700) {
                    h.fail(Component.literal("не собрал и четырёх грядок"));
                }
            } else if (h.getTick() == done[0] + 100L) {
                crop(spot, 4, HILL - 1, 6);
            } else if (h.getTick() == done[0] + 500L) {
                check(h, ripe(spot, 4, HILL, 6), "побежал за одной грядкой");
                succeed(spot);
            }
        });
    }

    /** What the player has told him goes into his save, and the one who only listened has nothing there. */
    @GameTest(maxTicks = 2000, environment = "mcfriend-gametest:talk")
    public void keepsTheTalkForTheNextTime(GameTestHelper h) {
        batch(h, "talk");
        Spot spot = new Spot(h, 78);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, 2, HILL, 2);
        List<String> asked = new CopyOnWriteArrayList<>();
        HttpServer model = model(asked, new AtomicInteger(), new AtomicInteger());
        Settings settings = Settings.get();
        Settings before = new Gson().fromJson(new Gson().toJson(settings), Settings.class);
        settings.provider = "";
        settings.enabled = true;
        settings.chat = true;
        settings.wordsOnlyModel = "";
        settings.url = "http://127.0.0.1:" + model.getAddress().getPort() + "/v1/chat/completions";
        Rights.testHost = you.getUUID();
        Runnable end = () -> {
            Rights.testHost = null;
            settings.chat = before.chat;
            settings.enabled = before.enabled;
            settings.provider = before.provider;
            settings.wordsOnlyModel = before.wordsOnlyModel;
            settings.url = before.url;
            model.stop(0);
        };
        h.runAfterDelay(80, () -> says(you, "Боря, я люблю лошадей"));
        boolean[] again = new boolean[1];
        h.onEachTick(() -> {
            CompoundTag saved = new CompoundTag();
            borya.talks().save(saved);
            String words = saved.toString();
            if (h.getTick() == 1990) {
                end.run();
                h.fail(Component.literal("запросов " + asked.size() + ", сохранено " + words));
            } else if (!again[0] && words.contains("я люблю лошадей")) {
                again[0] = true;
                says(you, "Боря, а ты?");
            } else if (again[0] && words.contains("а ты?")) {
                end.run();
                check(h, asked.size() == 2 && asked.get(1).contains("я люблю лошадей"), "запросов " + asked.size() + ", в последнем нет прошлой реплики");
                Talks next = new Talks();
                next.load(saved);
                CompoundTag twice = new CompoundTag();
                next.save(twice);
                check(h, twice.equals(saved), "после загрузки разговор другой: " + twice);
                succeed(spot);
            }
        });
    }

    /** He begins a talk himself, is answered without his name, and does not interrupt a talk that goes on. */
    @GameTest(maxTicks = 2000, environment = "mcfriend-gametest:begins")
    public void startsTalkingHimself(GameTestHelper h) {
        batch(h, "begins");
        Spot spot = new Spot(h, 79);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, 2, HILL, 2);
        List<String> asked = new CopyOnWriteArrayList<>();
        HttpServer model = model(asked, new AtomicInteger(), new AtomicInteger());
        Settings settings = Settings.get();
        Settings before = new Gson().fromJson(new Gson().toJson(settings), Settings.class);
        settings.provider = "";
        settings.enabled = true;
        settings.chat = false;
        settings.wordsOnlyModel = "";
        settings.url = "http://127.0.0.1:" + model.getAddress().getPort() + "/v1/chat/completions";
        Rights.testHost = you.getUUID();
        Runnable end = () -> {
            Rights.testHost = null;
            settings.chat = before.chat;
            settings.enabled = before.enabled;
            settings.provider = before.provider;
            settings.wordsOnlyModel = before.wordsOnlyModel;
            settings.url = before.url;
            model.stop(0);
        };
        int[] step = new int[1];
        h.onEachTick(() -> {
            CompoundTag saved = new CompoundTag();
            borya.talks().save(saved);
            if (h.getTick() == 1990) {
                end.run();
                h.fail(Component.literal("шаг " + step[0] + ", запросов " + asked.size() + ", сохранено " + saved));
            } else if (step[0] == 0 && h.getTick() == 80) {
                boolean off = BoryaChat.chats(you, borya, "Про коров.");
                settings.chat = true;
                boolean on = BoryaChat.chats(you, borya, "Про коров.");
                if (off || !on || BoryaChat.chats(you, borya, "Про овец.")) {
                    end.run();
                    h.fail(Component.literal("с выключенным чатом " + off + ", с включённым " + on + ", или начал второй раз сразу"));
                }
                step[0] = 1;
            } else if (step[0] == 1 && saved.toString().contains("Боря сам начал разговор")) {
                if (BoryaChat.chats(you, borya, "Про овец.") || BoryaChat.spokeAt(you) != 0) {
                    end.run();
                    h.fail(Component.literal("перебил разговор, или игрок будто бы уже ответил"));
                }
                step[0] = 2;
                says(you, "Боря, а почему?");
            } else if (step[0] == 2 && saved.toString().contains("а почему?")) {
                end.run();
                List<String> own = asked.stream().filter(one -> one.contains("Тебе захотелось поболтать")).toList();
                check(h, own.size() == 1 && own.get(0).contains("Про коров.") && own.get(0).contains("У игрока в руке"), "сам начинал разговор " + own.size() + ", запросов " + asked.size()
                    + asked.stream().map(one -> "; " + one.substring(Math.max(0, one.indexOf("\"tools\"") - 160), Math.max(0, one.indexOf("\"tools\"")))).toList());
                check(h, BoryaChat.spokeAt(you) > 0, "ответ игрока не замечен");
                succeed(spot);
            }
        });
    }

    /** A grown-up without work, as he is when a lectern is put beside him. */
    private static Villager jobless(Spot spot, int x, int z) {
        Villager one = villager(spot, x, z, VillagerProfession.NONE);
        one.setVillagerData(one.getVillagerData().withLevel(1));
        one.setVillagerXp(0);
        one.setOffers(null);
        return one;
    }

    private static BookOrder.Offer sells(Villager one) {
        return one.getVillagerData().profession().is(VillagerProfession.LIBRARIAN) ? one.getOffers().stream().map(MerchantOffer::getResult).filter(s -> s.is(Items.ENCHANTED_BOOK))
            .flatMap(s -> EnchantmentHelper.getEnchantmentsForCrafting(s).entrySet().stream()).map(e -> new BookOrder.Offer(e.getKey().getRegisteredName(), e.getIntValue(), 0)).findFirst().orElse(null) : null;
    }

    /** The lectern is broken and put back until the right book is on sale, and then it stays. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void findsTheBookOfTheLibrarian(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 82);
        spot.hill();
        day(h);
        Villager one = jobless(spot, 4, 4);
        spot.put(5, HILL, 4, Blocks.LECTERN);
        BoryaEntity borya = borya(spot, spot.at(7, HILL, 4), new ItemStack(Items.IRON_AXE));
        ServerPlayer you = player(spot, 8, HILL, 6);
        // No such level is ever sold, so he goes on and on.
        BookOrder never = new BookOrder(you.getUUID(), h.getLevel().dimension().identifier().toString(), spot.at(5, HILL, 4), "minecraft:mending", 9);
        borya.life().book = never;
        long[] found = {0L};
        h.onEachTick(() -> {
            BookOrder now = borya.life().book;
            BookOrder.Offer book = sells(one);
            if (now == never && never.tries >= 3 && never.taken == null && book != null && h.getLevel().getBlockState(never.lectern).is(Blocks.LECTERN)) {
                borya.life().book = new BookOrder(you.getUUID(), never.world, never.lectern, book.spell(), 1);
            } else if (now != null && now != never && now.found != null) {
                found[0]++;
            }
            if (found[0] > 200) {
                check(h, h.getLevel().getBlockState(never.lectern).is(Blocks.LECTERN) && now.fits(sells(one)), "нашёл, а книги уже нет");
                check(h, Box.count(borya.bag(), s -> s.is(Items.LECTERN)) == 0, "лишняя кафедра: " + bag(borya));
                succeed(spot);
            } else if (h.getTick() == 8990) {
                h.fail(Component.literal("попыток " + never.tries + ", шаг «" + now.step + "», беда «" + now.trouble + "», " + busy(borya) + ", житель " + one.getVillagerData().profession().getRegisteredName() + " " + one.blockPosition().toShortString()));
            }
        });
    }

    /** The right book for one emerald more than he was told is not taken, for exactly as much it is. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void leavesTheBookThatIsTooDear(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 93);
        spot.hill();
        day(h);
        Villager one = jobless(spot, 4, 4);
        spot.put(5, HILL, 4, Blocks.LECTERN);
        BoryaEntity borya = borya(spot, spot.at(7, HILL, 4), new ItemStack(Items.IRON_AXE));
        ServerPlayer you = player(spot, 8, HILL, 6);
        BookOrder never = new BookOrder(you.getUUID(), h.getLevel().dimension().identifier().toString(), spot.at(5, HILL, 4), "minecraft:mending", 9);
        borya.life().book = never;
        BookOrder[] dear = {null};
        BookOrder[] right = {null};
        h.onEachTick(() -> {
            BookOrder now = borya.life().book;
            BookOrder.Offer book = sells(one);
            boolean stands = now != null && now.taken == null && h.getLevel().getBlockState(never.lectern).is(Blocks.LECTERN);
            int price = book == null ? 0 : one.getOffers().stream().filter(o -> o.getResult().is(Items.ENCHANTED_BOOK)).findFirst().orElseThrow().getBaseCostA().getCount();
            if (now == never && never.tries >= 1 && stands && book != null) {
                dear[0] = new BookOrder(you.getUUID(), never.world, never.lectern, book.spell(), 1);
                dear[0].most = price - 1;
                borya.life().book = dear[0];
            } else if (now == dear[0] && dear[0] != null) {
                check(h, now.found == null || now.found.price() <= now.most, "взял дороже, чем велено");
                if (now.tries >= 2 && stands && book != null) {
                    right[0] = new BookOrder(you.getUUID(), never.world, never.lectern, book.spell(), 1);
                    right[0].most = price;
                    borya.life().book = right[0];
                }
            } else if (right[0] != null && right[0].found != null) {
                check(h, right[0].found.price() == right[0].most && dear[0].seen.stream().anyMatch(o -> o.spell().equals(dear[0].spell) && o.price() == dear[0].most + 1),
                    "нашёл за " + right[0].found.price() + " при пределе " + right[0].most + ", раньше видел " + dear[0].seen);
                succeed(spot);
            }
            if (h.getTick() == 8990) {
                h.fail(Component.literal("попыток " + never.tries + ", шаг «" + now.step + "», беда «" + now.trouble + "», " + busy(borya)));
            }
        });
    }

    /** Whoever has traded keeps his goods, and another place of work is taken as gladly as the lectern: he says so and breaks nothing for nothing. */
    @GameTest(maxTicks = 3000, environment = WORK)
    public void saysWhyThereWillBeNoBook(GameTestHelper h) {
        batch(h, "work");
        Spot old = new Spot(h, 83);
        Spot other = new Spot(h, 84);
        List<BoryaEntity> all = new ArrayList<>();
        for (Spot spot : List.of(old, other)) {
            spot.hill();
            spot.put(5, HILL, 4, Blocks.LECTERN);
            BoryaEntity borya = borya(spot, spot.at(7, HILL, 4), new ItemStack(Items.IRON_AXE));
            borya.life().book = new BookOrder(player(spot, 8, HILL, 6).getUUID(), h.getLevel().dimension().identifier().toString(), spot.at(5, HILL, 4), "minecraft:mending", 1);
            all.add(borya);
        }
        day(h);
        MerchantOffer paper = new MerchantOffer(new ItemCost(Items.PAPER, 24), new ItemStack(Items.EMERALD), 12, 1, 0.2F);
        Villager trader = villager(old, 4, 4, VillagerProfession.LIBRARIAN, paper);
        trader.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(h.getLevel().dimension(), old.at(5, HILL, 4)));
        other.put(3, HILL, 4, Blocks.COMPOSTER);
        boolean[] came = {false};
        h.onEachTick(() -> {
            // The game notes a place of work a moment after the block is there.
            if (came[0] || h.getTick() < 10 || !h.getLevel().getPoiManager().existsAtPosition(PoiTypes.FARMER, other.at(3, HILL, 4))) {
                return;
            }
            came[0] = true;
            Villager farmer = villager(other, 4, 4, VillagerProfession.FARMER, paper);
            farmer.setVillagerXp(0);
            farmer.setVillagerData(farmer.getVillagerData().withLevel(1));
            farmer.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(h.getLevel().dimension(), other.at(3, HILL, 4)));
        });
        h.succeedWhen(() -> {
            BookOrder first = all.get(0).life().book;
            BookOrder second = all.get(1).life().book;
            check(h, first.trouble.equals(RollsBooks.TRADED) && first.tries == 0, "опытный житель: «" + first.trouble + "», " + first.step + ", " + busy(all.get(0)));
            check(h, second.trouble.contains("другое рабочее место") && second.tries == 0, "занятый житель: «" + second.trouble + "», " + second.step + ", " + busy(all.get(1)));
            check(h, h.getLevel().getBlockState(first.lectern).is(Blocks.LECTERN) && h.getLevel().getBlockState(second.lectern).is(Blocks.LECTERN), "кафедру сломал зря");
            leaves(old);
            leaves(other);
        });
    }

    private static void asks(ServerPlayer you, String what, String choice) {
        BoryaChat.order(you, new Reply.Call(what, 0, choice, "", ""), Moment.of(you));
    }

    /** What he waits for a «да» to; his bubble may already show something else. */
    private static String question(ServerPlayer you) {
        try {
            var now = Class.forName("net.donila.friend.chat.Confirm").getDeclaredMethod("now", UUID.class, int.class);
            now.setAccessible(true);
            Object ask = now.invoke(null, you.getUUID(), you.level().getServer().getTickCount());
            if (ask == null) {
                return "";
            }
            var question = ask.getClass().getDeclaredMethod("question");
            question.setAccessible(true);
            return (String)question.invoke(ask);
        } catch (ReflectiveOperationException wrong) {
            throw new IllegalStateException(wrong);
        }
    }

    private static List<String> written(ServerLevel world, BlockPos at) {
        return world.getBlockEntity(at) instanceof SignBlockEntity sign ? java.util.Arrays.stream(sign.getFrontText().getMessages(false)).map(Component::getString).filter(line -> !line.isEmpty()).toList() : List.of();
    }

    /** Every chest gets a sign with what lies in it, his own one too; the sign of the player stays as it is, and a click on a sign opens the chest. */
    @GameTest(maxTicks = 3000, environment = WORK)
    public void signsTheChestsByHome(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 85);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        for (int x : new int[] {-5, -3, -1}) {
            spot.put(x, HILL, -4, Blocks.CHEST);
        }
        for (int slot = 0; slot < 5; slot++) {
            Box.at(world, spot.at(-5, HILL, -4)).setItem(slot, new ItemStack(Items.RAW_IRON, 5));
            Box.at(world, spot.at(-3, HILL, -4)).setItem(slot, new ItemStack(slot % 2 == 0 ? Items.BREAD : Items.APPLE, 5));
        }
        Box.at(world, spot.at(-3, HILL, -4)).setItem(8, new ItemStack(Items.SPRUCE_LOG, 3));
        spot.put(-1, HILL, -5, Blocks.OAK_WALL_SIGN);
        spot.put(-5, HILL, -1, Blocks.CHEST);
        OwnChests.of(world).add(spot.at(-5, HILL, -1));
        BoryaEntity borya = borya(spot, spot.at(-2, HILL, -2));
        ServerPlayer you = player(spot, 3, HILL, 3);
        home(spot, borya);
        h.runAfterDelay(20, () -> asks(you, "подписать_сундуки", ""));
        h.succeedWhen(() -> {
            String now = busy(borya) + ", " + bag(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»";
            check(h, written(world, spot.at(-5, HILL, -5)).equals(List.of(PlayerLanguage.tr(you, "Руда"))), "руда: " + written(world, spot.at(-5, HILL, -5)) + ", " + now);
            check(h, written(world, spot.at(-3, HILL, -5)).equals(List.of(PlayerLanguage.tr(you, "Еда"))), "еда: " + written(world, spot.at(-3, HILL, -5)) + ", " + now);
            check(h, written(world, spot.at(-5, HILL, -2)).equals(List.of(PlayerLanguage.tr(you, "Сундук Бори"), PlayerLanguage.tr(you, "Не трогать!"))), "свой: " + written(world, spot.at(-5, HILL, -2)) + ", " + now);
            check(h, written(world, spot.at(-1, HILL, -5)).isEmpty(), "тронул табличку игрока");
            BlockPos sign = spot.at(-5, HILL, -5);
            check(h, world.getBlockState(sign).is(Blocks.SPRUCE_WALL_SIGN), "табличка не из той ели");
            you.gameMode.useItemOn(you, world, ItemStack.EMPTY, InteractionHand.MAIN_HAND, new BlockHitResult(sign.getCenter(), Direction.NORTH, sign, false));
            check(h, you.containerMenu != you.inventoryMenu, "клик по табличке не открыл сундук");
            leaves(spot);
        });
    }

    /** A creeper blows up the wall: he offers to mend it and puts back the same blocks, with the torch that has fallen off. */
    @GameTest(maxTicks = 6000, environment = WORK)
    public void mendsAfterACreeperByHome(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 86);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        for (int x = -5; x <= 0; x++) {
            for (int y = 0; y < 3; y++) {
                spot.put(x, HILL + y, -4, Blocks.COBBLESTONE);
            }
        }
        BlockPos torch = spot.at(-3, HILL + 1, -5);
        world.setBlockAndUpdate(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        Map<BlockPos, BlockState> was = new HashMap<>();
        BlockPos.betweenClosed(spot.at(-5, HILL - 4, -5), spot.at(6, HILL + 3, 4)).forEach(p -> was.put(p.immutable(), world.getBlockState(p)));
        BoryaEntity borya = borya(spot, spot.at(4, HILL, 8), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.DIRT, 64), new ItemStack(Items.TORCH, 4), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.IRON_SHOVEL));
        ServerPlayer you = player(spot, 6, HILL, 10);
        home(spot, borya);
        int[] hole = {0};
        h.runAfterDelay(20, () -> {
            Creeper creeper = EntityType.CREEPER.create(world, EntitySpawnReason.COMMAND);
            BlockPos at = spot.at(-3, HILL, -3);
            world.explode(creeper, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 3.0F, Level.ExplosionInteraction.MOB);
        });
        h.runAfterDelay(40, () -> {
            hole[0] = borya.life().repair.hole(world);
            check(h, hole[0] > 5 && world.getBlockState(torch).isAir(), "запомнил блоков " + hole[0] + ", факел " + world.getBlockState(torch));
        });
        // He asks himself; the answer is the player's.
        boolean[] asked = {false};
        h.onEachTick(() -> {
            if (!asked[0]) {
                asked[0] = question(you).contains("Заделать");
                if (asked[0]) {
                    asks(you, "подтвердить", "да");
                }
                check(h, asked[0] || h.getTick() < 2000, "сам не предложил: " + borya.bubble().lastAccepted() + ", " + busy(borya));
                return;
            }
            List<String> wrong = was.entrySet().stream().filter(e -> !e.getValue().isAir() && !Blueprint.same(world.getBlockState(e.getKey()), e.getValue()) && !(e.getValue().is(Blocks.STONE) && world.getBlockState(e.getKey()).is(Blocks.COBBLESTONE)))
                .map(e -> e.getKey().subtract(spot.at(0, HILL, 0)).toShortString() + " " + world.getBlockState(e.getKey()).getBlock()).toList();
            if (wrong.isEmpty()) {
                check(h, world.getBlockState(torch).is(Blocks.WALL_TORCH), "факел не вернул");
                succeed(spot);
            } else if (h.getTick() == 5990) {
                h.fail(Component.literal("из " + hole[0] + " осталось " + wrong + ", " + busy(borya) + ", " + bag(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»"));
            }
        });
    }

    /** He builds a table under a roof, then cooks, calls, and gives the player a portion. */
    @GameTest(maxTicks = 12000, environment = WORK)
    public void callsToSupperByHome(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 87);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        BoryaEntity borya = borya(spot, spot.at(1, HILL, 1), new ItemStack(Items.OAK_LOG, 32), new ItemStack(Items.COAL, 2), new ItemStack(Items.COOKED_BEEF, 3), new ItemStack(Items.IRON_AXE));
        ServerPlayer you = player(spot, 1, HILL, 4);
        home(spot, borya);
        int[] step = {0};
        BlockPos[] table = {null};
        h.runAfterDelay(20, () -> asks(you, "ужин", ""));
        h.runAfterDelay(30, () -> asks(you, "подтвердить", "да"));
        h.onEachTick(() -> {
            String now = "шаг " + step[0] + ", " + busy(borya) + ", " + bag(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»" + (borya.life().plan == null ? "" : ", " + about(borya, borya.life().plan));
            if (h.getTick() == 11990) {
                h.fail(Component.literal(now));
            } else if (step[0] == 0 && h.getTick() > 100 && borya.life().plan == null) {
                table[0] = BlockPos.betweenClosedStream(spot.at(-5, HILL, -5), spot.at(13, HILL + 2, 13)).filter(p -> world.getBlockState(p).is(Blocks.OAK_PRESSURE_PLATE)).map(p -> p.below().immutable()).findFirst().orElse(null);
                check(h, table[0] != null, "стола нет: " + now);
                long roof = BlockPos.betweenClosedStream(spot.at(-5, HILL, -5), spot.at(13, HILL + 4, 13)).filter(p -> world.getBlockState(p).is(Blocks.OAK_SLAB)).count();
                check(h, roof == 25, "в крыше плит " + roof + ", " + now);
                asks(you, "ужин", "cooked_beef");
                step[0] = 1;
            } else if (step[0] == 1 && borya.bubble().lastAccepted().contains("готов")) {
                you.snapTo(table[0].getX() + 0.5, table[0].getY(), table[0].getZ() + 2.5);
                step[0] = 2;
            } else if (step[0] == 2 && has(you, Items.COOKED_BEEF) == 1) {
                check(h, Box.count(borya.bag(), s -> s.is(Items.COOKED_BEEF)) == 1, "сам не поел: " + now);
                step[0] = 3;
            } else if (step[0] == 3 && question(you).contains("вкусно")) {
                asks(you, "подтвердить", "да");
                check(h, borya.life().supper.loved(you.getUUID()).equals("cooked_beef"), "не запомнил, что понравилось");
                succeed(spot);
            }
        });
    }

    /** A campfire goes under the hive before the honey is taken; out of the combs he builds one more hive. */
    @GameTest(maxTicks = 9000, environment = WORK)
    public void keepsTheBeesByHome(GameTestHelper h) {
        batch(h, "work");
        Spot spot = new Spot(h, 88);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        BlockPos hive = spot.at(4, HILL, 4);
        world.setBlockAndUpdate(hive, Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.HONEY_LEVEL, 5));
        Bee bee = EntityType.BEE.create(world, EntitySpawnReason.COMMAND);
        bee.snapTo(hive.getX() + 0.5, hive.getY() + 1.5, hive.getZ() + 0.5);
        world.addFreshEntity(bee);
        BoryaEntity borya = borya(spot, spot.at(1, HILL, 1), new ItemStack(Items.CAMPFIRE, 2), new ItemStack(Items.SHEARS), new ItemStack(Items.POPPY, 4), new ItemStack(Items.OAK_LOG, 6), new ItemStack(Items.IRON_SHOVEL));
        ServerPlayer you = player(spot, 1, HILL, 7);
        home(spot, borya);
        int[] step = {0};
        h.runAfterDelay(40, () -> asks(you, "пасека", ""));
        h.onEachTick(() -> {
            boolean smoke = CampfireBlock.isSmokeyPos(world, hive);
            String now = "шаг " + step[0] + ", костёр " + smoke + ", " + busy(borya) + ", " + bag(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»";
            if (h.getTick() == 8990) {
                h.fail(Component.literal(now));
            } else if (step[0] == 0 && world.getBlockState(hive).getValue(BeehiveBlock.HONEY_LEVEL) == 0) {
                check(h, smoke && !bee.isAngry(), "взял мёд без дыма: " + now);
                check(h, Box.count(borya.bag(), s -> s.is(Items.HONEYCOMB)) == 3, "сот нет: " + now);
                step[0] = 1;
            } else if (step[0] == 1 && borya.life().chores.isEmpty()) {
                check(h, BlockPos.betweenClosedStream(hive.offset(-3, 0, -3), hive.offset(3, 0, 3)).anyMatch(p -> world.getBlockState(p).is(Blocks.POPPY)), "цветка нет: " + now);
                asks(you, "пасека", "");
                asks(you, "подтвердить", "да");
                step[0] = 2;
            } else if (step[0] == 2 && borya.life().plan == null && h.getTick() % 20 == 0) {
                List<BlockPos> all = BlockPos.betweenClosedStream(spot.at(-5, HILL, -5), spot.at(13, HILL, 13)).filter(p -> world.getBlockState(p).is(Blocks.BEEHIVE)).map(BlockPos::immutable).toList();
                check(h, all.size() == 2 && all.stream().allMatch(p -> CampfireBlock.isSmokeyPos(world, p)), "ульев " + all.size() + ", " + now);
                succeed(spot);
            }
        });
    }

    /** An empty boat does not catch him; he gets out when asked and stays out, and he does not sit there alone. */
    @GameTest(maxTicks = 1500, environment = "mcfriend-gametest:first")
    public void getsOutOfTheBoat(GameTestHelper h) {
        batch(h, "first");
        Spot spot = new Spot(h, 89);
        spot.hill();
        day(h);
        ServerLevel world = h.getLevel();
        BlockPos.betweenClosedStream(spot.at(4, HILL - 1, 0), spot.at(9, HILL - 1, 5)).forEach(p -> world.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState()));
        Boat boat = EntityType.OAK_BOAT.create(world, EntitySpawnReason.COMMAND);
        BlockPos at = spot.at(5, HILL, 3);
        boat.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        world.addFreshEntity(boat);
        BoryaEntity borya = borya(spot, spot.at(3, HILL, 3));
        ServerPlayer you = player(spot, 3, HILL, 5);
        check(h, !borya.startRiding(boat), "пустая лодка его забрала");
        borya.called(you);
        borya.flip(Wheel.FOLLOWS, true);
        int[] step = {0};
        long[] since = {0L};
        h.runAfterDelay(20, () -> check(h, you.startRiding(boat), "игрок не сел в лодку"));
        h.onEachTick(() -> {
            boolean in = borya.getVehicle() == boat;
            String now = "шаг " + step[0] + ", в лодке " + in + ", " + busy(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»";
            if (h.getTick() == 1490) {
                h.fail(Component.literal(now));
            } else if (step[0] == 0 && in) {
                asks(you, "выйти_из_лодки", "");
                check(h, !borya.isPassenger() && world.getFluidState(borya.blockPosition()).isEmpty(), "не вылез на берег: " + now);
                since[0] = h.getTick();
                step[0] = 1;
            } else if (step[0] == 1 && in) {
                h.fail(Component.literal("сразу залез обратно: " + now));
            } else if (step[0] == 1 && h.getTick() - since[0] == 200) {
                you.stopRiding();
                BlockPos shore = spot.at(3, HILL, 4);
                you.snapTo(shore.getX() + 0.5, shore.getY(), shore.getZ() + 0.5);
                step[0] = 2;
            } else if (step[0] == 2 && h.getTick() - since[0] == 260) {
                you.startRiding(boat);
                step[0] = 3;
            } else if (step[0] == 3 && in) {
                you.stopRiding();
                BlockPos shore = spot.at(3, HILL, 4);
                you.snapTo(shore.getX() + 0.5, shore.getY(), shore.getZ() + 0.5);
                since[0] = h.getTick();
                step[0] = 4;
            } else if (step[0] == 4 && !in) {
                check(h, h.getTick() - since[0] >= 90, "вылез сразу, а игрок мог выйти на минутку");
                succeed(spot);
            }
        });
    }

    /** A ready line of his is in the talk when the player answers it, and the model knows who has begun. */
    @GameTest(maxTicks = 600, environment = "mcfriend-gametest:first")
    public void remembersThatHeSpokeFirst(GameTestHelper h) {
        batch(h, "first");
        Spot spot = new Spot(h, 90);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0));
        ServerPlayer you = player(spot, 2, HILL, 2);
        List<String> asked = new CopyOnWriteArrayList<>();
        HttpServer model = model(asked, new AtomicInteger(), new AtomicInteger());
        Settings settings = Settings.get();
        Settings before = new Gson().fromJson(new Gson().toJson(settings), Settings.class);
        settings.provider = "";
        settings.enabled = true;
        settings.chat = true;
        settings.wordsOnlyModel = "";
        settings.url = "http://127.0.0.1:" + model.getAddress().getPort() + "/v1/chat/completions";
        Rights.testHost = you.getUUID();
        h.runAfterDelay(40, () -> borya.bubble().say2("Кстати, у меня лежит очко навыка."));
        h.runAfterDelay(60, () -> says(you, "Боря, а зачем оно?"));
        h.onEachTick(() -> {
            String body = asked.stream().filter(one -> one.contains("а зачем оно?")).findFirst().orElse("");
            if (!body.isEmpty() || h.getTick() == 590) {
                Rights.testHost = null;
                settings.chat = before.chat;
                settings.enabled = before.enabled;
                settings.provider = before.provider;
                settings.wordsOnlyModel = before.wordsOnlyModel;
                settings.url = before.url;
                model.stop(0);
                check(h, body.contains("Ты сам заговорил первым") && body.contains("Боря сам сказал это первым") && body.contains("\"assistant\""), "модель не знает, кто начал разговор: "
                    + (body.isEmpty() ? "запроса нет" : body.substring(Math.max(0, body.indexOf("\"tools\"") - 400), Math.max(0, body.indexOf("\"tools\"")))));
                succeed(spot);
            }
        });
    }

    /** «Сходи сам» to «пойдём в шахту?»: he goes down without the player and without the skill for it. */
    @GameTest(maxTicks = 1500, environment = "mcfriend-gametest:first")
    public void goesIntoTheMineAloneWhenTold(GameTestHelper h) {
        batch(h, "first");
        Spot spot = new Spot(h, 91);
        spot.hill();
        day(h);
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.TORCH, 32), new ItemStack(Items.BREAD, 8));
        ServerPlayer you = player(spot, 3, HILL, 3);
        OpenSkills.closesBranch("mine");
        h.runAfterDelay(45, () -> {
            check(h, Wheel.answer(you, borya, null).stream().noneMatch(one -> one.id().startsWith("в_шахту") || one.id().equals("шахта_сам")), "без навыка и без вопроса его уже можно послать");
            borya.mine().self().lot(borya, true);
        });
        h.onEachTick(() -> {
            if (h.getTick() == 1490) {
                SkillBook.ALL.forEach(node -> OpenSkills.opens2(node.branch(), node.id()));
                h.fail(Component.literal("не спросил: " + busy(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»"));
            } else if (h.getTick() > 45 && borya.mine().waitAnswer()) {
                BoryaChat.pressed(you, "шахта_сам");
                SkillBook.ALL.forEach(node -> OpenSkills.opens2(node.branch(), node.id()));
                check(h, !borya.mine().waitAnswer() && borya.ownMine().inTrip() && !borya.switched(Wheel.FOLLOWS), "не пошёл один: " + busy(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»");
                succeed(spot);
            }
        });
    }

    /** «Сходи сам» at night: he finds the monster without the player beside him and comes home at dawn. */
    @GameTest(maxTicks = 2400, environment = "mcfriend-gametest:alone")
    public void trainsAloneAtNight(GameTestHelper h) {
        batch(h, "alone");
        Spot spot = new Spot(h, 92);
        spot.hill();
        ServerLevel world = h.getLevel();
        BoryaEntity borya = borya(spot, spot.at(0, HILL, 0), new ItemStack(Items.IRON_SWORD));
        ServerPlayer you = player(spot, 2, HILL, 2);
        home(spot, borya);
        OpenSkills.closesBranch("fight");
        Settings settings = Settings.get();
        boolean chat = settings.chat;
        settings.chat = true;
        world.getServer().setDifficulty(Difficulty.NORMAL, true);
        Mob zombie = EntityType.ZOMBIE.create(world, EntitySpawnReason.COMMAND);
        zombie.setNoAi(true);
        zombie.setPersistenceRequired();
        BlockPos on = spot.at(12, HILL, 11);
        zombie.snapTo(on.getX() + 0.5, on.getY(), on.getZ() + 0.5, 90.0F, 0.0F);
        Runnable end = () -> {
            settings.chat = chat;
            world.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            SkillBook.ALL.forEach(node -> OpenSkills.opens2(node.branch(), node.id()));
        };
        int[] step = {0};
        h.onEachTick(() -> {
            String now = "шаг " + step[0] + ", " + busy(borya) + ", у зомби " + zombie.getHealth() + ", " + Fight.words(borya) + ", сказал «" + borya.bubble().lastAccepted() + "»";
            if (h.getTick() == 2390) {
                end.run();
                h.fail(Component.literal(now));
            } else if (step[0] == 0 && h.getTick() == 45) {
                asks(you, "тренироваться_одному", "");
                if (borya.mine().self().alone(borya)) {
                    end.run();
                    h.fail(Component.literal("ушёл драться днём: " + now));
                }
                world.setDayTime(14000L);
                borya.mine().self().lotNights(borya, true);
                step[0] = 1;
            } else if (step[0] == 1 && !question(you).isEmpty()) {
                BoryaChat.pressed(you, "сам");
                if (!borya.mine().self().alone(borya) || borya.switched(Wheel.FOLLOWS)) {
                    end.run();
                    h.fail(Component.literal("не ушёл один: " + now));
                }
                BlockPos far = spot.at(-28, HILL, -28);
                world.setBlockAndUpdate(far.below(), Blocks.STONE.defaultBlockState());
                you.snapTo(far.getX() + 0.5, far.getY(), far.getZ() + 0.5);
                world.addFreshEntity(zombie);
                step[0] = 2;
            } else if (step[0] == 2 && !zombie.isAlive()) {
                world.setDayTime(23600L);
                step[0] = 3;
            } else if (step[0] == 3 && !borya.mine().self().alone(borya) && borya.bubble().lastAccepted().contains("Побил монстров: 1")) {
                end.run();
                succeed(spot);
            }
        });
    }
}
