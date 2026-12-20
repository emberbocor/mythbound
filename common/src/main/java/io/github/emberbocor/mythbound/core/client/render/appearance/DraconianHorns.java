package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.List;
import java.util.Map;

import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** The empty player rig supplies vanilla head animation. */
public final class DraconianHorns extends Model<DraconianHorns.Draw> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mythbound.id("draconian_horns"), "main");

    public static final ModelLayerLocation INFERNAL_LAYER = new ModelLayerLocation(Mythbound.id("infernal_horns"), "main");
    public static final ModelLayerLocation VOIDSCALE_LAYER = new ModelLayerLocation(Mythbound.id("voidscale_horns"), "main");

    record Draw(AvatarRenderState avatar, boolean emissive, boolean boost, int tint) {
    }

    private final PlayerModel rig;
    private final HornMesh mesh;

    DraconianHorns(ModelPart baked, HornMesh mesh) {
        super(withHorns(baked, mesh), RenderTypes::entityCutoutCull);
        this.mesh = mesh;
        rig = new PlayerModel(root, false);
    }

    private static ModelPart withHorns(ModelPart baked, HornMesh mesh) {
        var head = new ModelPart(List.of(mesh), Map.of("hat", baked.getChild("head").getChild("hat")));
        return new ModelPart(List.of(), Map.of("head", head, "body", baked.getChild("body"),
                "left_arm", baked.getChild("left_arm"), "right_arm", baked.getChild("right_arm"),
                "left_leg", baked.getChild("left_leg"), "right_leg", baked.getChild("right_leg")));
    }

    public static LayerDefinition createLayer() {
        var mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        mesh.getRoot().clearRecursively();
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition infernal() {
        return createLayer();
    }

    public static LayerDefinition voidscale() {
        return createLayer();
    }

    @Override
    public void setupAnim(Draw draw) {
        rig.setupAnim(draw.avatar);
        mesh.prepare(!draw.avatar.headEquipment.isEmpty(), draw.emissive, draw.boost, draw.tint);
    }
}
