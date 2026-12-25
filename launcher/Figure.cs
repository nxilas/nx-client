using System;

namespace NxLauncher
{
    /// <summary>Bild als Zahlenfeld, damit der Zeichner schnell darauf zugreifen kann.</summary>
    internal sealed class Texture
    {
        public int[] Data;
        public int Width;
        public int Height;
    }

    /// <summary>Quader eines Hutes: acht Ecken mit je x, y, z.</summary>
    internal sealed class HatBox
    {
        public bool UsesColor;
        public int Fixed;
        public float Factor;
        public int Cloth;
        public float W;
        public float H;
        public float D;
        public float[] P;
    }

    /// <summary>
    /// Kleiner 3D-Zeichner für die Figur im Launcher. Immer vier Ecken ergeben eine Fläche.
    /// Maße in Blöcken, y zeigt nach unten, der Hals ist bei 0. Muss zu den Formen im Spiel passen.
    /// </summary>
    internal sealed class FigureMesh
    {
        public readonly int Width;
        public readonly int Height;
        public readonly int[] Pixels;
        private readonly float[] depth;
        private readonly float[][] corners = new float[4][];
        private readonly float cosYaw;
        private readonly float sinYaw;
        private readonly float pitch;
        private readonly float scale;
        private readonly float originX;
        private readonly float originY;
        private int count;
        private int color;
        public Texture Tex;
        /// <summary>Durchsichtig und mit weichen Kanten zeichnen. Erst nach allem anderen benutzen.</summary>
        public bool Soft;
        private float jointX;
        private float jointY;
        private bool bent;
        private float cosX = 1F, sinX, cosY = 1F, sinY, cosZ = 1F, sinZ;

        public FigureMesh(int width, int height, float yaw, float pitch, float scale, float originX, float originY)
        {
            Width = width;
            Height = height;
            Pixels = new int[width * height];
            depth = new float[width * height];
            for (int i = 0; i < depth.Length; i++)
            {
                depth[i] = 1.0E9F;
            }
            double angle = yaw * Math.PI / 180;
            cosYaw = (float)Math.Cos(angle);
            sinYaw = (float)Math.Sin(angle);
            this.pitch = pitch;
            this.scale = scale;
            this.originX = originX;
            this.originY = originY;
        }

        /// <summary>Alles danach dreht sich um das Gelenk bei x/y (in Pixeln am Spieler). Winkel im Bogenmaß.</summary>
        public void Joint(float x, float y, float turnX, float turnY, float turnZ)
        {
            jointX = x / 16F;
            jointY = y / 16F;
            bent = turnX != 0F || turnY != 0F || turnZ != 0F;
            cosX = (float)Math.Cos(turnX);
            sinX = (float)Math.Sin(turnX);
            cosY = (float)Math.Cos(turnY);
            sinY = (float)Math.Sin(turnY);
            cosZ = (float)Math.Cos(turnZ);
            sinZ = (float)Math.Sin(turnZ);
        }

        public void Straight()
        {
            bent = false;
        }

        private void Bend(ref float x, ref float y, ref float z)
        {
            float a = y * cosX - z * sinX;
            z = y * sinX + z * cosX;
            y = a;
            a = x * cosZ - y * sinZ;
            y = x * sinZ + y * cosZ;
            x = a;
            a = x * cosY + z * sinY;
            z = -x * sinY + z * cosY;
            x = a;
        }

        public static int Rgb(int rgb)
        {
            return (255 << 24) | rgb;
        }

        /// <summary>Unter 1 dunkler, über 1 heller.</summary>
        public static int Shade(int rgb, float f)
        {
            int result = 255;
            for (int shift = 16; shift >= 0; shift -= 8)
            {
                int c = (rgb >> shift) & 255;
                float v = f <= 1 ? c * f : c + (255 - c) * (f - 1) * 1.6F;
                result = (result << 8) | Math.Max(0, Math.Min(255, (int)v));
            }
            return result;
        }

        public void Vertex(float x, float y, float z, float u, float v, int tint, float nx, float ny, float nz)
        {
            if (bent)
            {
                x -= jointX;
                y -= jointY;
                Bend(ref x, ref y, ref z);
                x += jointX;
                y += jointY;
                Bend(ref nx, ref ny, ref nz);
            }
            float sideX = x * cosYaw + z * sinYaw;
            float back = -x * sinYaw + z * cosYaw;
            float down = y * (1 - pitch * pitch / 2) - back * pitch;
            if (Soft)
            {
                // Der Kreis ist etwas zum Betrachter gekippt, sonst sieht man das Muster nicht.
                down -= back * 0.15F;
            }
            float far = back + y * pitch;
            // Einfaches Licht: oben hell, vorne mittel, an der Seite dunkler.
            float light = 0.55F + 0.45F * Math.Max(0F, -ny * 0.7F + Math.Abs(nx * cosYaw + nz * sinYaw) * 0.25F
                + Math.Abs(-nx * sinYaw + nz * cosYaw) * 0.75F);
            corners[count] = new float[] { originX + sideX * scale, originY + down * scale, far, u, v, light };
            color = tint;
            count++;
            if (count == 4)
            {
                count = 0;
                Triangle(corners[0], corners[1], corners[2]);
                Triangle(corners[0], corners[2], corners[3]);
            }
        }

