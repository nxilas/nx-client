using System;

namespace NxLauncher
{
    /// <summary>Malt die Startseite als Pixelbild: verschneite Nacht mit Bergen, Haus, Laterne und Blöcken.</summary>
    internal static class Scene
    {
        private static int[] px;
        private static int w;
        private static int h;

        private static int Mix(int a, int b, float t)
        {
            t = Math.Max(0F, Math.Min(1F, t));
            int r = (int)(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
            int g = (int)(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
            int c = (int)((a & 255) * (1 - t) + (b & 255) * t);
            return (255 << 24) | (r << 16) | (g << 8) | c;
        }

        /// <summary>Fester Zufall: gleiche Stelle, gleicher Wert.</summary>
        private static float Rnd(int x, int y, int seed)
        {
            int n = x * 374761393 + y * 668265263 + seed * 1274126177;
            n = (n ^ ((n >> 13) & 0x7FFFF)) * 1103515245;
            n = n ^ ((n >> 16) & 0xFFFF);
            return (n & 0xFFFF) / 65535F;
        }

        private static float Smooth(float x, int seed)
        {
            int i = (int)Math.Floor(x);
            float f = x - i;
            f = f * f * (3 - 2 * f);
            return Rnd(i, 0, seed) * (1 - f) + Rnd(i + 1, 0, seed) * f;
        }

        private static void Set(int x, int y, int color)
        {
            if (x >= 0 && y >= 0 && x < w && y < h)
            {
                px[y * w + x] = (255 << 24) | (color & 0xFFFFFF);
            }
        }

        private static void Blend(int x, int y, int color, float t)
        {
            if (x >= 0 && y >= 0 && x < w && y < h && t > 0)
            {
                px[y * w + x] = Mix(px[y * w + x], color, t);
            }
        }

        private static void Box(int x, int y, int bw, int bh, int color)
        {
            for (int j = 0; j < bh; j++)
            {
                for (int i = 0; i < bw; i++)
                {
                    Set(x + i, y + j, color);
                }
            }
        }

        /// <summary>Weiches Licht in Stufen, wie Fackellicht im Spiel.</summary>
        private static void Light(int cx, int cy, float radius, int color, float power)
        {
            for (int y = (int)(cy - radius); y <= cy + radius; y++)
            {
                for (int x = (int)(cx - radius); x <= cx + radius; x++)
                {
                    float d = (float)Math.Sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy)) / radius;
                    if (d < 1)
                    {
                        float step = (float)Math.Ceiling((1 - d) * 7) / 7F;
                        Blend(x, y, color, step * step * power);
                    }
                }
            }
        }

        private static void Pine(int cx, int foot, int size, int dark, int lit, int snow, int seed)
        {
            Box(cx - Math.Max(1, size / 14), foot - size / 6, Math.Max(2, size / 7), size / 6, Mix(dark, 0x2A1710, 0.6F));
            int tiers = size < 24 ? 3 : 5;
            float body = size * 0.88F;
            for (int y = 0; y < body; y++)
            {
                float t = y / body;
                float part = t * tiers - (float)Math.Floor(t * tiers);
                float half = size * 0.34F * (0.12F + 0.62F * t + 0.34F * part * (0.35F + t));
                int row = foot - size + y;
                int reach = (int)half;
                for (int x = -reach; x <= reach; x++)
                {
                    float r = Rnd(cx + x, row, seed);
                    if (Math.Abs(x) >= reach - 1 && r < 0.35F)
                    {
                        continue;
                    }
                    int color = x < -reach * 0.15F + (r - 0.5F) * 3 ? lit : dark;
                    if (part < 0.3F && t > 0.02F && r < 0.75F - part * 1.6F || t < 0.05F)
                    {
                        color = x < 0 ? snow : Mix(snow, dark, 0.4F);
                    }
                    Set(cx + x, row, color);
                }
            }
        }

        private static void Hill(float middle, float height, float width, int seed, int color, int peak, float capAt)
        {
            for (int x = 0; x < w; x++)
            {
                float n = Smooth((x - w / 2 + 1000) / width, seed) * 0.62F + Smooth((x - w / 2 + 1000) / (width * 0.38F), seed + 1) * 0.28F
                    + Smooth((x - w / 2 + 1000) / (width * 0.12F), seed + 2) * 0.1F;
                int top = (int)(middle - n * height);
                float next = Smooth((x + 1 - w / 2 + 1000) / width, seed) * 0.62F + Smooth((x + 1 - w / 2 + 1000) / (width * 0.38F), seed + 1) * 0.28F;
                float here = Smooth((x - w / 2 + 1000) / width, seed) * 0.62F + Smooth((x - w / 2 + 1000) / (width * 0.38F), seed + 1) * 0.28F;
                bool bright = next > here;
                for (int y = Math.Max(0, top); y < h; y++)
                {
                    float deep = (y - top) / height;
                    int c = Mix(color, peak, bright ? 0.12F : 0F);
                    float limit = capAt - (top - (middle - height)) / height;
                    if (deep < limit * 0.55F + (Rnd(x, y / 2, seed) - 0.5F) * 0.12F && limit > 0)
                    {
                        c = bright ? peak : Mix(peak, color, 0.45F);
                    }
                    Set(x, y, c);
                }
            }
        }

