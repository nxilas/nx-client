using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;

namespace NxLauncher
{
    /// <summary>
    /// Malt die Landschaft der Startseite mit weichen Formen: Winternacht mit Mond, Bergen, Tannen, Haus und Laterne.
    /// Alle Maße sind Einheiten, die mit dem Fenster mitwachsen.
    /// </summary>
    internal static class Scene
    {
        private static Graphics g;
        private static float w;
        private static float h;

        public static Color Rgb(int rgb)
        {
            return Color.FromArgb(255, (rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255);
        }

        /// <summary>Fester Zufall: gleiche Stelle, gleicher Wert.</summary>
        public static float Rnd(int x, int y, int seed)
        {
            unchecked
            {
                int n = x * 374761393 + y * 668265263 + seed * 1274126177;
                n = (n ^ ((n >> 13) & 0x7FFFF)) * 1103515245;
                n = n ^ ((n >> 16) & 0xFFFF);
                return (n & 0xFFFF) / 65535F;
            }
        }

        private static float Smooth(float x, int seed)
        {
            int i = (int)Math.Floor(x);
            float f = x - i;
            f = f * f * (3 - 2 * f);
            return Rnd(i, 0, seed) * (1 - f) + Rnd(i + 1, 0, seed) * f;
        }

        private static void Dot(Color color, float x, float y, float r)
        {
            using (var brush = new SolidBrush(color))
            {
                g.FillEllipse(brush, x - r, y - r, r * 2, r * 2);
            }
        }

        private static void Light(float x, float y, float r, Color color, int power)
        {
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(x - r, y - r, r * 2, r * 2);
                using (var glow = new PathGradientBrush(path))
                {
                    // Innen hell, nach außen sanft auslaufend.
                    glow.InterpolationColors = new ColorBlend
                    {
                        Colors = new[] { Color.FromArgb(0, color), Color.FromArgb(power / 6, color), Color.FromArgb(power / 2, color), Color.FromArgb(power, color) },
                        Positions = new[] { 0F, 0.35F, 0.7F, 1F }
                    };
                    g.FillPath(glow, path);
                }
            }
        }

        private static void Box(Color color, float x, float y, float bw, float bh, float radius)
        {
            using (GraphicsPath path = Theme.RoundPath(new RectangleF(x, y, bw, bh), radius))
            using (var brush = new SolidBrush(color))
            {
                g.FillPath(brush, path);
            }
        }

        /// <summary>Füllt alles unter einer Linie mit einem Farbverlauf. at = Höhe der jeweiligen Farbe.</summary>
        private static void Below(List<PointF> line, float[] at, params Color[] colors)
        {
            float top = at[0];
            float bottom = Math.Max(h + 2, at[at.Length - 1] + 1);
            using (var path = new GraphicsPath())
            {
                path.AddCurve(line.ToArray(), 0.5F);
                path.AddLine(line[line.Count - 1].X, bottom, line[0].X, bottom);
                path.CloseFigure();
                using (var brush = new LinearGradientBrush(new RectangleF(-20, top - 1, w + 40, bottom - top + 2), colors[0], colors[0], 90F))
                {
                    var blend = new ColorBlend(at.Length + 1);
                    for (int i = 0; i < at.Length; i++)
                    {
                        blend.Colors[i] = colors[i];
                        blend.Positions[i] = i == 0 ? 0F : (at[i] - top) / (bottom - top);
                    }
                    blend.Colors[at.Length] = colors[at.Length - 1];
                    blend.Positions[at.Length] = 1F;
                    brush.InterpolationColors = blend;
                    g.FillPath(brush, path);
                }
            }
        }

        private static List<PointF> Ridge(float foot, float height, float width, int seed)
        {
            var line = new List<PointF>();
            for (float x = -9; x <= w + 9; x += 3)
            {
                float p = (x - w / 2 + 1000) / width;
                float n = Smooth(p, seed) * 0.68F + Smooth(p * 2.6F, seed + 1) * 0.25F + Smooth(p * 6F, seed + 2) * 0.07F;
                line.Add(new PointF(x, foot - n * height));
            }
            return line;
        }

        private static List<PointF> Drift(float y, float amount, float width, int seed)
        {
            var line = new List<PointF>();
            for (float x = -12; x <= w + 12; x += 6)
            {
                line.Add(new PointF(x, y - Smooth((x - w / 2 + 1000) / width, seed) * amount));
            }
            return line;
        }