        /// <summary>Mittelt sechs Punkte pro Pixel, weil der liegende Kreis sehr flach zu sehen ist.</summary>
        private void Blend(float[] a, float[] b, float[] c, float area, int x0, int x1, int y0, int y1)
        {
            const int taps = 6;
            float strength = ((color >> 24) & 255) / 255F / taps;
            for (int y = y0; y <= y1; y++)
            {
                for (int x = x0; x <= x1; x++)
                {
                    int at = y * Width + x;
                    float alpha = 0;
                    for (int k = 0; k < taps; k++)
                    {
                        float px = x + (k % 2) * 0.5F - 0.25F;
                        float py = y + (k + 0.5F) / taps - 0.5F;
                        float w1 = ((px - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (py - a[1])) / area;
                        float w2 = ((b[0] - a[0]) * (py - a[1]) - (px - a[0]) * (b[1] - a[1])) / area;
                        if (w1 < 0 || w2 < 0 || w1 + w2 > 1)
                        {
                            continue;
                        }
                        float w0 = 1 - w1 - w2;
                        if (a[2] * w0 + b[2] * w1 + c[2] * w2 >= depth[at])
                        {
                            continue;
                        }
                        int u = Math.Max(0, Math.Min(Tex.Width - 1, (int)((a[3] * w0 + b[3] * w1 + c[3] * w2) * Tex.Width)));
                        int v = Math.Max(0, Math.Min(Tex.Height - 1, (int)((a[4] * w0 + b[4] * w1 + c[4] * w2) * Tex.Height)));
                        alpha += (Tex.Data[v * Tex.Width + u] >> 24) & 255;
                    }
                    if (alpha <= 0)
                    {
                        continue;
                    }
                    alpha = Math.Min(1F, alpha * strength / 255F * 2.1F);
                    int old = Pixels[at];
                    float below = ((old >> 24) & 255) / 255F * (1 - alpha);
                    float sum = alpha + below;
                    int result = (int)(sum * 255);
                    for (int shift = 16; shift >= 0; shift -= 8)
                    {
                        result = (result << 8) | Math.Min(255, (int)((((color >> shift) & 255) * alpha + ((old >> shift) & 255) * below) / sum));
                    }
                    Pixels[at] = result;
                }
            }
        }

        private void Triangle(float[] a, float[] b, float[] c)
        {
            float area = (b[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (b[1] - a[1]);
            if (Math.Abs(area) < 1.0E-4F)
            {
                return;
            }
            int x0 = (int)Math.Max(0F, Math.Min(a[0], Math.Min(b[0], c[0])));
            int x1 = (int)Math.Min(Width - 1F, Math.Max(a[0], Math.Max(b[0], c[0])) + 1F);
            int y0 = (int)Math.Max(0F, Math.Min(a[1], Math.Min(b[1], c[1])));
            int y1 = (int)Math.Min(Height - 1F, Math.Max(a[1], Math.Max(b[1], c[1])) + 1F);
            if (Soft)
            {
                Blend(a, b, c, area, x0, x1, y0, y1);
                return;
            }
            for (int y = y0; y <= y1; y++)
            {
                for (int x = x0; x <= x1; x++)
                {
                    float w1 = ((x - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (y - a[1])) / area;
                    float w2 = ((b[0] - a[0]) * (y - a[1]) - (x - a[0]) * (b[1] - a[1])) / area;
                    if (w1 < 0 || w2 < 0 || w1 + w2 > 1)
                    {
                        continue;
                    }
                    float w0 = 1 - w1 - w2;
                    float z = a[2] * w0 + b[2] * w1 + c[2] * w2;
                    int at = y * Width + x;
                    if (z >= depth[at])
                    {
                        continue;
                    }
                    int u = (int)((a[3] * w0 + b[3] * w1 + c[3] * w2) * Tex.Width);
                    int v = (int)((a[4] * w0 + b[4] * w1 + c[4] * w2) * Tex.Height);
                    u = Math.Max(0, Math.Min(Tex.Width - 1, u));
                    v = Math.Max(0, Math.Min(Tex.Height - 1, v));
                    int pixel = Tex.Data[v * Tex.Width + u];
                    if (((pixel >> 24) & 255) < 26)
                    {
                        continue;
                    }
                    depth[at] = z;
                    int result = 255;
                    for (int shift = 16; shift >= 0; shift -= 8)
                    {
                        float part = ((pixel >> shift) & 255) * ((color >> shift) & 255) / 255F * a[5];
                        result = (result << 8) | Math.Min(255, (int)part);
                    }
                    Pixels[at] = result;
                }
            }
        }
    }

    /// <summary>Haltung der Figur. Yaw in Grad, der Rest im Bogenmaß.</summary>
    internal sealed class FigurePose
    {
        public float Yaw = 24F;
        public float HeadX;
        public float HeadY;
        public float Arms;
        public float Swing;
    }

    /// <summary>Zeichnet Körper, Cape, Flügel und Hut. Gleiche Formen wie im Spiel.</summary>
    internal static class FigureParts
    {
        public static void Skin(FigureMesh mesh, Texture skin, bool slim, FigurePose pose)
        {
            mesh.Tex = skin;
            bool old = skin.Height * 2 == skin.Width;
            int arm = slim && !old ? 3 : 4;
            Head(mesh, pose);
            Part(mesh, -4, -8, -4, 8, 8, 8, 0, 0, 0F);
            Part(mesh, -4, -8, -4, 8, 8, 8, 32, 0, 0.5F);
            mesh.Straight();
            Part(mesh, -4, 0, -2, 8, 12, 4, 16, 16, 0F);
            Part(mesh, -4, 12, -2, 4, 12, 4, 0, 16, 0F);
            Part(mesh, 0, 12, -2, 4, 12, 4, old ? 0 : 16, old ? 16 : 48, 0F);
            if (!old)
            {
                Part(mesh, -4, 0, -2, 8, 12, 4, 16, 32, 0.25F);
                Part(mesh, -4, 12, -2, 4, 12, 4, 0, 32, 0.25F);
                Part(mesh, 0, 12, -2, 4, 12, 4, 0, 48, 0.25F);
            }
            mesh.Joint(-5, 2, pose.Swing, 0F, pose.Arms);
            Part(mesh, -4 - arm, 0, -2, arm, 12, 4, 40, 16, 0F);
            if (!old)
            {
                Part(mesh, -4 - arm, 0, -2, arm, 12, 4, 40, 32, 0.25F);
            }
            mesh.Joint(5, 2, -pose.Swing, 0F, -pose.Arms);
            Part(mesh, 4, 0, -2, arm, 12, 4, old ? 40 : 32, old ? 16 : 48, 0F);
            if (!old)
            {
                Part(mesh, 4, 0, -2, arm, 12, 4, 48, 48, 0.25F);
            }
            mesh.Straight();
        }

        /// <summary>Kopf und Hut drehen sich zusammen am Hals.</summary>
        public static void Head(FigureMesh mesh, FigurePose pose)
        {
            mesh.Joint(0, 0, pose.HeadX, pose.HeadY, 0F);
        }

        /// <summary>Quader mit dem üblichen Skin-Aufbau. grow macht die zweite Ebene etwas größer.</summary>
        private static void Part(FigureMesh mesh, float x, float y, float z, int w, int h, int d, int u, int v, float grow)
        {
            float a = x - grow;
            float b = y - grow;
            float c = z - grow;
            float e = x + w + grow;
            float f = y + h + grow;
            float k = z + d + grow;
            Side(mesh, new float[] { a, b, c, a, f, c, e, f, c, e, b, c }, u + d, v + d, w, h, 0, 0, -1);
            Side(mesh, new float[] { e, b, k, e, f, k, a, f, k, a, b, k }, u + 2 * d + w, v + d, w, h, 0, 0, 1);
            Side(mesh, new float[] { a, b, k, a, f, k, a, f, c, a, b, c }, u, v + d, d, h, -1, 0, 0);
            Side(mesh, new float[] { e, b, c, e, f, c, e, f, k, e, b, k }, u + d + w, v + d, d, h, 1, 0, 0);
            Side(mesh, new float[] { a, b, k, a, b, c, e, b, c, e, b, k }, u + d, v, w, d, 0, -1, 0);
        }

        /// <summary>Fläche in Pixeln am Spieler, Bildausschnitt in Einheiten von 64 Pixeln Breite.</summary>
        private static void Side(FigureMesh mesh, float[] p, int u, int v, int w, int h, float nx, float ny, float nz)
        {
            float high = 64F * mesh.Tex.Height / mesh.Tex.Width;
            float left = u / 64F;
            float right = (u + w - 0.01F) / 64F;
            float top = v / high;
            float bottom = (v + h - 0.01F) / high;
            for (int i = 0; i < 4; i++)
            {
                mesh.Vertex(p[i * 3] / 16, p[i * 3 + 1] / 16, p[i * 3 + 2] / 16, i < 2 ? left : right,
                    i == 1 || i == 2 ? bottom : top, -1, nx, ny, nz);
            }
        }

        /// <summary>Cape mit 10 x 16 Pixeln, unten etwas nach hinten geschwungen.</summary>
        public static void Cape(FigureMesh mesh, Texture cape, float time)
        {
            mesh.Tex = cape;
            float swing = 2.6F + (float)Math.Sin(time * 0.07F) * 0.8F;
            float near = 2.3F;
            float low = near + swing;
            Side(mesh, new float[] { 5, 0, near + 1, 5, 16, low + 1, -5, 16, low + 1, -5, 0, near + 1 }, 1, 1, 10, 16, 0, 0, 1);
            Side(mesh, new float[] { -5, 0, near, -5, 16, low, 5, 16, low, 5, 0, near }, 12, 1, 10, 16, 0, 0, -1);
            Side(mesh, new float[] { -5, 0, near + 1, -5, 16, low + 1, -5, 16, low, -5, 0, near }, 0, 1, 1, 16, -1, 0, 0);
            Side(mesh, new float[] { 5, 0, near, 5, 16, low, 5, 16, low + 1, 5, 0, near + 1 }, 11, 1, 1, 16, 1, 0, 0);
        }

        /// <summary>Hut aus der Liste hats.txt.</summary>
        public static void Hat(FigureMesh mesh, Texture cloth, HatBox[] boxes, int rgb)
        {
            mesh.Tex = cloth;
            for (int i = 0; i < boxes.Length; i++)
            {
                HatBox b = boxes[i];
                int color = b.UsesColor ? FigureMesh.Shade(rgb, b.Factor) : b.Fixed;
                HatSide(mesh, color, b.Cloth, b.W, b.H, b.P, 0, 2, 3, 1);
                HatSide(mesh, color, b.Cloth, b.W, b.H, b.P, 5, 7, 6, 4);
                HatSide(mesh, color, b.Cloth, b.D, b.H, b.P, 4, 6, 2, 0);
                HatSide(mesh, color, b.Cloth, b.D, b.H, b.P, 1, 3, 7, 5);
                HatSide(mesh, color, b.Cloth, b.W, b.D, b.P, 4, 0, 1, 5);
                HatSide(mesh, color, b.Cloth, b.W, b.D, b.P, 2, 6, 7, 3);
            }
        }

        private static void HatSide(FigureMesh mesh, int color, int cloth, float w, float h, float[] p, int c0, int c1, int c2, int c3)
        {
            int o = c0 * 3;
            int down = c1 * 3;
            int right = c3 * 3;
            float ax = p[right] - p[o];
            float ay = p[right + 1] - p[o + 1];
            float az = p[right + 2] - p[o + 2];
            float bx = p[down] - p[o];
            float by = p[down + 1] - p[o + 1];
            float bz = p[down + 2] - p[o + 2];
            float nx = by * az - bz * ay;
            float ny = bz * ax - bx * az;
            float nz = bx * ay - by * ax;
            float length = Math.Max(1.0E-4F, (float)Math.Sqrt(nx * nx + ny * ny + nz * nz));
            float left = cloth / 4F;
            float u = left + Math.Min(1F, w / 16F) / 4F - 0.0005F;
            float v = Math.Min(1F, h / 16F) - 0.0005F;
            int[] order = new int[] { c0, c1, c2, c3 };
            for (int i = 0; i < 4; i++)
            {
                int c = order[i] * 3;
                mesh.Vertex(p[c] / 16, p[c + 1] / 16, p[c + 2] / 16, i < 2 ? left : u, i == 1 || i == 2 ? v : 0F, color,
                    nx / length, ny / length, nz / length);
            }
        }

        /// <summary>Beide Flügel. index ist die Nummer im Sammelbild mit 8 Spalten.</summary>
        public static void Wings(FigureMesh mesh, Texture atlas, int index, bool stiff, float time)
        {
            mesh.Tex = atlas;
            const int cell = 32;
            float beat = time * 0.11F;
            float power = stiff ? 4F : 9F;
            float start = (float)((24 + Math.Sin(beat) * power) * Math.PI / 180);
            float bend = (float)(((stiff ? 0 : 16) + Math.Sin(beat - 0.9F) * power * 0.9F) * Math.PI / 180);
            float px = 0.7F / 16;
            float half = 0.5F / 16;
            float top = 4F / 16 - 15 * px;
            float[] cx = new float[cell + 1];
            float[] cz = new float[cell + 1];
            float[] sin = new float[cell + 1];
            float[] cos = new float[cell + 1];
            cx[0] = 0.4F / 16;
            cz[0] = 3.2F / 16;
            for (int i = 0; i <= cell; i++)
            {
                float angle = start + bend * i / cell;
                sin[i] = (float)Math.Sin(angle);
                cos[i] = (float)Math.Cos(angle);
                if (i > 0)
                {
                    cx[i] = cx[i - 1] + cos[i] * px;
                    cz[i] = cz[i - 1] + sin[i] * px;
                }
            }
            int left = index % 8 * cell;
            int high = index / 8 * cell;
            float tw = atlas.Width;
            float th = atlas.Height;
            for (int side = -1; side <= 1; side += 2)
            {
                for (int x = 0; x < cell; x++)
                {
                    for (int y = 0; y < cell; y++)
                    {
                        if (!Filled(atlas, left, high, x, y))
                        {
                            continue;
                        }
                        // Jeder Pixel ist ein kleines Klötzchen, innen liegende Seiten fallen weg.
                        float u = (left + x + 0.5F) / tw;
                        float v = (high + y + 0.5F) / th;
                        float y0 = top + y * px;
                        float y1 = y0 + px;
                        for (int face = -1; face <= 1; face += 2)
                        {
                            float nx = -side * sin[x] * face;
                            float nz = cos[x] * face;
                            float h = half * face;
                            mesh.Vertex(side * (cx[x] - sin[x] * h), y0, cz[x] + cos[x] * h, u, v, -1, nx, 0, nz);
                            mesh.Vertex(side * (cx[x] - sin[x] * h), y1, cz[x] + cos[x] * h, u, v, -1, nx, 0, nz);
                            mesh.Vertex(side * (cx[x + 1] - sin[x + 1] * h), y1, cz[x + 1] + cos[x + 1] * h, u, v, -1, nx, 0, nz);
                            mesh.Vertex(side * (cx[x + 1] - sin[x + 1] * h), y0, cz[x + 1] + cos[x + 1] * h, u, v, -1, nx, 0, nz);
                        }
                        if (!Filled(atlas, left, high, x, y - 1))
                        {
                            Edge(mesh, side, cx, cz, sin, cos, half, x, x + 1, y0, y0, u, v, 0, -1, 0);
                        }
                        if (!Filled(atlas, left, high, x, y + 1))
                        {
                            Edge(mesh, side, cx, cz, sin, cos, half, x, x + 1, y1, y1, u, v, 0, 1, 0);
                        }
                        if (!Filled(atlas, left, high, x - 1, y))
                        {
                            Edge(mesh, side, cx, cz, sin, cos, half, x, x, y0, y1, u, v, -side * cos[x], 0, -sin[x]);
                        }
                        if (!Filled(atlas, left, high, x + 1, y))
                        {
                            Edge(mesh, side, cx, cz, sin, cos, half, x + 1, x + 1, y0, y1, u, v, side * cos[x + 1], 0, sin[x + 1]);
                        }
                    }
                }
            }
        }

        private static bool Filled(Texture atlas, int left, int top, int x, int y)
        {
            return x >= 0 && y >= 0 && x < 32 && y < 32
                && ((atlas.Data[(top + y) * atlas.Width + left + x] >> 24) & 255) > 127;
        }

        private static void Edge(FigureMesh mesh, int side, float[] cx, float[] cz, float[] sin, float[] cos, float half,
            int a, int b, float ya, float yb, float u, float v, float nx, float ny, float nz)
        {
            int color = FigureMesh.Rgb(0xC8C8D0);
            mesh.Vertex(side * (cx[a] + sin[a] * half), ya, cz[a] - cos[a] * half, u, v, color, nx, ny, nz);
            mesh.Vertex(side * (cx[a] - sin[a] * half), ya, cz[a] + cos[a] * half, u, v, color, nx, ny, nz);
            mesh.Vertex(side * (cx[b] - sin[b] * half), yb, cz[b] + cos[b] * half, u, v, color, nx, ny, nz);
            mesh.Vertex(side * (cx[b] + sin[b] * half), yb, cz[b] - cos[b] * half, u, v, color, nx, ny, nz);
        }
    }

    /// <summary>Auren aus kleinen Pixelfiguren, übernommen aus dem Spiel (Auras.java). Zeit in Ticks.</summary>
    internal sealed class FigureAura
    {
        private const float Turn = 6.2831855F;
        private const int Orb = 0;
        private const int Star = 1;
        private const int Heart = 2;
        private const int Flame = 3;
        private const int Snow = 5;
        private const int Petal = 6;
        private const int Drop = 7;
        private const int Gem = 8;
        private const int GoldStar = 9;
        private const int Bar = 10;
        private const int BandedOrb = 11;
        private static readonly float[] Blink = { 0.35F, 0.65F, 0.9F, 1.1F, 1.1F, 0.9F, 0.65F, 0.35F };

        private readonly FigureMesh mesh;

        private FigureAura(FigureMesh mesh)
        {
            this.mesh = mesh;
        }

        public static void Draw(FigureMesh mesh, Texture parts, string shape, int rgb, float t)
        {
            mesh.Tex = parts;
            int tint = Rgb(rgb);
            int pale = FigureMesh.Shade(rgb, 1.35F);
            var a = new FigureAura(mesh);
            switch (shape)
            {
                case "orbit": a.Planets(t, tint, pale); break;
                case "helix": a.Helix(t, tint, pale); break;
                case "rain": a.Cloud(t, Rgb(0xC9CCD0)); a.Rain(t, tint); break;
                case "cloud": a.Cloud(t, pale); break;
                case "sparks": a.Stars(t, Star, tint); break;
                case "crown": a.Gems(t, tint); break;
                case "double": a.Rings(t, tint, pale); break;
                case "hearts": a.Hearts(t); break;
                case "flames": a.Flames(t); break;
                case "snow": a.Falling(t, Snow, 0.75F); break;
                case "petals": a.Falling(t, Petal, 0.75F); break;
                case "sparkle": a.Stars(t, GoldStar, -1); break;
            }
        }

        private static int Rgb(int rgb)
        {
            return FigureMesh.Rgb(rgb);
        }

        private bool Filled(int x, int y)
        {
            return ((mesh.Tex.Data[y * mesh.Tex.Width + x] >> 24) & 255) > 127;
        }

        // ---------- Die einzelnen Auren ----------

        /// <summary>Drei Planeten auf einer schrägen Bahn, jeder zieht kleine Würfel hinter sich her.</summary>
        private void Planets(float t, int tint, int pale)
        {
            float[] size = {1.15F, 0.85F, 0.65F};
            for (int i = 0; i < 3; i++)
            {
                float a = t * 0.05F + i * Turn / 3;
                Standing(i == 0 ? BandedOrb : Orb, a, 14, 15 + 6 * Sin(a), size[i], t * 0.04F, 0, i == 1 ? pale : tint);
                for (int k = 1; k <= 5; k++)
                {
                    float b = a - 0.25F - k * 0.21F;
                    Cube(Cos(b) * 14, 15 + 6 * Sin(b), Sin(b) * 14, 1.15F - k * 0.15F, k % 2 == 0 ? pale : tint);
                }
            }
        }

        /// <summary>Zwei Bänder aus Würfeln, die sich nach oben drehen.</summary>
        private void Helix(float t, int tint, int pale)
        {
            for (int k = 0; k < 44; k++)
            {
                float h = (k / 2 * 1.6F + t * 0.22F) % 35.2F;
                float a = h * 0.21F + k % 2 * Turn / 2 + t * 0.02F;
                float r = 11.5F - h * 0.1F;
                Cube(Cos(a) * r, h + 0.6F, Sin(a) * r, 0.3F + 0.75F * Sin(h / 35.2F * Turn / 2), k % 2 == 0 ? tint : pale);
            }
        }

        /// <summary>Runder Runenkreis, gleich wie im Spiel: zwei Ringe und aufsteigende Zeichen.</summary>
        public static void Circle(FigureMesh mesh, Texture circle, int rgb, float t)
        {
            mesh.Tex = circle;
            mesh.Soft = true;
            // Etwas dunkler als im Spiel, weil die Figur auf hellem Schnee steht.
            int tint = FigureMesh.Shade(rgb, 0.72F);
            int pale = FigureMesh.Shade(rgb, 0.95F);
            var a = new FigureAura(mesh);
            a.Flat(0, 0, t * 0.012F, 0.35F, tint);
            a.Flat(512, 0, -t * 0.02F, 0.5F, pale);
            for (int k = 0; k < 9; k++)
            {
                float h = (t * 0.13F + k * 5.3F) % 17;
                float b = k * Turn / 9 + Sin(t * 0.03F + k) * 0.12F;
                float part = Sin(h / 17 * Turn / 2);
                int cell = k % 3;
                float size = (cell == 0 ? 1.5F : 1.9F) * part;
                float x = Cos(b) * 13;
                float z = Sin(b) * 13;
                float ux = -Sin(b) * size;
                float uz = Cos(b) * size;
                int color = ((cell == 0 ? pale : tint) & 0xFFFFFF) | ((int)(255 * part) << 24);
                a.SoftPoint(x - ux, h + 1.5F + size, z - uz, cell * 256, 512, color);
                a.SoftPoint(x - ux, h + 1.5F - size, z - uz, cell * 256, 768, color);
                a.SoftPoint(x + ux, h + 1.5F - size, z + uz, cell * 256 + 256, 768, color);
                a.SoftPoint(x + ux, h + 1.5F + size, z + uz, cell * 256 + 256, 512, color);
            }
            mesh.Soft = false;
        }

        private void Flat(float tx, float ty, float angle, float h, int color)
        {
            for (int k = 0; k < 4; k++)
            {
                float cx = k < 2 ? -1 : 1;
                float cz = k == 0 || k == 3 ? -1 : 1;
                float x = (cx * Cos(angle) - cz * Sin(angle)) * 16.5F;
                float z = (cx * Sin(angle) + cz * Cos(angle)) * 16.5F;
                SoftPoint(x, h, z, tx + (cx + 1) * 256, ty + (cz + 1) * 256, color);
            }
        }

        private void SoftPoint(float x, float h, float z, float tu, float tv, int color)
        {
            mesh.Vertex(x / 16, (24 - h) / 16, z / 16, tu / 1024, tv / 1024, color, 0, -1, 0);
        }

        private void Cloud(float t, int color)
        {
            float y = 42 + Sin(t * 0.06F) * 0.8F;
            int shade = FigureMesh.Shade(color & 0xFFFFFF, 0.86F);
            Box(-8, y, -3.5F, 8, y + 3, 3.5F, shade);
            Box(-6, y + 0.6F, -5, 5, y + 4.4F, 4.5F, color);
            Box(-4.6F, y + 3, -3, 1.4F, y + 7, 3, color);
            Box(0.6F, y + 3, -2.4F, 6, y + 5.6F, 2.4F, color);
            Box(6, y + 0.8F, -2.4F, 9.4F, y + 3.6F, 2.2F, color);
            Box(-9.2F, y + 1, -2, -6, y + 3.4F, 2.6F, color);
        }

        private void Rain(float t, int tint)
        {
            for (int k = 0; k < 12; k++)
            {
                float h = 41 - (t * 0.9F + k * 9.7F) % 41;
                float a = k * Turn / 12;
                float r = 6 + k % 3 * 1.4F;
                Standing(Drop, a, r, h, 0.6F, 0, 0, tint);
            }
        }

        /// <summary>Sterne, die an wechselnden Stellen kurz aufblitzen.</summary>
        private void Stars(float t, int cell, int tint)
        {
            for (int k = 0; k < 10; k++)
            {
                float phase = t / 30 + k * 0.37F;
                int round = (int)Math.Floor(phase);
                float size = Blink[(int)((phase - round) * 8)];
                if (size > 0)
                {
                    float a = k * Turn / 10 + round * 1.9F;
                    Standing(cell, a, 9.5F + (k + round) % 4, 4 + (k * 11 + round * 7) % 32, size, 0, 0, tint);
                }
            }
        }

        /// <summary>Edelsteine kreisen über dem Kopf und drehen sich dabei.</summary>
        private void Gems(float t, int tint)
        {
            for (int k = 0; k < 5; k++)
            {
                float a = t * 0.04F + k * Turn / 5;
                Standing(Gem, a, 8.5F, 40 + Sin(t * 0.1F + k * 1.26F) * 0.8F, 0.72F, t * 0.08F, 0, tint);
            }
        }

        /// <summary>Zwei Ringe aus Balken, die gegeneinander laufen.</summary>
        private void Rings(float t, int tint, int pale)
        {
            for (int k = 0; k < 10; k++)
            {
                float a = k * Turn / 10;
                Standing(Bar, a + t * 0.035F, 12.5F, 8, 0.85F, 0, 0, k % 2 == 0 ? tint : pale);
                Standing(Bar, a - t * 0.035F, 12.5F, 23, 0.85F, 0, 0, k % 2 == 0 ? pale : tint);
            }
        }

        private void Hearts(float t)
        {
            for (int k = 0; k < 8; k++)
            {
                float h = (t * 0.2F + k * 14.25F) % 38;
                float a = k * Turn / 8 + Sin(t * 0.05F + k) * 0.25F;
                // Unten klein, in der Mitte groß, oben wieder klein.
                Standing(Heart, a, 11, h + 1, 0.3F + 0.55F * Sin(h / 38 * Turn / 2),
                        Sin(t * 0.06F + k * 2) * 0.7F, 0, -1);
            }
        }

        private void Flames(float t)
        {
            for (int k = 0; k < 8; k++)
            {
                float h = (t * 0.3F + k * 6.1F) % 20;
                Cube(Cos(k * 2.4F) * 10, 4 + h, Sin(k * 2.4F) * 10, 0.55F * (1 - h / 20), k % 2 == 0 ? Rgb(0xE28C3A) : Rgb(0xF6D678));
            }
            for (int k = 0; k < 11; k++)
            {
                int frame = (int)(t / 4 + k) % 2;
                float size = k % 3 == 0 ? 1.15F : 0.8F;
                Standing(Flame + frame, k * Turn / 11, 11.5F, 4 * size, size, 0, 0, -1);
            }
        }

        private void Falling(float t, int cell, float size)
        {
            for (int k = 0; k < 11; k++)
            {
                float h = 39 - (t * 0.16F + k * 11.3F) % 39;
                float a = k * Turn / 11 + Sin(h * 0.16F + k) * 0.3F;
                Standing(cell, a, 8.5F + k % 4 * 1.4F, h, k % 3 == 0 ? size : size * 0.72F, Sin(h * 0.2F + k) * 0.9F,
                        t * 0.03F + k, -1);
            }
        }

        // ---------- Formen ----------

        /// <summary>Figur, die vom Spieler weg schaut. spin dreht um die Hochachse, roll in der Bildebene.</summary>
        private void Standing(int cell, float angle, float radius, float height, float px, float spin, float roll, int tint)
        {
            if (px < 0.05F)
            {
                return;
            }
            float s = angle + spin;
            float ux = -Sin(s);
            float uz = Cos(s);
            float c = Cos(roll);
            float d = Sin(roll);
            float[] u = {ux * c, -d, uz * c};
            float[] v = {-ux * d, -c, -uz * d};
            float x = Cos(angle) * radius;
            float z = Sin(angle) * radius;
            // Runde Figuren: mehrere Scheiben ineinander, die kleineren sind dicker.
            int layers = cell == Orb || cell == BandedOrb || cell == Gem || cell == Heart ? 3
                : cell == Drop || cell == Flame || cell == Flame + 1 ? 2 : 1;
            int first = cell == Orb || cell == BandedOrb ? 4 : cell == Heart ? 2 : 1;
            Sprite(cell % 8 * 8, cell / 8 * 8, 8, x, height, z, u, v, px, first, tint);
            if (layers > 1)
            {
                Sprite(cell % 8 * 8, 16 + cell / 8 * 8, 8, x, height, z, u, v, px, first + 2, tint);
            }
            if (layers > 2)
            {
                int column = cell == Orb ? 32 : cell == Heart ? 40 : cell == Gem ? 48 : 56;
                Sprite(column, 32, 8, x, height, z, u, v, px, first + (first == 4 ? 3 : 4), tint);
            }
        }

        /// <summary>Bild mit Dicke. u zeigt nach rechts, v nach unten im Bild, Höhe nach oben positiv.</summary>
        private void Sprite(int tx, int ty, int n, float x, float h, float z, float[] u, float[] v, float px, int thick,
            int tint)
        {
            float[] w = {u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0]};
            float half = n / 2.0F;
            for (int f = -1; f <= 1; f += 2)
            {
                Corner(x, h, z, u, v, w, -half, -half, f * thick / 2.0F, px, tx, ty, tint, w, f);
                Corner(x, h, z, u, v, w, -half, half, f * thick / 2.0F, px, tx, ty + n, tint, w, f);
                Corner(x, h, z, u, v, w, half, half, f * thick / 2.0F, px, tx + n, ty + n, tint, w, f);
                Corner(x, h, z, u, v, w, half, -half, f * thick / 2.0F, px, tx + n, ty, tint, w, f);
            }
            int dark = FigureMesh.Shade(tint & 0xFFFFFF, 0.78F);
            for (int i = 0; i < n; i++)
            {
                for (int j = 0; j < n; j++)
                {
                    if (!Filled(tx + i, ty + j))
                    {
                        continue;
                    }
                    float a = i - half;
                    float b = j - half;
                    float tu = tx + i + 0.5F;
                    float tv = ty + j + 0.5F;
                    if (i == 0 || !Filled(tx + i - 1, ty + j))
                    {
                        Side(x, h, z, u, v, w, a, b, a, b + 1, px, thick, tu, tv, dark, u, -1);
                    }
                    if (i == n - 1 || !Filled(tx + i + 1, ty + j))
                    {
                        Side(x, h, z, u, v, w, a + 1, b, a + 1, b + 1, px, thick, tu, tv, dark, u, 1);
                    }
                    if (j == 0 || !Filled(tx + i, ty + j - 1))
                    {
                        Side(x, h, z, u, v, w, a, b, a + 1, b, px, thick, tu, tv, dark, v, -1);
                    }
                    if (j == n - 1 || !Filled(tx + i, ty + j + 1))
                    {
                        Side(x, h, z, u, v, w, a, b + 1, a + 1, b + 1, px, thick, tu, tv, dark, v, 1);
                    }
                }
            }
        }

        private void Side(float x, float h, float z, float[] u, float[] v, float[] w, float a0, float b0, float a1, float b1,
            float px, int thick, float tu, float tv, int color, float[] normal, int sign)
        {
            float half = thick / 2.0F;
            Corner(x, h, z, u, v, w, a0, b0, -half, px, tu, tv, color, normal, sign);
            Corner(x, h, z, u, v, w, a0, b0, half, px, tu, tv, color, normal, sign);
            Corner(x, h, z, u, v, w, a1, b1, half, px, tu, tv, color, normal, sign);
            Corner(x, h, z, u, v, w, a1, b1, -half, px, tu, tv, color, normal, sign);
        }

        private void Corner(float x, float h, float z, float[] u, float[] v, float[] w, float a, float b, float c, float px,
            float tu, float tv, int color, float[] normal, int sign)
        {
            Point(x + (u[0] * a + v[0] * b + w[0] * c) * px, h + (u[1] * a + v[1] * b + w[1] * c) * px,
                    z + (u[2] * a + v[2] * b + w[2] * c) * px, tu, tv, color, normal[0] * sign, normal[1] * sign, normal[2] * sign);
        }

        private void Cube(float x, float h, float z, float r, int color)
        {
            if (r > 0.08F)
            {
                Box(x - r, h - r, z - r, x + r, h + r, z + r, color);
            }
        }

        private void Box(float x0, float y0, float z0, float x1, float y1, float z1, int color)
        {
            Face(color, 0, 0, -1, new float[] { x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0 });
            Face(color, 0, 0, 1, new float[] { x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1 });
            Face(color, -1, 0, 0, new float[] { x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1 });
            Face(color, 1, 0, 0, new float[] { x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1 });
            Face(color, 0, -1, 0, new float[] { x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1 });
            Face(color, 0, 1, 0, new float[] { x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1 });
        }

        /// <summary>Einfarbige Fläche, benutzt das weiße Feld im Bild.</summary>
        private void Face(int color, float nx, float ny, float nz, float[] p)
        {
            for (int i = 0; i < 12; i += 3)
            {
                Point(p[i], p[i + 1], p[i + 2], 60, 12, color, nx, ny, nz);
            }
        }

        /// <summary>Füße bei 24 Pixeln, y zeigt nach unten.</summary>
        private void Point(float x, float h, float z, float tu, float tv, int color, float nx, float ny, float nz)
        {
            mesh.Vertex(x / 16, (24 - h) / 16, z / 16, tu / 64, tv / 64, color, nx, -ny, nz);
        }

        private static float Sin(float a)
        {
            return (float)Math.Sin(a);
        }

        private static float Cos(float a)
        {
            return (float)Math.Cos(a);
        }
    }
}
