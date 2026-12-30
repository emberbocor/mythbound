package io.github.emberbocor.mythbound.core.client.render.appearance;

import io.github.emberbocor.mythbound.core.config.ClientConfig.Animation;

/** Local simulation for one folded avatar. No player, registry entry or texture is retained. */
final class PreviewMotion {
    private static final GroundMotion.Input STANDING = new GroundMotion.Input(GroundMotion.Mode.WALK,
            0, 0, 0, 0, 0, 0, 0, false, false, false, 0, false);
    private static final FlightAnimation.Input REST = new FlightAnimation.Input(false, false, true, false,
            false, 0, 0, 0, 0);

    private final FlightAnimation flight;
    private final GroundMotion ground;
    private final AnimationDetail.Tracker quality;
    private final MeshLevel mesh = new MeshLevel();
    private long tick;

    PreviewMotion(boolean fire, long tick, Animation config) {
        this.tick = tick;
        quality = new AnimationDetail.Tracker(config, true, 0);
        flight = new FlightAnimation(fire, REST, tick, 0);
        ground = new GroundMotion(fire, 0, tick, STANDING, quality.sample(1));
        track();
    }

    private void track() {
        mesh.preview(ground.sample(1), flight.sample(1, 0, quality.sample(1)));
    }

    WingMotion.Pose sample(long milliseconds, Animation config) {
        // Keep the next tick as interpolation endpoint, never advance from render count.
        while (tick <= milliseconds / 50) {
            tick++;
            flight.advance(REST);
            quality.advance(config, true, 0);
            ground.advance(STANDING, quality.sample(1));
            track();
        }
        double partial = milliseconds % 50 / 50.0;
        return new WingMotion.Pose(ground.sample(partial), flight.sample(partial, 0, quality.sample(partial)),
                mesh.sample(partial));
    }
}
