package io.github.emberbocor.mythbound.core.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PassiveAbility;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * {@code mythbound:trade_modifier}: villager prices drop by {@code discount} (a fraction of the price, at least one
 * item). With {@code gift_loot_table}, every {@code gift_interval} ticks a nearby villager throws a gift from that loot
 * table with {@code gift_chance}.
 */
public record TradeModifierAbility(float discount, Optional<ResourceKey<LootTable>> giftLootTable, float giftChance,
                                   int giftInterval) implements PassiveAbility {
    private static final double GIFT_RANGE = 6.0;
    public static final MapCodec<TradeModifierAbility> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.floatRange(0, 1).optionalFieldOf("discount", 0f).forGetter(TradeModifierAbility::discount),
            ResourceKey.codec(Registries.LOOT_TABLE).optionalFieldOf("gift_loot_table").forGetter(TradeModifierAbility::giftLootTable),
            Codec.floatRange(0, 1).optionalFieldOf("gift_chance", 0.25f).forGetter(TradeModifierAbility::giftChance),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("gift_interval", 1200).forGetter(TradeModifierAbility::giftInterval)
    ).apply(instance, TradeModifierAbility::new));

    @Override
    public MapCodec<TradeModifierAbility> codec() {
        return CODEC;
    }

    @Override
    public double tradeDiscount() {
        return discount;
    }

    @Override
    public void tick(String key, AbilityContext context) {
        if (giftLootTable.isEmpty() || context.level().getGameTime() % giftInterval != 0
                || context.player().getRandom().nextFloat() >= giftChance) {
            return;
        }
        ServerPlayer player = context.player();
        context.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(GIFT_RANGE),
                        villager -> villager.isAlive() && !villager.isBaby() && !villager.isSleeping() && villager.getTradingPlayer() == null)
                .stream().min(Comparator.comparingDouble(villager -> villager.distanceToSqr(player)))
                .ifPresent(villager -> villager.dropFromGiftLootTable(context.level(), giftLootTable.get(),
                        (level, stack) -> BehaviorUtils.throwItem(villager, stack, player.position())));
    }
}
