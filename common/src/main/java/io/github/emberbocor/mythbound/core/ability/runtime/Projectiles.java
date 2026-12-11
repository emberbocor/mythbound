package io.github.emberbocor.mythbound.core.ability.runtime;

import io.github.emberbocor.mythbound.core.ability.ProjectileImbueSkill;
import io.github.emberbocor.mythbound.core.ability.VolleySkill;
import io.github.emberbocor.mythbound.core.api.AbilityActions;
import io.github.emberbocor.mythbound.core.api.AbilityContext;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.CharacterService;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Arrows shot by players with a character: imbued shots, piercing, given-back ammo, straight shots, volleys, arrow
 * rain, arrows that vanish when they land, and hit streaks for resource bars.
 */
public final class Projectiles {
    private static final int STREAK_WINDOW = 200;
    private static final int MAX_TRACKED_TICKS = 1200;
    /** Arrows entering the level this close to their owner's eyes were just shot (not loaded with a chunk). */
    private static final double FRESH_DISTANCE_SQR = 9;
    private static final Map<AbstractArrow, Shot> SHOTS = new WeakHashMap<>();
    private static final List<AbstractArrow> PIERCING = new ArrayList<>();
    private static final List<Rain> RAINS = new ArrayList<>();

    private Projectiles() {
    }

    public static void imbue(ServerPlayer player, PathType path, ProjectileImbueSkill skill) {
        AbilityRuntime.state(player).projectileImbue = new AbilityState.ProjectileImbue(path, skill,
                player.level().getGameTime() + skill.duration(), new int[] {skill.shots()});
    }

    /** An arrow entered the level: shots by players with a character are tracked and changed by their passives. */
    public static synchronized void joined(Entity entity) {
        if (!(entity instanceof AbstractArrow arrow) || SHOTS.containsKey(arrow) || !(arrow.getOwner() instanceof ServerPlayer owner)
                || !CharacterService.get(owner).created() || arrow.distanceToSqr(owner.getEyePosition()) > FRESH_DISTANCE_SQR) {
            return;
        }
        Shot shot = new Shot(owner.getUUID());
        SHOTS.put(arrow, shot);
        AbilityState state = AbilityRuntime.state(owner);
        if (AbilityRuntime.accurateProjectiles(owner)) {
            arrow.setDeltaMovement(owner.getLookAngle().scale(arrow.getDeltaMovement().length()));
        }
        if (arrow.pickup == AbstractArrow.Pickup.ALLOWED && !owner.getAbilities().instabuild
                && owner.getRandom().nextFloat() < AbilityRuntime.ammoSaveChance(owner)) {
            owner.getInventory().placeItemBackInInventory(arrow.getPickupItemStackOrigin().copyWithCount(1));
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        }
        AbilityState.ProjectileImbue imbue = state.projectileImbue;
        if (imbue != null) {
            if (imbue.until() <= owner.level().getGameTime()) {
                state.projectileImbue = null;
            } else {
                shot.path = imbue.path();
                shot.imbue = imbue.skill();
                shot.pierceLeft = imbue.skill().pierce();
                if (--imbue.shotsLeft()[0] <= 0) {
                    state.projectileImbue = null;
                }
                if (shot.pierceLeft > 0) {
                    PIERCING.add(arrow);
                }
            }
        }
    }

    /** Damage of an arrow hit, after its imbue; runs the imbue's hit actions. */
    public static synchronized float onHit(LivingEntity victim, DamageSource source, float amount) {
        if (!(source.getDirectEntity() instanceof AbstractArrow arrow) || !(arrow.getOwner() instanceof ServerPlayer owner)) {
            return amount;
        }
        Shot shot = SHOTS.get(arrow);
        if (shot == null) {
            return amount;
        }
        shot.hitAny = true;
        if (shot.imbue == null || !shot.hit.add(victim.getUUID())) {
            return amount;
        }
        AbilityContext context = new AbilityContext(owner, shot.path, victim, source, amount);
        if (shot.imbue.condition().map(condition -> condition.test(context)).orElse(true)) {
            amount *= shot.imbue.damageMultiplier();
        }
        AbilityActions.runAll(shot.imbue.onHit(), context.withTarget(victim));
        return amount;
    }

    /** Streak of projectile hits within the streak window, counting this one. */
    public static int registerHit(ServerPlayer player) {
        AbilityState state = AbilityRuntime.state(player);
        long time = player.level().getGameTime();
        state.projectileStreak = time - state.lastProjectileHit <= STREAK_WINDOW ? state.projectileStreak + 1 : 1;
        state.lastProjectileHit = time;
        return state.projectileStreak;
    }

    public static boolean volley(ServerPlayer player, VolleySkill skill) {
        ItemStack weapon = weapon(player);
        ItemStack ammo = player.getProjectile(weapon.isEmpty() ? new ItemStack(Items.BOW) : weapon);
        boolean creative = player.getAbilities().instabuild;
        if (ammo.isEmpty() && !creative) {
            return false;
        }
        ItemStack arrowItem = ammo.isEmpty() ? new ItemStack(Items.ARROW) : ammo.copyWithCount(1);
        if (!creative && skill.ammo() > 0) {
            if (ammo.getCount() < skill.ammo()) {
                return false;
            }
            ammo.shrink(skill.ammo());
        }
        ServerLevel level = player.level();
        int middle = skill.count() / 2;
        for (int i = 0; i < skill.count(); i++) {
            float offset = skill.count() == 1 ? 0 : skill.spread() * ((float) i / (skill.count() - 1) - 0.5F);
            AbstractArrow arrow = arrow(level, player, arrowItem, weapon);
            arrow.shootFromRotation(player, player.getXRot(), player.getYRot() + offset, 0, skill.velocity(), 1.0F);
            arrow.setBaseDamage(2.0 * skill.damageMultiplier());
            boolean pickable = i == middle && !creative && skill.ammo() > 0;
            arrow.pickup = pickable ? AbstractArrow.Pickup.ALLOWED : AbstractArrow.Pickup.CREATIVE_ONLY;
            spawn(level, arrow, !pickable);
        }
        return true;
    }

