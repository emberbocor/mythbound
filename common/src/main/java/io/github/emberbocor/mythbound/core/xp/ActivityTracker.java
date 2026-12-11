package io.github.emberbocor.mythbound.core.xp;

import io.github.emberbocor.mythbound.core.ability.runtime.AbilityRuntime;
import io.github.emberbocor.mythbound.core.api.Activity;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Detects activities the same way on every loader, from vanilla statistics, open menus and nearby entities: trades
 * (with the villager price discount), smelting, anvils and smithing tables, enchanting, taming, loot chests, planted
 * saplings, brewing stand ingredients and eaten food (for food abilities).
 */
public final class ActivityTracker {
    private static final int SCAN_INTERVAL = 10;
    private static final double SCAN_RANGE = 8;

    private ActivityTracker() {
    }

    public static void tick(ServerPlayer player, State state) {
        AbstractContainerMenu menu = player.containerMenu;
        merchant(player, state, menu);
        smelted(player, state, menu);
        smithing(player, state, menu);
        anvil(player, state, menu);
        brewing(player, state, menu);
        enchant(player, state);
        food(player, state);
        loot(player, state, menu);
        plants(player, state);
        if (player.tickCount % SCAN_INTERVAL == 0) {
            scan(player, state);
        }
    }

    /** A right click on a block: remembers loot containers and spots where a sapling may be planted. */
    public static void interactBlock(ServerPlayer player, State state, InteractionHand hand, BlockHitResult hit) {
        BlockEntity blockEntity = player.level().getBlockEntity(hit.getBlockPos());
        if (blockEntity instanceof RandomizableContainer container && container.getLootTable() != null) {
            state.lootBlocks.add(new Pending<>(blockEntity, player.tickCount));
        }
        if (player.getItemInHand(hand).is(ItemTags.SAPLINGS)) {
            for (BlockPos pos : List.of(hit.getBlockPos(), hit.getBlockPos().relative(hit.getDirection()))) {
                state.plants.add(new Pending<>(new PlantSpot(pos.immutable(), player.level().getBlockState(pos)), player.tickCount));
            }
        }
    }

    private static void award(ServerPlayer player, Activity activity) {
        CharacterService.onActivity(player, activity);
    }

    private static int stat(ServerPlayer player, Stat<?> stat) {
        return player.getStats().getValue(stat);
    }

    // Trading

    private static void merchant(ServerPlayer player, State state, AbstractContainerMenu menu) {
        int trades = stat(player, Stats.CUSTOM.get(Stats.TRADED_WITH_VILLAGER));
        if (state.merchantMenu != null && trades > state.tradeStat) {
            award(player, new Activity(Activity.Kind.TRADE, state.merchant, ItemStack.EMPTY, null, trades - state.tradeStat));
        }
        state.tradeStat = trades;
        if (menu instanceof MerchantMenu merchantMenu) {
            if (state.merchantMenu != merchantMenu) {
                endMerchant(state);
                state.merchantMenu = merchantMenu;
                state.merchant = player.level().getEntitiesOfClass(AbstractVillager.class, player.getBoundingBox().inflate(SCAN_RANGE),
                        villager -> villager.getTradingPlayer() == player).stream().findFirst().orElse(null);
                discount(player, state, merchantMenu);
            }
        } else if (state.merchantMenu != null) {
            endMerchant(state);
        }
    }

    private static void discount(ServerPlayer player, State state, MerchantMenu menu) {
        double discount = AbilityRuntime.tradeDiscount(player);
        AbstractVillager merchant = state.merchant;
        if (discount <= 0 || merchant == null) {
            return;
        }
        for (MerchantOffer offer : menu.getOffers()) {
            int cut = Math.max(1, (int) Math.floor(discount * offer.getBaseCostA().getCount()));
            offer.addToSpecialPriceDiff(-cut);
            state.discounts.add(new Discount(offer, cut));
        }
        player.sendMerchantOffers(menu.containerId, menu.getOffers(), merchant instanceof Villager villager ? villager.getVillagerData().level() : 1,
                merchant.getVillagerXp(), merchant.showProgressBar(), merchant.canRestock());
    }

