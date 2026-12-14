package io.github.emberbocor.mythbound.core.client.render.appearance;

import com.mojang.blaze3d.vertex.PoseStack;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/** P6a test layer for player renderers (wide and slim): Draconian horns, tail and, after evolution, wings. */
public final class AppearanceLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier DRACONIAN = Mythbound.id("draconian");
    private static final int FULL_BRIGHT = 0xF000F0;
    private final DraconianModel body;
    private final DraconianWingsModel wings;
    private final EquipmentAssetManager equipmentAssets;

    public AppearanceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models, EquipmentAssetManager equipmentAssets) {
        super(parent);
        body = new DraconianModel(models.bakeLayer(AppearanceModels.DRACONIAN));
        wings = new DraconianWingsModel(models.bakeLayer(AppearanceModels.DRACONIAN_WINGS));
        this.equipmentAssets = equipmentAssets;
    }

    /** Performance test counters (submit time on the render thread). */
    public static long submitNanos;
    public static long submitCount;

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
        long start = System.nanoTime();
        draw(poseStack, collector, lightCoords, state);
        submitNanos += System.nanoTime() - start;
        submitCount++;
    }

    private void draw(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state) {
        if (state.isInvisible) {
            return;
        }
        AppearanceClient.Look look = AppearanceClient.look(state);
        if (look == null || !DRACONIAN.equals(look.origin())) {
            return;
        }
        String variant = look.evolution().isEmpty() ? "base" : look.evolution();
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        collector.submitModel(body, state, poseStack, RenderTypes.entityCutout(texture("draconian_" + variant)), lightCoords, overlay,
                state.outlineColor, null);
        if (look.evolution().isEmpty() || hasWingsEquipment(state.chestEquipment)) {
            return;
        }
        collector.submitModel(wings, state, poseStack, RenderTypes.entityCutout(texture("wings_" + variant)), lightCoords, overlay,
                state.outlineColor, null);
        if (!AppearanceClient.GLOW) {
            return;
        }
        collector.order(1).submitModel(wings, state, poseStack, RenderTypes.eyes(texture("wings_" + variant + "_glow")), FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, state.outlineColor, null);
    }

    private boolean hasWingsEquipment(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && equippable.assetId().isPresent()
                && !equipmentAssets.get(equippable.assetId().get()).getLayers(EquipmentClientInfo.LayerType.WINGS).isEmpty();
    }

    private static Identifier texture(String name) {
        return Mythbound.id("textures/entity/appearance/" + name + ".png");
    }
}
