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
    /// <summary>Was die Seite verwaltet.</summary>
    internal enum ContentKind
    {
        Mod,
        Pack,
        Shader
    }

    /// <summary>Eine installierte Mod, ein Ressourcenpaket oder ein Shader.</summary>
    internal sealed class ModInfo
    {
        public string File;
        public string Id;
        public string Name;
        public string Version;
        public bool Enabled;
        /// <summary>Gehört fest zum Client und kann nicht ausgeschaltet werden.</summary>
        public bool Locked;
        /// <summary>Shader werden im Spiel ausgesucht, nicht im Launcher.</summary>
        public bool CanToggle = true;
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

    /// <summary>Eine Seite der Suche.</summary>
    internal sealed class ModPage
    {
        public readonly List<ModHit> Hits = new List<ModHit>();
        public int Total;
    }

    /// <summary>Verwaltet Mods, Ressourcenpakete und Shader im Spielordner.</summary>
    internal sealed class ModManager
    {
        public const int IconSize = 44;
        private const string Off = ".disabled";
        private const string FabricApiProject = "P7dR8mSH";
        private const string IrisProject = "iris";

        public const int PageSize = 40;
        // Weiter hinten antwortet die Suche nicht mehr zuverlässig. Alles andere findet man über das Suchfeld.
        private const int MaxResults = 10000;

        private readonly string gameDir;
        private readonly string folder;
        private readonly string waiting;
        private readonly string registry;
        private readonly ContentKind kind;

        public ModManager(string gameDir, ContentKind kind = ContentKind.Mod)
        {
            this.gameDir = gameDir;
            this.kind = kind;
            folder = Folder(gameDir, kind);
            waiting = Path.Combine(gameDir, "nx-wartet");
            registry = Path.Combine(gameDir, "nx-installiert.json");
        }

        public static string Folder(string gameDir, ContentKind kind)
        {
            return Path.Combine(gameDir, kind == ContentKind.Mod ? "mods" : kind == ContentKind.Pack ? "resourcepacks" : "shaderpacks");
        }

        /// <summary>Solange das Spiel läuft, sind die Mod-Dateien gesperrt.</summary>
        public static bool GameRunning(string gameDir)
        {
            string file = Path.Combine(gameDir, "mods", "nx-client.jar");
            if (!File.Exists(file))
            {
                return false;
            }
            try
            {
                using (File.Open(file, FileMode.Open, FileAccess.ReadWrite, FileShare.None))
                {
                    return false;
                }
            }
            catch (IOException)
            {
                return true;
            }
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
            if (kind != ContentKind.Mod)
            {
                List<string> active = kind == ContentKind.Pack ? ActivePacks() : new List<string>();
                return Directory.GetFiles(folder, "*.zip").Select(f => ReadPack(f, active))
                    .OrderBy(m => m.Name, StringComparer.CurrentCultureIgnoreCase).ToList();
            }
            return Directory.GetFiles(folder)
                .Where(f => f.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)
                    || f.EndsWith(".jar" + Off, StringComparison.OrdinalIgnoreCase))
                .Select(f => Read(f, true))
                .OrderByDescending(m => m.Locked)
                .ThenBy(m => m.Name, StringComparer.CurrentCultureIgnoreCase)
                .ToList();
        }

        /// <summary>Liest das Bild aus dem Paket. Der Name kommt vom Dateinamen.</summary>
        private ModInfo ReadPack(string file, List<string> active)
        {
            string name = Path.GetFileName(file);
            var pack = new ModInfo
            {
                File = file,
                Id = "",
                Name = Path.GetFileNameWithoutExtension(file).Replace('_', ' '),
                CanToggle = kind == ContentKind.Pack,
                Enabled = active.Contains("file/" + name),
                Version = kind == ContentKind.Shader ? L.T("Im Spiel aussuchen", "Choose it in the game") : ""
            };
            try
            {
                using (ZipArchive zip = ZipFile.OpenRead(file))
                {
                    ZipArchiveEntry entry = zip.GetEntry("pack.png");
                    if (entry != null)
                    {
                        using (Stream stream = entry.Open())
                        using (var memory = new MemoryStream())
                        {
                            stream.CopyTo(memory);
                            pack.Icon = Scale(memory.ToArray());
                        }
                    }
                }
            }
            catch (Exception)
            {
                // Dann eben ohne Bild.
            }
            return pack;
        }

        // ---------- Ressourcenpakete an und aus ----------

        private string OptionsFile
        {
            get { return Path.Combine(gameDir, "options.txt"); }
        }

        private List<string> ActivePacks()
        {
            const string key = "resourcePacks:";
            try
            {
                if (File.Exists(OptionsFile))
                {
                    string line = File.ReadAllLines(OptionsFile).FirstOrDefault(l => l.StartsWith(key, StringComparison.Ordinal));
                    if (line != null)
                    {
                        return Json().Deserialize<List<string>>(line.Substring(key.Length)) ?? new List<string>();
                    }
                }
            }
            catch (Exception)
            {
                // Unlesbar: so tun, als wäre keins an.
            }
            return new List<string>();
        }

        /// <summary>Gibt false zurück, wenn es gerade nur im Spiel geht.</summary>
        private bool SetActive(string name, bool on)
        {
            const string key = "resourcePacks:";
            if (!File.Exists(OptionsFile) || GameRunning(gameDir))
            {
                return false;
            }
            List<string> packs = ActivePacks();
            packs.Remove("file/" + name);
            if (on)
            {
                packs.Add("file/" + name);
            }
            string line = key + Json().Serialize(packs);
            List<string> lines = File.ReadAllLines(OptionsFile).ToList();
            int index = lines.FindIndex(l => l.StartsWith(key, StringComparison.Ordinal));
            if (index >= 0)
            {
                lines[index] = line;
            }
            else
            {
                lines.Add(line);
            }
            File.WriteAllLines(OptionsFile, lines, new UTF8Encoding(false));
            return true;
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

        /// <summary>Kennungen von Mods, die diese Mod braucht. Was immer da ist, steht nicht in der Liste.</summary>
        public static List<string> Needs(string file)
        {
            var needs = new List<string>();
            try
            {
                using (ZipArchive zip = ZipFile.OpenRead(file))
                using (var reader = new StreamReader(zip.GetEntry("fabric.mod.json").Open(), Encoding.UTF8))
                {
                    object value;
                    var root = Json().Deserialize<Dictionary<string, object>>(reader.ReadToEnd());
                    var depends = root.TryGetValue("depends", out value) ? value as Dictionary<string, object> : null;
                    if (depends != null)
                    {
                        needs.AddRange(depends.Keys.Where(id => id != "minecraft" && id != "java" && id != "fabricloader"
                            && id != "mixinextras" && id != "fabric" && !id.StartsWith("fabric-", StringComparison.Ordinal)));
                    }
                }
            }
            catch (Exception)
            {
                // Nur ein Hinweis, darf das Einbauen nicht stören.
            }
            return needs;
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

        /// <summary>Gibt null zurück, wenn kein Bildleser das Format schafft.</summary>
        private static Bitmap Scale(byte[] data)
        {
            // Erst der schnelle Windows-Leser (PNG, JPG). Scheitert er (z. B. WebP), der eigene Leser.
            try
            {
                return Draw(data);
            }
            catch (Exception)
            {
            }
            try
            {
                return Draw(ToPng(data));
            }
            catch (Exception)
            {
                return null;
            }
        }

        private static Bitmap Draw(byte[] data)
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

        /// <summary>Liest auch WebP (viele Mod-Logos) ohne Windows-Codec und macht ein PNG draus.</summary>
        private static byte[] ToPng(byte[] data)
        {
            using (var image = SixLabors.ImageSharp.Image.Load(data))
            using (var target = new MemoryStream())
            {
                image.Save(target, new SixLabors.ImageSharp.Formats.Png.PngEncoder());
                return target.ToArray();
            }
        }

        public void SetEnabled(ModInfo mod, bool enabled)
        {
            if (kind == ContentKind.Pack)
            {
                if (!SetActive(Path.GetFileName(mod.File), enabled))
                {
                    throw new InvalidOperationException(L.T("Das geht gerade nur im Spiel: Optionen, Ressourcenpakete.",
                        "This only works in the game right now: Options, Resource Packs."));
                }
                mod.Enabled = enabled;
                return;
            }
            string target = enabled ? mod.File.Substring(0, mod.File.Length - Off.Length) : mod.File + Off;
            File.Delete(target);
            File.Move(mod.File, target);
            mod.File = target;
            mod.Enabled = enabled;
        }

        public void Delete(ModInfo mod)
        {
            File.Delete(mod.File);
            if (kind == ContentKind.Pack && mod.Enabled)
            {
                SetActive(Path.GetFileName(mod.File), false);
            }
        }

        /// <summary>Kopiert eine Datei vom Computer in den Spielordner. false heißt: kommt erst beim nächsten Start dazu.</summary>
        public bool Import(string source)
        {
            string name = Path.GetFileName(source);
            if (kind == ContentKind.Mod)
            {
                if (Read(source, false).Id == "")
                {
                    throw new InvalidDataException(name + L.T(" ist keine Fabric-Mod.", " is not a Fabric mod."));
                }
                return Store(File.ReadAllBytes(source), name);
            }
            using (ZipArchive zip = ZipFile.OpenRead(source))
            {
                bool fits = kind == ContentKind.Pack ? zip.GetEntry("pack.mcmeta") != null
                    : zip.Entries.Any(e => e.FullName.StartsWith("shaders/", StringComparison.Ordinal));
                if (!fits)
                {
                    throw new InvalidDataException(name + (kind == ContentKind.Pack
                        ? L.T(" ist kein Ressourcenpaket.", " is not a resource pack.") : L.T(" ist kein Shader.", " is not a shader.")));
                }
            }
            StorePack(File.ReadAllBytes(source), name);
            return true;
        }

        /// <summary>Speichert das Paket. Ressourcenpakete werden gleich angeschaltet, wenn das Spiel zu ist.</summary>
        private void StorePack(byte[] data, string name)
        {
            Directory.CreateDirectory(folder);
            File.WriteAllBytes(Path.Combine(folder, name), data);
            if (kind == ContentKind.Pack)
            {
                SetActive(name, true);
            }
        }

        /// <summary>Speichert eine Mod. Läuft das Spiel und ist eine alte Version gesperrt, wartet die Datei bis zum nächsten Start.</summary>
        private bool Store(byte[] data, string name)
        {
            Directory.CreateDirectory(folder);
            string temp = Path.Combine(folder, name + ".tmp");
            File.WriteAllBytes(temp, data);
            try
            {
                ModInfo added = Read(temp, false);
                if (added.Id == "nxclient" || added.Id == "fabric-api")
                {
                    return true;
                }
                string target = Path.Combine(folder, name);
                if (File.Exists(target))
                {
                    // Genau diese Version ist schon da.
                    return true;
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
                File.Move(temp, target);
                return true;
            }
            catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException)
            {
                Directory.CreateDirectory(waiting);
                File.WriteAllBytes(Path.Combine(waiting, name), data);
                return false;
            }
            finally
            {
                File.Delete(temp);
            }
        }

        /// <summary>Vor dem Spielstart: Mods einsetzen, die beim letzten Mal gesperrt waren.</summary>
        public void ApplyWaiting()
        {
            if (!Directory.Exists(waiting))
            {
                return;
            }
            foreach (string file in Directory.GetFiles(waiting))
            {
                if (Store(File.ReadAllBytes(file), Path.GetFileName(file)))
                {
                    File.Delete(file);
                }
            }
        }

        // ---------- Merken, was installiert ist ----------

        private Dictionary<string, string> Registry()
        {
            try
            {
                if (File.Exists(registry))
                {
                    return Json().Deserialize<Dictionary<string, string>>(File.ReadAllText(registry)) ?? new Dictionary<string, string>();
                }
            }
            catch (Exception)
            {
                // Kaputte Datei: neu anfangen.
            }
            return new Dictionary<string, string>();
        }

        private void Remember(string projectId, string name)
        {
            Dictionary<string, string> all = Registry();
            all[projectId] = name;
            File.WriteAllText(registry, Json().Serialize(all), new UTF8Encoding(false));
        }

        /// <summary>Projekte aus der Liste, deren Datei noch da ist.</summary>
        public HashSet<string> InstalledProjects()
        {
            return new HashSet<string>(Registry().Where(p => File.Exists(Path.Combine(folder, p.Value))
                || File.Exists(Path.Combine(folder, p.Value + Off)) || File.Exists(Path.Combine(waiting, p.Value))).Select(p => p.Key));
        }

        // ---------- Modrinth ----------

        /// <summary>Durchsucht alles auf Modrinth, was zu diesem Minecraft passt.</summary>
        /// <param name="sort">relevance, downloads, newest oder updated</param>
        public static async Task<ModPage> Search(ContentKind kind, string text, string sort, int page)
        {
            string type = kind == ContentKind.Mod ? "mod" : kind == ContentKind.Pack ? "resourcepack" : "shader";
            string facets = "[[\"project_type:" + type + "\"]," + (kind == ContentKind.Mod ? "[\"categories:fabric\"]," : "")
                + "[\"versions:" + Installer.Game + "\"]]";
            string url = "https://api.modrinth.com/v2/search?limit=" + PageSize + "&offset=" + page * PageSize + "&index=" + sort
                + "&query=" + Uri.EscapeDataString(text) + "&facets=" + Uri.EscapeDataString(facets);
            var root = Json().Deserialize<Dictionary<string, object>>(await Installer.Http.GetStringAsync(url));
            var result = new ModPage { Total = Math.Min(MaxResults, Convert.ToInt32(root["total_hits"])) };
            foreach (Dictionary<string, object> hit in (IEnumerable)root["hits"])
            {
                result.Hits.Add(new ModHit
                {
                    ProjectId = Text(hit, "project_id"),
                    Title = Text(hit, "title"),
                    Description = Text(hit, "description"),
                    IconUrl = Text(hit, "icon_url"),
                    Downloads = Convert.ToInt64(hit["downloads"])
                });
            }
            return result;
        }

        private static readonly string[] Recommended = {
            "sodium", "lithium", "iris", "ferrite-core", "modmenu", "immediatelyfast",
            "entityculling", "sodium-extra", "dynamic-fps", "appleskin", "cloth-config",
            "yacl", "controlling", "flashback"
        };

        /// <summary>Kuratierte Mods, die für fast alle Spieler gut sind. Wird beim leeren Suchfeld gezeigt.</summary>
        public static async Task<ModPage> Suggested(ContentKind kind)
        {
            if (kind != ContentKind.Mod)
            {
                return await Search(kind, "", "relevance", 0);
            }
            string ids = "[" + string.Join(",", Array.ConvertAll(Recommended, s => "\"" + s + "\"")) + "]";
            string url = "https://api.modrinth.com/v2/projects?ids=" + Uri.EscapeDataString(ids);
            var arr = Json().Deserialize<List<Dictionary<string, object>>>(await Installer.Http.GetStringAsync(url));
            var result = new ModPage { Total = arr.Count };
            foreach (Dictionary<string, object> p in arr)
            {
                result.Hits.Add(new ModHit
                {
                    ProjectId = Text(p, "id"),
                    Title = Text(p, "title"),
                    Description = Text(p, "description"),
                    IconUrl = Text(p, "icon_url"),
                    Downloads = Convert.ToInt64(p["downloads"])
                });
            }
            result.Hits.Sort((a, b) => b.Downloads.CompareTo(a.Downloads));
            return result;
        }

        public static async Task<Bitmap> LoadIcon(string url)
        {
            if (string.IsNullOrEmpty(url))
            {
                return null;
            }
            try
            {
                byte[] data = await Installer.Http.GetByteArrayAsync(url);
                return await Task.Run(() => Scale(data));
            }
            catch (Exception)
            {
                return null;
            }
        }

        /// <summary>Installiert etwas und alles, was es braucht. false heißt: wird erst beim nächsten Start fertig.</summary>
        public async Task<bool> Install(string projectId)
        {
            if (kind == ContentKind.Mod)
            {
                return await Install(projectId, new HashSet<string> { FabricApiProject });
            }
            Installer.ModFile file = await Installer.FindFile(projectId, false);
            byte[] data = await Installer.Download(file);
            StorePack(data, file.Name);
            Remember(projectId, file.Name);
            if (kind == ContentKind.Shader)
            {
                // Ohne Iris kann Minecraft keine Shader anzeigen.
                var mods = new ModManager(gameDir);
                return mods.InstalledProjects().Contains(IrisProject) || await mods.Install(IrisProject);
            }
            return true;
        }

        private async Task<bool> Install(string projectId, HashSet<string> done)
        {
            if (!done.Add(projectId))
            {
                return true;
            }
            Installer.ModFile file = await Installer.FindMod(projectId);
            bool ready = true;
            HashSet<string> present = InstalledProjects();
            foreach (string needed in file.Needs)
            {
                if (!present.Contains(needed))
                {
                    ready &= await Install(needed, done);
                }
            }
            ready &= Store(await Installer.Download(file), file.Name);
            Remember(projectId, file.Name);
            return ready;
        }
    }
}
