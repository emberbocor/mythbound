package io.github.emberbocor.mythbound.core.client.render.appearance;

/** One screen's reversible inspection. Times are milliseconds on the active preview clock. */
public final class PreviewWings {
    private boolean spread;
    private double from;
    private long start = -1;
    private long duration = 1;
    private long beat = -1;
    private long interrupted = -1;

    public boolean spread() {
        return spread;
    }

    public boolean inspecting(long now) {
        return spread || now < end();
    }

    public long end() {
        return start + duration;
    }

    public long returnStart() {
        return start + Math.round(duration * .7);
    }

    private static double smooth(double v) {
        double t = Math.clamp(v, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public double opening(long now) {
        double t = smooth((now - start) / (double) duration);
        return from + ((spread ? 1 : 0) - from) * t;
    }

    public void toggle(long now) {
        from = opening(now);
        if (spread && now >= end()) {
            beat = end();
            interrupted = now;
        }
        spread = !spread;
        start = now + (spread ? 50 : 0);
        duration = Math.max(40, Math.round(spread ? (1 - from) * 500 : from * 800));
    }

    // An interrupted stroke decays from its actual phase. A reversal cannot replay it.
    double age(long now) {
        if (spread && now >= end()) return now - end();
        return beat >= 0 && now >= interrupted && now - interrupted < 100 ? interrupted - beat : -1;
    }

    double weight(long now) {
        if (spread && now >= end()) return 1;
        return !inspecting(now) || interrupted < 0 ? 0 : 1 - smooth((now - interrupted) / 100.0);
    }
}
