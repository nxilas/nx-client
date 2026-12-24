using System;
using System.Collections.Generic;
using System.IO;
using System.Text;
using System.Web.Script.Serialization;

namespace NxLauncher
{
    /// <summary>Gespeicherte Einstellungen des Launchers (launcher.json).</summary>
    public sealed class Settings
    {
        public int MemoryGb { get; set; } = 4;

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

        public void Save(string file)
        {
            Directory.CreateDirectory(Path.GetDirectoryName(file));
            File.WriteAllText(file, new JavaScriptSerializer().Serialize(this), new UTF8Encoding(false));
        }
    }
}
