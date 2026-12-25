package de.nxclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;

/** Schnellere Trichter, nur in der eigenen Einzelspielerwelt. Die Arbeit macht HopperBlockEntityMixin. */
public final class HopperSpeed {
    public static final int MIN = 1;
    public static final int MAX = 1000;
    /** Gewünschte Gegenstände pro Sekunde. Normal sind etwa 2 bis 3. */
    private static volatile int perSec = 20;

    private HopperSpeed() {
    }

    public static int perSec() {
        return perSec;
    }

    public static void setPerSec(int value) {
        perSec = Math.max(MIN, Math.min(MAX, value));
    }

    public static String label() {
        return perSec + "/s";
    }

    private static boolean active() {
        IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
        return Module.HOPPER.enabled && server != null && !server.isPublished();
    }

    /** Pause in Ticks zwischen zwei Gegenständen. 20 Ticks sind eine Sekunde. */
    public static int pause(int ticks) {
        if (!active()) {
            return ticks;
        }
        return perSec >= 20 ? 1 : Math.max(1, Math.round(20.0F / perSec));
    }

    /** So oft darf ein Trichter in einem Tick zusätzlich arbeiten, für mehr als 20 pro Sekunde. */
    public static int extraRuns() {
        if (!active() || perSec <= 20) {
            return 0;
        }
        return (int) Math.ceil(perSec / 20.0) - 1;
    }
}
