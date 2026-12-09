package io.github.emberbocor.mythbound.core.client;

import java.util.ArrayList;
import java.util.List;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;

import io.github.emberbocor.mythbound.Mythbound;
import io.github.emberbocor.mythbound.core.api.PathType;
import io.github.emberbocor.mythbound.core.character.PathProgress;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

/**
 * Keybinds: 6 origin slots (default R, G, H), 6 class slots (default Z, N) and the character screen (K). All are
 * always registered; the server config decides how many slots are in use.
 */
public final class KeyBindings {
    public static final Identifier CATEGORY = Mythbound.id("mythbound");
    private static final int[] ORIGIN_KEYS = {GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_H};
    private static final int[] CLASS_KEYS = {GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_N};
    private static final KeyMapping[][] SLOTS = new KeyMapping[2][PathProgress.MAX_SLOTS];
    private static KeyMapping characterScreen;

    private KeyBindings() {
    }

    /** Creates every keybind once; the loader registers the returned list. */
    public static List<KeyMapping> create(KeyMapping.Category category) {
        List<KeyMapping> all = new ArrayList<>();
        for (PathType path : PathType.values()) {
            int[] defaults = path == PathType.ORIGIN ? ORIGIN_KEYS : CLASS_KEYS;
            for (int i = 0; i < PathProgress.MAX_SLOTS; i++) {
                int key = i < defaults.length ? defaults[i] : InputConstants.UNKNOWN.getValue();
                SLOTS[path.ordinal()][i] = new KeyMapping("key.mythbound." + path.getSerializedName() + "_slot_" + (i + 1), key, category);
                all.add(SLOTS[path.ordinal()][i]);
            }
        }
        characterScreen = new KeyMapping("key.mythbound.character", GLFW.GLFW_KEY_K, category);
        all.add(characterScreen);
        return all;
    }

    public static KeyMapping slot(PathType path, int index) {
        return SLOTS[path.ordinal()][index];
    }

    public static KeyMapping characterScreen() {
        return characterScreen;
    }
}
