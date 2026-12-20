package io.github.emberbocor.mythbound.core.client.render.appearance;

/** Tick-local motion in body space. Distances are model units, rotations are degrees. */
final class GroundMotion {
    enum Mode { DEAD, SLEEP, RIDE, GLIDE, SWIM, CRAWL, CREATIVE, CLIMB, WADE, LEVITATE, SLOW, WALK, AIR }

    record Input(Mode mode, double speed, double vertical, double forward, double strafe, double yaw,
                 double gait, double stride, boolean sprint, boolean sneak, boolean rising, int hurt, boolean busy) {
    }

    record Wing(double opening, double lift, double depth, double pitch, double yaw, double roll,
                double wrist, double finger, double flutter) {
        static final Wing STILL = new Wing(0, 0, 0, 0, 0, 0, 0, 0, 0);

        Wing blend(Wing target, double t) {
            if (t <= 0) return this;
            if (t >= 1) return target;
            return new Wing(mix(opening, target.opening, t), mix(lift, target.lift, t),
                    mix(depth, target.depth, t), mix(pitch, target.pitch, t), mix(yaw, target.yaw, t),
                    mix(roll, target.roll, t), mix(wrist, target.wrist, t), mix(finger, target.finger, t),
                    mix(flutter, target.flutter, t));
        }
    }

    record Pose(Wing left, Wing right) {
        Pose blend(Pose next, double t) {
            return new Pose(left.blend(next.left, t), right.blend(next.right, t));
        }
    }

    private final double period;
    private final double seed;
    private final double[] steps = new double[4];
    private Input last;
    private Pose previous;
    private Pose current;
    private Pose from;
    private double transition = 1;
    private int duration = 1;
    private double clock;
    private double breathPhase;
    private double sneak;
    private double sprint;
    private double reverse;
    private double strafe;
    private double acceleration;
    private double turn;
    private double jump;
    private double falling;
    private double impact;
    private double slip;
    private int tick;
    private int idle;
    private int sequence;
    private int wait;
    private int adjustAge = 33;
    private int damageAge = 12;
    private int impactAge = 8;
    private int slipAge = 5;
    private boolean jumping;

    GroundMotion(boolean fire, double offset, double time, Input initial) {
        this(fire, offset, time, initial, AnimationDetail.FULL);
    }

    private AnimationDetail detail;

    GroundMotion(boolean fire, double offset, double time, Input initial, AnimationDetail quality) {
        detail = quality;
        period = fire ? 90 : 80;
        seed = offset;
        clock = time;
        last = initial;
        breathPhase = offset + time % period / period;
        wait = idleDelay();
        sneak = initial.sneak ? 1 : 0;
        sprint = sprintTarget(initial);
        reverse = unit(-initial.forward / .2);
        strafe = signed(initial.strafe / .2);
        java.util.Arrays.fill(steps, step(initial));
        previous = current = from = pose(initial);
    }

    private int idleDelay() {
        // A new deterministic interval after each stretch, independent of frame rate.
        return 300 + (int) (301 * ((seed + sequence * .61803398875) % 1));
    }