    /** Arrows fall on {@code center} for {@code duration} ticks: {@code count} every {@code interval} ticks. */
    public static synchronized void rain(ServerPlayer owner, Vec3 center, double radius, int duration, int interval, int count, double damage) {
        RAINS.add(new Rain(owner.getUUID(), owner.level(), center, radius, interval, count, damage, owner.level().getGameTime() + duration));
    }

    public static synchronized void tick(MinecraftServer server) {
        for (AbstractArrow arrow : PIERCING) {
            pierce(arrow);
        }
        PIERCING.clear();
        Iterator<Map.Entry<AbstractArrow, Shot>> shots = SHOTS.entrySet().iterator();
        while (shots.hasNext()) {
            Map.Entry<AbstractArrow, Shot> entry = shots.next();
            AbstractArrow arrow = entry.getKey();
            Shot shot = entry.getValue();
            boolean landed = !arrow.isPushedByFluid();
            if (arrow.isRemoved() || arrow.tickCount > MAX_TRACKED_TICKS) {
                shots.remove();
            } else if (landed) {
                if (!shot.hitAny && server.getPlayerList().getPlayer(shot.owner) instanceof ServerPlayer owner && !shot.temporary) {
                    AbilityRuntime.state(owner).projectileStreak = 0;
                }
                if (shot.temporary) {
                    arrow.discard();
                }
                shots.remove();
            } else if (shot.imbue != null && arrow.level() instanceof ServerLevel level) {
                Fx.particles(level, shot.imbue.trail(), arrow.getX(), arrow.getY(), arrow.getZ());
            }
        }
        Iterator<Rain> rains = RAINS.iterator();
        while (rains.hasNext()) {
            Rain rain = rains.next();
            ServerPlayer owner = server.getPlayerList().getPlayer(rain.owner());
            long time = rain.level().getGameTime();
            if (owner == null || owner.level() != rain.level() || time >= rain.until()) {
                rains.remove();
            } else if (time % rain.interval() == 0) {
                for (int i = 0; i < rain.count(); i++) {
                    double angle = owner.getRandom().nextDouble() * Math.PI * 2;
                    double distance = Math.sqrt(owner.getRandom().nextDouble()) * rain.radius();
                    AbstractArrow arrow = arrow(rain.level(), owner, new ItemStack(Items.ARROW), ItemStack.EMPTY);
                    arrow.setPos(rain.center().x + Math.cos(angle) * distance, rain.center().y + 12, rain.center().z + Math.sin(angle) * distance);
                    arrow.shoot(0, -1, 0, 1.5F, 2.0F);
                    arrow.setBaseDamage(rain.damage());
                    arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                    spawn(rain.level(), arrow, true);
                }
            }
        }
    }

    /** Replaces an imbued arrow by one shot from a copy of the player's weapon with Piercing, so it passes through entities. */
    private static void pierce(AbstractArrow original) {
        Shot shot = SHOTS.get(original);
        if (shot == null || original.isRemoved() || !(original.getOwner() instanceof ServerPlayer owner) || !(original.level() instanceof ServerLevel level)) {
            return;
        }
        Holder<Enchantment> piercing = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.PIERCING).orElse(null);
        if (piercing == null) {
            return;
        }
        ItemStack weapon = weapon(owner);
        weapon = (weapon.isEmpty() ? new ItemStack(Items.CROSSBOW) : weapon).copy();
        weapon.enchant(piercing, shot.pierceLeft);
        AbstractArrow arrow = arrow(level, owner, original.getPickupItemStackOrigin(), weapon);
        arrow.setPos(original.position());
        arrow.setDeltaMovement(original.getDeltaMovement());
        arrow.setYRot(original.getYRot());
        arrow.setXRot(original.getXRot());
        arrow.setCritArrow(original.isCritArrow());
        arrow.pickup = original.pickup;
        SHOTS.remove(original);
        original.discard();
        SHOTS.put(arrow, shot);
        level.addFreshEntity(arrow);
    }

    private static AbstractArrow arrow(ServerLevel level, ServerPlayer owner, ItemStack ammo, ItemStack weapon) {
        ArrowItem item = ammo.getItem() instanceof ArrowItem arrowItem ? arrowItem : (ArrowItem) Items.ARROW;
        return item.createArrow(level, ammo.copyWithCount(1), owner, weapon.isEmpty() ? null : weapon);
    }

    private static void spawn(ServerLevel level, AbstractArrow arrow, boolean temporary) {
        if (arrow.getOwner() instanceof ServerPlayer owner) {
            Shot shot = new Shot(owner.getUUID());
            shot.temporary = temporary;
            SHOTS.put(arrow, shot);
        }
        level.addFreshEntity(arrow);
    }

    /** The bow or crossbow the player holds (main hand first), or empty. */
    private static ItemStack weapon(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof ProjectileWeaponItem) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        return off.getItem() instanceof ProjectileWeaponItem ? off : ItemStack.EMPTY;
    }

    private static final class Shot {
        final UUID owner;
        final Set<UUID> hit = new HashSet<>();
        PathType path = PathType.CLASS;
        @Nullable
        ProjectileImbueSkill imbue;
        int pierceLeft;
        boolean hitAny;
        boolean temporary;

        Shot(UUID owner) {
            this.owner = owner;
        }
    }

    private record Rain(UUID owner, ServerLevel level, Vec3 center, double radius, int interval, int count, double damage, long until) {
    }
}
