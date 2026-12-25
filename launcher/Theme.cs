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

        public static void LogoStrokes(Graphics g, Color top, Color bottom)
        {
            using (var color = new LinearGradientBrush(new Rectangle(0, 0, 76, 40), top, bottom, 90F))
            using (var pen = new Pen(color, 7F) { StartCap = LineCap.Round, EndCap = LineCap.Round, LineJoin = LineJoin.Round })
            {
                g.SmoothingMode = SmoothingMode.AntiAlias;
                g.DrawLines(pen, new[] { new Point(8, 32), new Point(8, 8), new Point(30, 32), new Point(30, 8) });
                g.DrawLine(pen, 45, 8, 67, 32);
                g.DrawLine(pen, 67, 8, 45, 32);
            }
        }

        /// <summary>Schriftzug mit runden Strichen für die linke Leiste.</summary>
        public static Bitmap Logo()
        {
            var image = new Bitmap(76, 40);
            using (Graphics g = Graphics.FromImage(image))
            {
                LogoStrokes(g, Mix(Accent, Color.White, 0.75F), Accent);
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
        /// <summary>Weicher Übergang beim Draufzeigen, 0 bis 1.</summary>
        protected float Heat;
        private float sweep = 2F;
        private bool down;
        private readonly Timer fade = new Timer { Interval = 16 };

        public NxButton()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer, true);
            FlatStyle = FlatStyle.Flat;
            FlatAppearance.BorderSize = 0;
            fade.Tick += (s, e) =>
            {
                float goal = Hover ? 1F : 0F;
                Heat += (goal - Heat) * 0.28F;
                sweep += 0.05F;
                if (Math.Abs(goal - Heat) < 0.02F && (!Glow || sweep > 1.4F))
                {
                    Heat = goal;
                    fade.Stop();
                }
                Invalidate();
            };
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                fade.Dispose();
            }
            base.Dispose(disposing);
        }

        protected override void OnMouseEnter(EventArgs e)
        {
            Hover = true;
            sweep = -0.2F;
            fade.Start();
            base.OnMouseEnter(e);
        }

        protected override void OnMouseLeave(EventArgs e)
        {
            Hover = false;
            down = false;
            fade.Start();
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
            if (Enabled)
            {
                color = Theme.Mix(color, Color.White, 0.13F * Heat);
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
                    Theme.Round(g, Color.FromArgb((int)(13 + 11 * Heat), Theme.Mix(color, Color.White, 0.35F)), ring, ring.Height / 2);
                }
                face.Inflate(-8, -8);
            }
            float radius = Glow || Full ? face.Height / 2 : Math.Min(10F, face.Height * 0.32F);
            using (var paint = new LinearGradientBrush(new RectangleF(0, face.Y - 1, Width, face.Height + 2),
                Theme.Mix(color, Color.White, Glow ? 0.20F : 0.07F), Theme.Mix(color, Color.Black, Glow ? 0.10F : 0.04F), 90F))
            {
                Theme.Round(g, paint, face, radius);
            }
            if (Glow && sweep > -0.2F && sweep < 1.3F)
            {
                // Lichtstreifen, der einmal über den Knopf läuft.
                GraphicsState before = g.Save();
                using (GraphicsPath shape = Theme.RoundPath(face, radius))
                {
                    g.SetClip(shape);
                    float x = face.X + face.Width * sweep;
                    var band = new RectangleF(x - 45, face.Y - 1, 90, face.Height + 2);
                    using (var shine = new LinearGradientBrush(band, Color.Transparent, Color.Transparent, 0F))
                    {
                        shine.InterpolationColors = new ColorBlend
                        {
                            Colors = new[] { Color.FromArgb(0, Color.White), Color.FromArgb(70, Color.White), Color.FromArgb(0, Color.White) },
                            Positions = new[] { 0F, 0.5F, 1F }
                        };
                        g.FillPolygon(shine, new[] { new PointF(x - 20, face.Y), new PointF(x + 42, face.Y), new PointF(x + 20, face.Bottom), new PointF(x - 42, face.Bottom) });
                    }
                }
                g.Restore(before);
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
            if (active || Heat > 0F)
            {
                Theme.Round(g, active ? Theme.Mix(Theme.Side, Theme.Accent, 0.38F + 0.10F * Heat) : Theme.Mix(Theme.Side, Color.White, 0.07F * Heat),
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

    /// <summary>
    /// Startseite: Winterlandschaft aus mehreren Ebenen, die sich mit der Maus leicht verschieben. Davor steht die eigene
    /// Figur. Sie schaut der Maus nach, lässt sich mit gedrückter Maus drehen und springt bei einem Klick.
    /// </summary>
    internal sealed class HeroPanel : Panel, IBackdrop
    {
        private const int Flakes = 60;
        private const int Layers = 5;
        private const int AuroraW = 150;
        private const int AuroraH = 44;
        /// <summary>Verschiebung der Ebenen in Einheiten. Der Boden bleibt stehen, der Himmel wandert am meisten.</summary>
        private static readonly float[] Depth = { 3.2F, 2.6F, 1.8F, 1F, 0F };

        public readonly Avatar Figure = new Avatar();
        private readonly Timer timer = new Timer { Interval = 30 };
        private readonly System.Diagnostics.Stopwatch clock = System.Diagnostics.Stopwatch.StartNew();
        private readonly Bitmap[] layers = new Bitmap[Layers];
        private readonly Bitmap aurora = new Bitmap(AuroraW, AuroraH, PixelFormat.Format32bppPArgb);
        private readonly int[] auroraPixels = new int[AuroraW * AuroraH];
        /// <summary>Fertiges Bild ohne Bewegung, liegt hinter den runden Ecken der Bausteine.</summary>
        private Bitmap scene;
        private Bitmap figureImage;
        private double last;
        private double cost;
        /// <summary>Zeit in Zwanzigstelsekunden, wie im Spiel.</summary>
        private float time;
        private float lookX;
        private float lookY;
        private float turn;
        private float turnGoal;
        private float jump = 1F;
        private bool dragging;
        private bool moved;
        private int dragX;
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
                double now = clock.Elapsed.TotalSeconds;
                float step = (float)Math.Min(0.1, now - last);
                last = now;
                if (Visible && Form.ActiveForm != null)
                {
                    Move(step);
                    Invalidate();
                }
            };
            timer.Start();
        }

        // ---------- Maße ----------

        private int CenterX { get { return Math.Max(360, Width - 300) / 2; } }
        private int Feet { get { return Height * 66 / 100; } }

        /// <summary>Größe einer Einheit der Landschaft. Ein Skin-Pixel ist ungefähr doppelt so groß.</summary>
        private float Pixel { get { return Math.Max(3F, Math.Min(Height / 167F, Width / 200F)); } }

        /// <summary>So viel breiter sind die Ebenen links und rechts, damit beim Verschieben kein Rand zu sehen ist.</summary>
        private int Extra { get { return (int)(Pixel * 4); } }

        private Rectangle FigureArea
        {
            get
            {
                float zoom = Pixel / 2F;
                int w = (int)(Avatar.Width * zoom);
                return new Rectangle(CenterX - w / 2, Feet - (int)(Avatar.Feet * zoom), w, (int)(Avatar.Height * zoom));
            }
        }

        /// <summary>Nur der Körper, zum Anfassen mit der Maus.</summary>
        private Rectangle BodyArea
        {
            get
            {
                float p = Pixel;
                return new Rectangle((int)(CenterX - p * 20), (int)(Feet - p * 66), (int)(p * 40), (int)(p * 68));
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

        // ---------- Bewegung ----------

        private void Move(float seconds)
        {
            time += seconds * 20F;
            Point mouse = PointToClient(Cursor.Position);
            float ease = 1F - (float)Math.Exp(-seconds * 7);
            lookX += (Limit((mouse.X - CenterX) / (Width * 0.5F)) - lookX) * ease;
            lookY += (Limit((mouse.Y - (Feet - Pixel * 52)) / (Height * 0.5F)) - lookY) * ease;
            if (!dragging && moved)
            {
                // Nach dem Loslassen dreht sich die Figur langsam wieder nach vorne.
                turnGoal *= (float)Math.Exp(-seconds * 0.8F);
            }
            turn += (turnGoal - turn) * (1F - (float)Math.Exp(-seconds * 12));
            jump = Math.Min(1F, jump + seconds / 0.75F);
            Pose();
            DrawFigure();
        }

        private static float Limit(float value)
        {
            return Math.Max(-1F, Math.Min(1F, value));
        }

        private void Pose()
        {
            FigurePose pose = Figure.Pose;
            bool jumping = jump < 1F;
            float smooth = jump * jump * (3 - 2 * jump);
            pose.Yaw = 24F + turn + (jumping ? 360F * smooth : 0F);
            // Der Kopf dreht sich zur Maus, aber nur so weit, wie ein Hals es kann.
            double body = pose.Yaw * Math.PI / 180;
            double want = -Math.Asin(lookX * 0.75F) - body;
            want = Math.Atan2(Math.Sin(want), Math.Cos(want));
            bool behind = Math.Abs(want) > 2.2;
            pose.HeadY = jumping || behind ? 0F : (float)Math.Max(-0.85, Math.Min(0.85, want));
            pose.HeadX = Math.Max(-0.4F, Math.Min(0.4F, lookY * 0.55F));
            float breath = (float)Math.Sin(time * 0.09F);
            pose.Arms = 0.05F + 0.025F * breath + (jumping ? 2.3F * (float)Math.Sin(jump * Math.PI) : 0F);
            pose.Swing = 0.045F * (float)Math.Sin(time * 0.067F);
        }

        /// <summary>Höhe beim Springen in Einheiten.</summary>
        private float Lift { get { return jump < 1F ? 4 * jump * (1 - jump) * 13F : 0F; } }

        protected override void OnMouseDown(MouseEventArgs e)
        {
            base.OnMouseDown(e);
            if (e.Button == MouseButtons.Left && BodyArea.Contains(e.Location))
            {
                dragging = true;
                moved = false;
                dragX = e.X;
            }
        }

        protected override void OnMouseMove(MouseEventArgs e)
        {
            base.OnMouseMove(e);
            if (dragging && (moved || Math.Abs(e.X - dragX) > 3))
            {
                moved = true;
                turnGoal -= (e.X - dragX) * 0.8F;
                dragX = e.X;
            }
            Cursor = dragging || BodyArea.Contains(e.Location) ? Cursors.Hand : Cursors.Default;
        }

        protected override void OnMouseUp(MouseEventArgs e)
        {
            base.OnMouseUp(e);
            if (dragging && !moved && jump >= 1F)
            {
                jump = 0F;
            }
            if (dragging)
            {
                // Volle Umdrehungen zählen nicht, sonst dreht sie sich später endlos zurück.
                float full = (float)Math.Round(turnGoal / 360F) * 360F;
                turnGoal -= full;
                turn -= full;
            }
            dragging = false;
        }

        // ---------- Zeichnen ----------

        /// <summary>Malt alle Ebenen einmal, danach werden nur noch die fertigen Bilder verschoben.</summary>
        private void PaintScene()
        {
            float unit = Pixel;
            int extra = Extra;
            for (int i = 0; i < Layers; i++)
            {
                if (layers[i] != null)
                {
                    layers[i].Dispose();
                }
                layers[i] = new Bitmap(Width + extra * 2, Height, PixelFormat.Format32bppPArgb);
                using (Graphics g = Graphics.FromImage(layers[i]))
                {
                    g.TranslateTransform(extra, 0);
                    Scene.Paint(g, Width, Height, unit, CenterX / unit, Feet / unit, Theme.Accent, i);
                }
            }
            if (scene != null)
            {
                scene.Dispose();
            }
            scene = new Bitmap(Width, Height, PixelFormat.Format32bppPArgb);
            using (Graphics g = Graphics.FromImage(scene))
            {
                for (int i = 0; i < Layers; i++)
                {
                    DrawLayer(g, i, 0);
                }
            }
            DrawFigure();
        }

        private int Shift(int layer)
        {
            return (int)Math.Round(lookX * Depth[layer] * Pixel);
        }

        private void DrawLayer(Graphics g, int i, int shift)
        {
            // Nur der Streifen, in dem auf dieser Ebene wirklich etwas ist.
            float line = Feet - 14 * Pixel;
            int top = i == 0 ? 0 : (int)Math.Max(0, i == 1 ? line - 86 * Pixel : i == 2 ? line - 24 * Pixel : i == 3 ? line - 46 * Pixel : Feet - 74 * Pixel);
            int bottom = i == 0 ? (int)(line + 6 * Pixel) : i == 4 ? Height : (int)Math.Min(Height, Feet + 8 * Pixel);
            g.InterpolationMode = InterpolationMode.NearestNeighbor;
            g.CompositingMode = i == 0 ? CompositingMode.SourceCopy : CompositingMode.SourceOver;
            g.DrawImage(layers[i], new Rectangle(0, top, Width, bottom - top), Extra + shift, top, Width, bottom - top, GraphicsUnit.Pixel);
            g.CompositingMode = CompositingMode.SourceOver;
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
                aurora.Dispose();
                foreach (Bitmap layer in layers)
                {
                    if (layer != null)
                    {
                        layer.Dispose();
                    }
                }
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
            double start = clock.Elapsed.TotalMilliseconds;
            DrawLayer(g, 0, Shift(0));
            DrawAurora(g);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            DrawStars(g);
            DrawLayer(g, 1, Shift(1));
            DrawLayer(g, 2, Shift(2));
            DrawLayer(g, 3, Shift(3));
            DrawSmoke(g);
            DrawSnow(g, 0, Flakes * 2 / 3, 1);
            DrawLayer(g, 4, 0);
            DrawLantern(g);
            DrawShadow(g);
            Rectangle area = FigureArea;
            area.Y -= (int)(Lift * Pixel);
            Theme.DrawPixels(g, figureImage, area, new Rectangle(0, 0, figureImage.Width, figureImage.Height));
            DrawSnow(g, Flakes * 2 / 3, Flakes, 2);
            DrawName(g);
            DrawInfo(g);
            base.OnPaint(e);
            // Auf langsamen PCs weniger Bilder pro Sekunde statt Ruckeln.
            cost += (clock.Elapsed.TotalMilliseconds - start - cost) * 0.1;
            int interval = cost > 40 ? 90 : cost > 20 ? 60 : 30;
            if (timer.Interval != interval)
            {
                timer.Interval = interval;
            }
        }

        /// <summary>Polarlicht: klein gerechnet und weich vergrößert, das spart viel Leistung.</summary>
        private void DrawAurora(Graphics g)
        {
            Color low = Theme.Mix(Color.FromArgb(70, 235, 200), Theme.Accent, 0.25F);
            Color high = Theme.Mix(Theme.Accent, Color.White, 0.15F);
            float t = time * 0.012F;
            Array.Clear(auroraPixels, 0, auroraPixels.Length);
            for (int band = 0; band < 2; band++)
            {
                for (int x = 0; x < AuroraW; x++)
                {
                    float u = x / (float)AuroraW;
                    float foot = AuroraH * (0.62F + 0.24F * band) + 5F * (float)Math.Sin(u * 7 + t * 1.3F + band * 2) + 3F * (float)Math.Sin(u * 17 - t * 1.9F + band);
                    float rays = 0.62F + 0.38F * (float)Math.Sin(u * 46 + t * 3.1F + 4 * Math.Sin(u * 9 - t));
                    float power = rays * (0.5F + 0.5F * (float)Math.Sin(u * 5.2F - t * 0.7F + band * 1.7F)) * Math.Min(1F, Math.Min(u, 1 - u) * 6);
                    if (power <= 0)
                    {
                        continue;
                    }
                    float tall = 16 + 12 * rays;
                    for (int y = 0; y < AuroraH; y++)
                    {
                        float d = (foot - y) / tall;
                        float a = d < -0.12F || d > 1 ? 0 : d < 0 ? (d + 0.12F) / 0.12F : (1 - d) * (1 - d);
                        a = a * power * (band == 0 ? 0.55F : 0.72F);
                        if (a <= 0.004F)
                        {
                            continue;
                        }
                        float mix = Math.Max(0F, Math.Min(1F, d * 1.5F));
                        int at = y * AuroraW + x;
                        int old = auroraPixels[at];
                        // Vormultiplizierte Farben, darum einfach zusammenzählen.
                        int alpha = Math.Min(190, ((old >> 24) & 255) + (int)(a * 255));
                        int red = Math.Min(alpha, ((old >> 16) & 255) + (int)((low.R + (high.R - low.R) * mix) * a));
                        int green = Math.Min(alpha, ((old >> 8) & 255) + (int)((low.G + (high.G - low.G) * mix) * a));
                        int blue = Math.Min(alpha, (old & 255) + (int)((low.B + (high.B - low.B) * mix) * a));
                        auroraPixels[at] = (alpha << 24) | (red << 16) | (green << 8) | blue;
                    }
                }
            }
            BitmapData data = aurora.LockBits(new Rectangle(0, 0, AuroraW, AuroraH), ImageLockMode.WriteOnly, PixelFormat.Format32bppPArgb);
            try
            {
                Marshal.Copy(auroraPixels, 0, data.Scan0, auroraPixels.Length);
            }
            finally
            {
                aurora.UnlockBits(data);
            }
            g.InterpolationMode = InterpolationMode.Bilinear;
            g.DrawImage(aurora, new Rectangle(-Extra - Shift(0), 0, Width + Extra * 2, (int)(Feet - 26 * Pixel)), 0, 0, AuroraW - 1, AuroraH - 1, GraphicsUnit.Pixel);
        }

        /// <summary>Funkelnde Sterne und ab und zu eine Sternschnuppe.</summary>
        private void DrawStars(Graphics g)
        {
            float p = Pixel;
            float sky = Feet - 14 * p;
            for (int i = 0; i < 26; i++)
            {
                float glow = 0.5F + 0.5F * (float)Math.Sin(time * (0.06F + 0.08F * Scene.Rnd(i, 1, 201)) + i * 2.4F);
                float x = Scene.Rnd(i, 2, 201) * Width - Shift(0);
                float y = Scene.Rnd(i, 3, 201) * sky * 0.6F;
                float r = p * (0.25F + 0.35F * glow);
                using (var brush = new SolidBrush(Color.FromArgb((int)(40 + 200 * glow), 240, 240, 255)))
                {
                    g.FillEllipse(brush, x - r, y - r, r * 2, r * 2);
                }
            }
            float round = time / 170F;
            int count = (int)round;
            float part = (round - count) * 9F;
            if (part < 1F)
            {
                float x = (0.1F + 0.6F * Scene.Rnd(count, 4, 201)) * Width + part * 95 * p;
                float y = (0.05F + 0.2F * Scene.Rnd(count, 5, 201)) * sky + part * 34 * p;
                float tail = 26 * p * (float)Math.Sin(part * Math.PI) + 1;
                var from = new PointF(x - tail, y - tail * 0.36F);
                var to = new PointF(x, y);
                using (var brush = new LinearGradientBrush(new PointF(from.X - 1, from.Y - 1), to, Color.FromArgb(0, 255, 255, 255), Color.FromArgb((int)(230 * Math.Sin(part * Math.PI)), 255, 255, 255)))
                using (var pen = new Pen(brush, p * 0.6F) { EndCap = LineCap.Round })
                {
                    g.DrawLine(pen, from, to);
                }
            }
        }

        private void DrawSmoke(Graphics g)
        {
            float p = Pixel;
            float x = CenterX - 53.8F * p - Shift(3);
            float y = Feet - 35.5F * p;
            for (int k = 0; k < 7; k++)
            {
                float age = (time * 0.012F + k / 7F) % 1F;
                float r = p * (1.4F + 4.4F * age);
                float cx = x + p * (age * 9 + 2F * (float)Math.Sin(age * 6 + k));
                float cy = y - p * age * 34;
                using (var brush = new SolidBrush(Color.FromArgb((int)(70 * Math.Sin(Math.Min(1, age * 1.1F + 0.08F) * Math.PI)), 236, 232, 255)))
                {
                    g.FillEllipse(brush, cx - r, cy - r, r * 2, r * 2);
                }
            }
        }

        /// <summary>Das Licht der Laterne flackert leicht.</summary>
        private void DrawLantern(Graphics g)
        {
            float p = Pixel;
            float flicker = 0.6F + 0.25F * (float)Math.Sin(time * 0.31F) + 0.15F * (float)Math.Sin(time * 0.83F);
            float r = p * (13 + 3 * flicker);
            float x = CenterX + 34 * p;
            float y = Feet - 28 * p;
            using (var path = new GraphicsPath())
            {
                path.AddEllipse(x - r, y - r, r * 2, r * 2);
                using (var glow = new PathGradientBrush(path))
                {
                    glow.CenterColor = Color.FromArgb((int)(50 + 60 * flicker), 255, 190, 90);
                    glow.SurroundColors = new[] { Color.FromArgb(0, 255, 190, 90) };
                    g.FillPath(glow, path);
                }
            }
        }

        /// <summary>Runde Flocken. Die hinteren sind kleiner und langsamer.</summary>
        private void DrawSnow(Graphics g, int from, int to, int size)
        {
            float p = Pixel;
            using (var brush = new SolidBrush(Color.FromArgb(size == 1 ? 110 : 185, 240, 240, 255)))
            {
                for (int i = from; i < to; i++)
                {
                    float weight = Scene.Rnd(i, 3, 301);
                    float fall = (Scene.Rnd(i, 2, 301) + time * (0.0013F + 0.0013F * weight) * size) % 1F;
                    float x = Scene.Rnd(i, 1, 301) * Width + (float)Math.Sin(time * 0.025F + Scene.Rnd(i, 4, 301) * 6.28F) * p * 4 - lookX * p * (size == 1 ? 1 : -2);
                    float s = p * (0.55F + 0.35F * weight) * (size == 1 ? 1F : 1.5F);
                    g.FillEllipse(brush, x, fall * (Feet + p * 4) - s, s, s);
                }
            }
        }

        private void DrawShadow(Graphics g)
        {
            // Im Sprung wird der Schatten kleiner.
            float p = Pixel * (1 - Lift / 13F * 0.45F);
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
                int y = Math.Max(10, FigureArea.Top + (int)((Figure.Top / 2F - Lift) * Pixel) - 44);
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

        /// <summary>Nur zum Anschauen und Messen: stellt eine Haltung ein und gibt die Zeit pro Bild zurück.</summary>
        public double Demo(float mouseX, float mouseY, float turned, float jumped, float at)
        {
            time = at;
            lookX = mouseX;
            lookY = mouseY;
            turn = turnGoal = turned;
            jump = jumped;
            double start = clock.Elapsed.TotalMilliseconds;
            for (int i = 0; i < 10; i++)
            {
                Pose();
                DrawFigure();
                Invalidate();
                Update();
            }
            return (clock.Elapsed.TotalMilliseconds - start) / 10;
        }
    }
}