    /** Villagers reset their prices when trading stops; other merchants get the discount taken back. */
    private static void endMerchant(State state) {
        if (state.merchant != null && !(state.merchant instanceof Villager)) {
            state.discounts.forEach(discount -> discount.offer().addToSpecialPriceDiff(discount.cut()));
        }
        state.discounts.clear();
        state.merchantMenu = null;
        state.merchant = null;
    }

    // Furnaces (result taken = crafted statistic of the result item)

    private static void smelted(ServerPlayer player, State state, AbstractContainerMenu menu) {
        if (!(menu instanceof AbstractFurnaceMenu) || menu != state.craftMenu) {
            state.craftMenu = menu instanceof AbstractFurnaceMenu ? menu : null;
            state.watched = null;
            if (state.craftMenu == null) {
                return;
            }
        }
        if (state.watched != null) {
            int now = stat(player, Stats.ITEM_CRAFTED.get(state.watched));
            if (now > state.watchedStat) {
                award(player, new Activity(Activity.Kind.SMELT, null, new ItemStack(state.watched), null, now - state.watchedStat));
            }
            state.watchedStat = now;
        }
        ItemStack result = menu.getSlot(2).getItem();
        if (!result.isEmpty() && result.getItem() != state.watched) {
            state.watched = result.getItem();
            state.watchedStat = stat(player, Stats.ITEM_CRAFTED.get(state.watched));
        }
    }

    // Smithing tables: the crafted statistic misses shift-clicked results, so a use is the template and the base used
    // up in the same tick while the result left the table for the player

    private static void smithing(ServerPlayer player, State state, AbstractContainerMenu menu) {
        if (!(menu instanceof SmithingMenu)) {
            state.smithingMenu = null;
            return;
        }
        int template = menu.getSlot(0).getItem().getCount();
        int base = menu.getSlot(1).getItem().getCount();
        ItemStack result = menu.getSlot(3).getItem();
        if (state.smithingMenu == menu && state.smithingResult != null && template < state.smithingTemplate && base < state.smithingBase
                && result.isEmpty() && held(player, menu, state.smithingResult) > state.smithingHeld) {
            award(player, new Activity(Activity.Kind.USE_STATION, null, ItemStack.EMPTY, Blocks.SMITHING_TABLE.defaultBlockState(), 1));
        }
        state.smithingMenu = menu;
        state.smithingTemplate = template;
        state.smithingBase = base;
        state.smithingResult = result.isEmpty() ? null : result.getItem();
        state.smithingHeld = state.smithingResult == null ? 0 : held(player, menu, state.smithingResult);
    }

    private static int held(ServerPlayer player, AbstractContainerMenu menu, Item item) {
        return player.getInventory().countItem(item) + (menu.getCarried().is(item) ? menu.getCarried().getCount() : 0);
    }

    /** Anvils cost levels: a drop in level while an anvil is open is a use. */
    private static void anvil(ServerPlayer player, State state, AbstractContainerMenu menu) {
        if (!(menu instanceof AnvilMenu)) {
            state.anvilMenu = null;
            return;
        }
        if (state.anvilMenu == menu && player.experienceLevel < state.anvilLevel) {
            award(player, new Activity(Activity.Kind.USE_STATION, null, ItemStack.EMPTY, Blocks.ANVIL.defaultBlockState(), 1));
        }
        state.anvilMenu = menu;
        state.anvilLevel = player.experienceLevel;
    }

