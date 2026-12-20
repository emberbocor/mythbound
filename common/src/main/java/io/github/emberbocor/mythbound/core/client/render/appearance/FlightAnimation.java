package io.github.emberbocor.mythbound.core.client.render.appearance;

/** Client simulation ticks only. Draws retain small, independent samples, never the mutable history. */
final class FlightAnimation {
    private static final double[] START = {0, .05, .10, .15, .20, .25};
    private static final double[] END = {.65, .75, .85, .90, .95, 1};
    private static final double TAU = 2 * Math.PI;

    record Input(boolean flying, boolean powered, boolean ground, boolean water, boolean sprint,
                 double walk, double pace, double pitch, double turn) {
    }

    record Side(double[] fold, double[] angles, double sweep, double pressure, double lean,
                double time, double influence, double tail) {
    }

    record Sample(Side left, Side right, double energy, double pulse, boolean fire, double beatPhase, double beatAccent) {
        int tint(boolean boost, boolean horn) {
            if (!boost) {
                return 0xFF000000 | (int) Math.round(255 * pulse) * 0x010101;
            }
            // Reserve headroom against the brightest texel in each authored chart.
            int base = (int) Math.round(255 * pulse);
            int red = channel(base, fire ? 255 : horn ? 233 : 232, 0);
            int green = channel(base, fire ? horn ? 213 : 184 : horn ? 180 : 177, fire ? .08 : .065);
            int blue = channel(base, fire ? 89 : 255, fire ? .23 : 0);
            return 0xFF000000 | red << 16 | green << 8 | blue;
        }

        private int channel(int base, int max, double shift) {
            int gain = (int) Math.round(255 * energy * (.25 * pulse + shift));
            // Keep part of the pulse even when the dominant channel reaches its ceiling.
            int headroom = 255 * 255 / max - base;
            int reserve = (int) Math.round((255 - base) * (max == 255 ? .55 : .38));
            return Math.min(gain, headroom - reserve);
        }
    }

    private final boolean fire;
    private final double[] open = new double[6];
    private final double[] from = new double[6];
    // 3 ticks to the tip + 1.5 to the membrane + 1 partial tick and the interpolation neighbour.
    private final double[] power = new double[8];
    private final double[] accent = new double[8];
    private int tick;
    private double clock;
    private double phase;
    private double beatAge;
    private double energy;
    private double energyStart;
    private int energyAge;
    private boolean powered;
    private boolean flying;
    private boolean water;
    private int hold;
    private double progress = 1;
    private double lean;
    private double pitch;
    private double pace;
    private double brakePace;
    private double residualLift;
    private int residualAge = 4;
    private int braking = 100;
    private int liftAge = 100;
    private int settleAge = 100;
    private double influence;
    private double powerStart;
    private int powerAge;
    private Frame previous;
    private Frame current;

    private record Frame(double time, double phase, double energy, double[] open, double influence,
                         double lean, double pace, double pitch, double extra, double brake, double tail) {
    }

    FlightAnimation(boolean fire, Input input, double time) {
        this.fire = fire;
        clock = time;
        phase = time % 100;
        flying = input.flying;
        powered = flying && input.powered;
        pace = input.pace;
        pitch = flying ? input.pitch : 0;
        influence = flying ? 1 : 0;
        java.util.Arrays.fill(open, influence);
        energy = powered ? 1 : 0;
        java.util.Arrays.fill(power, energy);
        powerAge = energyAge = 100;
        beatAge = 100 + time % 1200;
        previous = current = frame();
    }

    private static double unit(double v) {
        return Math.clamp(v, 0, 1);
    }

