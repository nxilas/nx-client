using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;
using System.Text;

namespace NxLauncher
{
    /// <summary>Bilder für Capes und Skins umwandeln und als Vorschau zeichnen.</summary>
    internal static class Images
    {
        /// <summary>Ein eingebautes Cape oder ein eingebauter Skin.</summary>
        public sealed class Entry
        {
            public string Id;
            public string Title;
            public byte[] Data;
        }

        private static readonly Dictionary<string, List<Entry>> Cache = new Dictionary<string, List<Entry>>();

        public static string EmbeddedText(string name)
        {
            return Encoding.UTF8.GetString(Resource(name));
        }

        /// <summary>Lädt ein eingebautes Bild für die Oberfläche.</summary>
        public static Bitmap Embedded(string name)
        {
            return Load(Resource(name));
        }

        /// <summary>Schneidet alle Bilder aus dem Sammelbild ("capes" oder "skins").</summary>
        public static List<Entry> BuiltIn(string kind)
        {
            List<Entry> entries;
            if (Cache.TryGetValue(kind, out entries))
            {
                return entries;
            }
            entries = new List<Entry>();
            bool capes = kind == "capes";
            int columns = capes ? 9 : 8;
            int width = capes ? 80 : 64;
            int height = capes ? 128 : 64;
            string[] lines = Encoding.UTF8.GetString(Resource(kind + ".txt"))
                .Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
            using (Bitmap atlas = Load(Resource(kind + ".png")))
            {
                for (int i = 0; i < lines.Length; i++)
                {
                    string[] parts = lines[i].Split('|');
                    var source = new Rectangle(i % columns * width, i / columns * height, width, height);
                    using (var cell = new Bitmap(width, height, PixelFormat.Format32bppArgb))
                    {
                        using (Graphics g = Canvas(cell, false))
                        {
                            g.DrawImage(atlas, new Rectangle(0, 0, width, height), source, GraphicsUnit.Pixel);
                        }
                        entries.Add(new Entry { Id = parts[0], Title = L.T(parts[1], parts[2]), Data = Png(cell) });
                    }
                }
            }
            if (capes)
            {
                foreach (Entry entry in entries)
                {
                    entry.Data = MakeCape(entry.Data);
                }
            }
            Cache[kind] = entries;
            return entries;
        }

        private static byte[] Resource(string name)
        {
            using (Stream source = typeof(Images).Assembly.GetManifestResourceStream(name))
            using (var memory = new MemoryStream())
            {
                source.CopyTo(memory);
                return memory.ToArray();
            }
        }

        /// <summary>Lädt ein Bild, ohne die Datei gesperrt zu halten.</summary>
        public static Bitmap Load(byte[] data)
        {
            using (var memory = new MemoryStream(data))
            using (Image image = Image.FromStream(memory))
            {
                return new Bitmap(image);
            }
        }

        private static Graphics Canvas(Bitmap target, bool smooth)
        {
            Graphics g = Graphics.FromImage(target);
            g.InterpolationMode = smooth ? InterpolationMode.HighQualityBicubic : InterpolationMode.NearestNeighbor;
            g.PixelOffsetMode = PixelOffsetMode.Half;
            return g;
        }

        /// <summary>Macht aus einem beliebigen Bild ein Cape. Das Bild wird mittig zugeschnitten.</summary>
        public static byte[] MakeCape(byte[] data)
        {
            const int s = 8;
            using (Bitmap source = Load(data))
            {
                if (source.Width == source.Height * 2 && source.Width % 64 == 0 && source.Width <= 2048)
                {
                    return Png(source);
                }
                using (var cape = new Bitmap(64 * s, 32 * s, PixelFormat.Format32bppArgb))
                {
                    using (Graphics g = Canvas(cape, source.Width > 80))
                    using (var edge = new SolidBrush(Average(source)))
                    {
                        g.FillRectangle(edge, 0, s, 22 * s, 16 * s);
                        g.FillRectangle(edge, s, 0, 20 * s, s);
                        // Außenseite des Capes: 10 breit und 16 hoch.
                        float width = Math.Min(source.Width, source.Height * 10F / 16F);
                        float height = width * 16F / 10F;
                        var part = new RectangleF((source.Width - width) / 2, (source.Height - height) / 2, width, height);
                        g.DrawImage(source, new RectangleF(s, s, 10 * s, 16 * s), part, GraphicsUnit.Pixel);
                    }
                    return Png(cape);
                }
            }
        }

