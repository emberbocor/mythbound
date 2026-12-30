package io.github.emberbocor.mythbound.core.client.appearance;

import java.util.Optional;
import java.util.function.BooleanSupplier;

import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.config.ClientConfig.Appearance;
import io.github.emberbocor.mythbound.core.config.ClientConfig.Quality;

/** The seven device settings and the owner's in-flight request. Never used as renderer input. */
public final class AppearanceSettings {
    public record Local(Appearance options, Quality you, Quality others) {
        public static final Local DEFAULT = new Local(Appearance.DEFAULT, Quality.FULL, Quality.FULL);

        public static Local current() {
            var animation = ClientConfig.animation();
            return new Local(ClientConfig.appearance(), animation.you(), animation.others());
        }

        public boolean save() {
            return ClientConfig.saveAppearance(options, you, others);
        }

        public boolean enabled(int index) {
            return switch (index) {
                case 1 -> options.showAppearanceOthers();
                case 2 -> options.emissiveDetailsYou();
                case 3 -> options.emissiveDetailsOthers();
                case 4 -> options.hideCapeWithWingsYou();
                case 5 -> options.hideCapeWithWingsOthers();
                default -> throw new IllegalArgumentException();
            };
        }

        /** Control indices follow the tab order. Zero belongs to the server. */
        public Local change(int index, int direction) {
            if (index == 6 || index == 7) {
                Quality[] choices = Quality.values();
                Quality current = index == 6 ? you : others;
                Quality next = choices[Math.floorMod(current.ordinal() + (direction < 0 ? -1 : 1), choices.length)];
                return index == 6 ? new Local(options, next, others) : new Local(options, you, next);
            }
            boolean value = direction == 0 ? !enabled(index) : direction > 0;
            return new Local(new Appearance(index == 1 ? value : enabled(1), index == 2 ? value : enabled(2),
                    index == 3 ? value : enabled(3), index == 4 ? value : enabled(4), index == 5 ? value : enabled(5)),
                    you, others);
        }
    }

    public enum Error { NONE, SAVE, CONFIRM, PARTIAL }

    private boolean pending;
    private boolean target;
    private boolean reset;
    private long started;
    private Error error = Error.NONE;
    private long errorUntil;

    public boolean pending() {
        return pending;
    }

    public boolean marked(long now) {
        return pending && now - started >= 250;
    }

    public boolean displayed(boolean confirmed) {
        return pending ? target : confirmed;
    }

    public Error error() {
        return error;
    }

    public void tick(long now) {
        if (pending && now - started >= 5000) {
            failed(started + 5000);
        }
        if (now >= errorUntil) error = Error.NONE;
    }

    public void clear() {
        pending = false;
        error = Error.NONE;
    }

    void confirm(boolean enabled) {
        if (enabled == target) {
            pending = false;
            if (error == Error.CONFIRM || error == Error.PARTIAL) error = Error.NONE;
        }
    }

    private void failed(long now) {
        pending = false;
        error = reset ? Error.PARTIAL : Error.CONFIRM;
        errorUntil = now + 5000;
    }

    boolean request(boolean enabled, boolean afterReset, Optional<Boolean> confirmed, long now, Runnable send) {
        if (pending || confirmed.isEmpty() || confirmed.get() == enabled) return false;
        started = now;
        reset = afterReset;
        target = enabled;
        pending = true;
        try {
            send.run();
            return true;
        } catch (RuntimeException ex) {
            failed(now);
            return false;
        }
    }

    public boolean canReset(Local local, boolean supported, Optional<Boolean> confirmed) {
        return !pending && (!supported || confirmed.isPresent())
                && (!Local.DEFAULT.equals(local) || (supported && !confirmed.orElse(true)));
    }

    public boolean resetDefaults(Local local, boolean supported, Optional<Boolean> confirmed, long now,
                                 BooleanSupplier write, Runnable enableOwner) {
        if (!canReset(local, supported, confirmed)) return false;
        if (!Local.DEFAULT.equals(local) && !save(write, now)) return false;
        if (supported && !confirmed.orElse(true)) enableOwner.run();
        return true;
    }

    public boolean save(BooleanSupplier write, long now) {
        if (!write.getAsBoolean()) {
            error = Error.SAVE;
            errorUntil = now + 5000;
            return false;
        }
        if (error == Error.SAVE) error = Error.NONE;
        return true;
    }
}
