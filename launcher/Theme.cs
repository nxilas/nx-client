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

        /// <summary>Umriss mit runden Ecken.</summary>
        public static GraphicsPath RoundPath(RectangleF r, float radius)
        {
            var path = new GraphicsPath();
            float d = Math.Max(0.1F, Math.Min(radius * 2, Math.Min(r.Width, r.Height)));
            path.AddArc(r.X, r.Y, d, d, 180, 90);
            path.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            path.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            path.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            path.CloseFigure();
            return path;
        }

        /// <summary>Weich gezeichnete Fläche mit runden Ecken.</summary>
        public static void Round(Graphics g, Color color, RectangleF r, float radius)
        {
            using (var brush = new SolidBrush(color))
            {
                Round(g, brush, r, radius);
            }
        }

        public static void Round(Graphics g, Brush brush, RectangleF r, float radius)
        {
            SmoothingMode smoothing = g.SmoothingMode;
            PixelOffsetMode offset = g.PixelOffsetMode;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.PixelOffsetMode = PixelOffsetMode.Half;
            using (GraphicsPath path = RoundPath(r, radius))
            {
                g.FillPath(brush, path);
            }
            g.SmoothingMode = smoothing;
            g.PixelOffsetMode = offset;
        }

        /// <summary>Play-Dreieck mit runden Ecken.</summary>
        public static void PlayMark(Graphics g, Color color, float x, float y, float size)
        {
            SmoothingMode before = g.SmoothingMode;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var points = new[] { new PointF(x - size * 0.55F, y - size * 0.8F), new PointF(x + size * 0.85F, y), new PointF(x - size * 0.55F, y + size * 0.8F) };
            using (var brush = new SolidBrush(color))
            using (var pen = new Pen(color, size * 0.5F) { LineJoin = LineJoin.Round })
            {
                g.FillPolygon(brush, points);
                g.DrawPolygon(pen, points);
            }
            g.SmoothingMode = before;
        }

        /// <summary>Schriftzug mit runden Strichen für die linke Leiste.</summary>
        public static Bitmap Logo()
        {
            var image = new Bitmap(76, 40);
            using (Graphics g = Graphics.FromImage(image))
            using (var color = new LinearGradientBrush(new Rectangle(0, 0, 76, 40), Mix(Accent, Color.White, 0.75F), Accent, 90F))
            using (var pen = new Pen(color, 7F) { StartCap = LineCap.Round, EndCap = LineCap.Round, LineJoin = LineJoin.Round })
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.DrawLines(pen, new[] { new Point(8, 32), new Point(8, 8), new Point(30, 32), new Point(30, 8) });
                g.DrawLine(pen, 45, 8, 67, 32);
                g.DrawLine(pen, 67, 8, 45, 32);
            }
            return image;
        }

        /// <summary>Malt das, was hinter einem Baustein liegt, damit die runden Ecken durchsichtig aussehen.</summary>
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

    /// <summary>Fläche mit runden Ecken: Kasten auf der Startseite, Serverzeile oder Eingabefeld.</summary>
    internal sealed class NxBox : Panel, IBackdrop
    {
        private readonly Color fill;
        private readonly int corner;

        /// <summary>Rand in der Farbe vom Launcher.</summary>
        public bool Selected;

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
            if (Selected)
            {
                Theme.Round(g, Theme.Accent, new RectangleF(0, 0, Width, Height), corner);
                Theme.Round(g, BackColor, new RectangleF(2, 2, Width - 4, Height - 4), corner - 2);
                return;
            }
            Theme.Round(g, fill, new RectangleF(0, 0, Width, Height), corner);
        }

        protected override void OnPaintBackground(PaintEventArgs e)
        {
            PaintBackdrop(e.Graphics);
        }
    }

    /// <summary>Knopf mit runden Ecken und leichtem Verlauf.</summary>
    internal class NxButton : Button
    {
        /// <summary>Kleine zweite Zeile unter dem Text, z. B. die Version.</summary>
        public string Sub;
        /// <summary>Großer Hauptknopf mit Leuchten und Play-Dreieck.</summary>
        public bool Glow;
        /// <summary>Ganz rund statt nur an den Ecken.</summary>
        public bool Full;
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
            if (down)
            {
                color = Theme.Mix(color, Color.Black, 0.18F);
            }
            var face = new RectangleF(0, 0, Width, Height);
            if (Glow)
            {
                // Weicher Schein rund um den großen Knopf.
                for (int k = 0; k < 8; k++)
                {
                    var ring = RectangleF.Inflate(face, -k, -k);
                    Theme.Round(g, Color.FromArgb(Hover ? 20 : 13, Theme.Mix(color, Color.White, 0.35F)), ring, ring.Height / 2);
                }
                face.Inflate(-8, -8);
            }
            float radius = Glow || Full ? face.Height / 2 : Math.Min(10F, face.Height * 0.32F);
            using (var fade = new LinearGradientBrush(new RectangleF(0, face.Y - 1, Width, face.Height + 2),
                Theme.Mix(color, Color.White, Glow ? 0.20F : 0.07F), Theme.Mix(color, Color.Black, Glow ? 0.10F : 0.04F), 90F))
            {
                Theme.Round(g, fade, face, radius);
            }
            int press = 0;
            if (Glow)
            {
                float cy = Height / 2F;
                Theme.Round(g, Color.FromArgb(45, 255, 255, 255), new RectangleF(16, cy - 21, 42, 42), 21);
                Theme.PlayMark(g, Enabled ? Color.White : Theme.Muted, 39, cy, 7.5F);
            }
            int lift = string.IsNullOrEmpty(Sub) ? 0 : 9;
            var area = new Rectangle(0, press - lift, Width, Height);
            const TextFormatFlags flags = TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter
                | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix;
            if (Glow)
            {
                var shadow = new Rectangle(area.X, area.Y + 1, area.Width, area.Height);
                TextRenderer.DrawText(g, Text, Font, shadow, Theme.Mix(color, Color.Black, 0.3F), flags);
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

    /// <summary>Dunkles Auswahlfeld mit runden Ecken.</summary>
    internal sealed class NxCombo : ComboBox
    {
        public NxCombo()
        {
            DropDownStyle = ComboBoxStyle.DropDownList;
            FlatStyle = FlatStyle.Flat;
            DrawMode = DrawMode.OwnerDrawFixed;
            ItemHeight = 26;
            BackColor = Theme.Row;
            ForeColor = Theme.Light;
            Cursor = Cursors.Hand;
        }

        protected override void OnDrawItem(DrawItemEventArgs e)
        {
            bool on = (e.State & DrawItemState.Selected) != 0;
            using (var back = new SolidBrush(on ? Theme.Mix(Theme.Row, Theme.Accent, 0.5F) : Theme.Row))
            {
                e.Graphics.FillRectangle(back, e.Bounds);
            }
            if (e.Index >= 0)
            {
                TextRenderer.DrawText(e.Graphics, GetItemText(Items[e.Index]), Font, new Rectangle(e.Bounds.X + 8, e.Bounds.Y, e.Bounds.Width - 8, e.Bounds.Height),
                    Theme.Light, TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            }
        }

        protected override void WndProc(ref Message m)
        {
            base.WndProc(ref m);
            if (m.Msg != 0x000F)
            {
                return;
            }
            // Windows malt einen eckigen Rahmen, darum kommt das eigene Aussehen darüber.
            using (Graphics window = Graphics.FromHwnd(Handle))
            using (var image = new Bitmap(Math.Max(1, Width), Math.Max(1, Height)))
            {
                using (Graphics g = Graphics.FromImage(image))
                {
                    Theme.Behind(g, this);
                    Theme.Round(g, Theme.Row, new RectangleF(0, 0, Width, Height), 9);
                    g.SmoothingMode = SmoothingMode.AntiAlias;
                    using (var pen = new Pen(Theme.Muted, 2F) { StartCap = LineCap.Round, EndCap = LineCap.Round, LineJoin = LineJoin.Round })
                    {
                        float cy = Height / 2F;
                        g.DrawLines(pen, new[] { new PointF(Width - 21, cy - 2), new PointF(Width - 16, cy + 3), new PointF(Width - 11, cy - 2) });
                    }
                    TextRenderer.DrawText(g, Text, Font, new Rectangle(10, 0, Width - 36, Height), Theme.Light, Theme.Row,
                        TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
                }
                window.DrawImage(image, 0, 0, Width, Height);
            }
        }
    }

    /// <summary>Eintrag in der linken Leiste mit Symbol.</summary>
    internal sealed class NxTab : NxButton
    {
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
                Theme.Round(g, Theme.Mix(Theme.Side, active ? Theme.Accent : Color.White, active ? 0.38F : 0.06F),
                    new RectangleF(10, 0, Width - 20, Height), 13);
            }
            Symbol(g, icon, active || Hover ? Theme.Light : Theme.Muted, 34, Height / 2F);
            TextRenderer.DrawText(g, Text, Font, new Rectangle(54, 0, Width - 62, Height), active || Hover ? Theme.Light : Theme.Muted,
                TextFormatFlags.Left | TextFormatFlags.VerticalCenter | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix);
        }

        /// <summary>Einfache Symbole aus runden Strichen, mittig um x/y.</summary>
        private static void Symbol(Graphics g, int kind, Color color, float x, float y)
        {
            if (kind == 0)
            {
                Theme.PlayMark(g, color, x - 1, y, 8F);
                return;
            }
            GraphicsState before = g.Save();
            g.SmoothingMode = SmoothingMode.AntiAlias;
            g.TranslateTransform(x, y);
            using (var pen = new Pen(color, 2F) { StartCap = LineCap.Round, EndCap = LineCap.Round, LineJoin = LineJoin.Round })
            using (var path = new GraphicsPath())
            {
                if (kind == 1)
                {
                    // Paket
                    g.DrawPolygon(pen, new[] { new PointF(0, -9), new PointF(8, -4.5F), new PointF(8, 4.5F), new PointF(0, 9), new PointF(-8, 4.5F), new PointF(-8, -4.5F) });
                    g.DrawLines(pen, new[] { new PointF(-8, -4.5F), new PointF(0, 0), new PointF(8, -4.5F) });
                    g.DrawLine(pen, 0, 0, 0, 9);
                }
                else if (kind == 2)
                {
                    // Umhang
                    path.AddBezier(-4.5F, -8, -2, -5.5F, 2, -5.5F, 4.5F, -8);
                    path.AddBezier(4.5F, -8, 6, -2, 7, 3, 8.5F, 7.5F);
                    path.AddBezier(8.5F, 7.5F, 4, 10, -4, 10, -8.5F, 7.5F);
                    path.CloseFigure();
                    g.DrawPath(pen, path);
                }
                else if (kind == 3)
                {
                    // Person
                    g.DrawEllipse(pen, -4, -9, 8, 8);
                    path.AddArc(-8, 2, 16, 14, 180, 180);
                    path.CloseFigure();
                    g.DrawPath(pen, path);
                }
                else
                {
                    // Regler
                    float[] knobs = { -3F, 4F, -1F };
                    for (int i = 0; i < 3; i++)
                    {
                        float line = -7 + i * 7;
                        g.DrawLine(pen, -8, line, 8, line);
                        using (var fill = new SolidBrush(color))
                        {
                            g.FillEllipse(fill, knobs[i] - 3, line - 3, 6, 6);
                        }
                    }
                }
            }
            g.Restore(before);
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
                using (var scaled = new Bitmap(Width, Height))
                {
                    using (Graphics g = Graphics.FromImage(scaled))
                    {
                        g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                        g.DrawImage(image, new Rectangle(0, 0, Width, Height));
                    }
                    using (var brush = new TextureBrush(scaled))
                    {
                        Theme.Round(e.Graphics, brush, new RectangleF(0, 0, Width, Height), 10);
                    }
                }
                return;
            }
            Theme.Round(e.Graphics, Theme.DarkAccent, new RectangleF(0, 0, Width, Height), 10);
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

    /// <summary>Startseite: gemalte Winterlandschaft, davor die eigene Figur und leiser Schnee.</summary>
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

        /// <summary>Größe einer Einheit der Landschaft. Ein Skin-Pixel ist ungefähr doppelt so groß.</summary>
        private float Pixel { get { return Math.Max(3F, Math.Min(Height / 167F, Width / 200F)); } }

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
            int y = Feet + (int)(Pixel * 6);
            // Rundherum sind 8 Pixel für den Schein.
            launch.SetBounds(CenterX - w / 2 - 8, y, w + 16, 82);
            direct.SetBounds(CenterX - w / 2 + 30, y + 82, w - 60, 32);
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
            if (scene != null)
            {
                scene.Dispose();
            }
            float unit = Pixel;
            scene = new Bitmap(Width, Height, PixelFormat.Format32bppPArgb);
            using (Graphics g = Graphics.FromImage(scene))
            {
                Scene.Paint(g, Width, Height, unit, CenterX / unit, Feet / unit, Theme.Accent);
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

        /// <summary>Runde Flocken. Die hinteren sind kleiner und langsamer.</summary>
        private void DrawSnow(Graphics g, int from, int to, int size)
        {
            float p = Pixel;
            g.SmoothingMode = SmoothingMode.AntiAlias;
            using (var brush = new SolidBrush(Color.FromArgb(size == 1 ? 110 : 185, 240, 240, 255)))
            {
                for (int i = from; i < to; i++)
                {
                    float fall = (snow[i * 4 + 1] + time * (0.0016F + 0.0016F * snow[i * 4 + 2]) * size) % 1F;
                    float x = snow[i * 4] * Width + (float)Math.Sin(time * 0.03F + snow[i * 4 + 3] * 6.28F) * p * 4;
                    float s = p * (0.55F + 0.35F * snow[i * 4 + 2]) * (size == 1 ? 1F : 1.5F);
                    g.FillEllipse(brush, x, fall * Feet - s, s, s);
                }
            }
        }

        private void DrawShadow(Graphics g)
        {
            float p = Pixel;
            using (var brush = new SolidBrush(Color.FromArgb(26, 40, 20, 80)))
            {
                for (int k = 0; k < 4; k++)
                {
                    float half = p * (19 - k * 2.5F);
                    float high = p * (3.2F - k * 0.5F);
                    g.FillEllipse(brush, CenterX - half, Feet - high, half * 2, high * 2);
                }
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
                Theme.Round(g, Color.FromArgb(190, 14, 10, 22), new RectangleF(x, y, w, 32), 16);
                using (var dot = new SolidBrush(Theme.Good))
                {
                    g.FillEllipse(dot, x + 13, y + 12, 9, 9);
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
                int y = direct.Visible ? direct.Bottom + 6 : launch.Bottom + 2;
                var area = new Rectangle(CenterX - w / 2, y, w, 24);
                Theme.Round(g, Color.FromArgb(150, 14, 10, 22), area, 12);
                TextRenderer.DrawText(g, info, font, area, Theme.Mix(Theme.Light, Theme.Muted, 0.35F),
                    TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
            }
        }
    }
}
