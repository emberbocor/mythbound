package io.github.emberbocor.mythbound.core.client.render.appearance;

import io.github.emberbocor.mythbound.core.config.ClientConfig.Animation;

final class MeshLevel {
    record Choice(int from, int to, double weight) {
        int high() {
            return WingTable.WEB[from] >= WingTable.WEB[to] ? from : to;
        }
        int low() {
            return high() == from ? to : from;
        }
        double mix() {
            return high() == from ? weight : 1 - weight;
        }
    }
    record Frame(int detail, Choice left, Choice right) {}
    private final Track left = new Track();
    private final Track right = new Track();
    private int band = -1;
    private int level;

    static int resolve(int previous, double distance, boolean self, boolean lod, int quality, boolean preview) {
        if (preview) return 0;
        if (self || !lod) return quality;
        return Math.max(quality, distanceBand(previous, distance));
    }

    private static int distanceBand(int last, double d) {
        if (last < 0) return d <= 8 ? 0 : d <= 24 ? 1 : d <= 48 ? 2 : 3;
        return d <= (last == 0 ? 9 : 7) ? 0 : d <= (last <= 1 ? 26 : 22) ? 1 : d <= (last <= 2 ? 50 : 46) ? 2 : 3;
    }

    void tick(Animation config, boolean self, double distance, GroundMotion.Pose ground, FlightAnimation.Sample flight) {
        level = resolve(band, distance, self, config.lod(), (self ? config.you() : config.others()).ordinal(), false);
        band = self || !config.lod() ? -1 : distanceBand(band, distance);
        updateSides(ground, flight);
    }

    void preview(GroundMotion.Pose ground, FlightAnimation.Sample flight) {
        level = resolve(-1, 0, true, false, 0, true);
        updateSides(ground, flight);
    }

    private void updateSides(GroundMotion.Pose ground, FlightAnimation.Sample flight) {
        left.advance(level, flight.left().fold(), ground.left().opening());
        right.advance(level, flight.right().fold(), ground.right().opening());
    }

    Frame sample(double partial) {
        return new Frame(level, left.sample(partial), right.sample(partial));
    }

    static final class Track {
        private int from = -1, to = -1, age, steady;
        private final double[] previous = new double[6];
        void advance(int level, double[] folds, double opening) {
            boolean near = true, openingNow = false;
            for (int i = 0; i < previous.length; i++) {
                double f = Math.min(1 - opening, folds[i]);
                near &= f >= .95;
                openingNow |= f + 1e-6 < previous[i];
                previous[i] = f;
            }
            steady = near && !openingNow ? Math.min(2, steady + 1) : 0;
            int target = level + (steady == 2 ? 4 : 0);
            if (to < 0) {
                from = to = target;
                age = 5;
            } else if (target != to) {
                if (target == from && age < 5) {
                    from = to;
                    age = 5 - age;
                } else {
                    from = age < 3 ? from : to;
                    age = 0;
                }
                to = target;
                if (to < 4 && from >= 4 && (openingNow || !near)) {
                    from = to;
                    age = 5;
                }
            } else if (++age >= 5) {
                age = 5;
                from = to;
            }
        }
        Choice sample(double partial) {
            double t = Math.clamp((age + partial) * .2, 0, 1);
            return new Choice(from, to, t * t * (3 - 2 * t));
        }
    }
}
