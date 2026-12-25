using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace NxLauncher
{
    /// <summary>Farben und Bausteine der Oberfläche.</summary>
    internal static class Theme
    {
        public static readonly Color Back = Color.FromArgb(30, 28, 34);
        public static readonly Color Side = Color.FromArgb(24, 22, 27);
        public static readonly Color Card = Color.FromArgb(42, 40, 47);
        public static readonly Color Row = Color.FromArgb(59, 56, 65);
        public static Color Accent = Color.FromArgb(143, 66, 245);
        public static Color DarkAccent = Color.FromArgb(76, 31, 143);
        public static readonly Color Light = Color.FromArgb(240, 236, 224);
        public static readonly Color Muted = Color.FromArgb(158, 152, 164);
        public static readonly Color Good = Color.FromArgb(143, 190, 96);
        public static readonly Color Middle = Color.FromArgb(224, 178, 74);
        public static readonly Color Bad = Color.FromArgb(206, 90, 78);

        /// <summary>Setzt die Farbe der Oberfläche, der dunkle Ton ist halb so hell.</summary>
        public static void SetAccent(Color color)
        {
            Accent = Color.FromArgb(color.R, color.G, color.B);
            DarkAccent = Color.FromArgb(color.R / 2, color.G / 2, color.B / 2);
        }

        [DllImport("uxtheme.dll", CharSet = CharSet.Unicode)]
        private static extern int SetWindowTheme(IntPtr window, string app, string ids);

        [DllImport("dwmapi.dll")]
        private static extern int DwmSetWindowAttribute(IntPtr window, int attribute, ref int value, int size);

        /// <summary>Dunkle Titelleiste. Ältere Windows-Versionen kennen das nicht, dann bleibt sie hell.</summary>
        public static void DarkTitle(Form form)
        {
            form.HandleCreated += (s, e) =>
            {
                try
                {
                    int on = 1;
                    DwmSetWindowAttribute(form.Handle, 20, ref on, sizeof(int));
                }
                catch (Exception)
                {
                    // Nur Aussehen, darf nie den Start verhindern.
                }
            };
        }

        /// <summary>Mischt zwei Farben, part = 0 ist nur a.</summary>
        public static Color Mix(Color a, Color b, float part)
        {
            return Color.FromArgb((int)(a.R + (b.R - a.R) * part), (int)(a.G + (b.G - a.G) * part), (int)(a.B + (b.B - a.B) * part));
        }

        /// <summary>Zeichnet einen Bildausschnitt mit harten Pixeln.</summary>
        public static void DrawPixels(Graphics g, Image image, Rectangle target, Rectangle source)
        {
            g.InterpolationMode = InterpolationMode.NearestNeighbor;
            g.PixelOffsetMode = PixelOffsetMode.Half;
            g.DrawImage(image, target, source, GraphicsUnit.Pixel);
            g.PixelOffsetMode = PixelOffsetMode.Default;
        }

        /// <summary>Dunkle Bildlaufleiste.</summary>
        public static void DarkScroll(Control control)
        {
            control.HandleCreated += (s, e) => SetWindowTheme(control.Handle, "DarkMode_Explorer", null);
        }

        public static Label Text(string text, Color color, float size, bool bold, int x, int y, int width, int height)
        {
            return new Label
            {
                Text = text,
                ForeColor = color,
                BackColor = Color.Transparent,
                Font = new Font("Segoe UI", size, bold ? FontStyle.Bold : FontStyle.Regular),
                Bounds = new Rectangle(x, y, width, height)
            };
        }

        public static Button Button(string text, Color color, int x, int y, int width, int height)
        {
            var button = new NxButton
            {
                Text = text,
                BackColor = color,
                ForeColor = Light,
                Bounds = new Rectangle(x, y, width, height),
                Cursor = Cursors.Hand,
                Font = new Font("Segoe UI", 10F, FontStyle.Bold)
            };
            return button;
        }
    }

    /// <summary>Flacher Knopf mit heller Ober- und dunkler Unterkante, wie aus einem Pixelspiel.</summary>
    internal class NxButton : Button
    {
        /// <summary>Kleine zweite Zeile unter dem Text, z. B. die Version.</summary>
        public string Sub;
        /// <summary>Großer Hauptknopf mit Leuchten und Play-Dreieck.</summary>
        public bool Glow;
        protected bool Hover;
        private bool down;

        public NxButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer, true);
            FlatStyle = FlatStyle.Flat;
            FlatAppearance.BorderSize = 0;
        }

        protected override void OnMouseEnter(EventArgs e)
        {
            Hover = true;
            Invalidate();
            base.OnMouseEnter(e);
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            Hover = false;
            down = false;
            Invalidate();
            base.OnMouseLeave(e);
        }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            down = true;
            Invalidate();
            base.OnMouseDown(e);
        }

        protected override void OnMouseUp(MouseEventArgs e)
        {
            down = false;
            Invalidate();
            base.OnMouseUp(e);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            Color color = Enabled ? BackColor : Theme.Mix(BackColor, Theme.Back, 0.5F);
            if (Hover && Enabled)
            {
                color = Theme.Mix(color, Color.White, 0.12F);
            }
            int edge = Height >= 50 ? 4 : 2;
            if (Glow)
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                int spread = Hover ? 12 : 8;
                for (int k = spread; k > 0; k -= 2)
                {
                    using (var halo = new SolidBrush(Color.FromArgb(10, Theme.Mix(color, Color.White, 0.3F))))
                    {
                        g.FillRectangle(halo, -k, -k, Width + k * 2, Height + k * 2);
                    }
                }
                using (var grad = new LinearGradientBrush(new Rectangle(0, 0, Width, Height),
                    Theme.Mix(color, Color.White, 0.22F), Theme.Mix(color, Color.Black, 0.18F), 90F))
                {
                    g.FillRectangle(grad, 0, 0, Width, Height);
                }
                using (var dark = new SolidBrush(Theme.Mix(color, Color.Black, 0.4F)))
                {
                    if (!down)
                    {
                        g.FillRectangle(dark, 0, Height - edge, Width, edge);
                    }
                }
                using (var tri = new SolidBrush(Color.FromArgb(235, 255, 255, 255)))
                {
                    int cy = down ? Height / 2 + 1 : Height / 2;
                    int tx = 26;
                    g.FillPolygon(tri, new[]
                    {
                        new Point(tx, cy - 11), new Point(tx + 18, cy), new Point(tx, cy + 11)
                    });
                }
            }
            else
            {
            using (var fill = new SolidBrush(color))
            using (var light = new SolidBrush(Theme.Mix(color, Color.White, down ? 0F : 0.18F)))
            using (var dark = new SolidBrush(Theme.Mix(color, Color.Black, 0.35F)))
            {
                g.FillRectangle(fill, 0, 0, Width, Height);
                g.FillRectangle(light, 0, 0, Width, edge / 2);
                if (!down)
                {
                    g.FillRectangle(dark, 0, Height - edge, Width, edge);
                }
            }
            }
            int lift = string.IsNullOrEmpty(Sub) ? 0 : 7;
            var area = new Rectangle(0, (down ? 1 : -1) - lift, Width, Height);
            const TextFormatFlags flags = TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter
                | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix;
            if (Height >= 50)
            {
                var shadow = new Rectangle(area.X + 2, area.Y + 2, area.Width, area.Height);
                TextRenderer.DrawText(g, Text, Font, shadow, Theme.Mix(color, Color.Black, 0.45F), flags);
            }
            TextRenderer.DrawText(g, Text, Font, area, Enabled ? ForeColor : Theme.Muted, flags);
            if (!string.IsNullOrEmpty(Sub))
            {
                var below = new Rectangle(0, Height / 2 + 4 + (down ? 1 : 0), Width, Height / 2 - 6);
                using (var small = new Font(Font.FontFamily, 8.5F, FontStyle.Regular))
                {
                    TextRenderer.DrawText(g, Sub, small, below, Theme.Mix(ForeColor, color, 0.35F), flags);
                }
            }
        }
    }

    /// <summary>Eintrag in der linken Leiste mit Pixelsymbol.</summary>
    internal sealed class NxTab : NxButton
    {
        private static readonly Image Icons = Images.Embedded("icons.png");
        private readonly int icon;
        private bool active;

        public NxTab(string text, int icon)
        {
            this.icon = icon;
            Text = text;
            BackColor = Theme.Side;
            Cursor = Cursors.Hand;
            TabStop = false;
            Font = new Font("Segoe UI", 10.5F, FontStyle.Bold);
        }

        public bool Active
        {
            get { return active; }
            set
            {
                active = value;
                Invalidate();
            }
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            using (var fill = new SolidBrush(active ? Theme.Row : Hover ? Theme.Card : Theme.Side))
            {
                g.FillRectangle(fill, 0, 0, Width, Height);
            }
            if (active)
            {
                using (var stripe = new SolidBrush(Theme.Accent))
                {
                    g.FillRectangle(stripe, 0, 0, 4, Height);
                }
            }
            Theme.DrawPixels(g, Icons, new Rectangle(18, (Height - 24) / 2, 24, 24),
                new Rectangle(icon * 12, active || Hover ? 12 : 0, 12, 12));
            TextRenderer.DrawText(g, Text, Font, new Rectangle(52, 0, Width - 54, Height), active || Hover ? Theme.Light : Theme.Muted,
                TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix);
        }
    }

    /// <summary>Serverlogo, vor dem Laden ein Buchstabe, und vier Balken für die Verbindung.</summary>
    internal sealed class ServerIcon : Control
    {
        private Image image;
        private readonly string letter;

        public ServerIcon(string address)
        {
            DoubleBuffered = true;
            letter = address.Substring(0, 1).ToUpperInvariant();
        }

        public void SetImage(Image value)
        {
            image = value;
            Invalidate();
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing && image != null)
            {
                image.Dispose();
                image = null;
            }
            base.Dispose(disposing);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            if (image != null)
            {
                e.Graphics.InterpolationMode = InterpolationMode.HighQualityBicubic;
                e.Graphics.DrawImage(image, new Rectangle(0, 0, Width, Height));
                return;
            }
            using (var back = new SolidBrush(Theme.DarkAccent))
            {
                e.Graphics.FillRectangle(back, 0, 0, Width, Height);
            }
            using (var font = new Font("Segoe UI", 14F, FontStyle.Bold))
            {
                TextRenderer.DrawText(e.Graphics, letter, font, new Rectangle(0, 0, Width, Height), Theme.Light,
                    TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            }
        }
    }

    /// <summary>Vier Balken wie in der Serverliste vom Spiel.</summary>
    internal sealed class PingBars : Control
    {
        private long ping = -1;

        public PingBars()
        {
            DoubleBuffered = true;
            Size = new Size(18, 14);
        }

        public void SetPing(long value)
        {
            ping = value;
            Invalidate();
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            int count = ping < 0 ? 0 : ping < 60 ? 4 : ping < 120 ? 3 : ping < 220 ? 2 : 1;
            Color color = count >= 3 ? Theme.Good : count == 2 ? Theme.Middle : Theme.Bad;
            for (int i = 0; i < 4; i++)
            {
                using (var brush = new SolidBrush(i < count ? color : Theme.Mix(BackColor, Color.White, 0.12F)))
                {
                    int height = 5 + i * 3;
                    e.Graphics.FillRectangle(brush, i * 5, 14 - height, 3, height);
                }
            }
        }
    }

    /// <summary>Startseite mit gemaltem Pixelbild und der eigenen Figur. Alles wird doppelt so groß gezeichnet.</summary>
    internal sealed class HeroPanel : Panel
    {
        public readonly Avatar Figure = new Avatar();

        private int RightEdge { get { return Math.Max(360, Width - 300); } }
        private float Scale { get { return Math.Max(1.05F, Math.Min(RightEdge / 320F, Height * 0.56F / Avatar.Height)); } }
        private int FigW { get { return (int)(Avatar.Width * Scale); } }
        private int FigH { get { return (int)(Avatar.Height * Scale); } }
        private int FigLeft { get { return CenterX - FigW / 2; } }
        private int CenterX { get { return RightEdge / 2; } }
        private int FigTop { get { return (int)(Height * 0.16F); } }

        private Rectangle FigureArea
        {
            get { return new Rectangle(CenterX - FigW / 2, FigTop, FigW, FigH); }
        }

        private readonly Bitmap figureImage = Avatar.NewImage();
        private readonly Timer timer = new Timer { Interval = 66 };
        private readonly float[] stars = NewStars();
        private readonly float[] snow = NewSnow();
        private float time;
        private Control launch;
        private Control direct;
        private Control info;

        private static float[] NewStars()
        {
            var random = new Random(7);
            var list = new System.Collections.Generic.List<float>();
            for (int i = 0; i < 80; i++)
            {
                list.Add((float)random.NextDouble());
                list.Add((float)(random.NextDouble() * 0.62));
                list.Add(1F + (float)random.NextDouble() * 2.6F);
                list.Add((float)(random.NextDouble() * 6.28)); // Phase fürs Funkeln
            }
            return list.ToArray();
        }

        private static float[] NewSnow()
        {
            var random = new Random(13);
            var list = new System.Collections.Generic.List<float>();
            for (int i = 0; i < 55; i++)
            {
                list.Add((float)random.NextDouble());          // x
                list.Add((float)random.NextDouble());          // y
                list.Add(1.3F + (float)random.NextDouble() * 2.6F); // Größe
                list.Add(0.004F + (float)random.NextDouble() * 0.008F); // Falltempo
                list.Add((float)(random.NextDouble() * 6.28)); // Phase
            }
            return list.ToArray();
        }

        /// <summary>Merkt sich die Knöpfe unter der Figur, damit sie immer mittig stehen.</summary>
        public void Attach(Control launchButton, Control directButton, Control infoLabel)
        {
            launch = launchButton;
            direct = directButton;
            info = infoLabel;
            PositionControls();
        }

        public void PositionControls()
        {
            if (launch == null)
            {
                return;
            }
            int w = Math.Max(230, Math.Min(330, RightEdge - 150));
            int y = FigTop + FigH - 20;
            launch.SetBounds(CenterX - w / 2, y, w, 66);
            direct.SetBounds(CenterX - w / 2, y + 74, w, 34);
            info.SetBounds(CenterX - 170, y + (direct.Visible ? 112 : 74), 340, 22);
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            PositionControls();
            Invalidate();
        }

        public HeroPanel()
        {
            DoubleBuffered = true;
            BackColor = Color.FromArgb(14, 9, 22);
            Figure.Render(figureImage, time);
            timer.Tick += (s, e) =>
            {
                // Nur bewegen, wenn man hinschaut. So kostet es beim Spielen keine Leistung.
                if (Visible && Form.ActiveForm != null)
                {
                    time += 1F;
                    Figure.Render(figureImage, time);
                    Invalidate();
                }
            };
            timer.Start();
        }

        public void Redraw()
        {
            Figure.Render(figureImage, time);
            Invalidate();
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                timer.Dispose();
                figureImage.Dispose();
            }
            base.Dispose(disposing);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            using (var bg = new LinearGradientBrush(new Rectangle(0, 0, Width, Math.Max(1, Height)),
                Color.FromArgb(34, 20, 56), Color.FromArgb(7, 5, 14), 90F))
            {
                g.FillRectangle(bg, 0, 0, Width, Height);
            }
            DrawHorizonGlow(g);
            DrawGrid(g);
            DrawStars(g);
            DrawStage(g);
            DrawReflection(g);
            Theme.DrawPixels(g, figureImage, FigureArea, new Rectangle(0, 0, Avatar.Width, Avatar.Height));
            DrawSnow(g);
            DrawName(g);
            base.OnPaint(e);
        }

        private float Horizon { get { return Height * 0.46F; } }

        /// <summary>Weicher Lichtschein am Horizont, damit der Boden lebt.</summary>
        private void DrawHorizonGlow(Graphics g)
        {
            var rect = new Rectangle(CenterX - Width, (int)(Horizon - Height * 0.34F), Width * 2, (int)(Height * 0.5F));
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(rect);
                using (var glow = new PathGradientBrush(path))
                {
                    glow.CenterColor = Color.FromArgb(95, Theme.Accent);
                    glow.SurroundColors = new[] { Color.FromArgb(0, Theme.Accent) };
                    g.FillPath(glow, path);
                }
            }
        }

        /// <summary>Leuchtender Boden mit Fluchtpunkt und heller Horizontlinie.</summary>
        private void DrawGrid(Graphics g)
        {
            float vx = CenterX;
            float horizon = Horizon;
            // Bodenlinien laufen langsam auf einen zu, das gibt Bewegung.
            float shift = (time * 0.014F) % 1F;
            using (var pen = new Pen(Color.FromArgb(70, Theme.Accent), 1F))
            {
                for (int i = -10; i <= 10; i++)
                {
                    float bottomX = vx + i * (Width * 0.16F);
                    pen.Color = Color.FromArgb(i == 0 ? 120 : 70, Theme.Accent);
                    g.DrawLine(pen, vx, horizon, bottomX, Height);
                }
                for (int k = 0; k <= 11; k++)
                {
                    float t = (k + shift) / 11F;
                    if (t <= 0F || t > 1F)
                    {
                        continue;
                    }
                    float y = horizon + (Height - horizon) * (t * t);
                    pen.Color = Color.FromArgb((int)(18 + 80 * t), Theme.Accent);
                    g.DrawLine(pen, vx - Width * t, y, vx + Width * t, y);
                }
            }
            using (var line = new Pen(Color.FromArgb(150, Theme.Mix(Theme.Accent, Color.White, 0.5F)), 2F))
            {
                g.DrawLine(line, vx - Width * 0.5F, horizon, vx + Width * 0.5F, horizon);
            }
        }

        private void DrawStars(Graphics g)
        {
            for (int i = 0; i < stars.Length; i += 4)
            {
                float cx = stars[i] * Width;
                float cy = stars[i + 1] * Height;
                float r = stars[i + 2];
                // Funkeln: Helligkeit wandert langsam auf und ab.
                float twinkle = 0.35F + 0.45F * (float)(0.5 + 0.5 * Math.Sin(time * 0.08 + stars[i + 3]));
                int a = (int)(twinkle * 255);
                using (var brush = new SolidBrush(Color.FromArgb(a, 236, 232, 247)))
                {
                    g.FillPolygon(brush, new[]
                    {
                        new PointF(cx, cy - r * 2), new PointF(cx + r, cy),
                        new PointF(cx, cy + r * 2), new PointF(cx - r, cy)
                    });
                }
            }
        }

        private void DrawSnow(Graphics g)
        {
            for (int i = 0; i < snow.Length; i += 5)
            {
                float fall = (snow[i + 1] + time * snow[i + 3]) % 1F;
                float cx = (snow[i] + (float)Math.Sin(time * 0.03 + snow[i + 4]) * 0.02F) * Width;
                float cy = fall * Height;
                float r = snow[i + 2];
                int a = 90 + (int)(90 * (0.5 + 0.5 * Math.Sin(snow[i + 4])));
                using (var brush = new SolidBrush(Color.FromArgb(a, 255, 255, 255)))
                {
                    g.FillEllipse(brush, cx - r, cy - r, r * 2, r * 2);
                }
            }
        }

        /// <summary>Gespiegelte, blasse Figur auf dem Boden.</summary>
        private void DrawReflection(Graphics g)
        {
            int refH = (int)(FigH * 0.42F);
            var dest = new[]
            {
                new Point(FigLeft, FigTop + FigH + refH),
                new Point(FigLeft + FigW, FigTop + FigH + refH),
                new Point(FigLeft, FigTop + FigH)
            };
            using (var attr = new ImageAttributes())
            {
                var matrix = new ColorMatrix { Matrix33 = 0.16F };
                attr.SetColorMatrix(matrix);
                InterpolationMode before = g.InterpolationMode;
                g.InterpolationMode = InterpolationMode.NearestNeighbor;
                g.PixelOffsetMode = PixelOffsetMode.Half;
                g.DrawImage(figureImage, dest, new Rectangle(0, 0, Avatar.Width, Avatar.Height), GraphicsUnit.Pixel, attr);
                g.InterpolationMode = before;
            }
        }

        /// <summary>Runder Schein unter den Füßen.</summary>
        private void DrawStage(Graphics g)
        {
            int w = (int)(FigW * 1.15F);
            var rect = new Rectangle(CenterX - w / 2, FigTop + FigH - w / 6, w, w / 3);
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(rect);
                using (var glow = new PathGradientBrush(path))
                {
                    glow.CenterColor = Color.FromArgb(160, Theme.Accent);
                    glow.SurroundColors = new[] { Color.FromArgb(0, Theme.Accent) };
                    g.FillPath(glow, path);
                }
            }
        }

        private void DrawName(Graphics g)
        {
            string name = string.IsNullOrEmpty(Figure.Name) ? L.T("Spieler", "Player") : Figure.Name;
            using (var font = new Font("Segoe UI", 15F, FontStyle.Bold))
            {
                Size size = TextRenderer.MeasureText(name, font);
                int w = size.Width + 30;
                int h = 34;
                int x = CenterX - w / 2;
                int y = FigTop - h - 6;
                using (var path = Round(new Rectangle(x, y, w, h), 9))
                using (var fill = new SolidBrush(Color.FromArgb(220, 16, 11, 24)))
                using (var edge = new Pen(Color.FromArgb(120, Theme.Accent), 1.5F))
                {
                    g.FillPath(fill, path);
                    g.DrawPath(edge, path);
                }
                TextRenderer.DrawText(g, name, font, new Rectangle(x + 8, y, w, h), Theme.Light,
                    TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
                using (var dot = new SolidBrush(Theme.Good))
                {
                    g.FillEllipse(dot, x + 12, y + h / 2 - 4, 8, 8);
                }
            }
        }

        private static GraphicsPath Round(Rectangle r, int radius)
        {
            var path = new GraphicsPath();
            int d = radius * 2;
            path.AddArc(r.X, r.Y, d, d, 180, 90);
            path.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            path.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            path.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            path.CloseFigure();
            return path;
        }
    }
}
