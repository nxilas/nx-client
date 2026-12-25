using System;
using System.Collections.Generic;
using System.ComponentModel;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;
using Microsoft.Win32.SafeHandles;

namespace NxLauncher
{
    /// <summary>
    /// CurseForge ohne Schlüssel: Die Webseite öffnet sich im Browser, geladen wird dort. Der Launcher schaut dabei in
    /// den Download-Ordner und meldet neue Dateien, damit man sie nicht selbst einsortieren muss.
    /// </summary>
    internal sealed class CurseForge
    {
        /// <summary>So lange wird nach dem letzten Fund weiter geschaut.</summary>
        private static readonly TimeSpan Patience = TimeSpan.FromMinutes(30);

        private readonly string folder;
        private readonly HashSet<string> known = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
        private readonly Dictionary<string, long> growing = new Dictionary<string, long>(StringComparer.OrdinalIgnoreCase);
        private DateTime until;

        public CurseForge(string folder)
        {
            this.folder = folder;
        }

        public bool Active
        {
            get { return DateTime.UtcNow < until; }
        }

        /// <summary>Alles, was schon da ist, wird übersehen. Nur was ab jetzt dazukommt, zählt.</summary>
        public void Start()
        {
            if (!Active)
            {
                known.Clear();
                growing.Clear();
                foreach (string file in Files())
                {
                    known.Add(Mark(file));
                }
            }
            until = DateTime.UtcNow + Patience;
        }

        private IEnumerable<string> Files()
        {
            return !Directory.Exists(folder) ? Enumerable.Empty<string>()
                : Directory.GetFiles(folder).Where(f => f.EndsWith(".jar", StringComparison.OrdinalIgnoreCase)
                    || f.EndsWith(".zip", StringComparison.OrdinalIgnoreCase));
        }

        private static string Mark(string file)
        {
            return file + "|" + File.GetLastWriteTimeUtc(file).Ticks;
        }

        /// <summary>Fertig geladene neue Dateien. Fertig heißt: seit dem letzten Blick nicht mehr gewachsen.</summary>
        public List<string> Scan()
        {
            var ready = new List<string>();
            foreach (string file in Files())
            {
                try
                {
                    string mark = Mark(file);
                    if (known.Contains(mark))
                    {
                        continue;
                    }
                    long size = new FileInfo(file).Length;
                    long before;
                    if (size == 0 || !growing.TryGetValue(file, out before) || before != size)
                    {
                        growing[file] = size;
                        continue;
                    }
                    using (File.Open(file, FileMode.Open, FileAccess.Read, FileShare.Read))
                    {
                        // Geht das, schreibt der Browser nicht mehr.
                    }
                    known.Add(mark);
                    ready.Add(file);
                    until = DateTime.UtcNow + Patience;
                }
                catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException)
                {
                    // Noch gesperrt, beim nächsten Mal wieder.
                }
            }
            return ready;
        }

        /// <summary>Webseite mit der Suche, schon auf dieses Minecraft und Fabric eingestellt.</summary>
        public static string Page(ContentKind kind, string text)
        {
            string type = kind == ContentKind.Mod ? "mc-mods" : kind == ContentKind.Pack ? "texture-packs" : "shaders";
            return "https://www.curseforge.com/minecraft/search?page=1&pageSize=20&class=" + type + "&version=" + Installer.Game
                + (kind == ContentKind.Mod ? "&gameVersionTypeId=4" : "")
                + "&sortBy=" + (text == "" ? "popularity" : "relevancy") + (text == "" ? "" : "&search=" + Uri.EscapeDataString(text));
        }

        /// <summary>Schaut in die Datei, was es ist. null heißt: nichts, was hier hingehört.</summary>
        public static ContentKind? KindOf(string file)
        {
            try
            {
                using (ZipArchive zip = ZipFile.OpenRead(file))
                {
                    if (zip.GetEntry("fabric.mod.json") != null)
                    {
                        return ContentKind.Mod;
                    }
                    if (file.EndsWith(".jar", StringComparison.OrdinalIgnoreCase))
                    {
                        return null;
                    }
                    if (zip.Entries.Any(e => e.FullName.StartsWith("shaders/", StringComparison.Ordinal)))
                    {
                        return ContentKind.Shader;
                    }
                    return zip.GetEntry("pack.mcmeta") != null ? ContentKind.Pack : (ContentKind?)null;
                }
            }
            catch (Exception ex) when (ex is IOException || ex is InvalidDataException || ex is UnauthorizedAccessException)
            {
                return null;
            }
        }

