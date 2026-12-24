using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace NxLauncher
{
    /// <summary>Richtet Fabric, die Mods und das Profil "Nx Client" ein.</summary>
    internal sealed class Installer
    {
        public const string Game = "1.21.11";
        private const string LoaderUrl = "https://meta.fabricmc.net/v2/versions/loader/" + Game;
        private const string JoinFile = "nx-join.txt";

        public static readonly HttpClient Http = CreateClient();
        private static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue };

        private readonly string minecraft;
        private readonly string game;

        /// <param name="minecraft">Ordner .minecraft</param>
        /// <param name="game">Eigener Spielordner des Nx Client</param>
        public Installer(string minecraft, string game)
        {
            this.minecraft = minecraft;
            this.game = game;
        }

        private static HttpClient CreateClient()
        {
            var client = new HttpClient { Timeout = TimeSpan.FromMinutes(3) };
            client.DefaultRequestHeaders.UserAgent.ParseAdd("nx-client-launcher/1.0");
            return client;
        }

        /// <param name="join">Serveradresse zum direkten Beitreten oder null</param>
        public async Task Run(int memoryGb, string join, Action<string> status)
        {
            var profileFiles = new[] { "launcher_profiles.json", "launcher_profiles_microsoft_store.json" }
                .Select(n => Path.Combine(minecraft, n)).Where(File.Exists).ToList();
            if (profileFiles.Count == 0)
            {
                throw new InvalidOperationException(
                    L.T("Der Minecraft Launcher wurde nicht gefunden. Installiere ihn, starte ihn einmal und versuche es dann erneut.", "The Minecraft Launcher was not found. Install it, start it once and try again."));
            }

            status(L.T("Fabric wird eingerichtet ...", "Setting up Fabric ..."));
            string versionId = await InstallFabric();
            await InstallGame(status);
            status(L.T("Profil wird erstellt ...", "Creating profile ..."));
            foreach (string file in profileFiles)
            {
                WriteProfile(file, memoryGb, versionId);
            }

            string joinPath = Path.Combine(game, JoinFile);
            if (join == null)
            {
                File.Delete(joinPath);
            }
            else
            {
                File.WriteAllText(joinPath, join, new UTF8Encoding(false));
            }
        }

        /// <summary>Lädt die Mods und übernimmt beim ersten Mal die Einstellungen.</summary>
        public async Task InstallGame(Action<string> status)
        {
            status(L.T("Mods werden geladen ...", "Downloading mods ..."));
            await InstallMods();
            status(L.T("Einstellungen werden übernommen ...", "Copying settings ..."));
            CopySettings();
        }

        /// <summary>Neueste stabile Version vom Fabric Loader.</summary>
        public static async Task<string> FindLoader()
        {
            var all = Json.Deserialize<List<Dictionary<string, object>>>(await Http.GetStringAsync(LoaderUrl));
            string loader = null;
            foreach (var entry in all)
            {
                var info = (Dictionary<string, object>)entry["loader"];
                if ((bool)info["stable"])
                {
                    loader = (string)info["version"];
                    break;
                }
            }
            if (loader == null)
            {
                throw new InvalidDataException(L.T("Kein Fabric Loader gefunden für Minecraft ", "No Fabric Loader found for Minecraft ") + Game);
            }
            return loader;
        }

        private async Task<string> InstallFabric()
        {
            string loader = await FindLoader();
            string id = "fabric-loader-" + loader + "-" + Game;
            string dir = Path.Combine(minecraft, "versions", id);
            string file = Path.Combine(dir, id + ".json");
            if (File.Exists(file))
            {
                return id;
            }
            string profile = await Http.GetStringAsync(LoaderUrl + "/" + loader + "/profile/json");
            if (!Json.Deserialize<Dictionary<string, object>>(profile).ContainsKey("mainClass"))
            {
                throw new InvalidDataException("Fabric hat eine unerwartete Antwort geschickt.");
            }
            Directory.CreateDirectory(dir);
            // Der Minecraft Launcher erwartet eine leere .jar neben der .json.
            File.WriteAllBytes(Path.Combine(dir, id + ".jar"), new byte[0]);
            File.WriteAllText(file, profile, new UTF8Encoding(false));
            return id;
        }

        private async Task InstallMods()
        {
            string mods = Path.Combine(game, "mods");
            Directory.CreateDirectory(mods);

            ModFile api = await FindMod("fabric-api");
            string apiPath = Path.Combine(mods, api.Name);
            if (!File.Exists(apiPath))
            {
                byte[] data = await Download(api);
                foreach (string old in Directory.GetFiles(mods, "fabric-api-*.jar"))
                {
                    File.Delete(old);
                }
                File.WriteAllBytes(apiPath, data);
            }

            using (Stream source = typeof(Installer).Assembly.GetManifestResourceStream("nx-client.jar"))
            using (FileStream target = File.Create(Path.Combine(mods, "nx-client.jar")))
            {
                await source.CopyToAsync(target);
            }
        }

        public sealed class ModFile
        {
            public string Name;
            public string Url;
            public string Sha512;
            /// <summary>Projekte, die diese Mod braucht.</summary>
            public List<string> Needs;
        }

        /// <summary>Sucht die neueste fertige Fabric-Version für dieses Minecraft.</summary>
        public static Task<ModFile> FindMod(string slug)
        {
            return FindFile(slug, true);
        }

        /// <summary>Wie FindMod, mit fabric = false auch für Ressourcenpakete und Shader.</summary>
        public static async Task<ModFile> FindFile(string slug, bool fabric)
        {
            string query = "https://api.modrinth.com/v2/project/" + slug + "/version?game_versions="
                + Uri.EscapeDataString("[\"" + Game + "\"]") + (fabric ? "&loaders=" + Uri.EscapeDataString("[\"fabric\"]") : "");
            var versions = Json.Deserialize<List<Dictionary<string, object>>>(await Http.GetStringAsync(query));
            var version = versions.FirstOrDefault(v => (string)v["version_type"] == "release") ?? versions.FirstOrDefault();
            if (version == null)
            {
                throw new InvalidDataException(slug + L.T(" gibt es nicht für Minecraft ", " is not available for Minecraft ") + Game);
            }
            var files = ((IEnumerable)version["files"]).Cast<Dictionary<string, object>>().ToList();
            var file = files.FirstOrDefault(f => (bool)f["primary"]) ?? files[0];
            var needs = new List<string>();
            foreach (Dictionary<string, object> dependency in (IEnumerable)version["dependencies"])
            {
                var project = dependency["project_id"] as string;
                if (project != null && (string)dependency["dependency_type"] == "required")
                {
                    needs.Add(project);
                }
            }
            return new ModFile
            {
                Needs = needs,
                Name = Path.GetFileName((string)file["filename"]),
                Url = (string)file["url"],
                Sha512 = (string)((Dictionary<string, object>)file["hashes"])["sha512"]
            };
        }

        public static async Task<byte[]> Download(ModFile file)
        {
            byte[] data = await Http.GetByteArrayAsync(file.Url);
            using (SHA512 sha = SHA512.Create())
            {
                string actual = string.Concat(sha.ComputeHash(data).Select(b => b.ToString("x2")));
                if (!string.Equals(actual, file.Sha512, StringComparison.OrdinalIgnoreCase))
                {
                    throw new InvalidDataException(file.Name + L.T(": Der Download ist beschädigt. Versuche es noch einmal.", ": The download is damaged. Try again."));
                }
            }
            return data;
        }

        /// <summary>Kopiert beim ersten Mal Steuerung, Grafik und Serverliste.</summary>
        private void CopySettings()
        {
            Directory.CreateDirectory(game);
            foreach (string name in new[] { "options.txt", "servers.dat" })
            {
                string from = Path.Combine(minecraft, name);
                string to = Path.Combine(game, name);
                if (File.Exists(from) && !File.Exists(to))
                {
                    File.Copy(from, to);
                }
            }
        }

        private void WriteProfile(string file, int memoryGb, string versionId)
        {
            var root = Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(file));
            if (root == null)
            {
                throw new InvalidDataException(L.T("Die Profile des Minecraft Launchers sind nicht lesbar.", "The Minecraft Launcher profiles cannot be read."));
            }
            if (!(root.TryGetValue("profiles", out object value) && value is Dictionary<string, object> profiles))
            {
                profiles = new Dictionary<string, object>();
                root["profiles"] = profiles;
            }
            string now = DateTime.UtcNow.ToString("yyyy-MM-dd'T'HH:mm:ss.fff'Z'");
            profiles["nx-client"] = new Dictionary<string, object>
            {
                ["created"] = now,
                ["gameDir"] = game,
                ["icon"] = "data:image/png;base64," + Convert.ToBase64String(IconBytes()),
                ["javaArgs"] = "-Xmx" + memoryGb + "G",
                ["lastUsed"] = now,
                ["lastVersionId"] = versionId,
                ["name"] = "Nx Client",
                ["type"] = "custom"
            };
            File.Copy(file, file + ".nx-backup", true);
            File.WriteAllText(file, Json.Serialize(root), new UTF8Encoding(false));
        }

        public static byte[] IconBytes()
        {
            using (Stream source = typeof(Installer).Assembly.GetManifestResourceStream("icon.png"))
            using (var memory = new MemoryStream())
            {
                source.CopyTo(memory);
                return memory.ToArray();
            }
        }
    }
}
