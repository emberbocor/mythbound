package io.github.emberbocor.mythbound.core.client.render.appearance;

import com.mojang.blaze3d.vertex.PoseStack;

import io.github.emberbocor.mythbound.core.client.appearance.AppearanceState;
import io.github.emberbocor.mythbound.core.client.appearance.OriginAppearance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.EntityType;

public final class OriginAppearanceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private final DraconianHorns horns;

    public OriginAppearanceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models) {
        super(parent);
        horns = new DraconianHorns(models.bakeLayer(DraconianHorns.LAYER));
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
        var level = Minecraft.getInstance().level;
        if (level == null || state.entityType != EntityType.PLAYER || state.isInvisible || state.isSpectator
                || !(level.getEntity(state.id) instanceof AbstractClientPlayer player)) {
            return;
        }
        var visible = AppearanceState.visible(player);
        if (visible.isEmpty()) {
            return;
        }
        var selection = visible.get().selection();
        if (selection.model() != OriginAppearance.Model.DRACONIAN || !selection.base()) {
            return;
        }
        var texture = selection.form().horns().texture();
        collector.submitModel(horns, state, pose, RenderTypes.entityCutout(texture), light,
                LivingEntityRenderer.getOverlayCoords(state, 0.0F), state.outlineColor, null);
    }
}