        private static Color Average(Bitmap source)
        {
            using (var small = new Bitmap(8, 8, PixelFormat.Format32bppArgb))
            {
                using (Graphics g = Canvas(small, true))
                {
                    g.DrawImage(source, 0, 0, 8, 8);
                }
                int red = 0, green = 0, blue = 0;
                for (int x = 0; x < 8; x++)
                {
                    for (int y = 0; y < 8; y++)
                    {
                        Color c = small.GetPixel(x, y);
                        red += c.R;
                        green += c.G;
                        blue += c.B;
                    }
                }
                return Color.FromArgb(red / 96, green / 96, blue / 96);
            }
        }

        /// <summary>Prüft einen Skin: PNG mit 64 x 64 oder 64 x 32 Pixeln.</summary>
        public static byte[] CheckSkin(byte[] data)
        {
            using (Bitmap skin = Load(data))
            {
                if (skin.Width != 64 || skin.Height != 64 && skin.Height != 32)
                {
                    throw new InvalidDataException(L.T("Das ist kein Skin. Er muss 64 x 64 Pixel groß sein.",
                        "This is not a skin. It must be 64 x 64 pixels."));
                }
                return Png(skin);
            }
        }

        private static byte[] Png(Bitmap image)
        {
            using (var memory = new MemoryStream())
            {
                image.Save(memory, ImageFormat.Png);
                return memory.ToArray();
            }
        }

        public static Bitmap CapePreview(byte[] data)
        {
            using (Bitmap cape = Load(data))
            {
                float s = cape.Width / 64F;
                var result = new Bitmap(80, 128);
                using (Graphics g = Canvas(result, false))
                {
                    g.DrawImage(cape, new RectangleF(0, 0, 80, 128), new RectangleF(s, s, 10 * s, 16 * s), GraphicsUnit.Pixel);
                }
                return result;
            }
        }

        /// <summary>Zeichnet den Skin von vorne.</summary>
        public static Bitmap SkinPreview(byte[] data, bool slim)
        {
            const int s = 4;
            int arm = slim ? 3 : 4;
            using (Bitmap skin = Load(data))
            {
                bool old = skin.Height == 32;
                var result = new Bitmap(80, 128);
                using (Graphics g = Canvas(result, false))
                {
                    Action<int, int, int, int, int, int> part = (u, v, w, h, x, y) =>
                        g.DrawImage(skin, new Rectangle(8 + x * s, y * s, w * s, h * s), new Rectangle(u, v, w, h), GraphicsUnit.Pixel);
                    part(8, 8, 8, 8, 4, 0);
                    part(20, 20, 8, 12, 4, 8);
                    part(44, 20, arm, 12, 4 - arm, 8);
                    part(4, 20, 4, 12, 4, 20);
                    if (old)
                    {
                        part(44, 20, arm, 12, 12, 8);
                        part(4, 20, 4, 12, 8, 20);
                    }
                    else
                    {
                        part(36, 52, arm, 12, 12, 8);
                        part(20, 52, 4, 12, 8, 20);
                        part(20, 36, 8, 12, 4, 8);
                        part(44, 36, arm, 12, 4 - arm, 8);
                        part(52, 52, arm, 12, 12, 8);
                        part(4, 36, 4, 12, 4, 20);
                        part(4, 52, 4, 12, 8, 20);
                    }
                    part(40, 8, 8, 8, 4, 0);
                }
                return result;
            }
        }
    }
}
