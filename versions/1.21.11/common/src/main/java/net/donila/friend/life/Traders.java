package net.donila.friend.life;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.donila.friend.chat.BoryaChat;
import net.donila.friend.chat.ChatText;
import net.donila.friend.craft.Recipes;
import net.donila.friend.entity.BoryaEntity;
import net.donila.friend.errand.Things;
import net.donila.friend.task.Trades;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;

/** Who sells and buys what: he remembers the villagers he has been near to. */
public final class Traders implements Part {
    static final int MOST = 60;
    private static final int OFTEN = 40;
    private static final double SEES = 10.0;
    private static final long AGAIN = 2400L;
    private static final double GONE = 12.0;
    private static final int TOLD = 12;
    private static final int OFFER_EVERY = 2;
    private static final int WORTH = 2;
    /** Good enough to tell the player at once. */
    private static final Set<String> RARE = Set.of("enchanted_book:mending", "enchanted_book:silk_touch", "enchanted_book:fortune", "enchanted_book:looting", "enchanted_book:infinity", "ender_pearl");
    private final Map<UUID, Trader> all = new LinkedHashMap<>();
    private final Map<UUID, Long> seen = new HashMap<>();

    /** @param id the thing itself, with the enchantment for a book: {@code enchanted_book:mending} */
    public record Deal(boolean sells, String id, String pays, String gets) {
        private String words() {
            return this.gets + " за " + this.pays;
        }
    }

    public record Trader(UUID id, String job, int level, String world, BlockPos at, long day, List<Deal> deals) {
        private String words(BlockPos from) {
            List<String> sells = this.deals.stream().filter(Deal::sells).map(Deal::words).toList();
            List<String> takes = this.deals.stream().filter(one -> !one.sells()).map(Deal::words).toList();
            return this.job + ", " + way(from) + (sells.isEmpty() ? "" : ": продаёт " + String.join(", ", sells)) + (takes.isEmpty() ? "" : "; скупает: " + String.join(", ", takes));
        }

        public String way(BlockPos from) {
            return ChatText.way(this.at.getX() - from.getX(), this.at.getY() - from.getY(), this.at.getZ() - from.getZ());
        }
    }

    public static String id(ItemStack stack) {
        if (stack.is(Items.ENCHANTED_BOOK)) {
            for (Holder<Enchantment> one : EnchantmentHelper.getEnchantmentsForCrafting(stack).keySet()) {
                return Recipes.id(stack) + ":" + one.getRegisteredName().replaceFirst("^minecraft:", "");
            }
        }
        return Recipes.id(stack);
    }

    public static String name(ItemStack stack) {
        List<String> spells = new ArrayList<>();
        for (Object2IntMap.Entry<Holder<Enchantment>> one : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            spells.add(Enchantment.getFullname(one.getKey(), one.getIntValue()).getString());
        }
        return stack.getHoverName().getString() + (spells.isEmpty() ? "" : " (" + String.join(", ", spells) + ")") + (stack.getCount() > 1 ? " ×" + stack.getCount() : "");
    }

    /** «bread», «хлеб», «enchanted_book:mending», «починка». */
    public static boolean is(String want, ItemStack stack) {
        return is(want, id(stack), name(stack.copyWithCount(1)));
    }

    static boolean is(String want, String id, String name) {
        String clean = want.toLowerCase(Locale.ROOT).replace("minecraft:", "").strip();
        String book = Recipes.id(Items.ENCHANTED_BOOK);
        if (clean.isEmpty()) {
            return false;
        }
        if (clean.startsWith(book)) {
            String spell = clean.substring(book.length()).replaceFirst("^[:_ ]+", "").replace(' ', '_');
            return id.startsWith(book) && (spell.isEmpty() || id.equals(book + ":" + spell));
        }
        Identifier known = Identifier.tryParse(clean);
        return id.equals(clean) || id.equals(book + ":" + clean) || (known == null || !BuiltInRegistries.ITEM.containsKey(known)) && Things.named(clean.replace('_', ' '), name);
    }

    /** Looks what he has to offer. @return what is rare and was not there before */
    public List<String> look(ServerLevel world, Villager one) {
        if (one.getOffers().isEmpty()) {
            this.all.remove(one.getUUID());
            return List.of();
        }
        List<Deal> deals = new ArrayList<>();
        for (MerchantOffer offer : one.getOffers()) {
            boolean sells = !offer.getResult().is(Items.EMERALD);
            String pays = name(offer.getBaseCostA()) + (offer.getCostB().isEmpty() ? "" : " и " + name(offer.getCostB()));
            deals.add(new Deal(sells, id(sells ? offer.getResult() : offer.getBaseCostA()), pays, name(offer.getResult())));
        }
        Trader was = this.all.remove(one.getUUID());
        if (this.all.size() >= MOST) {
            this.all.remove(this.all.values().stream().min(Comparator.comparingLong(Trader::day)).orElseThrow().id());
        }
        this.all.put(one.getUUID(), new Trader(one.getUUID(), one.getVillagerData().profession().value().name().getString(), one.getVillagerData().level(),
            world.dimension().identifier().toString(), one.blockPosition(), Life.day(world), List.copyOf(deals)));
        return deals.stream().filter(deal -> deal.sells() && RARE.contains(deal.id()) && (was == null || was.deals().stream().noneMatch(old -> old.id().equals(deal.id())))).map(Deal::words).toList();
    }