        /// <summary>Tanne aus geschwungenen Stufen. Ohne Schnee ist sie nur ein Schatten.</summary>
        private static void Pine(float x, float foot, float size, Color lit, Color dark, Color snow)
        {
            Box(Theme.Mix(dark, Rgb(0x2A1710), 0.5F), x - size * 0.035F, foot - size * 0.16F, size * 0.07F, size * 0.17F, 0.5F);
            const int tiers = 4;
            for (int k = tiers - 1; k >= 0; k--)
            {
                float top = foot - size + size * 0.185F * k;
                float bottom = top + size * (0.27F + 0.025F * k);
                float half = size * (0.12F + 0.062F * k);
                using (var path = new GraphicsPath())
                {
                    path.AddBezier(x, top, x + half * 0.22F, top + (bottom - top) * 0.55F, x + half * 0.6F, bottom - size * 0.04F, x + half, bottom - size * 0.015F);
                    path.AddBezier(x + half, bottom - size * 0.015F, x + half * 0.5F, bottom + size * 0.035F, x - half * 0.5F, bottom + size * 0.035F, x - half, bottom - size * 0.015F);
                    path.AddBezier(x - half, bottom - size * 0.015F, x - half * 0.6F, bottom - size * 0.04F, x - half * 0.22F, top + (bottom - top) * 0.55F, x, top);
                    using (var brush = new LinearGradientBrush(new RectangleF(x - half - 1, top - 1, half * 2 + 2, bottom - top + size * 0.05F + 2), lit, dark, 60F))
                    {
                        g.FillPath(brush, path);
                    }
                }
                if (snow.A == 0)
                {
                    continue;
                }
                float edge = top + (bottom - top) * 0.62F;
                float reach = half * 0.56F;
                using (var path = new GraphicsPath())
                {
                    path.AddBezier(x, top, x + reach * 0.3F, top + (edge - top) * 0.6F, x + reach * 0.7F, edge - size * 0.02F, x + reach, edge);
                    path.AddBezier(x + reach, edge, x + reach * 0.8F, edge + size * 0.03F, x + reach * 0.4F, edge + size * 0.02F, x + reach * 0.3F, edge - size * 0.012F);
                    path.AddBezier(x + reach * 0.3F, edge - size * 0.012F, x + reach * 0.1F, edge + size * 0.045F, x - reach * 0.3F, edge + size * 0.045F, x - reach * 0.4F, edge - size * 0.008F);
                    path.AddBezier(x - reach * 0.4F, edge - size * 0.008F, x - reach * 0.6F, edge + size * 0.025F, x - reach * 0.9F, edge + size * 0.02F, x - reach, edge);
                    path.AddBezier(x - reach, edge, x - reach * 0.7F, edge - size * 0.02F, x - reach * 0.3F, top + (edge - top) * 0.6F, x, top);
                    using (var brush = new SolidBrush(snow))
                    {
                        g.FillPath(brush, path);
                    }
                }
            }
        }

        private static void Cabin(float x, float foot, Color night, Color white)
        {
            Color wood = Theme.Mix(Rgb(0x6B4431), night, 0.30F);
            Color dark = Theme.Mix(wood, night, 0.55F);
            Box(Theme.Mix(Rgb(0x6A5560), night, 0.35F), x + 6, foot - 30, 4.4F, 12, 0.8F);
            Box(white, x + 5.2F, foot - 31, 6, 2.4F, 1.2F);
            Box(wood, x - 13, foot - 15, 26, 15.5F, 1.2F);
            using (var pen = new Pen(Color.FromArgb(90, dark), 0.5F))
            {
                for (int k = 1; k < 5; k++)
                {
                    g.DrawLine(pen, x - 12.5F, foot - 15 + k * 3, x + 12.5F, foot - 15 + k * 3);
                }
            }
            using (var path = new GraphicsPath())
            {
                // Dickes, rundes Schneedach.
                path.AddBezier(x - 17.5F, foot - 13, x - 12, foot - 17, x - 7, foot - 27.5F, x, foot - 27.5F);
                path.AddBezier(x, foot - 27.5F, x + 7, foot - 27.5F, x + 12, foot - 17, x + 17.5F, foot - 13);
                path.AddBezier(x + 17.5F, foot - 13, x + 17, foot - 10.5F, x + 13, foot - 11.5F, x + 11, foot - 13);
                path.AddBezier(x + 11, foot - 13, x + 5, foot - 11, x - 5, foot - 11, x - 11, foot - 13);
                path.AddBezier(x - 11, foot - 13, x - 13, foot - 11.5F, x - 17, foot - 10.5F, x - 17.5F, foot - 13);
                using (var brush = new LinearGradientBrush(new RectangleF(x - 18, foot - 28.5F, 36, 20), white, Theme.Mix(white, night, 0.35F), 75F))
                {
                    g.FillPath(brush, path);
                }
            }
            using (var door = new GraphicsPath())
            {
                door.AddArc(x - 2.6F, foot - 9.4F, 5.2F, 5.2F, 180, 180);
                door.AddLine(x + 2.6F, foot + 0.5F, x - 2.6F, foot + 0.5F);
                door.CloseFigure();
                using (var brush = new SolidBrush(dark))
                {
                    g.FillPath(brush, door);
                }
            }
            foreach (int side in new[] { -1, 1 })
            {
                float wx = x + side * 7.6F;
                Light(wx, foot - 6.6F, 13, Rgb(0xFFB040), 110);
                Box(Rgb(0xFFCF70), wx - 2.6F, foot - 9.4F, 5.2F, 5.2F, 1.4F);
                using (var pen = new Pen(dark, 0.6F))
                {
                    g.DrawLine(pen, wx, foot - 9.4F, wx, foot - 4.2F);
                    g.DrawLine(pen, wx - 2.6F, foot - 6.8F, wx + 2.6F, foot - 6.8F);
                }
            }
        }

