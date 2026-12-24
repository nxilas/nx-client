package de.nxclient.cosmetic;

import de.nxclient.NxClient;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Alle Flügel liegen in einem Bild (wings.png), 8 Spalten mit je 32 x 32 Pixeln, Wurzel links. */
public final class WingAtlas {
    public static final int CELL = 32;
    public static final int COLUMNS = 8;
    public static final int ROWS = (Look.WINGS.size() + COLUMNS - 1) / COLUMNS;
    public static final Identifier TEXTURE = NxClient.id("textures/wings.png");

    private static final Map<String, boolean[][]> SHAPES = new HashMap<>();
    private static BufferedImage atlas;

    private WingAtlas() {
    }

    /** Welche Pixel gefüllt sind, [x][y]. Daraus entstehen die Kanten, damit der Flügel dick wirkt. */
    public static boolean[][] pixels(String id) {
        return SHAPES.computeIfAbsent(id, WingAtlas::read);
    }

    private static boolean[][] read(String id) {
        boolean[][] filled = new boolean[CELL][CELL];
        int index = Look.WINGS.indexOf(id);
        try {
            if (atlas == null) {
                try (InputStream in = WingAtlas.class.getResourceAsStream("/assets/nxclient/textures/wings.png")) {
                    atlas = ImageIO.read(in);
                }
            }
            for (int x = 0; index >= 0 && x < CELL; x++) {
                for (int y = 0; y < CELL; y++) {
                    filled[x][y] = atlas.getRGB(index % COLUMNS * CELL + x, index / COLUMNS * CELL + y) >>> 24 > 127;
                }
            }
        } catch (IOException | RuntimeException e) {
            NxClient.LOGGER.warn("Flügelbild fehlt", e);
        }
        return filled;
    }
}