    @Override
    public void tick(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        if (who.tickCount % OFTEN != 0 || who.isSleeping() || who.perished() || who.inFaint()) {
            return;
        }
        long now = world.getGameTime();
        String here = world.dimension().identifier().toString();
        this.all.values().removeIf(one -> one.world().equals(here) && one.at().closerThan(who.blockPosition(), GONE) && world.getEntity(one.id()) == null);
        this.seen.values().removeIf(at -> now - at >= AGAIN || now < at);
        Villager fresh = world.getEntitiesOfClass(Villager.class, who.getBoundingBox().inflate(SEES), one -> one.isAlive() && !one.isBaby() && !one.isSleeping() && !this.seen.containsKey(one.getUUID()) && who.hasLineOfSight(one))
            .stream().min(Comparator.comparingDouble(who::distanceToSqr)).orElse(null);
        if (fresh != null) {
            this.seen.put(fresh.getUUID(), now);
            List<String> rare = this.look(world, fresh);
            if (!rare.isEmpty() && you != null) {
                String job = fresh.getVillagerData().profession().value().name().getString();
                BoryaChat.tells(you, who, "Боря высмотрел у жителя (" + job + ") редкое: " + String.join(", ", rare) + ". Расскажи игроку одной-двумя фразами, цену не меняй.",
                    "Смотри, " + job + " продаёт: " + String.join(", ", rare) + "!", () -> true);
            }
        } else if (you != null && who.life().trade == null && Life.calm(who) && who.life().may(Life.day(world), "торговля", OFFER_EVERY)) {
            this.offers(who, world, you);
        }
    }

    /** The spare harvest is with him and there is somebody who takes it: he asks whether to sell. */
    private void offers(BoryaEntity who, ServerLevel world, ServerPlayer you) {
        TradeOrder order = new TradeOrder(you.getUUID(), true, "", 0, false, Life.day(world));
        order.fetched = true;
        int emeralds = Trades.earns(who, order, you);
        if (emeralds >= WORTH) {
            who.life().proposes(who, you, "торговля", OFFER_EVERY, "Тут жители берут мой урожай. Выйдет изумрудов: " + emeralds + ". Продать?", () -> {
                who.life().trade = order;
                return "Сейчас поторгуюсь!";
            });
        }
    }

    /** The nearest one who sells it. */
    public Trader seller(String want, String world, BlockPos from) {
        return this.all.values().stream().filter(one -> one.world().equals(world) && one.deals().stream().anyMatch(deal -> deal.sells() && is(want, deal.id(), deal.gets())))
            .min(Comparator.comparingDouble(one -> one.at().distSqr(from))).orElse(null);
    }

    /** The nearest one who takes such things, for the harvest any farmer. */
    public Trader buyer(String want, String world, BlockPos from) {
        return this.all.values().stream().filter(one -> one.world().equals(world) && one.deals().stream().anyMatch(deal -> !deal.sells() && (want.isEmpty() ? Trades.harvest(Recipes.stack(deal.id())) : is(want, deal.id(), deal.pays()))))
            .min(Comparator.comparingDouble(one -> one.at().distSqr(from))).orElse(null);
    }

    /** All he knows, or only about one thing. */
    public String about(String want, String world, BlockPos from) {
        List<Trader> known = this.all.values().stream().filter(one -> one.world().equals(world))
            .filter(one -> want.isBlank() || Things.named(want, one.job()) || one.deals().stream().anyMatch(deal -> is(want, deal.id(), deal.sells() ? deal.gets() : deal.pays())))
            .sorted(Comparator.comparingDouble(one -> one.at().distSqr(from))).limit(TOLD).toList();
        if (known.isEmpty()) {
            return this.all.isEmpty() ? "Торговцев Боря пока не знает: надо пройти с ним по деревне, он присмотрится к жителям." : "Никого с таким товаром Боря не видел.";
        }
        return "Торговцы, которых Боря видел (сторона от игрока, цены обычные, без скидок):\n" + String.join("\n", known.stream().map(one -> "- " + one.words(from)).toList());
    }

    public List<Trader> all() {
        return List.copyOf(this.all.values());
    }

    String words() {
        return this.all.isEmpty() ? "" : "Боря знает торговцев: " + this.all.size() + " (" + String.join(", ", this.all.values().stream().map(Trader::job).distinct().toList()) + "). Что почём — узнать, торговцы";
    }

    @Override
    public void save(CompoundTag t, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        for (Trader one : this.all.values()) {
            CompoundTag p = new CompoundTag();
            p.putString("id", one.id().toString());
            p.putString("job", one.job());
            p.putInt("level", one.level());
            p.putString("world", one.world());
            p.putLong("at", one.at().asLong());
            p.putLong("day", one.day());
            ListTag deals = new ListTag();
            for (Deal deal : one.deals()) {
                CompoundTag d = new CompoundTag();
                d.putBoolean("sells", deal.sells());
                d.putString("id", deal.id());
                d.putString("pays", deal.pays());
                d.putString("gets", deal.gets());
                deals.add(d);
            }
            p.put("deals", deals);
            list.add(p);
        }
        t.put("traders", list);
    }

    @Override
    public void load(CompoundTag t, HolderLookup.Provider lookup) {
        this.all.clear();
        t.getListOrEmpty("traders").compoundStream().limit(MOST).forEach(p -> {
            UUID id;
            try {
                id = UUID.fromString(p.getStringOr("id", ""));
            } catch (IllegalArgumentException broken) {
                return;
            }
            List<Deal> deals = p.getListOrEmpty("deals").compoundStream().map(d -> new Deal(d.getBooleanOr("sells", true), d.getStringOr("id", ""), d.getStringOr("pays", ""), d.getStringOr("gets", ""))).toList();
            this.all.put(id, new Trader(id, p.getStringOr("job", ""), p.getIntOr("level", 1), p.getStringOr("world", ""), BlockPos.of(p.getLongOr("at", 0L)), p.getLongOr("day", 0L), deals));
        });
    }
}