    private static double mix(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double unit(double v) {
        return Math.clamp(v, 0, 1);
    }

    private static double signed(double v) {
        return Math.clamp(v, -1, 1);
    }

    private static double ease(double t) {
        t = unit(t);
        return t * t * (3 - 2 * t);
    }

    private static double impulse(int age, int length) {
        return age >= length ? 0 : Math.sin(Math.PI * age / length);
    }

    private static double sprintTarget(Input input) {
        return input.sprint && (input.mode == Mode.WALK || input.mode == Mode.AIR)
                ? unit(input.speed / .28) : 0;
    }

    private double step(Input input) {
        if (input.mode != Mode.WALK && input.mode != Mode.WADE && input.mode != Mode.CRAWL) return 0;
        double drag = input.mode == Mode.WADE ? .7 : input.mode == Mode.CRAWL ? .35 : 1;
        return Math.sin(input.stride) * unit(input.gait) * drag * (1 - .58 * sneak);
    }

    private static int duration(Mode mode) {
        return switch (mode) {
            case SLEEP -> 20;
            case SWIM, CRAWL, RIDE -> 6;
            case AIR, DEAD -> 2;
            default -> 4;
        };
    }

    void advance(Input input) {
        advance(input, AnimationDetail.FULL);
    }

    void advance(Input input, AnimationDetail quality) {
        detail = quality;
        previous = current;
        tick++;
        clock++;
        Mode mode = input.mode;
        boolean walking = mode == Mode.WALK;
        if (mode != last.mode) {
            from = current;
            duration = mode == Mode.DEAD || mode == Mode.AIR ? 2 : Math.max(duration(mode), duration(last.mode));
            if (mode == Mode.GLIDE) duration = 10;
            transition = 0;
        }
        transition = Math.min(1, transition + 1.0 / duration);
        breathPhase = (breathPhase + (mode == Mode.SLEEP ? .6 : 1) / period) % 1;
        sneak = unit(sneak + (input.sneak ? 1 : -1) / 3.0);
        sprint = mix(sprint, sprintTarget(input), .45);
        reverse = mix(reverse, walking ? unit(-input.forward / .2) : 0, .45);
        strafe = mix(strafe, walking ? signed(input.strafe / .2) : 0, .45);
        acceleration = mix(acceleration, mode == Mode.RIDE && last.mode == Mode.RIDE
                ? signed((input.speed - last.speed) / .12) : 0, .4);
        turn = mode == Mode.WALK || mode == Mode.RIDE ? signed((input.yaw + last.yaw) / 12) : 0;
        steps[tick & 3] = step(input);

        boolean still = detail.full() > 0 && walking && !input.busy && !input.sneak && input.hurt == 0
                && input.speed < .001 && Math.abs(input.yaw) < .1 && Math.abs(input.vertical) < .001;
        idle = still ? idle + 1 : 0;
        if (idle >= wait) {
            adjustAge = 0;
            idle = 0;
            sequence++;
            wait = idleDelay();
        }
        if (!still && adjustAge < 33) {
            adjustAge = Math.max(adjustAge, 33 - adjustAge);
        }
        adjustAge = Math.min(33, adjustAge + (still ? 1 : 3));

        if (detail.full() > 0 && input.hurt > last.hurt && damageAge >= 10 && mode != Mode.DEAD && mode != Mode.GLIDE) {
            damageAge = 0;
        }
        damageAge = Math.min(12, damageAge + 1);
        if (walking && last.mode == Mode.WALK && last.speed - input.speed > .12) {
            slipAge = 0;
            slip = unit((last.speed - input.speed) / .28);
        }
        slipAge = Math.min(5, slipAge + 1);
        if (mode == Mode.AIR && last.mode == Mode.WALK && input.rising && input.vertical > .12) {
            jumping = true;
        }
        if (walking && last.mode == Mode.AIR && falling > .08) {
            impact = unit(falling / .95);
            impactAge = 0;
        }
        impactAge = Math.min(8, impactAge + 1);
        if (mode != Mode.AIR) jumping = false;
        falling = mode == Mode.AIR ? Math.max(0, -input.vertical) : 0;
        double target = jumping ? .2 * ease(1 - Math.abs(input.vertical - .045) / .4) : 0;
        jump += Math.clamp(target - jump, -.055, .055);
        current = from.blend(pose(input), ease(transition));
        last = input;
    }

    private Pose pose(Input input) {
        if (input.mode == Mode.GLIDE || input.mode == Mode.DEAD) return new Pose(Wing.STILL, Wing.STILL);
        return new Pose(wing(input, 1), wing(input, -1));
    }

    private Wing wing(Input input, int side) {
        Mode mode = input.mode;
        boolean walk = mode == Mode.WALK || mode == Mode.WADE;
        double sleep = mode == Mode.SLEEP ? 1 : 0;
        double ride = mode == Mode.RIDE ? 1 : 0;
        double climb = mode == Mode.CLIMB ? 1 : 0;
        double flat = mode == Mode.CRAWL || mode == Mode.SWIM ? 1 : 0;
        double water = mode == Mode.SWIM || mode == Mode.WADE ? 1 : 0;
        double crouch = walk ? ease(sneak) : 0;
        double breath = detail.responsive() == 0 ? 0 : detail.responsive() * Math.sin(2 * Math.PI * breathPhase) * (1 - .65 * sleep)
                * (1 - .77 * unit(input.gait)) * (1 - flat);
        double stretch = (sequence + (int) (seed * 3)) % 3 == (side > 0 ? 0 : 1)
                ? 0 : detail.full() * impulse(adjustAge, 33);
        double step = detail.near() * steps[tick & 3] * side;
        double finger = detail.flex() * steps[(tick - 1) & 3] * side;
        double tip = detail.flex() * steps[(tick - 2) & 3] * side;
        double stop = detail.flex() * impulse(slipAge, 5) * slip;
        double land = detail.flex() * impulse(impactAge, 8) * impact;
        double hurt = detail.full() * impulse(damageAge, 7);
        double hover = mode == Mode.CREATIVE ? 1 : 0;
        double slow = mode == Mode.SLOW ? 1 : 0;
        double drift = mode == Mode.AIR || slow > 0 ? unit(-input.vertical / .6) : 0;
        double opening = switch (mode) {
            case CREATIVE -> .30 + .05 * detail.near() * Math.sin(clock * .1);
            case LEVITATE -> .14;
            case SLOW -> .15 + .05 * drift + .05 * (.5 + .5 * detail.near() * Math.sin(clock * .12));
            case SLEEP -> .22;
            default -> Math.max(jump, .1 * stretch);
        };
        double lift = .10 * breath + .19 * step + .26 * sprint - 1.8 * crouch
                - .85 * sleep + .55 * ride + .56 * climb - .42 * land + .23 * stretch + .24 * hover;
        double bank = 1.6 * strafe + .8 * ride * turn;
        double sweep = 2.8 * sprint + 1.4 * reverse + 2 * crouch + 1.6 * climb
                + 2.1 * ride - 13 * sleep - 2.5 * stretch;
        double tuck = 4 * sprint + 2 * reverse + 3 * crouch + 3 * climb + 4 * ride + 5 * flat;
        double wrist = 1.5 * breath + .75 * (detail.flex() * step + finger) - 3.6 * hurt + 4.2 * stretch;
        double end = 1.5 * finger - 3.6 * hurt + 1.35 * ride * acceleration * detail.flex() - (ride > 0 ? 2 : 6) * turn * side * detail.flex();
        double flutter = .15 * breath + .09 * (finger + tip) + .20 * drift * detail.flex()
                + (water == 0 || detail.flex() == 0 ? 0 : .16 * water * Math.sin(clock * .14) * detail.flex());
        return new Wing(opening, lift, .32 * flat - .06 * sleep, -9 * flat - 2 * sprint - 4 * stop - 3 * land,
                -side * tuck, bank + side * sweep, wrist, end, flutter);
    }

    Pose sample(double partial) {
        return previous.blend(current, unit(partial));
    }
}
