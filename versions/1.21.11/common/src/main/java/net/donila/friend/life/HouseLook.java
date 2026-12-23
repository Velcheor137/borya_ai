package net.donila.friend.life;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.donila.friend.box.Box;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.Reply;
import net.donila.friend.craft.Stock;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.home.HomeMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/** Once a day he looks over the house and offers to put one thing right: a dark corner, a ripe bed, a furnace without coal. */
final class HouseLook implements Part {
    private static final int A_TICK = 200;
    private static final int WIDE = 20;
    private static final int HIGH = 12;
    private static final int EVERY = 3;
    private static final int RIPE = 3;
    private static final int LONG = 2400;
    private static final List<String> ORDER = List.of("печь", "калитка", "забор", "грядка", "темно", "дверь", "сундук");
    private final Map<String, List<BlockPos>> seen = new LinkedHashMap<>();
    private long day = -1L;
    private BlockPos from;
    private BlockPos to;
    private long next = -1L;
    private boolean spawner;

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (this.next >= 0L) {
            this.scan(world);
            if (this.next < 0L) {
                this.tells(who, world, you);
            }
            return;
        }
        long time = world.getDayTime() % 24000L;
        HomeMemory.Home home = who.home().home();
        if (who.tickCount % 40 != 0 || Life.day(world) == this.day || time < 500L || time > 11000L || home == null || you == null || !Life.calm(who) || who.resting()
            || Math.hypot(home.x() - who.getX(), home.z() - who.getZ()) > WIDE) {
            return;
        }
        this.day = Life.day(world);
        this.seen.clear();
        this.spawner = false;
        int wide = Math.min(WIDE, (int)Math.ceil(Math.max(reach(home.cornerX(), home.x()), reach(home.cornerZ(), home.z()))) + 6);
        int low = home.lower() - 1;
        this.from = BlockPos.containing(home.x() - wide, low, home.z() - wide);
        this.to = BlockPos.containing(home.x() + wide, Math.min(low + HIGH, home.top() + 2), home.z() + wide);
        this.next = 0L;
    }

    private static double reach(float[] corners, double middle) {
        double most = 6.0;
        for (float one : corners == null ? new float[0] : corners) {
            most = Math.max(most, Math.abs(one - middle));
        }
        return most;
    }

    private void scan(ServerLevel world) {
        int wx = this.to.getX() - this.from.getX() + 1;
        int wz = this.to.getZ() - this.from.getZ() + 1;
        long all = (long)wx * wz * (this.to.getY() - this.from.getY() + 1);
        for (int i = 0; i < A_TICK && this.next < all; i++, this.next++) {
            BlockPos p = this.from.offset((int)(this.next % wx), (int)(this.next / wx / wz), (int)(this.next / wx % wz));
            if (world.isLoaded(p)) {
                String what = this.look(world, p, world.getBlockState(p));
                if (!what.isEmpty()) {
                    this.seen.computeIfAbsent(what, key -> new ArrayList<>()).add(p);
                }
            }
        }
        if (this.next >= all) {
            this.next = -1L;
        }
    }

    private String look(ServerLevel world, BlockPos p, BlockState state) {
        if (state.is(Blocks.SPAWNER)) {
            this.spawner = true;
        } else if (state.isAir() && !Fence.hole(world, p).isEmpty() && animals(world, p)) {
            return "забор";
        } else if (state.isAir()) {
            // Dark even by day and a monster has where to stand.
            return world.getBrightness(LightLayer.BLOCK, p) == 0 && world.getBrightness(LightLayer.SKY, p) == 0
                && world.getBlockState(p.below()).isFaceSturdy(world, p.below(), Direction.UP) && world.getBlockState(p.above()).isAir() ? "темно" : "";
        } else if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
            return "грядка";
        } else if (state.getBlock() instanceof DoorBlock door && door.type().canOpenByHand() && state.getValue(DoorBlock.OPEN) && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
            return "дверь";
        } else if (state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN) && animals(world, p)) {
            return "калитка";
        } else if (world.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity oven) {
            return !oven.getItem(0).isEmpty() && oven.getItem(1).isEmpty() && !state.getOptionalValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT).orElse(false) ? "печь" : "";
        } else if (state.getBlock() instanceof ChestBlock && Box.at(world, p) != null) {
            return full(Box.at(world, p)) ? "сундук" : "";
        }
        return "";
    }

    private static boolean animals(ServerLevel world, BlockPos p) {
        return !world.getEntitiesOfClass(Animal.class, new AABB(p).inflate(8.0), animal -> !animal.isVehicle()).isEmpty();
    }

    /** Full, and there is something to put together in it. */
    static boolean full(Container box) {
        int empty = 0;
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            empty += box.getItem(slot).isEmpty() ? 1 : 0;
        }
        return empty <= box.getContainerSize() / 27;
    }

    private void tells(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (this.spawner) {
            // Somebody has made a farm of monsters here: it has to be dark.
            this.seen.remove("темно");
        }
        if (this.seen.getOrDefault("грядка", List.of()).size() < RIPE) {
            this.seen.remove("грядка");
        }
        if (you == null) {
            return;
        }
        for (String what : ORDER) {
            List<BlockPos> where = this.seen.get(what);
            if (where != null && this.offers(who, world, you, what, where.get(0))) {
                return;
            }
        }
    }

    private boolean offers(BoryaEntity who, ServerLevel world, ServerPlayer you, String what, BlockPos p) {
        Life life = who.life();
        String topic = "дом:" + what;
        return switch (what) {
            case "печь" -> life.proposes(who, you, topic, EVERY, "В печке лежит, что плавить, а топить нечем. Подложить угля?", () -> {
                String fuel = Stock.bag(who).containsKey("coal") ? "coal" : Stock.bag(who).containsKey("charcoal") ? "charcoal" : "";
                if (fuel.isEmpty()) {
                    return "Ой. А угля-то у меня и нет.";
                }
                return this.chore(who, world, "топит печку", p, () -> world.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity oven && oven.getItem(1).isEmpty(), () -> {
                    if (Stock.spend(who, Map.of(fuel, 1)) && world.getBlockEntity(p) instanceof AbstractFurnaceBlockEntity oven) {
                        oven.setItem(1, new ItemStack(net.donila.friend.craft.Recipes.item(fuel)));
                    }
                });
            });
            case "калитка" -> life.proposes(who, you, topic, EVERY, "Калитка открыта, звери разбегутся. Закрыть?",
                () -> this.chore(who, world, "закрывает калитку", p, () -> world.getBlockState(p).getOptionalValue(FenceGateBlock.OPEN).orElse(false), () -> {
                    world.setBlock(p, world.getBlockState(p).setValue(FenceGateBlock.OPEN, false), 10);
                    world.playSound(null, p, net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
                }));
            case "забор" -> life.proposes(who, you, topic, EVERY, "В заборе дыра, звери разбегутся. Заделать?", () -> {
                List<BlockPos> hole = Fence.hole(world, p);
                String fence = Fence.material(who, hole.size());
                if (fence.isEmpty()) {
                    return "Забора при себе нет, надо " + hole.size() + ". Дай мне или скажи: сделай забор.";
                }
                return this.chore(who, world, "чинит забор", p, () -> !Fence.hole(world, p).isEmpty(), () -> Fence.mends(who, world, Fence.hole(world, p), fence));
            });
            case "грядка" -> life.proposes(who, you, topic, EVERY, "Грядка поспела. Собрать?", () -> {
                BoryaChat.order(you, new Reply.Call("работать_на_грядках", 0, "", "", ""), null);
                return "";
            });
            case "темно" -> life.proposes(who, you, topic, EVERY, "Дома угол тёмный, там монстры заведутся. Поставить факел?", () -> {
                if (!Stock.bag(who).containsKey("torch")) {
                    return "Факелов нет. Дай один или скажи: сделай факелы.";
                }
                return this.chore(who, world, "ставит факел", p, () -> world.getBlockState(p).isAir(), () -> {
                    if (Blocks.TORCH.defaultBlockState().canSurvive(world, p) && Stock.spend(who, Map.of("torch", 1))) {
                        Life.puts(who, world, p, Blocks.TORCH.defaultBlockState());
                    }
                });
            });
            case "дверь" -> life.proposes(who, you, topic, EVERY, "Дверь нараспашку. Закрыть?",
                () -> this.chore(who, world, "закрывает дверь", p, () -> world.getBlockState(p).getOptionalValue(DoorBlock.OPEN).orElse(false), () -> {
                    if (world.getBlockState(p).getBlock() instanceof DoorBlock door) {
                        door.setOpen(who, world, world.getBlockState(p), p, false);
                    }
                }));
            default -> life.proposes(who, you, topic, EVERY, "У тебя сундук забит. Разобрать?", () -> this.chore(who, world, "разбирает сундук", p, () -> Box.at(world, p) != null, () -> {
                int free = sort(Box.at(world, p));
                BoryaChat.report(you, who, free > 0 ? "Разобрал. Мест стало больше на " + free + "." : "Разложил по порядку, а места всё равно нет.", "Боря разобрал сундук, освободил ячеек: " + free);
            }));
        };
    }

    private String chore(BoryaEntity who, ServerLevel world, String name, BlockPos p, java.util.function.BooleanSupplier still, Runnable act) {
        who.life().chores.add(new Chore(name, p, 3.0, world.getGameTime() + LONG, still, () -> {
            act.run();
            who.swing(InteractionHand.MAIN_HAND);
        }));
        return "Сейчас.";
    }

    /** Puts the same things together and in order; nothing leaves the chest. @return how many slots have become free */
    static int sort(Container box) {
        List<ItemStack> all = new ArrayList<>();
        int was = 0;
        for (int slot = 0; slot < box.getContainerSize(); slot++) {
            ItemStack stack = box.removeItemNoUpdate(slot);
            if (stack.isEmpty()) {
                continue;
            }
            was++;
            for (ItemStack one : all) {
                if (ItemStack.isSameItemSameComponents(one, stack)) {
                    int part = Math.min(stack.getCount(), one.getMaxStackSize() - one.getCount());
                    one.grow(part);
                    stack.shrink(part);
                }
            }
            if (!stack.isEmpty()) {
                all.add(stack);
            }
        }
        all.sort(java.util.Comparator.comparing((ItemStack one) -> net.donila.friend.craft.Recipes.id(one.getItem())).thenComparing(ItemStack::getCount, java.util.Comparator.reverseOrder()));
        for (int slot = 0; slot < all.size(); slot++) {
            box.setItem(slot, all.get(slot));
        }
        box.setChanged();
        return was - all.size();
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        t.putLong("houseDay", this.day);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.day = t.getLongOr("houseDay", -1L);
    }
}