        /// <summary>Malt die ganze Landschaft. cx = Mitte der Figur, ground = Höhe der Füße, accent = Farbe vom Launcher.</summary>
        public static int[] Paint(int width, int height, int cx, int ground, int accent)
        {
            w = width;
            h = height;
            px = new int[w * h];
            int top = Mix(0x080916, accent, 0.07F);
            int mid = Mix(0x1D1A3E, accent, 0.26F);
            int glow = Mix(Mix(0xF08FA0, accent, 0.45F), 0xFFFFFF, 0.08F);
            int white = Mix(0xE9ECFF, accent, 0.10F);
            int night = Mix(0x100D20, accent, 0.10F);
            float line = ground - 14F;
            int[] bayer = { 0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5 };
            for (int y = 0; y < h; y++)
            {
                for (int x = 0; x < w; x++)
                {
                    // Himmel in Farbstufen mit gemustertem Übergang.
                    float t = Math.Min(1F, y / line) * 15F + bayer[(y & 3) * 4 + (x & 3)] / 16F * 0.9F;
                    t = (float)Math.Floor(t) / 15F;
                    px[y * w + x] = t < 0.55F ? Mix(top, mid, t / 0.55F) : Mix(mid, glow, (t - 0.55F) / 0.45F * 0.72F);
                }
            }
            for (int i = 0; i < w * line / 420; i++)
            {
                int x = (int)(Rnd(i, 1, 5) * w);
                int y = (int)(Rnd(i, 2, 5) * line * 0.62F);
                Blend(x, y, white, 0.25F + 0.6F * Rnd(i, 3, 5));
            }
            // Eckiger Mond wie im Spiel.
            int mx = cx + 60;
            int my = 30;
            Light(mx, my, 46, Mix(white, accent, 0.45F), 0.4F);
            int moon = Mix(0xFFF6E0, accent, 0.05F);
            Box(mx - 11, my - 11, 22, 22, moon);
            int spot = Mix(moon, accent, 0.28F);
            Box(mx - 7, my - 7, 6, 4, spot);
            Box(mx + 3, my - 3, 4, 4, spot);
            Box(mx - 5, my + 3, 4, 4, spot);
            Box(mx + 1, my + 5, 8, 2, spot);
            Box(mx + 7, my - 9, 2, 2, spot);
            // Schmale Wolken.
            for (int k = 0; k < 9; k++)
            {
                int bx = (int)(Rnd(k, 7, 9) * w) - 20;
                int by = (int)(line * (0.3F + 0.42F * Rnd(k, 8, 9)));
                int bw = 26 + (int)(Rnd(k, 9, 9) * 46);
                for (int j = 0; j < 3; j++)
                {
                    int cut = j == 1 ? 0 : 5 + (int)(Rnd(k, 10 + j, 9) * 14);
                    for (int i = cut; i < bw - cut; i++)
                    {
                        Blend(bx + i, by + j * 2, glow, 0.13F);
                        Blend(bx + i, by + j * 2 + 1, glow, 0.13F);
                    }
                }
            }
            Hill(line + 2, 80, 40, 24, Mix(mid, glow, 0.30F), Mix(glow, white, 0.55F), 0.62F);
            Hill(line + 6, 46, 40, 33, Mix(mid, glow, 0.08F), Mix(mid, white, 0.45F), 0.35F);
            // Nebel vor den Bergen.
            for (int y = (int)line - 34; y < line + 8; y++)
            {
                for (int x = 0; x < w; x++)
                {
                    Blend(x, y, glow, 0.30F * (float)Math.Floor(Math.Max(0F, (y - line + 34) / 42F) * 6) / 6F);
                }
            }
            int far = Mix(mid, night, 0.45F);
            for (int x = -4; x < w + 6; x += 5)
            {
                int s = 13 + (int)(Rnd(x, 1, 41) * 13);
                Pine(x + (int)(Rnd(x, 2, 41) * 4), (int)line + 6, s, far, Mix(far, glow, 0.12F), Mix(far, white, 0.38F), 41);
            }
            Box(0, (int)line + 4, w, h, Mix(far, white, 0.34F));
            int nearDark = Mix(night, 0x0E2A2E, 0.35F);
            int nearLit = Mix(nearDark, 0x3C6E74, 0.45F);
            for (int k = 0; k < 40; k++)
            {
                int x = (int)(Rnd(k, 4, 51) * w);
                if (Math.Abs(x - cx) < 34 || Math.Abs(x - cx + 62) < 21)
                {
                    continue;
                }
                Pine(x, ground - 3 + k / 14, 30 + (int)(Rnd(k, 5, 51) * 24), nearDark, nearLit, Mix(nearLit, white, 0.7F), 50 + k);
            }
            Cabin(cx - 62, (int)line + 9, night, white);
            Ground(cx, ground, accent, night, white);
            Lantern(cx + 41, ground);
            return px;
        }

