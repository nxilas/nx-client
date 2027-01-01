package de.nxclient;

/** Wie groß das Item in der Hand gezeichnet wird (1.0 = normal, kleiner = weniger Bildschirm verdeckt). */
public final class SmallItems {
    private static float scale = 0.55F;

    private SmallItems() {
    }

    public static float raw() {
        return scale;
    }

    public static void set(float s) {
        setRaw(s);
        Config.save();
    }

    public static void setRaw(float s) {
        scale = Math.clamp(s, 0.3F, 1.0F);
    }
}
