using System;
using System.Collections;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Text;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace NxLauncher
{
    /// <summary>Eine installierte Mod.</summary>
    internal sealed class ModInfo
    {
        public string File;
        public string Id;
        public string Name;
        public string Version;
        public bool Enabled;
        /// <summary>Gehört fest zum Client und kann nicht ausgeschaltet werden.</summary>
        public bool Locked;
        public Bitmap Icon;
    }

    /// <summary>Ein Suchergebnis von Modrinth.</summary>
    internal sealed class ModHit
    {
        public string ProjectId;
        public string Title;
        public string Description;
        public string IconUrl;
        public long Downloads;
    }

    /// <summary>Verwaltet die Mods im Spielordner.</summary>
    internal sealed class ModManager
    {
        public const int IconSize = 44;
        private const string Off = ".disabled";
        private const string FabricApiProject = "P7dR8mSH";

        private readonly string folder;

        public ModManager(string gameDir)
        {
            folder = Path.Combine(gameDir, "mods");
        }

        private static JavaScriptSerializer Json()
        {
            return new JavaScriptSerializer { MaxJsonLength = int.MaxValue };
        }

        // ---------- Installierte Mods ----------

        public List<ModInfo> List()
        {
            if (!Directory.Exists(folder))
            {
                return new List<ModInfo>();
            }
            return Directory.GetFiles(folder)
                .Where(f => f.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)
                    || f.EndsWith(".jar" + Off, StringComparison.OrdinalIgnoreCase))
                .Select(f => Read(f, true))
                .OrderByDescending(m => m.Locked)
                .ThenBy(m => m.Name, StringComparer.CurrentCultureIgnoreCase)
                .ToList();
        }

        /// <summary>Liest Name, Version und Bild aus der .jar.</summary>
        private static ModInfo Read(string file, bool withIcon)
        {
            string name = Path.GetFileName(file);
            var mod = new ModInfo
            {
                File = file,
                Enabled = !file.EndsWith(Off, StringComparison.OrdinalIgnoreCase),
                Name = name.Replace(Off, "").Replace(".jar", ""),
                Id = "",
                Version = ""
            };
            try
            {
                using (ZipArchive zip = ZipFile.OpenRead(file))
                {
                    ZipArchiveEntry entry = zip.GetEntry("fabric.mod.json");
                    if (entry != null)
                    {
                        string text;
                        using (var reader = new StreamReader(entry.Open(), Encoding.UTF8))
                        {
                            text = reader.ReadToEnd();
                        }
                        var root = Json().Deserialize<Dictionary<string, object>>(text);
                        mod.Id = Text(root, "id") ?? "";
                        mod.Name = Text(root, "name") ?? mod.Name;
                        mod.Version = Text(root, "version") ?? "";
                        if (withIcon)
                        {
                            mod.Icon = ReadIcon(zip, root);
                        }
                    }
                }
            }
            catch (Exception)
            {
                // Nicht lesbar: dann wird nur der Dateiname angezeigt.
            }
            mod.Locked = mod.Id == "nxclient" || mod.Id == "fabric-api";
            return mod;
        }

        private static string Text(Dictionary<string, object> values, string key)
        {
            object value;
            return values.TryGetValue(key, out value) ? value as string : null;
        }

        private static Bitmap ReadIcon(ZipArchive zip, Dictionary<string, object> root)
        {
            object value;
            if (!root.TryGetValue("icon", out value))
            {
                return null;
            }
            string path = value as string;
            var sizes = value as Dictionary<string, object>;
            if (sizes != null)
            {
                path = sizes.Values.LastOrDefault() as string;
            }
            ZipArchiveEntry entry = path == null ? null : zip.GetEntry(path.TrimStart('.', '/'));
            if (entry == null)
            {
                return null;
            }
            using (Stream stream = entry.Open())
            using (var memory = new MemoryStream())
            {
                stream.CopyTo(memory);
                return Scale(memory.ToArray());
            }
        }

        /// <summary>Gibt null zurück, wenn Windows das Bildformat nicht kennt.</summary>
        private static Bitmap Scale(byte[] data)
        {
            try
            {
                using (var memory = new MemoryStream(data))
                using (Image image = Image.FromStream(memory))
                {
                    var result = new Bitmap(IconSize, IconSize);
                    using (Graphics g = Graphics.FromImage(result))
                    {
                        g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                        g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                        g.DrawImage(image, 0, 0, IconSize, IconSize);
                    }
                    return result;
                }
            }
            catch (Exception)
            {
                return null;
            }
        }

        public void SetEnabled(ModInfo mod, bool enabled)
        {
            string target = enabled ? mod.File.Substring(0, mod.File.Length - Off.Length) : mod.File + Off;
            File.Delete(target);
            File.Move(mod.File, target);
            mod.File = target;
            mod.Enabled = enabled;
        }

        public void Delete(ModInfo mod)
        {
            File.Delete(mod.File);
        }

        /// <summary>Kopiert eine .jar vom Computer in den Mods-Ordner.</summary>
        public void Import(string source)
        {
            ModInfo mod = Read(source, false);
            if (mod.Id == "")
            {
                throw new InvalidDataException(Path.GetFileName(source) + L.T(" ist keine Fabric-Mod.", " is not a Fabric mod."));
            }
            Store(File.ReadAllBytes(source), Path.GetFileName(source));
        }

        private void Store(byte[] data, string name)
        {
            Directory.CreateDirectory(folder);
            string temp = Path.Combine(folder, name + ".tmp");
            File.WriteAllBytes(temp, data);
            try
            {
                ModInfo added = Read(temp, false);
                if (added.Id == "nxclient" || added.Id == "fabric-api")
                {
                    return;
                }
                if (added.Id != "")
                {
                    // Dieselbe Mod in einer anderen Version würde das Spiel abstürzen lassen.
                    foreach (string old in Directory.GetFiles(folder))
                    {
                        bool isMod = old.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)
                            || old.EndsWith(".jar" + Off, StringComparison.OrdinalIgnoreCase);
                        if (isMod && Read(old, false).Id == added.Id)
                        {
                            File.Delete(old);
                        }
                    }
                }
                string target = Path.Combine(folder, name);
                File.Delete(target);
                File.Move(temp, target);
            }
            finally
            {
                File.Delete(temp);
            }
        }

        // ---------- Modrinth ----------

        /// <summary>Sucht Fabric-Mods für dieses Minecraft. Ohne Text kommen die beliebtesten.</summary>
        public static async Task<List<ModHit>> Search(string text)
        {
            string facets = "[[\"project_type:mod\"],[\"categories:fabric\"],[\"versions:" + Installer.Game + "\"]]";
            string url = "https://api.modrinth.com/v2/search?limit=30&index=" + (text == "" ? "downloads" : "relevance")
                + "&query=" + Uri.EscapeDataString(text) + "&facets=" + Uri.EscapeDataString(facets);
            var root = Json().Deserialize<Dictionary<string, object>>(await Installer.Http.GetStringAsync(url));
            var hits = new List<ModHit>();
            foreach (Dictionary<string, object> hit in (IEnumerable)root["hits"])
            {
                hits.Add(new ModHit
                {
                    ProjectId = Text(hit, "project_id"),
                    Title = Text(hit, "title"),
                    Description = Text(hit, "description"),
                    IconUrl = Text(hit, "icon_url"),
                    Downloads = Convert.ToInt64(hit["downloads"])
                });
            }
            return hits;
        }

        public static async Task<Bitmap> LoadIcon(string url)
        {
            if (string.IsNullOrEmpty(url))
            {
                return null;
            }
            try
            {
                return Scale(await Installer.Http.GetByteArrayAsync(url));
            }
            catch (Exception)
            {
                return null;
            }
        }

        /// <summary>Installiert eine Mod und alles, was sie braucht.</summary>
        public async Task Install(string projectId)
        {
            await Install(projectId, new HashSet<string> { FabricApiProject });
        }

        private async Task Install(string projectId, HashSet<string> done)
        {
            if (!done.Add(projectId))
            {
                return;
            }
            Installer.ModFile file = await Installer.FindMod(projectId);
            foreach (string needed in file.Needs)
            {
                await Install(needed, done);
            }
            Store(await Installer.Download(file), file.Name);
        }
    }
}