        private static void Cabin(int x, int foot, int night, int white)
        {
            int wood = Mix(0x5B3A2A, night, 0.35F);
            for (int y = 0; y < 14; y++)
            {
                Box(x - 13, foot - 14 + y, 26, 1, y % 3 == 2 ? Mix(wood, night, 0.4F) : wood);
            }
            for (int y = 0; y < 11; y++)
            {
                Box(x - 5 - y, foot - 25 + y, 10 + y * 2, 1, y < 3 ? white : Mix(white, night, 0.12F + y % 4 * 0.05F));
            }
            Box(x + 6, foot - 29, 4, 8, Mix(0x6A5560, night, 0.35F));
            Box(x + 5, foot - 30, 6, 2, white);
            for (int k = 0; k < 7; k++)
            {
                int s = 2 + k / 2;
                for (int j = 0; j < s * s; j++)
                {
                    Blend(x + 7 + k + j % s + (k % 2), foot - 35 - k * 4 + j / s, white, 0.34F - k * 0.04F);
                }
            }
            Box(x - 10, foot - 10, 6, 5, 0xFFC860);
            Box(x + 4, foot - 10, 6, 5, 0xFFC860);
            Box(x - 7, foot - 10, 1, 5, wood);
            Box(x + 7, foot - 10, 1, 5, wood);
            Box(x - 2, foot - 9, 5, 9, Mix(wood, night, 0.6F));
            Light(x - 7, foot - 7, 13, 0xFFB040, 0.42F);
            Light(x + 7, foot - 7, 13, 0xFFB040, 0.42F);
        }

        /// <summary>Verschneite Blöcke von der Seite. Ein Bildpunkt vom Block ist 2 x 2 groß, genau wie beim Skin.</summary>
        private static void Ground(int cx, int ground, int accent, int night, int white)
        {
            int left = cx - 16 - 32 * 40;
            int y0 = ground - 5;
            for (int x = 0; x < w; x++)
            {
                for (int y = y0; y < h; y++)
                {
                    int tx = (x - left) / 2;
                    int ty = (y - y0) / 2;
                    float r = Rnd(tx, ty, 61);
                    int color;
                    int face = ty - 4;
                    int drip = 2 + (int)(Rnd(tx, 0, 62) * 3.4F);
                    if (ty < 4)
                    {
                        color = Mix(white, accent, 0.03F + 0.03F * ty + (r < 0.12F ? 0.07F : 0F));
                    }
                    else if (face < drip)
                    {
                        color = Mix(Mix(white, night, 0.20F), accent, 0.12F + (r < 0.3F ? 0.08F : 0F));
                    }
                    else
                    {
                        int bx = tx / 16;
                        int by = face / 16;
                        bool stone = by > 0;
                        int body = stone ? Mix(0x5A5870, accent, 0.10F) : Mix(0x6B4A3E, accent, 0.10F);
                        float tone = r < 0.18F ? 0.30F : r < 0.5F ? 0.12F : r > 0.88F ? -0.14F : 0F;
                        color = tone < 0 ? Mix(body, 0xFFFFFF, -tone) : Mix(body, 0x000000, tone);
                        if (face == drip)
                        {
                            color = Mix(color, 0x000000, 0.35F);
                        }
                        if (tx % 16 == 0 || face % 16 == 0)
                        {
                            color = Mix(color, 0x000000, 0.22F);
                        }
                        if (stone && Rnd(bx, by, 63) < 0.42F)
                        {
                            // Amethyst in der Farbe vom Launcher.
                            int gx = tx % 16;
                            int gy = face % 16;
                            if (Rnd(gx / 3 + bx * 9, gy / 3 + by * 9, 64) < 0.38F && gx > 1 && gx < 14 && gy > 1 && gy < 14 && Rnd(tx, ty, 65) < 0.8F)
                            {
                                color = Mix(accent, 0xFFFFFF, gx % 3 == 0 ? 0.5F : gy % 3 == 2 ? 0F : 0.2F);
                            }
                        }
                        color = Mix(color, night, 0.34F + Math.Min(0.5F, (y - ground) / 130F));
                    }
                    Set(x, y, color);
                }
            }
        }

        private static void Lantern(int x, int ground)
        {
            int post = 0x3A2620;
            Box(x, ground - 40, 4, 40, post);
            Box(x, ground - 40, 1, 40, 0x5A3D30);
            Box(x - 12, ground - 40, 16, 3, post);
            Box(x - 12, ground - 40, 16, 1, 0xE4E6FA);
            Box(x - 9, ground - 37, 2, 4, 0x15131C);
            Light(x - 8, ground - 27, 40, 0xFFA63A, 0.42F);
            Box(x - 12, ground - 33, 8, 2, 0x2A2834);
            Box(x - 13, ground - 31, 10, 9, 0x2A2834);
            Box(x - 12, ground - 30, 8, 7, 0xFFB347);
            Box(x - 10, ground - 29, 4, 5, 0xFFF0B0);
        }
    }
}
