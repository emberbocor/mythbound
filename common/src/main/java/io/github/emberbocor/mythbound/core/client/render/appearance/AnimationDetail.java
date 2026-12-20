package io.github.emberbocor.mythbound.core.client.render.appearance;

import io.github.emberbocor.mythbound.core.config.ClientConfig.Animation;

/** Independent weights let a direct Full-to-Far transition skip intermediate effects. */
record AnimationDetail(double full, double responsive, double flex, double near, double pulse) {
    static final AnimationDetail FULL = new AnimationDetail(1, 1, 1, 1, 1);
    private static final AnimationDetail STEADY = new AnimationDetail(1, 1, 1, 1, 0);
    private static final AnimationDetail REDUCED = new AnimationDetail(0, 1, .45, 1, 0);
    private static final AnimationDetail MINIMAL = new AnimationDetail(0, 0, 0, 1, 0);
    private static final AnimationDetail FAR = new AnimationDetail(0, 0, 0, 0, 0);

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private AnimationDetail blend(AnimationDetail target, double t) {
        if (this == target || t <= 0) return this;
        if (t >= 1) return target;
        return new AnimationDetail(mix(full, target.full, t), mix(responsive, target.responsive, t),
                mix(flex, target.flex, t), mix(near, target.near, t), mix(pulse, target.pulse, t));
    }

    static final class Tracker {
        private Animation settings;
        private int band;
        private AnimationDetail previous;
        private AnimationDetail current;
        private AnimationDetail from;
        private AnimationDetail target;
        private int age = 6;

        Tracker(Animation config, boolean self, double distance) {
            previous = current = from = target = resolve(config, self, distance);
        }

        private AnimationDetail resolve(Animation config, boolean self, double distance) {
            if (self || !config.lod()) {
                band = 0;
            } else {
                int a = config.full(), b = config.reduced(), c = config.minimal();
                double margin = config == settings ? Math.min(2, .25 * Math.min(a, Math.min(b - a, c - b))) : 0;
                band = distance <= a + (band == 0 ? margin : -margin) ? 0
                        : distance <= b + (band <= 1 ? margin : -margin) ? 1
                        : distance <= c + (band <= 2 ? margin : -margin) ? 2 : 3;
            }
            settings = config;
            return switch (Math.max(band, (self ? config.you() : config.others()).ordinal())) {
                case 0 -> config.pulse() ? FULL : STEADY;
                case 1 -> REDUCED;
                case 2 -> MINIMAL;
                default -> FAR;
            };
        }

        void advance(Animation config, boolean self, double distance) {
            previous = current;
            var next = resolve(config, self, distance);
            if (target != next) {
                from = current;
                target = next;
                age = 0;
            }
            if (age < 6) {
                double t = ++age / 6.0;
                current = from.blend(target, t * t * (3 - 2 * t));
            }
        }

        AnimationDetail sample(double partial) {
            return previous.blend(current, partial);
        }
    }
}
