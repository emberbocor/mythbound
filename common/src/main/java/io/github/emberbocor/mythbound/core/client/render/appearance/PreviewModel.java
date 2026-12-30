package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.Optional;

import org.jetbrains.annotations.Nullable;

import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearances;
import io.github.emberbocor.mythbound.core.config.ClientConfig;
import io.github.emberbocor.mythbound.core.network.AppearancePayload.Form;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/** A wizard candidate is local. The character screen only accepts the owner's installed snapshot. */
public final class PreviewModel {
    public enum Mode { WIZARD, CHARACTER }

    private final Mode mode;
    private Optional<Form> form = Optional.empty();
    private boolean visible;
    private @Nullable PreviewMotion motion;
    private long lastSample;
    private PreviewWings wings = new PreviewWings();

    public PreviewWings wings() {
        return wings;
    }

    public void fold() {
        wings = new PreviewWings();
        motion = null;
    }

    private Optional<OriginAppearances.Selection> selection() {
        return form.filter(ignored -> visible)
                .flatMap(key -> OriginAppearances.INSTANCE.select(key.origin(), key.evolution()));
    }

    public boolean canSpread() {
        return selection().filter(value -> value.evolution().isPresent() && value.wings().isPresent()).isPresent();
    }

    public boolean infernal() {
        return form.flatMap(Form::evolution).filter("infernal"::equals).isPresent();
    }

    public PreviewModel(Mode mode) {
        this.mode = mode;
    }

    /** Report an actual form change, never a temporary absence of permission. */
    public boolean select(LocalPlayer player, @Nullable Identifier candidate, Optional<String> evolution) {
        Optional<Form> next;
        if (mode == Mode.WIZARD) {
            next = Optional.ofNullable(candidate).map(id -> new Form(id, evolution));
            visible = true;
        } else {
            var snapshot = AppearanceState.preview();
            visible = snapshot.isPresent() && snapshot.get().enabled() && !player.isInvisible() && !player.isSpectator();
            next = snapshot.flatMap(value -> value.form());
            if (next.isEmpty()) {
                visible = false;
                if (motion != null) fold();
                return false;
            }
        }
        if (form.equals(next)) return false;
        boolean changed = form.isPresent() && (mode == Mode.CHARACTER
                || !form.map(Form::origin).equals(next.map(Form::origin)));
        form = next;
        fold();
        return changed;
    }

    public AvatarRenderState extract(LocalPlayer player, float yaw, long time) {
        var settings = ClientConfig.appearance();
        // Resolve the active resource generation on every extraction, including after a reload.
        var look = selection()
                .map(selection -> new AppearanceState.Visible(selection, settings.emissiveDetailsYou(),
                        settings.hideCapeWithWingsYou())).orElse(null);
        WingMotion.Pose pose = null;
        if (look != null && look.selection().evolution().isPresent()) {
            if (motion == null || time - lastSample > 5000) {
                boolean fire = look.selection().evolution().filter("infernal"::equals).isPresent();
                motion = new PreviewMotion(fire, time / 50, ClientConfig.animation());
            }
            lastSample = time;
            pose = motion.sample(time, ClientConfig.animation(), wings, look.emissiveDetails());
        } else {
            motion = null;
        }
        return new PreviewAvatar(player, mode == Mode.CHARACTER, yaw, time / 50.0F, look, pose, canSpread() && wings.inspecting(time));
    }
}
