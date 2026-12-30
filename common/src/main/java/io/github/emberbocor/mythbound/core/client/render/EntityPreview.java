package io.github.emberbocor.mythbound.core.client.render;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Pass the complete, single-use avatar to the vanilla picture-in-picture renderer. */
public final class EntityPreview {
    private EntityPreview() {
    }

    public static void draw(GuiGraphicsExtractor graphics, AvatarRenderState avatar, float scale, float pitch,
                            int x, int y, int width, int height) {
        // Rotate around the upper torso, 20 model pixels above the soles, including vanilla's avatar scale.
        Quaternionf tilt = new Quaternionf().rotationX((float) Math.toRadians(-pitch));
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);
        Vector3f translation = rotation.transform(new Vector3f(0, -20 / 16.0F * 0.9375F, 0));
        MythDraw.scissor(graphics, x, y, x + width, y + height);
        try {
            graphics.entity(avatar, scale, translation, rotation, tilt, x, y, x + width, y + height);
        } finally {
            MythDraw.endScissor(graphics);
        }
    }
}