    /** Enchanting raises a statistic; levels it cost above 1 may be given back by an enchant cost passive. */
    private static void enchant(ServerPlayer player, State state) {
        int enchanted = stat(player, Stats.CUSTOM.get(Stats.ENCHANT_ITEM));
        if (state.enchantStat >= 0 && enchanted > state.enchantStat) {
            int refund = Math.min(AbilityRuntime.enchantCostReduction(player), state.enchantLevel - player.experienceLevel - 1);
            if (refund > 0 && !player.hasInfiniteMaterials()) {
                player.giveExperienceLevels(refund);
            }
            award(player, new Activity(Activity.Kind.ENCHANT, null, ItemStack.EMPTY, null, enchanted - state.enchantStat));
        }
        state.enchantStat = enchanted;
        state.enchantLevel = player.experienceLevel;
    }

    /** Putting an ingredient into a brewing stand makes the player the one credited for its next brew. */
    private static void brewing(ServerPlayer player, State state, AbstractContainerMenu menu) {
        if (!(menu instanceof BrewingStandMenu)) {
            state.brewMenu = null;
            return;
        }
        ItemStack ingredient = menu.getSlot(3).getItem();
        Container container = menu.getSlot(3).container;
        if (state.brewMenu == menu && !ingredient.isEmpty() && container instanceof BlockEntity stand
                && (!ItemStack.isSameItemSameComponents(ingredient, state.brewIngredient) || ingredient.getCount() > state.brewIngredient.getCount())) {
            BrewCredit.set(stand, player);
        }
        state.brewMenu = menu;
        state.brewIngredient = ingredient.copy();
    }

    // Food (for food abilities): eaten when the item-used statistic went up after using a food

    private static void food(ServerPlayer player, State state) {
        ItemStack using = player.isUsingItem() ? player.getUseItem() : ItemStack.EMPTY;
        if (state.food != null && (using.isEmpty() || using.getItem() != state.food.getItem())) {
            if (stat(player, Stats.ITEM_USED.get(state.food.getItem())) > state.foodStat) {
                FoodProperties food = state.food.get(DataComponents.FOOD);
                if (food != null) {
                    int nutrition = (int) Math.round(food.nutrition() * (AbilityRuntime.nutritionMultiplier(player, state.food) - 1));
                    float saturation = (float) (food.saturation() * (AbilityRuntime.saturationMultiplier(player, state.food) - 1));
                    FoodData data = player.getFoodData();
                    if (nutrition > 0 || saturation > 0) {
                        data.eat(new FoodProperties(Math.max(0, nutrition), Math.max(0, saturation), false));
                    }
                    if (nutrition < 0 || saturation < 0) {
                        data.setFoodLevel(Math.max(0, data.getFoodLevel() + Math.min(0, nutrition)));
                        data.setSaturation(Math.max(0, Math.min(data.getSaturationLevel() + Math.min(0, saturation), data.getFoodLevel())));
                    }
                }
                for (MobEffectInstance effect : List.copyOf(player.getActiveEffects())) {
                    if (!state.foodEffects.contains(effect.getEffect()) && AbilityRuntime.blocksFoodEffect(player, state.food, effect.getEffect())) {
                        player.removeEffect(effect.getEffect());
                    }
                }
            }
            state.food = null;
        }
        if (state.food == null && !using.isEmpty() && using.has(DataComponents.FOOD)) {
            state.food = using.copy();
            state.foodStat = stat(player, Stats.ITEM_USED.get(using.getItem()));
            state.foodEffects.clear();
            player.getActiveEffects().forEach(effect -> state.foodEffects.add(effect.getEffect()));
        }
    }

    // Loot chests: a container that had a loot table, opened by the player, lost it

