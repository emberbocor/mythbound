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

    public PreviewModel(Mode mode) {
        this.mode = mode;
    }

    /** Report an actual form change, never a temporary absence of permission. */
    public boolean select(LocalPlayer player, @Nullable Identifier candidate) {
        Optional<Form> next;
        if (mode == Mode.WIZARD) {
            next = Optional.ofNullable(candidate).map(id -> new Form(id, Optional.empty()));
            visible = true;
        } else {
            var snapshot = AppearanceState.preview();
            visible = snapshot.isPresent() && snapshot.get().enabled() && !player.isInvisible() && !player.isSpectator();
            next = snapshot.flatMap(value -> value.form());
            if (next.isEmpty()) {
                visible = false;
                return false;
            }
        }
        if (form.equals(next)) return false;
        boolean changed = form.isPresent();
        form = next;
        motion = null;
        return changed;
    }

    public AvatarRenderState extract(LocalPlayer player, float yaw, long time) {
        var settings = ClientConfig.appearance();
        // Resolve the active resource generation on every extraction, including after a reload.
        var look = form.filter(ignored -> visible)
                .flatMap(key -> OriginAppearances.INSTANCE.select(key.origin(), key.evolution()))
                .map(selection -> new AppearanceState.Visible(selection, settings.emissiveDetailsYou(),
                        settings.hideCapeWithWingsYou())).orElse(null);
        WingMotion.Pose pose = null;
        if (look != null && look.selection().evolution().isPresent()) {
            if (motion == null) {
                boolean fire = look.selection().evolution().filter("infernal"::equals).isPresent();
                motion = new PreviewMotion(fire, time / 50, ClientConfig.animation());
            }
            pose = motion.sample(time, ClientConfig.animation());
        } else {
            motion = null;
        }
        return new PreviewAvatar(player, mode == Mode.CHARACTER, yaw, time / 50.0F, look, pose);
    }
}
