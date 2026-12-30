package io.github.emberbocor.mythbound.core.client.render.appearance;

import io.github.emberbocor.mythbound.core.config.ClientConfig.Animation;
import io.github.emberbocor.mythbound.core.config.ClientConfig.Quality;

/** Local simulation for one avatar. No player, registry entry or texture is retained. */
final class PreviewMotion {
    private static final GroundMotion.Input STANDING = new GroundMotion.Input(GroundMotion.Mode.WALK,
            0, 0, 0, 0, 0, 0, 0, false, false, false, 0, false);
    private static final FlightAnimation.Input REST = new FlightAnimation.Input(false, false, true, false,
            false, 0, 0, 0, 0);

    private final boolean fire;
    private final FlightAnimation flight;
    private final GroundMotion ground;
    private final AnimationDetail.Tracker quality;
    private final MeshLevel mesh = new MeshLevel();
    private long tick;
    private boolean suppressed;

    PreviewMotion(boolean fire, long tick, Animation config) {
        this.fire = fire;
        this.tick = tick;
        quality = new AnimationDetail.Tracker(config, true, 0);
        flight = new FlightAnimation(fire, REST, tick, 0);
        ground = new GroundMotion(fire, 0, tick, STANDING, quality.sample(1));
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // Enter and leave the production stroke at its neutral crossing, with a small delay down the arm.
    static double stroke(double phase) {
        if (phase <= 0 || phase >= 1) return 0;
        if (phase < .35) return 35 * smooth(phase / .35);
        if (phase < .8) return FlightAnimation.swingAt(.6 + .4 * (phase - .35) / .45);
        return -25 * (1 - smooth((phase - .8) / .2));
    }

    private FlightAnimation.Sample pose(FlightAnimation.Sample rest, PreviewWings wings, long ms,
                                        AnimationDetail detail, boolean boost) {
        double open = wings.opening(ms);
        if (open == 0) return rest;
        double age = wings.age(ms);
        double weight = wings.weight(ms);
        double phase = age / (fire ? 800 : 667);
        double[] fold = new double[6];
        double[] angles = new double[7];
        double flex = detail.flex();
        double idle = ms * (fire ? .0023 : .0029);
        for (int i = 0; i < angles.length; i++) {
            double lag = i * .018 * flex;
            double wave = (fire ? 4.8 : 5.2) * flex * Math.sin(idle - i * .16 * flex);
            double beat = stroke((phase - lag) / (1 - lag)) * weight * .45 * (fire ? .95 : .9 * .93);
            angles[i] = (wave + beat) * open;
            if (i < fold.length) fold[i] = 1 - open;
        }
        var side = new FlightAnimation.Side(fold, angles, 0, angles[3] / 35 * flex, 0, ms / 50.0,
                open * flex, Math.sin(idle - .8) * open * flex);
        var light = boost ? FlightEnergy.preview(rest.light(), age / 50, weight) : rest.light();
        return new FlightAnimation.Sample(side, side, light, 0, 0);
    }

    private GroundMotion.Pose standing(double partial, double open) {
        var idle = ground.sample(partial);
        if (open == 0) return idle;
        var still = GroundMotion.Wing.STILL;
        return idle.blend(new GroundMotion.Pose(still, still), open);
    }

    WingMotion.Pose sample(long milliseconds, Animation config, PreviewWings wings, boolean glow) {
        // Keep the next tick as interpolation endpoint, never advance from render count.
        while (tick <= milliseconds / 50) {
            long time = tick++ * 50;
            var detail = quality.sample(1);
            mesh.preview(standing(1, wings.opening(time)), pose(flight.sample(1, 0, detail), wings, time, detail, false));
            flight.advance(REST);
            quality.advance(config, true, 0);
            ground.advance(STANDING, quality.sample(1));
        }
        double partial = milliseconds % 50 / 50.0;
        var detail = quality.sample(partial);
        boolean boost = glow && config.pulse() && config.you() == Quality.FULL;
        if (wings.age(milliseconds) < 0) suppressed = false;
        else if (!boost) suppressed = true;
        var sample = pose(flight.sample(partial, 0, detail), wings, milliseconds, detail, boost && !suppressed);
        return new WingMotion.Pose(standing(partial, wings.opening(milliseconds)), sample, mesh.sample(partial));
    }
}
