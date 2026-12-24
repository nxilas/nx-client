using System;
using System.Drawing;
using System.Drawing.Drawing2D;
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
            var area = new Rectangle(0, down ? 1 : -1, Width, Height);
            const TextFormatFlags flags = TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter
                | TextFormatFlags.SingleLine | TextFormatFlags.NoPrefix;
            if (Height >= 50)
            {
                var shadow = new Rectangle(area.X + 2, area.Y + 2, area.Width, area.Height);
                TextRenderer.DrawText(g, Text, Font, shadow, Theme.Mix(color, Color.Black, 0.45F), flags);
            }
            TextRenderer.DrawText(g, Text, Font, area, Enabled ? ForeColor : Theme.Muted, flags);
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
        /// <summary>Bild füllt immer die ganze Seite und steht unten auf.</summary>
        private float Zoom
        {
            get { return Math.Max(2F, Math.Max((float)Width / picture.Width, (float)Height / picture.Height)); }
        }

        private Rectangle Area(float x, float y, int width, int height)
        {
            float zoom = Zoom;
            float top = Math.Min(0F, Height - picture.Height * zoom);
            return new Rectangle((int)(x * zoom), (int)(top + y * zoom), (int)Math.Ceiling(width * zoom), (int)Math.Ceiling(height * zoom));
        }

        private Rectangle FigureArea
        {
            get { return Area(85, 1, Avatar.Width, Avatar.Height); }
        }

        public readonly Avatar Figure = new Avatar();
        private readonly Image picture = Images.Embedded("hero.png");
        private readonly Bitmap figureImage = Avatar.NewImage();
        private readonly Timer timer = new Timer { Interval = 66 };
        private float time;

        public HeroPanel()
        {
            DoubleBuffered = true;
            BackColor = Theme.Back;
            Figure.Render(figureImage, time);
            timer.Tick += (s, e) =>
            {
                // Nur bewegen, wenn man hinschaut. So kostet es beim Spielen keine Leistung.
                if (Visible && Form.ActiveForm != null)
                {
                    time += 1.32F;
                    Redraw();
                }
            };
            timer.Start();
        }

        public void Redraw()
        {
            Figure.Render(figureImage, time);
            Invalidate(FigureArea);
        }

        protected override void Dispose(bool disposing)
        {
            if (disposing)
            {
                timer.Dispose();
                figureImage.Dispose();
                picture.Dispose();
            }
            base.Dispose(disposing);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Theme.DrawPixels(e.Graphics, picture, Area(0, 0, picture.Width, picture.Height),
                new Rectangle(0, 0, picture.Width, picture.Height));
            Theme.DrawPixels(e.Graphics, figureImage, FigureArea, new Rectangle(0, 0, Avatar.Width, Avatar.Height));
            base.OnPaint(e);
        }
    }
}
