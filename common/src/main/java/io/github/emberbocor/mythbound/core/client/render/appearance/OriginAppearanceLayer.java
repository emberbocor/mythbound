package io.github.emberbocor.mythbound.core.client.render.appearance;

import net.minecraft.client.resources.model.EquipmentAssetManager;
import net.minecraft.client.resources.model.EquipmentClientInfo.Layer;
import net.minecraft.client.resources.model.EquipmentClientInfo.LayerType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.jetbrains.annotations.Nullable;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;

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
    private record Evolved(DraconianHorns horns, DragonWings wings) {
    }

    // The client dispatcher supplies the same asset manager for both skins and cape hooks.
    private static EquipmentAssetManager assets;
    private static BiPredicate<ItemStack, List<Layer>> hasTint = OriginAppearanceLayer::vanillaTint;

    public static void setLayerTintCheck(BiPredicate<ItemStack, List<Layer>> check) {
        hasTint = check;
    }
    private final DraconianHorns horns;
    private final Map<String, Evolved> evolutions;

    public OriginAppearanceLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, EntityModelSet models,
                                 EquipmentAssetManager equipment) {
        super(parent);
        assets = equipment;
        horns = new DraconianHorns(models.bakeLayer(DraconianHorns.LAYER), BronzeHornData.create());
        evolutions = Map.of(
                "infernal", new Evolved(new DraconianHorns(models.bakeLayer(DraconianHorns.INFERNAL_LAYER), InfernalHornData.create()),
                        new DragonWings(true)),
                "voidscale", new Evolved(new DraconianHorns(models.bakeLayer(DraconianHorns.VOIDSCALE_LAYER), VoidscaleHornData.create()),
                        new DragonWings(false)));
    }

    private record Look(AbstractClientPlayer player, AppearanceState.Visible visible, boolean wings) {
    }

    // Match the layer color and trim checks of EquipmentLayerRenderer, not GLIDER or the item ID.
    private static boolean renders(ItemStack chest, LayerType type) {
        var equippable = chest.get(DataComponents.EQUIPPABLE);
        if (equippable == null || equippable.assetId().isEmpty()) {
            return false;
        }
        var layers = assets.get(equippable.assetId().get()).getLayers(type);
        return !layers.isEmpty() && (chest.has(DataComponents.TRIM) || hasTint.test(chest, layers));
    }

    private static boolean vanillaTint(ItemStack chest, List<Layer> layers) {
        for (var layer : layers) {
            if (layer.dyeable().isEmpty() || layer.dyeable().get().colorWhenUndyed().isPresent()
                    || DyedItemColor.getOrDefault(chest, 0) != 0) {
                return true;
            }
        }
        return false;
    }

    public static boolean allowCape(AvatarRenderState state) {
        Look look = resolve(state);
        return look == null || !look.wings || !look.visible.hideCapeWithWings();
    }

    private static @Nullable Look resolve(AvatarRenderState state) {
        var level = Minecraft.getInstance().level;
        if (level == null || assets == null || state.entityType != EntityType.PLAYER || state.isInvisible || state.isSpectator
                || !(level.getEntity(state.id) instanceof AbstractClientPlayer player)) {
            return null;
        }
        var visible = AppearanceState.visible(player).orElse(null);
        if (visible == null || visible.selection().model() != OriginAppearance.Model.DRACONIAN) {
            return null;
        }
        var selection = visible.selection();
        boolean wings = selection.evolution().isPresent() && selection.wings().isPresent()
                && !renders(state.chestEquipment, LayerType.WINGS);
        return new Look(player, visible, wings);
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, AvatarRenderState state, float yaw, float pitch) {
        Look look = resolve(state);
        if (look == null) {
            return;
        }
        var selection = look.visible.selection();
        Evolved branch = selection.evolution().map(evolutions::get).orElse(null);
        if (branch == null && selection.evolution().isPresent()) {
            return;
        }
        int overlay = LivingEntityRenderer.getOverlayCoords(state, 0.0F);
        boolean glow = look.visible.emissiveDetails();
        var motion = branch == null ? null : WingMotion.sample(look.player, selection, state);
        boolean boost = glow && motion != null && motion.flight().energy() > 0;
        if (selection.horns().isPresent()) {
            var model = branch == null ? horns : branch.horns();
            collector.submitModel(model, new DraconianHorns.Draw(state, false, false, 0), pose,
                    RenderTypes.entityCutoutCull(selection.horns().get()),
                    light, overlay, state.outlineColor, null);
            if (glow && motion != null && selection.hornMask().isPresent()) {
                collector.order(1).submitModel(model, new DraconianHorns.Draw(state, true, false,
                        motion.flight().tint(false, true)), pose,
                        RenderTypes.entityTranslucentEmissive(selection.hornMask().get(), false),
                        LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
                if (boost) {
                    collector.order(2).submitModel(model,
                            new DraconianHorns.Draw(state, true, true, motion.flight().tint(true, true)), pose,
                            RenderTypes.energySwirl(selection.hornMask().get(), 0, 0),
                            LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
                }
            }
        }
        if (branch != null && motion != null && look.wings) {
            boolean armor = renders(state.chestEquipment, LayerType.HUMANOID);
            var draw = new DragonWings.Draw(state, motion, armor, false, false);
            collector.submitModel(branch.wings(), draw, pose, RenderTypes.entityCutoutCull(selection.wings().get()),
                    light, overlay, state.outlineColor, null);
            if (glow && selection.wingMask().isPresent()) {
                collector.order(1).submitModel(branch.wings(), new DragonWings.Draw(state, motion, armor, true, false), pose,
                        RenderTypes.entityTranslucentEmissive(selection.wingMask().get(), false),
                        LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
                if (boost) {
                    collector.order(2).submitModel(branch.wings(),
                            new DragonWings.Draw(state, motion, armor, true, true), pose,
                            RenderTypes.energySwirl(selection.wingMask().get(), 0, 0),
                            LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0, null);
                }
            }
        }
    }
}
