package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.Set;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelPart;

/** One closed pair. Each split replaces a single mask triangle with three coplanar pieces. */
final class HornMesh extends ModelPart.Cube {
    private static final float MASK_BOUNDARY = 57.0F / 64;
    private final float[] vertices;
    private final int[] faces;
    private final int[] splits;
    private final Vector3f[] normals;
    private final Vector3f position = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private float offset;
    private boolean emissive;
    private boolean boost;
    private int crackColor;

    HornMesh(float[] vertices, int[] faces, int[] splits) {
        super(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 64, 64, Set.of());
        this.vertices = vertices;
        this.faces = faces;
        this.splits = splits;
        normals = new Vector3f[faces.length / 3];
        for (int i = 0; i < faces.length; i += 3) {
            Vector3f a = point(faces[i]);
            normals[i / 3] = point(faces[i + 1]).sub(a).cross(point(faces[i + 2]).sub(a)).normalize();
        }
    }

    private Vector3f point(int index) {
        int k = index * 5;
        return new Vector3f(vertices[k], vertices[k + 1], vertices[k + 2]);
    }

    void prepare(boolean helmet, boolean mask, boolean extra, int tint) {
        offset = helmet ? 0.38F : 0;
        emissive = mask;
        boost = extra;
        crackColor = tint;
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        int split = 0;
        for (int i = 0; i < normals.length; i++) {
            pose.transformNormal(normals[i], normal);
            if (emissive && split < splits.length && splits[split] == i) {
                for (int k = 1; k < 10; k += 3) {
                    triangle(pose, buffer, light, overlay, color, splits, split + k);
                }
                split += 10;
            } else {
                triangle(pose, buffer, light, overlay, color, faces, i * 3);
            }
        }
    }

    private void triangle(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color,
                          int[] indices, int start) {
        // Mask pieces never straddle row 57. The shared edge belongs to both adjoining regions.
        if (emissive && (v(indices[start]) < MASK_BOUNDARY || v(indices[start + 1]) < MASK_BOUNDARY
                || v(indices[start + 2]) < MASK_BOUNDARY)) {
            color = crackColor;
        } else if (boost) {
            return;
        }
        for (int corner = 0; corner < 4; corner++) {
            int k = 5 * indices[start + Math.min(corner, 2)];
            float x = vertices[k];
            pose.pose().transformPosition(position.set(x + Math.copySign(offset, x), vertices[k + 1], vertices[k + 2]).mul(1 / 16F));
            buffer.addVertex(position.x, position.y, position.z, color, vertices[k + 3], vertices[k + 4],
                    overlay, light, normal.x, normal.y, normal.z);
        }
    }

    private float v(int index) {
        return vertices[5 * index + 4];
    }
}
