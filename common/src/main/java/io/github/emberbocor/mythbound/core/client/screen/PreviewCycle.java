package io.github.emberbocor.mythbound.core.client.screen;

import java.util.List;

import org.jetbrains.annotations.Nullable;

/** The midpoint is the deadline. Fade time is part of the nine seconds. */
final class PreviewCycle {
    static final String BASE = "";
    private static final long PERIOD = 9000;
    private static final long FADE = 200;
    private List<String> order = List.of(BASE);
    private String current = BASE;
    private @Nullable String locked;
    private long deadline = PERIOD + 1000;
    private long switched = -FADE;
    private boolean holding;
    private long revision;

    long revision() {
        return revision;
    }

    String current() {
        return current;
    }

    boolean cycling() {
        return locked == null && order.size() > 1;
    }

    void configure(long now, List<String> forms, @Nullable String lock) {
        // Leaving Evolution commits its resolved selection even if no frame reached the midpoint.
        if (lock == null && locked != null && forms.contains(locked) && !locked.equals(current)) {
            change(locked, now - FADE);
        }
        if (!order.equals(forms)) {
            if (order.size() == 1 && forms.size() > 1) deadline = Math.max(1000, now) + PERIOD;
            order = forms;
            if (!forms.contains(current)) {
                change(lock != null && forms.contains(lock) ? lock : BASE, now - FADE);
                deadline = now + PERIOD;
            }
        }
        if (java.util.Objects.equals(lock, locked)) return;
        // Retarget the outgoing half without flashing back to full opacity on a rapid branch click.
        boolean retarget = lock != null && !lock.equals(current) && locked != null && !locked.equals(current)
                && now < deadline;
        locked = lock;
        if (!retarget) {
            switched = now - FADE;
            deadline = now + (lock == null ? PERIOD : FADE);
        }
    }

    private void change(String form, long at) {
        current = form;
        switched = at;
        revision++;
    }

    void advance(long now) {
        if (now < deadline) return;
        if (locked != null) {
            if (!locked.equals(current)) change(locked, deadline);
        } else if (cycling() && !holding) {
            long count = 1 + (now - deadline) / PERIOD;
            int index = (int) ((order.indexOf(current) + count) % order.size());
            deadline += count * PERIOD;
            change(order.get(index), deadline - PERIOD);
        }
    }

    void interact(long now, boolean pressed) {
        holding = pressed;
        // A branch selection is explicit. Never detach a locked preview from its detail card.
        if (locked == null) {
            switched = now - FADE;
            deadline = now + PERIOD;
        }
    }

    double progress(long now) {
        return holding ? 1 : Math.clamp((deadline - now) / (double) PERIOD, 0, 1);
    }

    double opacity(long now) {
        if (now - switched < FADE) return Math.clamp((now - switched) / (double) FADE, 0, 1);
        if (cycling() && !holding || locked != null && !locked.equals(current)) {
            return Math.clamp((deadline - now) / (double) FADE, 0, 1);
        }
        return 1;
    }
}