        // ---------- Windows ----------

        [DllImport("shell32.dll")]
        private static extern int SHGetKnownFolderPath([MarshalAs(UnmanagedType.LPStruct)] Guid id, uint flags, IntPtr token, out IntPtr path);

        /// <summary>Der echte Download-Ordner, auch wenn er verschoben wurde.</summary>
        public static string Downloads()
        {
            IntPtr path;
            if (SHGetKnownFolderPath(new Guid("374DE290-123F-4565-9164-39C4925E467B"), 0, IntPtr.Zero, out path) == 0)
            {
                string found = Marshal.PtrToStringUni(path);
                Marshal.FreeCoTaskMem(path);
                return found;
            }
            return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads");
        }

        [DllImport("kernel32.dll", CharSet = CharSet.Unicode, SetLastError = true)]
        private static extern SafeFileHandle CreateFile(string name, uint access, uint share, IntPtr security, uint mode, uint flags, IntPtr template);

        /// <summary>
        /// Windows merkt sich bei jedem Download, von welcher Seite er kam. Nur Dateien von CurseForge werden ohne
        /// Nachfrage eingebaut.
        /// </summary>
        public static bool IsFrom(string file)
        {
            try
            {
                using (SafeFileHandle handle = CreateFile(file + ":Zone.Identifier", 0x80000000, 1, IntPtr.Zero, 3, 0, IntPtr.Zero))
                {
                    if (handle.IsInvalid)
                    {
                        return false;
                    }
                    using (var stream = new FileStream(handle, FileAccess.Read))
                    using (var reader = new StreamReader(stream, Encoding.UTF8))
                    {
                        foreach (string line in reader.ReadToEnd().Split('\r', '\n'))
                        {
                            Uri from;
                            if (line.StartsWith("HostUrl=", StringComparison.Ordinal)
                                && Uri.TryCreate(line.Substring(8), UriKind.Absolute, out from)
                                && from.Scheme == Uri.UriSchemeHttps && IsHost(from.Host))
                            {
                                return true;
                            }
                        }
                    }
                }
            }
            catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException || ex is ArgumentException)
            {
                // Dann wird eben nachgefragt.
            }
            return false;
        }

        private static bool IsHost(string host)
        {
            return new[] { "curseforge.com", "forgecdn.net" }.Any(h => host == h || host.EndsWith("." + h, StringComparison.Ordinal));
        }

        /// <summary>Nur für den Test beim Bauen: spielt Downloads durch.</summary>
        public static void Check(string temp, string gameDir)
        {
            string folder = Path.Combine(temp, "downloads");
            Directory.CreateDirectory(folder);
            string mod = Directory.GetFiles(Path.Combine(gameDir, "mods"), "sodium*.jar").First();
            string old = Path.Combine(folder, "alt.jar");
            File.Copy(mod, old);
            var watch = new CurseForge(folder);
            watch.Start();
            string file = Path.Combine(folder, "neu.jar");
            File.Copy(mod, file);
            Mark(file, "https://mediafilez.forgecdn.net/files/1/2/neu.jar");
            if (watch.Scan().Count != 0 || !watch.Scan().SequenceEqual(new[] { file }) || watch.Scan().Count != 0)
            {
                throw new InvalidOperationException("Downloads werden nicht richtig erkannt.");
            }
            if (KindOf(file) != ContentKind.Mod || !IsFrom(file) || IsFrom(old))
            {
                throw new InvalidOperationException("CurseForge-Dateien werden nicht erkannt.");
            }
            Mark(file, "https://forgecdn.net.example.org/neu.jar");
            if (IsFrom(file))
            {
                throw new InvalidOperationException("Eine fremde Seite gilt als CurseForge.");
            }
        }

        private static void Mark(string file, string url)
        {
            using (SafeFileHandle handle = CreateFile(file + ":Zone.Identifier", 0x40000000, 0, IntPtr.Zero, 2, 0, IntPtr.Zero))
            {
                if (handle.IsInvalid)
                {
                    throw new Win32Exception();
                }
                byte[] data = Encoding.UTF8.GetBytes("[ZoneTransfer]\r\nZoneId=3\r\nHostUrl=" + url + "\r\n");
                using (var stream = new FileStream(handle, FileAccess.Write))
                {
                    stream.Write(data, 0, data.Length);
                }
            }
        }
    }
}
