package de.nxclient.cosmetic;

import com.mojang.blaze3d.platform.NativeImage;
import de.nxclient.Lang;
import de.nxclient.NxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Alle fertigen Capes liegen in einem Bild (capes.png), ihre Namen in capes.txt. */
public final class CapeAtlas {
    public static final int CELL_W = 80;
    public static final int CELL_H = 128;
    public static final int COLUMNS = 9;
    public static final Identifier TEXTURE = NxClient.id("textures/capes.png");

    private static final String ROOT = "/assets/nxclient/";
    private static final List<String[]> ENTRIES = read();
    private static final Map<String, Identifier> READY = new HashMap<>();
    private static BufferedImage atlas;

    private CapeAtlas() {
    }

    private static List<String[]> read() {
        List<String[]> out = new ArrayList<>();
        try (InputStream in = CapeAtlas.class.getResourceAsStream(ROOT + "capes.txt")) {
            for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                String[] parts = line.split("\\|");
                if (parts.length == 3) {
                    out.add(parts);
                }
            }
        } catch (IOException | NullPointerException e) {
            NxClient.LOGGER.warn("Cape-Liste fehlt", e);
        }
        return out;
    }

    public static List<String> ids() {
        return ENTRIES.stream().map(e -> e[0]).toList();
    }

    public static int rows() {
        return (ENTRIES.size() + COLUMNS - 1) / COLUMNS;
    }

    public static String name(String id) {
        for (String[] entry : ENTRIES) {
            if (entry[0].equals(id)) {
                return Lang.t(entry[1], entry[2]);
            }
        }
        return id;
    }

    /** Baut das Cape beim ersten Mal zusammen. Gibt null zurück, wenn das nicht geht. */
    public static Identifier texture(String id) {
        return READY.computeIfAbsent(id, CapeAtlas::build);
    }

    private static Identifier build(String id) {
        int index = ids().indexOf(id);
        if (index < 0) {
            return null;
        }
        try {
            if (atlas == null) {
                try (InputStream in = CapeAtlas.class.getResourceAsStream(ROOT + "textures/capes.png")) {
                    atlas = ImageIO.read(in);
                }
            }
            // Ein Cape hat 64 x 32 Einheiten, hier mit 8 Pixeln pro Einheit. Die Außenseite beginnt bei 1/1.
            BufferedImage cape = new BufferedImage(512, 256, BufferedImage.TYPE_INT_ARGB);
            int left = index % COLUMNS * CELL_W;
            int top = index / COLUMNS * CELL_H;
            int edge = 0xFF000000 | atlas.getRGB(left + 4, top + CELL_H - 8) >> 1 & 0x7F7F7F;
            for (int y = 0; y < 136; y++) {
                for (int x = y < 8 ? 8 : 0; x < (y < 8 ? 168 : 176); x++) {
                    boolean front = x >= 8 && x < 8 + CELL_W && y >= 8;
                    cape.setRGB(x, y, front ? 0xFF000000 | atlas.getRGB(left + x - 8, top + y - 8) : edge);
                }
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            ImageIO.write(cape, "png", png);
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png.toByteArray()));
            Identifier texture = NxClient.id("cape/" + id);
            Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> "Nx Cape " + id, image));
            return texture;
        } catch (IOException e) {
            NxClient.LOGGER.warn("Cape {} konnte nicht gebaut werden", id, e);
            return null;
        }
    }
}
