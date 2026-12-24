package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.IdentityHashMap;
import java.util.Map;

import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances.Selection;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/** Advance once at the end of a client tick. Rendering only interpolates the two samples. */
public final class WingMotion {
    private static final Map<Player, WingMotion> MOTION = new IdentityHashMap<>();

    record Pose(GroundMotion.Pose ground, FlightAnimation.Sample flight, MeshLevel.Frame mesh) {
    }

    private final MeshLevel geometry = new MeshLevel();

    private void trackMesh(Minecraft client, Player player) {
        geometry.tick(ClientConfig.animation(), player == client.player, distance(client, player),
                ground.sample(1), animation.sample(1, 0, detail.sample(1)));
    }

    private final Selection branch;
    private final FlightAnimation animation;
    private double x;
    private double y;
    private double z;
    private int lastTick;
    private final GroundMotion ground;
    private final AnimationDetail.Tracker detail;

    private static double distance(Minecraft client, Player player) {
        if (player == client.player || !ClientConfig.animation().lod()) return 0;
        var camera = client.gameRenderer.getMainCamera().position();
        return Math.sqrt(player.distanceToSqr(camera.x, camera.y, camera.z));
    }

    private WingMotion(Player player, Selection branch, boolean thrust) {
        this.branch = branch;
        remember(player);
        boolean fire = branch.evolution().filter("infernal"::equals).isPresent();
        double time = player.level().getGameTime();
        double offset = FlightEnergy.offset(player.getUUID());
        var delta = player.getDeltaMovement();
        var input = input(player, thrust, delta.length(), 0);
        animation = new FlightAnimation(fire, input, time, offset);
        var client = Minecraft.getInstance();
        detail = new AnimationDetail.Tracker(ClientConfig.animation(), player == client.player, distance(client, player));
        ground = new GroundMotion(fire, offset, time, read(player, input, delta.x, delta.y, delta.z, 0), detail.sample(1));
        trackMesh(client, player);
    }

    private static GroundMotion.Mode mode(Player p, FlightAnimation.Input flight) {
        if (!p.isAlive()) return GroundMotion.Mode.DEAD;
        if (p.isSleeping()) return GroundMotion.Mode.SLEEP;
        if (p.isPassenger()) return GroundMotion.Mode.RIDE;
        if (flight.flying()) return GroundMotion.Mode.GLIDE;
        if (p.getPose() == net.minecraft.world.entity.Pose.SWIMMING) {
            return p.isInWater() ? GroundMotion.Mode.SWIM : GroundMotion.Mode.CRAWL;
        }
        // Abilities are owner data. Never infer creative flight from an observer's velocity.
        if (p.isLocalPlayer() && p.getAbilities().flying) return GroundMotion.Mode.CREATIVE;
        if (p.getInBlockState().is(BlockTags.CLIMBABLE)) return GroundMotion.Mode.CLIMB;
        if (p.isInWater()) return GroundMotion.Mode.WADE;
        if (!p.onGround()) {
            if (p.hasEffect(MobEffects.LEVITATION)) return GroundMotion.Mode.LEVITATE;
            if (p.hasEffect(MobEffects.SLOW_FALLING)) return GroundMotion.Mode.SLOW;
            return GroundMotion.Mode.AIR;
        }
        return GroundMotion.Mode.WALK;
    }

    private static GroundMotion.Input read(Player p, FlightAnimation.Input flight, double dx, double dy,
                                           double dz, double turn) {
        double yaw = Math.toRadians(p.yBodyRot);
        double forward = dz * Math.cos(yaw) - dx * Math.sin(yaw);
        double left = dx * Math.cos(yaw) + dz * Math.sin(yaw);
        boolean busy = p.swinging || p.isUsingItem() || Math.abs(Mth.wrapDegrees(p.getYRot() - p.yRotO)) > .1
                || Math.abs(p.getXRot() - p.xRotO) > .1;
        return new GroundMotion.Input(mode(p, flight), Math.hypot(dx, dz), dy, forward, left, turn,
                p.walkAnimation.speed(), p.walkAnimation.position() * .6662, p.isSprinting(), p.isCrouching(),
                p.isLocalPlayer() ? p.isJumping() : dy > .18, p.hurtTime, busy);
    }

    private void remember(Player player) {
        x = player.getX();
        y = player.getY();
        z = player.getZ();
        lastTick = player.tickCount;
    }

    private static FlightAnimation.Input input(Player p, boolean thrust, double speed, float step) {
        boolean ground = p.onGround();
        boolean water = p.isInWater() || p.isVisuallySwimming();
        boolean flying = p.isFallFlying() && !ground && !water && !p.isPassenger() && !p.isSleeping()
                && !p.getAbilities().flying && p.isAlive();
        double pace = Math.clamp((speed - .2) / 1.6, 0, 1);
        double turn = Math.clamp(-Mth.wrapDegrees(p.yBodyRot - p.yBodyRotO) / 12.0, -1, 1);
        return new FlightAnimation.Input(flying, thrust, ground, water, p.isSprinting(), step, pace, p.getXRot(), turn);
    }

    public static void clear() {
        MOTION.clear();
        EmissionTextures.clear();
    }

    public static void remove(Player player) {
        MOTION.remove(player);
    }

    public static void tick(Minecraft client, boolean localThrust) {
        if (client.level == null || client.isPaused()) {
            return;
        }
        for (Player player : client.level.players()) {
            var visible = AppearanceState.visible(player).orElse(null);
            if (visible == null || visible.selection().evolution().isEmpty()) {
                remove(player);
                continue;
            }
            var motion = MOTION.get(player);
            boolean thrust = player == client.player ? localThrust : AppearanceState.thrusting(player);
            if (motion == null || motion.branch != visible.selection() || motion.discontinuous(player)) {
                MOTION.put(player, new WingMotion(player, visible.selection(), thrust));
            } else if (motion.lastTick != player.tickCount) {
                motion.advance(player, thrust);
            }
        }
    }

    private boolean discontinuous(Player p) {
        return p.tickCount < lastTick || p.tickCount - lastTick > 1 || p.distanceToSqr(x, y, z) > 64;
    }

    static Pose sample(Player player, Selection selection, AvatarRenderState state) {
        WingMotion motion = MOTION.get(player);
        if (motion == null || motion.branch != selection || motion.discontinuous(player)) {
            var client = Minecraft.getInstance();
            boolean thrust = player == client.player ? MythboundClient.thrusting(client.player) : AppearanceState.thrusting(player);
            motion = new WingMotion(player, selection, thrust);
            MOTION.put(player, motion);
        }
        float t = Mth.clamp(state.ageInTicks - player.tickCount, 0, 1);
        return new Pose(motion.ground.sample(t), motion.animation.sample(t, 0, motion.detail.sample(t)), motion.geometry.sample(t));
    }

    private void advance(Player player, boolean thrust) {
        float step = player.onGround() && !player.isPassenger() && !player.isSleeping()
                && !player.isVisuallySwimming() && !player.isInWater() ? player.walkAnimation.speed() : 0;
        var input = input(player, thrust, Math.sqrt(player.distanceToSqr(x, y, z)), step);
        animation.advance(input);
        var client = Minecraft.getInstance();
        detail.advance(ClientConfig.animation(), player == client.player, distance(client, player));
        ground.advance(read(player, input, player.getX() - x, player.getY() - y, player.getZ() - z,
                Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO)), detail.sample(1));
        trackMesh(client, player);
        remember(player);
    }
}
