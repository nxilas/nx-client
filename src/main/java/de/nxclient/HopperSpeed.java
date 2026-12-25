package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

/** Schnellere Trichter, nur in der eigenen Einzelspielerwelt. Die Arbeit macht HopperBlockEntityMixin. */
public final class HopperSpeed {
    /** Normal sind 8 Ticks Pause pro Item. Ab 8x ist jeder Tick voll, darüber arbeitet der Trichter mehrmals pro Tick. */
    private static final int[] FACTORS = {2, 4, 8, 64};
    private static final int NORMAL_PAUSE = 8;
    private static volatile int step = 1;

    private HopperSpeed() {
    }

    public static int step() {
        return step;
    }

    public static void setStep(int value) {
        step = Math.floorMod(value, FACTORS.length);
    }

    public static String label() {
        return FACTORS[step] + "x";
    }

    private static int factor() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return Module.HOPPER.enabled && server != null && !server.isPublished() ? FACTORS[step] : 1;
    }

    /** Verkürzt die Pause nach einem Item. */
    public static int pause(int ticks) {
        int factor = factor();
        return ticks <= 1 || factor == 1 ? ticks : Math.max(1, ticks / factor);
    }

    /** So oft darf ein Trichter in einem Tick zusätzlich arbeiten. */
    public static int extraRuns() {
        return Math.max(1, factor() / NORMAL_PAUSE) - 1;
    }
}
