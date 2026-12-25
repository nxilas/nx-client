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
        public static Color Back = Color.FromArgb(24, 22, 30);
        public static Color Side = Color.FromArgb(17, 15, 22);
        public static Color Card = Color.FromArgb(35, 32, 42);
        public static Color Row = Color.FromArgb(51, 47, 61);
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
            // Die Grautöne bekommen einen Hauch der Farbe, dann passt alles zusammen.
            Back = Mix(Color.FromArgb(24, 22, 30), Accent, 0.04F);
            Side = Mix(Color.FromArgb(17, 15, 22), Accent, 0.04F);
            Card = Mix(Color.FromArgb(35, 32, 42), Accent, 0.05F);
            Row = Mix(Color.FromArgb(51, 47, 61), Accent, 0.07F);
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

        /// <summary>Rechteck mit ausgeschnittenen Pixelecken.</summary>
        public static void Notch(Graphics g, Color color, Rectangle r, int corner)
        {
            using (var brush = new SolidBrush(color))
            {
                g.FillRectangle(brush, r.X + corner, r.Y, r.Width - corner * 2, corner);
                g.FillRectangle(brush, r.X, r.Y + corner, r.Width, r.Height - corner * 2);
                g.FillRectangle(brush, r.X + corner, r.Bottom - corner, r.Width - corner * 2, corner);
            }
        }

        /// <summary>Malt das, was hinter einem Baustein liegt, damit die Pixelecken durchsichtig aussehen.</summary>
        public static void Behind(Graphics g, Control control)
        {
            Control parent = control.Parent;
            if (parent == null)
            {
                return;
            }
            var backdrop = parent as IBackdrop;
            if (backdrop == null && parent.BackColor.A == 255)
            {
                g.Clear(parent.BackColor);
                return;
            }
            GraphicsState before = g.Save();
            g.TranslateTransform(-control.Left, -control.Top);
            if (backdrop != null)
            {
                backdrop.PaintBackdrop(g);
            }
            else
            {
                Behind(g, parent);
            }
            g.Restore(before);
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

        [DllImport("user32.dll", CharSet = CharSet.Unicode)]
        private static extern IntPtr SendMessage(IntPtr window, int message, IntPtr first, string text);

        /// <summary>Grauer Hinweis in einem leeren Eingabefeld.</summary>
        public static void Hint(TextBox box, string text)
        {
            box.HandleCreated += (s, e) => SendMessage(box.Handle, 0x1501, (IntPtr)1, text);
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

    /// <summary>Fläche mit eigenem Bild, das durch die Ecken der Bausteine darauf zu sehen ist.</summary>
    internal interface IBackdrop
    {
        void PaintBackdrop(Graphics g);
    }

    /// <summary>Fläche mit Pixelecken: Kasten auf der Startseite, Serverzeile oder Eingabefeld.</summary>
    internal sealed class NxBox : Panel, IBackdrop
    {
        private readonly Color fill;
        private readonly int corner;

        public NxBox(Color fill, int corner)
        {
            this.fill = fill;
            this.corner = corner;
            // Bausteine darin übernehmen diese Farbe.
            BackColor = Color.FromArgb(255, fill);
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.ResizeRedraw, true);
        }

        public void PaintBackdrop(Graphics g)
        {
            Theme.Behind(g, this);
            Theme.Notch(g, fill, new Rectangle(0, 0, Width, Height), corner);
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            PaintBackdrop(e.Graphics);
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
            Theme.Behind(g, this);
            Color color = Enabled ? BackColor : Theme.Mix(BackColor, Theme.Back, 0.5F);
            if (Hover && Enabled)
            {
                color = Theme.Mix(color, Color.White, 0.12F);
            }
            var face = new Rectangle(0, 0, Width, Height);
            int pixel = Glow ? 3 : 2;
            if (Glow)
            {
                // Dunkler Rand, damit der Knopf vor der Landschaft klar zu sehen ist.
                Theme.Notch(g, Hover ? Theme.Light : Color.FromArgb(16, 11, 24), face, pixel);
                face.Inflate(-pixel, -pixel);
            }
            int edge = Glow ? pixel * 2 : pixel;
            if (down)
            {
                Theme.Notch(g, Theme.Mix(color, Color.Black, 0.12F), face, pixel);
            }
            else
            {
                Theme.Notch(g, Theme.Mix(color, Color.Black, 0.38F), face, pixel);
                Theme.Notch(g, color, new Rectangle(face.X, face.Y, face.Width, face.Height - edge), pixel);
                using (var light = new SolidBrush(Theme.Mix(color, Color.White, 0.28F)))
                {
                    g.FillRectangle(light, face.X + pixel, face.Y, face.Width - pixel * 2, Glow ? pixel : 1);
                }
            }
            int press = down ? edge / 2 : -edge / 2;
            if (Glow)
            {
                // Play-Dreieck aus Pixeln.
                using (var white = new SolidBrush(Enabled ? Color.White : Theme.Muted))
                {
                    for (int i = 0; i < 6; i++)
                    {
                        g.FillRectangle(white, 30 + i * pixel, Height / 2 + press - (6 - i) * pixel, pixel, (6 - i) * pixel * 2);
                    }
                }
            }
            int lift = string.IsNullOrEmpty(Sub) ? 0 : 9;
            var area = new Rectangle(0, press - lift, Width, Height);
            const TextFormatFlags flags = TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter
                | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix;
            if (Glow)
            {
                var shadow = new Rectangle(area.X + 2, area.Y + 2, area.Width, area.Height);
                TextRenderer.DrawText(g, Text, Font, shadow, Theme.Mix(color, Color.Black, 0.5F), flags);
            }
            TextRenderer.DrawText(g, Text, Font, area, Enabled ? ForeColor : Theme.Muted, flags);
            if (!string.IsNullOrEmpty(Sub))
            {
                var below = new Rectangle(0, Height / 2 + 6 + press, Width, 18);
                using (var small = new Font(Font.FontFamily, 8.5F, FontStyle.Regular))
                {
                    TextRenderer.DrawText(g, Sub, small, below, Theme.Mix(ForeColor, color, 0.2F), flags);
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
            g.Clear(Theme.Side);
            if (active || Hover)
            {
                var field = new Rectangle(8, 0, Width - 16, Height);
                Theme.Notch(g, Theme.Mix(Theme.Side, active ? Theme.Accent : Color.White, active ? 0.32F : 0.06F), field, 3);
                if (active)
                {
                    using (var stripe = new SolidBrush(Theme.Accent))
                    {
                        g.FillRectangle(stripe, 8, 3, 3, Height - 6);
                    }
                }
            }
            Theme.DrawPixels(g, Icons, new Rectangle(20, (Height - 24) / 2, 24, 24),
                new Rectangle(icon * 12, active || Hover ? 12 : 0, 12, 12));
            TextRenderer.DrawText(g, Text, Font, new Rectangle(54, 0, Width - 62, Height), active || Hover ? Theme.Light : Theme.Muted,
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

    /// <summary>Startseite: gemalte Pixel-Landschaft, davor die eigene Figur und leiser Schnee.</summary>
    internal sealed class HeroPanel : Panel, IBackdrop
    {
        private const int Flakes = 46;

        public readonly Avatar Figure = new Avatar();
        private readonly Timer timer = new Timer { Interval = 66 };
        private readonly float[] snow = NewSnow();
        private Bitmap scene;
        private Bitmap figureImage;
        private float time;
        private string info = "";
        private Control launch;
        private Control direct;

        public HeroPanel()
        {
            DoubleBuffered = true;
            BackColor = Theme.Side;
            timer.Tick += (s, e) =>
            {
                // Nur bewegen, wenn man hinschaut. So kostet es beim Spielen keine Leistung.
                if (Visible && Form.ActiveForm != null)
                {
                    time += 1F;
                    DrawFigure();
                    Invalidate();
                }
            };
            timer.Start();
        }

        private static float[] NewSnow()
        {
            var random = new Random(13);
            var list = new float[Flakes * 4];
            for (int i = 0; i < list.Length; i++)
            {
                list[i] = (float)random.NextDouble();
            }
            return list;
        }

        // ---------- Maße ----------

        private int CenterX { get { return Math.Max(360, Width - 300) / 2; } }
        private int Feet { get { return Height * 66 / 100; } }

        /// <summary>Größe von einem Bildpunkt der Landschaft. Ein Skin-Pixel ist genau doppelt so groß.</summary>
        private int Pixel { get { return Math.Max(3, (int)Math.Round(Math.Min(Height / 167F, Width / 200F))); } }

        private Rectangle FigureArea
        {
            get
            {
                float zoom = Pixel / 2F;
                int w = (int)(Avatar.Width * zoom);
                return new Rectangle(CenterX - w / 2, Feet - (int)(Avatar.Feet * zoom), w, (int)(Avatar.Height * zoom));
            }
        }

        /// <summary>Merkt sich die Knöpfe unter der Figur, damit sie immer mittig stehen.</summary>
        public void Attach(Control launchButton, Control directButton)
        {
            launch = launchButton;
            direct = directButton;
            PositionControls();
        }

        /// <summary>Kleine Zeile unter den Knöpfen.</summary>
        public string Info
        {
            set
            {
                info = value;
                Invalidate();
            }
        }

        public void PositionControls()
        {
            if (launch == null)
            {
                return;
            }
            int w = Math.Max(230, Math.Min(330, CenterX * 2 - 150));
            int y = Feet + Pixel * 9;
            launch.SetBounds(CenterX - w / 2, y, w, 70);
            direct.SetBounds(CenterX - w / 2, y + 76, w, 32);
        }

        protected override void OnResize(EventArgs e)
        {
            base.OnResize(e);
            if (Width < 10 || Height < 10)
            {
                return;
            }
            PaintScene();
            PositionControls();
            Invalidate(true);
        }

        // ---------- Zeichnen ----------

        /// <summary>Malt die Landschaft einmal, danach wird nur noch das fertige Bild gezeigt.</summary>
        private void PaintScene()
        {
            int p = Pixel;
            int w = (Width + p - 1) / p;
            int h = (Height + p - 1) / p;
            int[] pixels = Scene.Paint(w, h, CenterX / p, Feet / p, Theme.Accent.ToArgb());
            using (var small = new Bitmap(w, h, PixelFormat.Format32bppRgb))
            {
                BitmapData data = small.LockBits(new Rectangle(0, 0, w, h), ImageLockMode.WriteOnly, PixelFormat.Format32bppRgb);
                try
                {
                    Marshal.Copy(pixels, 0, data.Scan0, pixels.Length);
                }
                finally
                {
                    small.UnlockBits(data);
                }
                if (scene != null)
                {
                    scene.Dispose();
                }
                scene = new Bitmap(Width, Height, PixelFormat.Format32bppPArgb);
                using (Graphics g = Graphics.FromImage(scene))
                {
                    Theme.DrawPixels(g, small, new Rectangle(0, 0, w * p, h * p), new Rectangle(0, 0, w, h));
                }
            }
            DrawFigure();
        }

        private void DrawFigure()
        {
            // Im Vollbild halb so fein, sonst wird das Bewegen zu teuer.
            float zoom = Pixel > 4 ? Pixel / 4F : Pixel / 2F;
            if (figureImage == null || figureImage.Width != (int)(Avatar.Width * zoom))
            {
                if (figureImage != null)
                {
                    figureImage.Dispose();
                }
                figureImage = Avatar.NewImage(zoom);
            }
            Figure.Render(figureImage, time);
        }

        public void Redraw()
        {
            DrawFigure();
            Invalidate();
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                timer.Dispose();
                if (scene != null)
                {
                    scene.Dispose();
                    scene = null;
                }
                if (figureImage != null)
                {
                    figureImage.Dispose();
                    figureImage = null;
                }
            }
            base.Dispose(disposing);
        }

        public void PaintBackdrop(Graphics g)
        {
            if (scene != null)
            {
                g.DrawImage(scene, new Rectangle(0, 0, scene.Width, scene.Height), 0, 0, scene.Width, scene.Height, GraphicsUnit.Pixel);
            }
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            // Die Landschaft deckt alles ab.
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            if (scene == null)
            {
                g.Clear(BackColor);
                return;
            }
            PaintBackdrop(g);
            DrawSnow(g, 0, Flakes * 2 / 3, 1);
            DrawShadow(g);
            Theme.DrawPixels(g, figureImage, FigureArea, new Rectangle(0, 0, figureImage.Width, figureImage.Height));
            DrawSnow(g, Flakes * 2 / 3, Flakes, 2);
            DrawName(g);
            DrawInfo(g);
            base.OnPaint(e);
        }

        /// <summary>Eckige Flocken im Raster der Landschaft. Die hinteren sind kleiner und langsamer.</summary>
        private void DrawSnow(Graphics g, int from, int to, int size)
        {
            int p = Pixel;
            using (var brush = new SolidBrush(Color.FromArgb(size == 1 ? 120 : 190, 240, 240, 255)))
            {
                for (int i = from; i < to; i++)
                {
                    float fall = (snow[i * 4 + 1] + time * (0.0016F + 0.0016F * snow[i * 4 + 2]) * size) % 1F;
                    float x = snow[i * 4] * Width + (float)Math.Sin(time * 0.03F + snow[i * 4 + 3] * 6.28F) * p * 4;
                    int s = size == 1 ? p : p + p / 2;
                    g.FillRectangle(brush, (int)(x / p) * p, (int)(fall * Feet / p) * p, s, s);
                }
            }
        }

        private void DrawShadow(Graphics g)
        {
            int p = Pixel;
            using (var brush = new SolidBrush(Color.FromArgb(70, 30, 16, 60)))
            {
                g.FillRectangle(brush, CenterX - p * 15, Feet - p * 2, p * 30, p);
                g.FillRectangle(brush, CenterX - p * 18, Feet - p, p * 36, p * 2);
                g.FillRectangle(brush, CenterX - p * 14, Feet + p, p * 28, p);
            }
        }

        private void DrawName(Graphics g)
        {
            string name = string.IsNullOrEmpty(Figure.Name) ? L.T("Spieler", "Player") : Figure.Name;
            using (var font = new Font("Segoe UI", 13F, FontStyle.Bold))
            {
                int text = TextRenderer.MeasureText(g, name, font, Size.Empty, TextFormatFlags.NoPadding | TextFormatFlags.NoPrefix).Width;
                int w = text + 43;
                int x = CenterX - w / 2;
                int y = Math.Max(10, FigureArea.Top + (int)(Figure.Top * Pixel / 2F) - 44);
                Theme.Notch(g, Color.FromArgb(205, 14, 10, 22), new Rectangle(x, y, w, 32), 3);
                using (var dot = new SolidBrush(Theme.Good))
                {
                    g.FillRectangle(dot, x + 13, y + 12, 9, 9);
                }
                TextRenderer.DrawText(g, name, font, new Rectangle(x + 30, y - 1, text + 6, 32), Theme.Light,
                    TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPadding | TextFormatFlags.NoPrefix);
            }
        }

        private void DrawInfo(Graphics g)
        {
            if (launch == null || info == "")
            {
                return;
            }
            using (var font = new Font("Segoe UI", 9F))
            {
                int w = TextRenderer.MeasureText(info, font).Width + 20;
                int y = direct.Visible ? direct.Bottom + 6 : launch.Bottom + 10;
                var area = new Rectangle(CenterX - w / 2, y, w, 24);
                Theme.Notch(g, Color.FromArgb(150, 14, 10, 22), area, 3);
                TextRenderer.DrawText(g, info, font, area, Theme.Mix(Theme.Light, Theme.Muted, 0.35F),
                    TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            }
        }
    }
}
