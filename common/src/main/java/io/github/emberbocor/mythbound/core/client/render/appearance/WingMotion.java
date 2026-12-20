package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.IdentityHashMap;
import java.util.Map;

import io.github.emberbocor.mythbound.core.client.MythboundClient;
import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances.Selection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

/** Advance once at the end of a client tick. Rendering only interpolates the two samples. */
public final class WingMotion {
    private static final Map<Player, WingMotion> MOTION = new IdentityHashMap<>();
    private static final int JUMP_TICKS = 7;

    record Pose(float tuck, float lift, float bank, FlightAnimation.Sample flight) {
    }

    private final Selection branch;
    private final FlightAnimation animation;
    private boolean grounded;
    private double x;
    private double y;
    private double z;
    private int lastTick;
    private int jump;
    private float previousHop;
    private float hop;
    private float previousTuck;
    private float tuck;
    private float previousLift;
    private float lift;
    private float previousBank;
    private float bank;

    private WingMotion(Player player, Selection branch, boolean thrust) {
        this.branch = branch;
        remember(player);
        animation = new FlightAnimation(branch.evolution().filter("infernal"::equals).isPresent(),
                input(player, thrust, player.getDeltaMovement().length(), 0), player.level().getGameTime(),
                FlightEnergy.offset(player.getUUID()));
    }

    private void remember(Player player) {
        grounded = player.onGround();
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
        return new Pose(Mth.lerp(t, motion.previousTuck, motion.tuck), Mth.lerp(t, motion.previousLift, motion.lift),
                Mth.lerp(t, motion.previousBank, motion.bank),
                motion.animation.sample(t, Mth.lerp(t, motion.previousHop, motion.hop)));
    }

    private void advance(Player player, boolean thrust) {
        previousHop = hop;
        previousTuck = tuck;
        previousLift = lift;
        previousBank = bank;
        boolean compact = player.isSleeping() || player.isVisuallySwimming() || player.isInWater();
        boolean riding = player.isPassenger();
        boolean ground = player.onGround();
        float step = ground && !compact && !riding ? player.walkAnimation.speed() : 0;
        var input = input(player, thrust, Math.sqrt(player.distanceToSqr(x, y, z)), step);
        animation.advance(input);
        if (compact || riding || input.flying() || player.getAbilities().flying || ground) {
            jump = 0;
        } else if (grounded && player.getY() - y > 0.12 && !player.onClimbable()) {
            jump = JUMP_TICKS;
        }
        remember(player);
        hop = jump > 0 ? 0.19F * (float) Math.sin(Math.PI * jump-- / JUMP_TICKS) : 0;
        boolean crouch = player.isCrouching() && !input.flying();
        float phase = player.walkAnimation.position() * 0.6662F;
        float breath = (float) Math.sin(lastTick * 0.092F) * 0.065F;
        float target = compact ? 1 : riding ? 0.75F : crouch ? 0.8F : player.isSprinting() && ground ? 0.62F : 0;
        tuck = Mth.lerp(0.32F, tuck, target);
        lift = Mth.lerp(0.35F, lift, compact ? 0 : riding ? 0.57F : crouch ? -0.38F : breath + step * 0.19F * (float) Math.cos(phase));
        bank = Mth.lerp(0.35F, bank, step * 0.025F * (float) Math.sin(phase));
    }
}