    private static double smooth(double x) {
        double t = unit(x);
        return t * t * (3 - 2 * t);
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private void begin(boolean glide, boolean splash) {
        System.arraycopy(open, 0, from, 0, open.length);
        residualLift = current.extra;
        residualAge = 0;
        flying = glide;
        water = splash;
        progress = 0;
        hold = 0;
        braking = liftAge = settleAge = 100;
    }

    void advance(Input input) {
        previous = current;
        tick++;
        clock++;
        boolean edge = input.flying != flying;
        if (edge || input.water && !water && (progress < 1 || hold > 0)) {
            begin(input.flying, input.water);
            if (!flying && input.ground && !water && edge) {
                brakePace = pace;
                braking = 0;
                hold = 4;
            }
        }
        if (flying) {
            pace = input.pace;
        }
        lean = mix(lean, flying ? input.turn : 0, .30);
        if (pitch > 15 && input.pitch <= 15 && flying && liftAge >= 6) {
            liftAge = 0;
        }
        pitch = mix(pitch, flying ? input.pitch : 0, .5);
        if (hold > 0) {
            hold--;
        } else if (progress < 1) {
            double duration = flying ? 10 : water ? 6 : input.sprint ? 10 : 16 - 4 * unit(input.walk);
            progress = Math.min(1, progress + 1 / duration + 1e-12);
            for (int i = 0; i < open.length; i++) {
                double t = unit(((flying ? progress : 1 - progress) - START[i]) / (END[i] - START[i]));
                open[i] = flying ? mix(from[i], 1, t) : from[i] * t;
            }
            if (progress == 1) {
                if (flying) {
                    liftAge = 0;
                } else if (!water) {
                    settleAge = 0;
                }
            }
        }
        double target = flying ? 1 : 0;
        double step = water ? 1.0 / 6 : .1;
        influence += Math.clamp(target - influence, -step, step);
        if (progress == 1) {
            influence = target;
        }
        advancePower(input.powered && flying);
        residualAge = Math.min(4, residualAge + 1);
        current = frame();
        braking = Math.min(100, braking + 1);
        liftAge = Math.min(100, liftAge + 1);
        settleAge = Math.min(100, settleAge + 1);
    }

    private void advancePower(boolean active) {
        int last = (tick - 1) & 7;
        if (active != powered) {
            powered = active;
            energyStart = energy;
            powerStart = power[last];
            energyAge = powerAge = 0;
            if (active && powerStart == 0 && delayed(power, 6) == 0) {
                beatAge = 0;
            }
        }
        double lastEnergy = energy;
        energy = mix(energyStart, powered ? 1 : 0, smooth(++energyAge / (powered ? 5.0 : 12.0)));
        phase += 1 + (lastEnergy + energy) * .5;
        beatAge++;
        power[tick & 7] = mix(powerStart, powered ? 1 : 0, smooth(++powerAge / (powered ? 2.5 : 7)));
        accent[tick & 7] = 1 - smooth((beatAge - 3) / period());
    }

    private Frame frame() {
        double brake = Math.sin(Math.PI * unit(braking / 9.0));
        double extra = brake * mix(4, 18, brakePace) + 5 * Math.sin(Math.PI * unit(liftAge / 6.0));
        extra += residualLift * (1 - smooth(residualAge / 4.0));
        double tail = Math.sin(Math.PI * unit(settleAge / 8.0));
        return new Frame(clock, phase, energy, open.clone(), influence, lean, pace, pitch, extra, brake, tail);
    }

    private double period() {
        return 20 / (fire ? 1.25 : 1.50);
    }

    private double delayed(double[] data, double delay) {
        int whole = (int) delay;
        return mix(data[(tick - whole) & 7], data[(tick - whole - 1) & 7], delay - whole);
    }

    private double beatPhase(double age) {
        double wave = (age - 2.5) / period() + .6 + (fire ? .042 : .035) * Math.sin(age * .068);
        return wave - Math.floor(wave);
    }

    private double swing(double delay) {
        double ph = beatPhase(beatAge - delay);
        return ph < .6 ? mix(-25, 35, smooth(ph / .6)) : mix(35, -25, smooth((ph - .6) / .4));
    }

    private double strength(double delay, double down) {
        return delayed(power, delay) * (1 + .13 * delayed(accent, delay))
                * (1 - .6 * smooth(down / 85)) * (fire ? .95 : .9 * .93);
    }

    private double stroke(double delay, double down) {
        return swing(delay) * strength(delay, down);
    }

    private double scoop(double delay, double down) {
        return (fire ? .125 : .15) * unit(strength(delay, down) * smooth((swing(delay) + 18) / 53));
    }

    private double dive(double angle) {
        if (angle <= 15) return 0;
        if (angle <= 30) return mix(0, fire ? .05 : .06, (angle - 15) / 15);
        if (angle <= 45) return mix(fire ? .05 : .06, fire ? .12 : .14, (angle - 30) / 15);
        if (angle <= 60) return mix(fire ? .12 : .14, fire ? .20 : .24, (angle - 45) / 15);
        return mix(fire ? .20 : .24, fire ? .30 : .35, unit((angle - 60) / 20));
    }

    Sample sample(double partial, double hop) {
        double t = previous == current ? 1 : unit(partial);
        double pulse = .925 + .075 * Math.sin(TAU * mix(previous.phase, current.phase, t) / 100);
        // Reserve the actual beat for the later energy pass. Neither value affects tint here.
        double beat = beatPhase(beatAge - (1 - t));
        double highlight = .05 * delayed(power, 1 - t) * smooth((swing(1 - t) - 17) / 18);
        return new Sample(side(1, t, hop), side(-1, t, hop), mix(previous.energy, current.energy, t),
                pulse, fire, beat, highlight);
    }

    private Side side(int side, double t, double hop) {
        double time = mix(previous.time, current.time, t);
        double flight = mix(previous.influence, current.influence, t);
        double pitchNow = mix(previous.pitch, current.pitch, t);
        double down = Math.max(0, pitchNow);
        double leanNow = mix(previous.lean, current.lean, t) * flight;
        double inner = side * leanNow;
        double speed = mix(previous.pace, current.pace, t);
        double brake = mix(previous.brake, current.brake, t);
        double tail = mix(previous.tail, current.tail, t);
        double extra = mix(previous.extra, current.extra, t) + 6 * unit(-pitchNow / 40) * flight - 2 * tail;
        double[] fold = new double[6];
        double[] angles = new double[7];
        for (int i = 0; i < angles.length; i++) {
            double delta = i * .5;
            double delay = delta + 1 - t;
            double age = beatAge - delay;
            double prep = age > 0 && age < 2.5 ? 5 * Math.sin(Math.PI * age / 2.5) : 0;
            double swing = mix(stroke(delay, down), stroke(delay + .55, down), .48) + prep;
            double wobble = (fire ? 1.2 : 1.9) * Math.sin((time - delta) * .13) * flight;
            // In the vanilla glide rotation positive local Z lifts the wing. Lower the inside.
            angles[i] = swing * Math.min(1, flight * 2) * (1 - inner * .075) + extra + wobble - inner * 11;
            if (i < fold.length) {
                double value = mix(previous.open[i], current.open[i], t);
                double tuck = dive(down) + Math.max(0, inner) * .075 + scoop(delay, down);
                fold[i] = unit(Math.min(1 - value, 1 - hop) + value * tuck * (1 - .8 * brake));
            }
        }
        return new Side(fold, angles, Math.min(23, speed * speed * 9 + down * .255) * flight,
                stroke(4.5 + 1 - t, down) * Math.min(1, flight * 2) / 35, inner, time, flight, 1.6 * tail);
    }
}
