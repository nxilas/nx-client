package de.nxclient;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.lwjgl.glfw.GLFW;

/** Die Tasten vom Client. Im Menü kann jeder seine eigene Taste aussuchen. */
public final class Keys {
    public static KeyMapping menu;
    public static KeyMapping zoom;
    public static KeyMapping dance;
    public static KeyMapping build;
    /** Diese Taste wird gerade neu ausgesucht. */
    private static KeyMapping waiting;

    private Keys() {
    }

    public static void register() {
        KeyMapping.Category category = KeyMapping.Category.register(NxClient.id("main"));
        menu = add("menu", GLFW.GLFW_KEY_RIGHT_SHIFT, category);
        zoom = add("zoom", GLFW.GLFW_KEY_V, category);
        dance = add("dance", GLFW.GLFW_KEY_B, category);
        build = add("build", GLFW.GLFW_KEY_N, category);
    }

    private static KeyMapping add(String name, int key, KeyMapping.Category category) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.nxclient." + name, InputConstants.Type.KEYSYM, key, category));
    }

    public static String name(KeyMapping key) {
        return key.getTranslatedKeyMessage().getString();
    }

    /** Text im Tastenfeld. */
    public static String label(KeyMapping key) {
        return key == waiting ? Lang.t("Taste drücken", "Press a key") : name(key);
    }

    public static void draw(GuiGraphics g, String label, int x, int y, int w, boolean hover, boolean active) {
        Ui.card(g, x, y, w, 14, 5, active || hover ? Ui.ACCENT : Ui.OFF, active ? Ui.ACCENT_DARK : 0xFF24202E);
        Ui.centered(g, label, x + w / 2, y + 3, Ui.TEXT);
    }

    public static boolean isWaiting(KeyMapping key) {
        return key != null && key == waiting;
    }

    public static void choose(KeyMapping key) {
        waiting = key;
    }

    public static void cancel() {
        waiting = null;
    }

    /** Wahr, wenn der Tastendruck zum Aussuchen gebraucht wurde. */
    public static boolean pressed(KeyEvent event) {
        if (waiting == null) {
            return false;
        }
        if (event.key() != GLFW.GLFW_KEY_ESCAPE) {
            set(InputConstants.getKey(event));
        }
        waiting = null;
        return true;
    }

    /** Seitentasten der Maus gehen auch. Ein normaler Klick bricht ab. */
    public static boolean pressed(MouseButtonEvent event) {
        if (waiting == null) {
            return false;
        }
        if (event.button() > 1) {
            set(InputConstants.Type.MOUSE.getOrCreate(event.button()));
        }
        waiting = null;
        return true;
    }

    private static void set(InputConstants.Key key) {
        waiting.setKey(key);
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
        Ui.click();
    }
}
