package net.donila.friend.platform;

import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.util.ProblemReporter;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import java.util.function.Supplier;
import java.util.function.Function;
import java.util.function.BiFunction;
import net.donila.friend.McFriend;
import com.mojang.serialization.MapCodec;
import java.util.UUID;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Чего в 1.21.11 больше нет в самой игре, а общий код этим пользуется. */
public final class Mc {
    private static final MapCodec<CompoundTag> ROOT = MapCodec.assumeMapUnsafe(CompoundTag.CODEC);

    /** Тег как синхронизируемое поле сущности. */
    public static final EntityDataSerializer<CompoundTag> COMPOUND_TAG = Platform.get().registry().dataSerializer(
        McFriend.id("compound_tag"),
        new EntityDataSerializer<>() {
            @Override
            public StreamCodec<? super RegistryFriendlyByteBuf, CompoundTag> codec() {
                return ByteBufCodecs.TRUSTED_COMPOUND_TAG;
            }

            @Override
            public CompoundTag copy(CompoundTag tag) {
                return tag.copy();
            }
        }
    );

    private Mc() {
    }

    public static <T extends SavedData> SavedDataType<T> saved(
        String id, Supplier<T> fresh, Function<CompoundTag, T> load, BiFunction<T, CompoundTag, CompoundTag> save
    ) {
        return new SavedDataType<>(id, fresh, CompoundTag.CODEC.xmap(load, data -> save.apply(data, new CompoundTag())), null);
    }

    public static ResourceKey<EntityType<?>> entityKey(String name) {
        return ResourceKey.create(Registries.ENTITY_TYPE, McFriend.id(name));
    }

    public static Item.Properties tool(String name) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, McFriend.id(name))).stacksTo(1);
    }

    /** Угол солнца в радианах, в полдень ноль. */
    public static double sunAngle(Level level) {
        return Math.toRadians(level.environmentAttributes().getDimensionValue(EnvironmentAttributes.SUN_ANGLE));
    }

    public static MoonPhase moon(Level level) {
        return level.environmentAttributes().getDimensionValue(EnvironmentAttributes.MOON_PHASE);
    }

    /** Мир, где лава течёт быстро: раньше это был признак ultrawarm. */
    public static boolean fastLava(Level level) {
        return level.environmentAttributes().getDimensionValue(EnvironmentAttributes.FAST_LAVA);
    }

    public static ResourceKey<Level> respawnDimension(ServerPlayer player) {
        ServerPlayer.RespawnConfig where = player.getRespawnConfig();
        return where == null ? Level.OVERWORLD : where.respawnData().dimension();
    }

    public static BlockPos respawnPosition(ServerPlayer player) {
        ServerPlayer.RespawnConfig where = player.getRespawnConfig();
        return where == null ? null : where.respawnData().pos();
    }

    /** Еда, после которой бывает вредный эффект. */
    public static boolean harmful(ItemStack food) {
        Consumable eaten = food.get(DataComponents.CONSUMABLE);
        return eaten != null && eaten.onConsumeEffects().stream().anyMatch(
            what -> what instanceof ApplyStatusEffectsConsumeEffect gives
                && gives.effects().stream().anyMatch(effect -> !effect.getEffect().value().isBeneficial())
        );
    }

    public static CompoundTag saveEntity(Entity entity) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
    }

    /** Все данные сущности одним тегом: формат сохранения остаётся прежним. */
    public static CompoundTag read(ValueInput input) {
        return input.read(ROOT).orElseGet(CompoundTag::new);
    }

    public static void write(ValueOutput output, CompoundTag nbt) {
        output.store(ROOT, nbt);
    }

    public static void loadEntity(Entity entity, CompoundTag nbt) {
        entity.load(TagValueInput.create(ProblemReporter.DISCARDING, entity.registryAccess(), nbt));
    }

    public static boolean hasUUID(CompoundTag nbt, String key) {
        return nbt.read(key, UUIDUtil.CODEC).isPresent();
    }

    public static UUID getUUID(CompoundTag nbt, String key) {
        return nbt.read(key, UUIDUtil.CODEC).orElseThrow();
    }

    public static void putUUID(CompoundTag nbt, String key, UUID id) {
        nbt.store(key, UUIDUtil.CODEC, id);
    }

    /** Пустую стопку не записывать: сначала проверить isEmpty, как и раньше. */
    public static Tag save(ItemStack stack, Provider lookup) {
        return ItemStack.CODEC.encodeStart(lookup.createSerializationContext(NbtOps.INSTANCE), stack).getOrThrow();
    }

    public static java.util.Optional<ItemStack> parse(Provider lookup, Tag tag) {
        return ItemStack.CODEC.parse(lookup.createSerializationContext(NbtOps.INSTANCE), tag).result();
    }

    /** Звук слышит только сам игрок. */
    public static void notifySound(Player player, SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (player instanceof ServerPlayer to) {
            to.connection.send(new ClientboundSoundPacket(
                BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, to.getX(), to.getY(), to.getZ(), volume, pitch, to.getRandom().nextLong()
            ));
        }
    }
}