    private static void loot(ServerPlayer player, State state, AbstractContainerMenu menu) {
        boolean open = !(menu instanceof InventoryMenu);
        Iterator<Pending<BlockEntity>> blocks = state.lootBlocks.iterator();
        while (blocks.hasNext()) {
            Pending<BlockEntity> pending = blocks.next();
            if (pending.value() instanceof RandomizableContainer container && container.getLootTable() == null) {
                if (open) {
                    award(player, Activity.of(Activity.Kind.LOOT_CHEST));
                }
                blocks.remove();
            } else if (player.tickCount - pending.tick() > 5) {
                blocks.remove();
            }
        }
        Iterator<Entity> entities = state.lootEntities.iterator();
        while (entities.hasNext()) {
            Entity entity = entities.next();
            if (!(entity instanceof ContainerEntity container) || entity.isRemoved() || entity.distanceTo(player) > SCAN_RANGE * 2) {
                entities.remove();
            } else if (container.getContainerLootTable() == null) {
                if (open) {
                    award(player, Activity.of(Activity.Kind.LOOT_CHEST));
                }
                entities.remove();
            }
        }
    }

    private static void plants(ServerPlayer player, State state) {
        Iterator<Pending<PlantSpot>> spots = state.plants.iterator();
        while (spots.hasNext()) {
            Pending<PlantSpot> pending = spots.next();
            if (player.tickCount == pending.tick()) {
                continue;
            }
            BlockState now = player.level().getBlockState(pending.value().pos());
            if (now.is(BlockTags.SAPLINGS) && now != pending.value().before()) {
                PlantedTrees.add(player, pending.value().pos(), now);
            }
            spots.remove();
        }
    }

    /** Untamed animals and loot minecarts near the player. */
    private static void scan(ServerPlayer player, State state) {
        for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(SCAN_RANGE))) {
            if (entity instanceof OwnableEntity ownable && entity instanceof Mob && ownable.getOwnerReference() == null) {
                state.untamed.add(entity);
            } else if (entity instanceof ContainerEntity container && container.getContainerLootTable() != null) {
                state.lootEntities.add(entity);
            }
        }
        Iterator<Entity> untamed = state.untamed.iterator();
        while (untamed.hasNext()) {
            Entity entity = untamed.next();
            OwnableEntity ownable = (OwnableEntity) entity;
            if (entity.isRemoved() || entity.distanceTo(player) > SCAN_RANGE * 2) {
                untamed.remove();
            } else if (ownable.getOwnerReference() != null) {
                if (ownable.getOwner() == player) {
                    award(player, new Activity(Activity.Kind.TAME, entity, ItemStack.EMPTY, null, 1));
                }
                untamed.remove();
            }
        }
    }

    /** Tracking state of one player; never saved. */
    public static final class State {
        @Nullable
        MerchantMenu merchantMenu;
        @Nullable
        AbstractVillager merchant;
        final List<Discount> discounts = new ArrayList<>();
        int tradeStat;
        @Nullable
        AbstractContainerMenu craftMenu;
        @Nullable
        Item watched;
        int watchedStat;
        @Nullable
        AbstractContainerMenu smithingMenu;
        int smithingTemplate;
        int smithingBase;
        @Nullable
        Item smithingResult;
        int smithingHeld;
        @Nullable
        AbstractContainerMenu anvilMenu;
        int anvilLevel;
        int enchantStat = -1;
        int enchantLevel;
        @Nullable
        AbstractContainerMenu brewMenu;
        ItemStack brewIngredient = ItemStack.EMPTY;
        @Nullable
        ItemStack food;
        int foodStat;
        final Set<Holder<MobEffect>> foodEffects = new HashSet<>();
        final List<Pending<BlockEntity>> lootBlocks = new ArrayList<>();
        final Set<Entity> lootEntities = Collections.newSetFromMap(new WeakHashMap<>());
        final List<Pending<PlantSpot>> plants = new ArrayList<>();
        final Set<Entity> untamed = Collections.newSetFromMap(new WeakHashMap<>());
    }

    record Pending<T>(T value, int tick) {
    }

    record PlantSpot(BlockPos pos, BlockState before) {
    }

    record Discount(MerchantOffer offer, int cut) {
    }
}
