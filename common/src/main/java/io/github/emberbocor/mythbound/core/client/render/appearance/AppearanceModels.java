package io.github.emberbocor.mythbound.core.client.render.appearance;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;

/** P6a test geometry (rough, flat colours). Parts hang on the vanilla head and body so they follow every pose. */
public final class AppearanceModels {
    public static final ModelLayerLocation DRACONIAN = new ModelLayerLocation(Mythbound.id("draconian"), "main");
    public static final ModelLayerLocation DRACONIAN_WINGS = new ModelLayerLocation(Mythbound.id("draconian"), "wings");
    static final float WING_CHORD = 14.0F;
    static final float WING_SPAN = 22.0F;

    private AppearanceModels() {
    }

    public static LayerDefinition draconian() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = mesh.getRoot().clearRecursively();
        PartDefinition head = root.getChild("head");
        for (int side = -1; side <= 1; side += 2) {
            String name = side < 0 ? "right_horn" : "left_horn";
            CubeListBuilder base = CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 4.0F);
            PartDefinition horn = head.addOrReplaceChild(name, base,
                    PartPose.offsetAndRotation(side * 4.5F, -6.5F, -1.0F, 0.2F, side * 0.3F, 0.0F));
            horn.addOrReplaceChild("tip", CubeListBuilder.create().texOffs(0, 8).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 4.0F),
                    PartPose.offsetAndRotation(0.0F, -0.3F, 3.6F, 0.45F, side * -0.15F, 0.0F));
        }
        PartDefinition body = root.getChild("body");
        PartDefinition tail = body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 16).addBox(-1.5F, -1.5F, 0.0F, 3.0F, 3.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 10.5F, 1.5F, -0.75F, 0.0F, 0.0F));
        PartDefinition mid = tail.addOrReplaceChild("mid", CubeListBuilder.create().texOffs(0, 28).addBox(-1.0F, -1.0F, 0.0F, 2.0F, 2.0F, 6.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 5.5F, 0.3F, 0.0F, 0.0F));
        mid.addOrReplaceChild("end", CubeListBuilder.create().texOffs(0, 38).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 5.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 5.5F, 0.3F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition wings() {
        MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        PartDefinition root = mesh.getRoot().clearRecursively();
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-WING_CHORD, 0.0F, 0.0F, WING_CHORD, WING_SPAN, 1.0F)
                .texOffs(0, 26).addBox(-1.0F, 0.0F, -0.5F, 1.0F, WING_SPAN, 2.0F), PartPose.offset(5.0F, 1.0F, 2.4F));
        body.addOrReplaceChild("right_wing", CubeListBuilder.create().mirror()
                .texOffs(0, 0).addBox(0.0F, 0.0F, 0.0F, WING_CHORD, WING_SPAN, 1.0F)
                .texOffs(0, 26).addBox(0.0F, 0.0F, -0.5F, 1.0F, WING_SPAN, 2.0F), PartPose.offset(-5.0F, 1.0F, 2.4F));
        return LayerDefinition.create(mesh, 64, 64);
    }
}
