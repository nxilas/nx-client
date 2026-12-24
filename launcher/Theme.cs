using System;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Windows.Forms;

namespace NxLauncher
{
    /// <summary>Farben und Bausteine der Oberfläche.</summary>
    internal static class Theme
    {
        public static readonly Color Back = Color.FromArgb(11, 8, 17);
        public static readonly Color Side = Color.FromArgb(20, 13, 32);
        public static readonly Color Card = Color.FromArgb(25, 19, 37);
        public static readonly Color Row = Color.FromArgb(38, 29, 55);
        public static Color Accent = Color.FromArgb(143, 66, 245);
        public static Color DarkAccent = Color.FromArgb(76, 31, 143);
        public static readonly Color Light = Color.FromArgb(243, 240, 247);
        public static readonly Color Muted = Color.FromArgb(168, 160, 181);
        public static readonly Color Good = Color.FromArgb(107, 230, 117);
        public static readonly Color Middle = Color.FromArgb(255, 211, 77);
        public static readonly Color Bad = Color.FromArgb(255, 92, 92);

        /// <summary>Setzt die Farbe der Oberfläche, der dunkle Ton ist halb so hell.</summary>
        public static void SetAccent(Color color)
        {
            Accent = Color.FromArgb(color.R, color.G, color.B);
            DarkAccent = Color.FromArgb(color.R / 2, color.G / 2, color.B / 2);
        }

        [DllImport("uxtheme.dll", CharSet = CharSet.Unicode)]
        private static extern int SetWindowTheme(IntPtr window, string app, string ids);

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
            var button = new Button
            {
                Text = text,
                BackColor = color,
                ForeColor = Light,
                FlatStyle = FlatStyle.Flat,
                Bounds = new Rectangle(x, y, width, height),
                Cursor = Cursors.Hand,
                Font = new Font("Segoe UI", 10F, FontStyle.Bold)
            };
            button.FlatAppearance.BorderSize = 0;
            button.FlatAppearance.MouseOverBackColor = ControlPaint.Light(color, 0.15F);
            return button;
        }
    }

    /// <summary>Startseite mit gezeichneter Klötzchen-Landschaft.</summary>
    internal sealed class HeroPanel : Panel
    {
        private const int Block = 22;

        public HeroPanel()
        {
            DoubleBuffered = true;
            BackColor = Theme.Back;
        }

        private static Color Shade(float part)
        {
            Color c = Theme.Accent;
            return Color.FromArgb((int)(8 + c.R * part), (int)(6 + c.G * part), (int)(12 + c.B * part));
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            Graphics g = e.Graphics;
            var random = new Random(1211);
            int columns = Width / Block + 1;
            for (int layer = 0; layer < 3; layer++)
            {
                int height = 9 - layer * 3;
                for (int column = 0; column < columns; column++)
                {
                    height = Math.Max(1, Math.Min(11 - layer * 3, height + random.Next(-1, 2)));
                    for (int row = 0; row < height; row++)
                    {
                        int light = random.Next(0, 8) + layer * 16 + (row == height - 1 ? 14 : 0);
                        using (var brush = new SolidBrush(Shade(0.08F + light * 0.0055F)))
                        {
                            g.FillRectangle(brush, column * Block, Height - (row + 1) * Block, Block - 1, Block - 1);
                        }
                    }
                }
            }
            base.OnPaint(e);
        }
    }
}