        private static void Lantern(float x, float ground)
        {
            float lx = x - 11;
            float ly = ground - 27;
            Light(lx, ly, 44, Rgb(0xFFA63A), 135);
            using (var pen = new Pen(Rgb(0x34303F), 2.4F) { StartCap = LineCap.Round, EndCap = LineCap.Round })
            using (var path = new GraphicsPath())
            {
                path.AddLine(x, ground + 1, x, ground - 33);
                path.AddBezier(x, ground - 33, x, ground - 43, lx, ground - 43, lx, ground - 36);
                g.DrawPath(pen, path);
            }
            Box(Rgb(0x34303F), lx - 4.4F, ly - 7.6F, 8.8F, 3, 1.5F);
            Box(Rgb(0x34303F), lx - 3.6F, ly + 4.4F, 7.2F, 2.2F, 1.1F);
            Box(Rgb(0xFFB84D), lx - 3.6F, ly - 5, 7.2F, 10, 2.6F);
            Box(Rgb(0xFFF1BE), lx - 1.7F, ly - 3, 3.4F, 6, 1.7F);
            using (var mound = new SolidBrush(Color.FromArgb(255, 232, 226, 252)))
            {
                g.FillEllipse(mound, x - 5, ground, 10, 2.6F);
            }
        }

        /// <summary>Malt eine Ebene: 0 Himmel, 1 Berge, 2 ferner Wald, 3 nahe Bäume und Haus, 4 Schnee und Laterne. unit = Größe einer Einheit, cx = Mitte der Figur, ground = Höhe der Füße, beides in Einheiten.</summary>
        public static void Paint(Graphics target, float width, float height, float unit, float cx, float ground, Color accent, int layer)
        {
            g = target;
            w = width / unit;
            h = height / unit;
            g.ScaleTransform(unit, unit);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.PixelOffsetMode = PixelOffsetMode.Half;

            Color top = Theme.Mix(Rgb(0x080916), accent, 0.07F);
            Color mid = Theme.Mix(Rgb(0x1D1A3E), accent, 0.26F);
            Color glow = Theme.Mix(Theme.Mix(Rgb(0xF08FA0), accent, 0.45F), Color.White, 0.08F);
            Color white = Theme.Mix(Rgb(0xECEEFF), accent, 0.09F);
            Color night = Theme.Mix(Rgb(0x100D20), accent, 0.10F);
            float line = ground - 14;

            if (layer == 0)
            {
                var sky = new List<PointF> { new PointF(-20, -2), new PointF(w / 2, -2), new PointF(w + 20, -2) };
                Below(sky, new[] { -2F, line * 0.55F, line }, top, mid, Theme.Mix(mid, glow, 0.72F));
                for (int i = 0; i < w * line / 420; i++)
                {
                    float r = 0.22F + 0.42F * Rnd(i, 3, 5) * Rnd(i, 4, 5);
                    Dot(Color.FromArgb(90 + (int)(150 * Rnd(i, 3, 5)), white), Rnd(i, 1, 5) * w, Rnd(i, 2, 5) * line * 0.66F, r);
                }

                // Rechts steht der Serverkasten, davor muss der Mond frei bleiben.
                float mx = Math.Min(cx + 60, cx * 2 - 16);
                const float my = 31;
                Light(mx, my, 54, Theme.Mix(white, accent, 0.4F), 120);
                Color moon = Theme.Mix(Rgb(0xFFF6E0), accent, 0.04F);
                Dot(moon, mx, my, 11.5F);
                Color spot = Color.FromArgb(70, Theme.Mix(moon, accent, 0.7F));
                Dot(spot, mx - 4, my - 3.6F, 2.9F);
                Dot(spot, mx + 4.4F, my + 0.6F, 2.1F);
                Dot(spot, mx - 2.2F, my + 5.2F, 1.8F);
                Dot(spot, mx + 3.2F, my - 6.4F, 1.2F);
                Dot(spot, mx + 3.4F, my + 6.6F, 1F);

                for (int k = 0; k < 8; k++)
                {
                    float x = Rnd(k, 7, 9) * w;
                    float y = line * (0.3F + 0.4F * Rnd(k, 8, 9));
                    float size = 14 + Rnd(k, 9, 9) * 18;
                    using (var brush = new SolidBrush(Color.FromArgb(20, glow)))
                    {
                        g.FillEllipse(brush, x - size, y, size * 2, 4);
                        g.FillEllipse(brush, x - size * 0.3F, y - 2.4F, size * 1.7F, 4);
                        g.FillEllipse(brush, x - size * 1.4F, y + 2, size * 1.8F, 3.4F);
                    }
                }
            }
            else if (layer == 1)
            {
                Color haze = Theme.Mix(mid, glow, 0.62F);
                Below(Ridge(line + 2, 84, 40, 24), new[] { line - 72, line - 46, line - 22, line + 4 },
                    Theme.Mix(glow, white, 0.72F), Theme.Mix(glow, white, 0.25F), Theme.Mix(mid, glow, 0.42F), haze);
                Below(Ridge(line + 6, 46, 34, 33), new[] { line - 40, line - 20, line + 6 },
                    Theme.Mix(mid, glow, 0.34F), Theme.Mix(mid, glow, 0.14F), Theme.Mix(mid, glow, 0.46F));
            }
            else if (layer == 2)
            {
                Color far = Theme.Mix(mid, night, 0.35F);
                for (int x = -4; x < w + 6; x += 5)
                {
                    Pine(x + Rnd(x, 2, 41) * 4, line + 7, 13 + Rnd(x, 1, 41) * 13, Theme.Mix(far, glow, 0.16F), far, Color.Transparent);
                }
                Below(Drift(line + 7, 3, 40, 71), new[] { line + 3, ground }, Theme.Mix(far, white, 0.42F), Theme.Mix(far, white, 0.6F));
            }
            else if (layer == 3)
            {
                Color needle = Theme.Mix(night, Rgb(0x0E2A2E), 0.35F);
                Color bright = Theme.Mix(needle, Rgb(0x4A828A), 0.5F);
                for (int k = 0; k * 13 < w + 20; k++)
                {
                    float x = k * 13 - 6 + Rnd(k, 4, 53) * 8;
                    float size = 30 + Rnd(k, 5, 53) * 24;
                    if (Math.Abs(x - cx) < 30 || Math.Abs(x - cx + 62) < 20)
                    {
                        continue;
                    }
                    Pine(x, ground - 3 + Rnd(k, 6, 53) * 2, size, bright, needle, Color.FromArgb(205, Theme.Mix(bright, white, 0.78F)));
                }
                Cabin(cx - 62, ground - 4, night, white);
            }
            else if (layer == 4)
            {
                // Sanfte Schneehügel, nach unten immer dunkler, damit die Knöpfe gut zu lesen sind.
                Color shade = Theme.Mix(white, mid, 0.42F);
                Below(Drift(ground - 3, 3.4F, 46, 81), new[] { ground - 7, ground + 4, ground + 26, h }, white, Theme.Mix(white, shade, 0.35F), shade, Theme.Mix(mid, night, 0.4F));
                Below(Drift(ground + 19, 8, 58, 91), new[] { ground + 10, ground + 34, h }, Theme.Mix(white, mid, 0.30F), Theme.Mix(white, mid, 0.68F), Theme.Mix(mid, night, 0.55F));
                Below(Drift(ground + 38, 12, 72, 97), new[] { ground + 25, ground + 46, h }, Theme.Mix(white, mid, 0.55F), Theme.Mix(mid, white, 0.10F), Theme.Mix(mid, night, 0.75F));
                Lantern(cx + 45, ground - 1);
            }
            g = null;
        }
    }
}
