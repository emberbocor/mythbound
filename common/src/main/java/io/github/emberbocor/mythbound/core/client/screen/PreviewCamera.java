package io.github.emberbocor.mythbound.core.client.screen;

/** Only active time advances. Angles are in degrees, zoom in percentage points. */
final class PreviewCamera {
    private long previous;
    private boolean running;
    private long time;
    private long resume = 1000;
    private long zoomStart = -2000;
    private double yaw = 20;
    private double pitch;
    private double releasePitch;
    private double startZoom = 100;
    private int target = 100;
    private double wheel;
    private boolean pressed;
    private boolean dragged;
    private double anchorX;
    private double anchorY;
    private double startYaw;
    private double startPitch;

    long time() {
        return time;
    }

    double yaw() {
        return yaw;
    }

    double pitch() {
        return pitch;
    }

    int target() {
        return target;
    }

    boolean pressed() {
        return pressed;
    }

    void pause() {
        if (pressed) release();
        running = false;
    }

    void update(long now) {
        if (running) {
            long dt = Math.max(0, now - previous);
            time += dt;
            if (!pressed && time >= resume) {
                // Decreasing view yaw preserves the original increasing vanilla body rotation.
                yaw = (yaw - Math.min(dt, time - resume) / 25.0) % 360;
                pitch = releasePitch * smooth(1 - (time - resume) / 400.0);
            }
        }
        previous = now;
        running = true;
    }

    private static double smooth(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    double zoom() {
        return startZoom + (target - startZoom) * smooth((time - zoomStart) / 150.0);
    }

    boolean showZoom() {
        return time - zoomStart < 2000;
    }

    void zoomBy(int steps) {
        int next = steps == 0 ? 100 : Math.clamp(target + 10L * steps, 30, 200);
        if (target != next) {
            startZoom = zoom();
            target = next;
            zoomStart = time;
        }
        if (steps == 0) wheel = 0;
    }

    void scroll(double delta) {
        if (wheel * delta < 0) wheel = 0;
        wheel += delta;
        int steps = (int) (wheel + Math.copySign(1e-9, wheel));
        if (steps != 0) {
            wheel -= steps;
            zoomBy(steps);
        }
    }

    void press(double x, double y) {
        pressed = true;
        dragged = false;
        anchorX = x;
        anchorY = y;
        startYaw = yaw;
        startPitch = pitch;
    }

    void drag(double x, double y, int width, int height) {
        if (!pressed) return;
        dragged |= x != anchorX || y != anchorY;
        yaw = (startYaw + 360 * (x - anchorX) / width) % 360;
        pitch = Math.clamp(startPitch + 100 * (y - anchorY) / height, -35, 35);
    }

    void release() {
        if (pressed && dragged) delay();
        pressed = false;
    }

    void rotate(int horizontal, int vertical) {
        pressed = false;
        yaw = (yaw + horizontal * 10) % 360;
        pitch = Math.clamp(pitch + vertical * 5, -35, 35);
        delay();
    }

    private void delay() {
        resume = time + 3000;
        releasePitch = pitch;
    }
}
