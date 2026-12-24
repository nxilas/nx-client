using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Text;
using System.Web.Script.Serialization;

namespace NxLauncher
{
    /// <summary>Gespeicherte Einstellungen des Launchers (launcher.json).</summary>
    public sealed class Settings
    {
        public int MemoryGb { get; set; } = 4;

        public string Accent { get; set; } = "#8F42F5";

        /// <summary>"de" oder "en".</summary>
        public string Language { get; set; } = "de";

        /// <summary>Zuletzt ausgesuchtes eigenes Cape.</summary>
        public string CustomCape { get; set; } = "";

        public List<string> Servers { get; set; }

        private static List<string> DefaultServers()
        {
            return new List<string> { "hugosmp.net", "donutsmp.net", "pvphq.com", "duelprac.net" };
        }

        public static Settings Load(string file)
        {
            Settings settings = null;
            try
            {
                if (File.Exists(file))
                {
                    settings = new JavaScriptSerializer().Deserialize<Settings>(File.ReadAllText(file));
                }
            }
            catch (Exception)
            {
                // Kaputte Datei: mit den Standardwerten weitermachen.
            }
            settings = settings ?? new Settings();
            settings.Servers = settings.Servers ?? DefaultServers();
            return settings;
        }

        public Color AccentColor()
        {
            try
            {
                return ColorTranslator.FromHtml(Accent);
            }
            catch (Exception)
            {
                return Color.FromArgb(143, 66, 245);
            }
        }

        /// <summary>Gibt Farbe und Sprache an das Spiel weiter.</summary>
        public void WriteForGame(string gameDir)
        {
            Color color = AccentColor();
            var values = new Dictionary<string, object>
            {
                ["accent"] = "#" + color.R.ToString("X2") + color.G.ToString("X2") + color.B.ToString("X2"),
                ["language"] = Language
            };
            string folder = Path.Combine(gameDir, "config");
            Directory.CreateDirectory(folder);
            File.WriteAllText(Path.Combine(folder, "nxlauncher.json"),
                new JavaScriptSerializer().Serialize(values), new UTF8Encoding(false));
        }

        public void Save(string file)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(file));
            File.WriteAllText(file, new JavaScriptSerializer().Serialize(this), new UTF8Encoding(false));
        }
    }
}
