package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.UUID;

/** The light clock integrates speed independently of the mechanical wing envelope. */
final class FlightEnergy {
    private static final double TAU = 2 * Math.PI;
    private final int period;
    private final Interval[] history = new Interval[5];
    private int tick;
    private Ramp ramp;

    static double offset(UUID id) {
        long x = id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 23);
        x = (x ^ x >>> 30) * 0xbf58476d1ce4e5b9L;
        x = (x ^ x >>> 27) * 0x94d049bb133111ebL;
        return ((x ^ x >>> 31) >>> 11) * 0x1.0p-53;
    }

    FlightEnergy(boolean fire, boolean active, double time, double offset) {
        period = fire ? 80 : 120;
        ramp = new Ramp(active, -12, active ? 1 : 0, new double[65], 0);
        for (int j = 0; j < 5; j++) {
            int start = j - 5;
            history[j] = new Interval(time % period + offset * period + start * (active ? 2 : 1), ramp, start);
        }
    }

    private static double smooth(double x) {
        double t = Math.clamp(x, 0, 1);
        return t * t * (3 - 2 * t);
    }

    // A new edge captures the interrupted wave at every chart index. The old ramp stays immutable.
    private record Ramp(boolean active, int start, double initial, double[] zones, double accent) {
        double global(double age) {
            return initial + ((active ? 1 : 0) - initial) * smooth(age / (active ? 8 : 12));
        }

        double local(int zone, double age) {
            if (!active) {
                return zones[zone] * (1 - smooth(age / 12));
            }
            double delay = 2.1 + 3.3 * zone / 64;
            return zones[zone] + (1 - zones[zone]) * smooth((age - delay) / 2.6);
        }

        // Integral of 1 + global, including the constant-speed plateau.
        double integral(double age) {
            double duration = active ? 8 : 12;
            double t = Math.min(1, age / duration);
            double area = duration * t * t * t * (1 - .5 * t) + Math.max(0, age - duration);
            return age * (1 + initial) + ((active ? 1 : 0) - initial) * area;
        }
    }

    private record Interval(double phase, Ramp ramp, int start) {
        double at(double partial) {
            double age = start - ramp.start;
            return phase + (ramp.integral(age + partial) - ramp.integral(age));
        }
    }

    void advance(boolean active, double lastAccent) {
        if (active != ramp.active) {
            double age = tick - ramp.start;
            double[] zones = new double[65];
            for (int j = 0; j < zones.length; j++) {
                zones[j] = ramp.local(j, age);
            }
            double carry = accent(ramp, age, lastAccent);
            ramp = new Ramp(active, tick, ramp.global(age), zones, carry);
        }
        double phase = history[(tick + 4) % 5].at(1) % period;
        history[tick % 5] = new Interval(phase, ramp, tick);
        tick++;
    }

    private static double accent(Ramp ramp, double age, double beat) {
        // Preserve the last highlight as it fades. No new beat can flash during release.
        if (!ramp.active) {
            return ramp.accent * (1 - smooth(age / 12));
        }
        return ramp.accent == 0 ? beat : ramp.accent + (beat - ramp.accent) * smooth(age / 2.5);
    }

    private double pulse(double phase) {
        return .925 + .075 * Math.sin(TAU * (phase % period) / period);
    }

    Frame sample(double partial, AnimationDetail detail) {
        if (detail.responsive() == 0) return Frame.STATIC;
        double age = tick - 1 - ramp.start + partial;
        double head = detail.pulse() == 0 ? 1 : pulse(history[(tick + 4) % 5].at(partial));
        double wing = detail.pulse() == 0 ? 1 : pulse(history[tick % 5].at(partial));
        if (detail.pulse() < 1) {
            head = 1 + (head - 1) * detail.pulse();
            wing = 1 + (wing - 1) * detail.pulse();
        }
        return new Frame(head, wing, ramp.global(age) * detail.responsive(), ramp, age, detail);
    }

    // A separate non-gameplay ramp reuses the production zone order and channel limiter.
    private static final Ramp PREVIEW = new Ramp(true, 0, 0, new double[65], 0);

    static Frame preview(Frame idle, double age, double weight) {
        if (age < 0 || age >= 20 || weight <= 0 || idle.detail == null || idle.detail.pulse() == 0) return idle;
        double gain = .5 * weight * (1 - smooth((age - 8) / 12));
        return new Frame(idle.head, idle.wing, PREVIEW.global(age) * gain, PREVIEW, age, idle.detail);
    }

    record Frame(double head, double wing, double energy, Ramp ramp, double age, AnimationDetail detail) {
        private static final Frame STATIC = new Frame(1, 1, 0, null, 0, null);

        double accent(double beat) {
            return this == STATIC || detail.full() == 0 ? 0 : detail.full() * FlightEnergy.accent(ramp, age, beat);
        }

        double zone(int index) {
            if (this == STATIC || detail.full() == 0) return energy;
            double local = ramp.local(index, age);
            if (ramp == PREVIEW) return age <= 0 ? 0 : local * energy / ramp.global(age);
            return detail.full() == 1 ? local : energy + (local - ramp.global(age)) * detail.full();
        }
    }
}
