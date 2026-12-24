package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.List;
import java.util.Map;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

final class DragonWings extends Model<DragonWings.Draw> {
    record Draw(AvatarRenderState avatar, WingMotion.Pose motion, boolean armored, boolean glow, EmissionMask mask) {
    }

    private final PlayerModel player;
    private final WingMembrane left;
    private final WingMembrane right;

    DragonWings(boolean fire) {
        this(new WingMembrane(new WingRig(fire), 1), new WingMembrane(new WingRig(fire), -1));
    }

    private DragonWings(WingMembrane left, WingMembrane right) {
        super(root(left, right), RenderTypes::entityCutout);
        this.left = left;
        this.right = right;
        player = new PlayerModel(root, false);
    }

    private static ModelPart root(WingMembrane left, WingMembrane right) {
        var empty = PlayerModel.createMesh(CubeDeformation.NONE, false).getRoot().clearRecursively().bake(128, 128);
        ModelPart body = new ModelPart(List.of(), Map.of("jacket", empty.getChild("body").getChild("jacket"),
                "left_wing", new ModelPart(List.of(left), Map.of()),
                "right_wing", new ModelPart(List.of(right), Map.of())));
        return new ModelPart(List.of(), Map.of("head", empty.getChild("head"), "body", body,
                "left_arm", empty.getChild("left_arm"), "right_arm", empty.getChild("right_arm"),
                "left_leg", empty.getChild("left_leg"), "right_leg", empty.getChild("right_leg")));
    }

    @Override
    public void setupAnim(Draw draw) {
        player.setupAnim(draw.avatar);
        left.prepare(player.body.getChild("left_wing"), draw);
        right.prepare(player.body.getChild("right_wing"), draw);
    }
}
