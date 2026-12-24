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
        private const string Game = "1.21.11";
        private const string Loader = "0.18.1";
        private const string FabricApi = "0.139.5+1.21.11";
        private const string VersionId = "fabric-loader-" + Loader + "-" + Game;

        private static readonly HttpClient Http = CreateClient();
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

        public async Task Run(int memoryGb, Action<string> status)
        {
            var profileFiles = new[] { "launcher_profiles.json", "launcher_profiles_microsoft_store.json" }
                .Select(n => Path.Combine(minecraft, n)).Where(File.Exists).ToList();
            if (profileFiles.Count == 0)
            {
                throw new InvalidOperationException(
                    "Der Minecraft Launcher wurde nicht gefunden. Installiere ihn, starte ihn einmal und versuche es dann erneut.");
            }

            status("Fabric wird eingerichtet ...");
            await InstallFabric();
            status("Mods werden geladen ...");
            await InstallMods();
            status("Einstellungen werden übernommen ...");
            CopySettings();
            status("Profil wird erstellt ...");
            foreach (string file in profileFiles)
            {
                WriteProfile(file, memoryGb);
            }
        }

        private async Task InstallFabric()
        {
            string dir = Path.Combine(minecraft, "versions", VersionId);
            string file = Path.Combine(dir, VersionId + ".json");
            if (File.Exists(file))
            {
                return;
            }
            string profile = await Http.GetStringAsync(
                "https://meta.fabricmc.net/v2/versions/loader/" + Game + "/" + Loader + "/profile/json");
            var parsed = Json.Deserialize<Dictionary<string, object>>(profile);
            if (!parsed.ContainsKey("mainClass"))
            {
                throw new InvalidDataException("Fabric hat eine unerwartete Antwort geschickt.");
            }
            Directory.CreateDirectory(dir);
            // Der Minecraft Launcher erwartet eine leere .jar neben der .json.
            File.WriteAllBytes(Path.Combine(dir, VersionId + ".jar"), new byte[0]);
            File.WriteAllText(file, profile, new UTF8Encoding(false));
        }

        private async Task InstallMods()
        {
            string mods = Path.Combine(game, "mods");
            Directory.CreateDirectory(mods);

            string apiFile = Path.Combine(mods, "fabric-api-" + FabricApi + ".jar");
            if (!File.Exists(apiFile))
            {
                byte[] data = await DownloadFabricApi();
                foreach (string old in Directory.GetFiles(mods, "fabric-api-*.jar"))
                {
                    File.Delete(old);
                }
                File.WriteAllBytes(apiFile, data);
            }

            using (Stream source = typeof(Installer).Assembly.GetManifestResourceStream("nx-client.jar"))
            using (FileStream target = File.Create(Path.Combine(mods, "nx-client.jar")))
            {
                await source.CopyToAsync(target);
            }
        }

        private static async Task<byte[]> DownloadFabricApi()
        {
            string query = "https://api.modrinth.com/v2/project/fabric-api/version?game_versions="
                + Uri.EscapeDataString("[\"" + Game + "\"]") + "&loaders=" + Uri.EscapeDataString("[\"fabric\"]");
            var versions = Json.Deserialize<List<Dictionary<string, object>>>(await Http.GetStringAsync(query));
            var version = versions.FirstOrDefault(v => (string)v["version_number"] == FabricApi);
            if (version == null)
            {
                throw new InvalidDataException("Fabric API " + FabricApi + " wurde nicht gefunden.");
            }
            var files = ((IEnumerable)version["files"]).Cast<Dictionary<string, object>>().ToList();
            var file = files.FirstOrDefault(f => (bool)f["primary"]) ?? files[0];
            string expected = (string)((Dictionary<string, object>)file["hashes"])["sha512"];
            byte[] data = await Http.GetByteArrayAsync((string)file["url"]);
            using (SHA512 sha = SHA512.Create())
            {
                string actual = string.Concat(sha.ComputeHash(data).Select(b => b.ToString("x2")));
                if (!string.Equals(actual, expected, StringComparison.OrdinalIgnoreCase))
                {
                    throw new InvalidDataException("Der Download von Fabric API ist beschädigt. Versuche es noch einmal.");
                }
            }
            return data;
        }

        /// <summary>Kopiert beim ersten Mal Steuerung, Grafik und Serverliste.</summary>
        private void CopySettings()
        {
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

        private void WriteProfile(string file, int memoryGb)
        {
            var root = Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(file));
            if (root == null)
            {
                throw new InvalidDataException("Die Profile des Minecraft Launchers sind nicht lesbar.");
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
                ["icon"] = "data:image/png;base64," + Icon(),
                ["javaArgs"] = "-Xmx" + memoryGb + "G",
                ["lastUsed"] = now,
                ["lastVersionId"] = VersionId,
                ["name"] = "Nx Client",
                ["type"] = "custom"
            };
            File.Copy(file, file + ".nx-backup", true);
            File.WriteAllText(file, Json.Serialize(root), new UTF8Encoding(false));
        }

        private static string Icon()
        {
            using (Stream source = typeof(Installer).Assembly.GetManifestResourceStream("icon.png"))
            using (var memory = new MemoryStream())
            {
                source.CopyTo(memory);
                return Convert.ToBase64String(memory.ToArray());
            }
        }
    }
}
