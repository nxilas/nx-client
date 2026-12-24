using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Text;
using System.Threading.Tasks;

namespace NxLauncher
{
    /// <summary>
    /// Direktstart über den Prism Launcher: Dort ist man einmal angemeldet,
    /// danach startet der Nx Launcher das Spiel ohne weiteren Klick.
    /// </summary>
    internal sealed class Prism
    {
        public const string DownloadPage = "https://prismlauncher.org/download/windows/";
        private const string InstanceId = "Nx-Client";

        private readonly string data;
        private readonly string instance;

        /// <param name="data">Datenordner von Prism (%appdata%\PrismLauncher)</param>
        public Prism(string data)
        {
            this.data = data;
            instance = Path.Combine(data, "instances", InstanceId);
        }

        /// <summary>Spielordner der Nx-Instanz.</summary>
        public string GameDir
        {
            get { return Path.Combine(instance, ".minecraft"); }
        }

        /// <summary>Prism legt diese Datei beim ersten Start an.</summary>
        public bool SetUp
        {
            get { return File.Exists(Path.Combine(data, "prismlauncher.cfg")); }
        }

        /// <summary>Pfad zur prismlauncher.exe oder null.</summary>
        public static string FindExe()
        {
            var folders = new[]
            {
                Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs"),
                Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles),
                Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86)
            };
            return folders.Select(f => Path.Combine(f, "PrismLauncher", "prismlauncher.exe")).FirstOrDefault(File.Exists);
        }

        /// <summary>Legt die Instanz an oder aktualisiert sie.</summary>
        public async Task Prepare(string minecraft, string oldGame, int memoryGb, Action<string> status)
        {
            string config = Path.Combine(instance, "instance.cfg");
            bool isNew = !File.Exists(config);
            if (isNew)
            {
                status(L.T("Nx Client wird für den Direktstart eingerichtet ...", "Setting up Nx Client for direct start ..."));
                Directory.CreateDirectory(GameDir);
                if (Directory.Exists(oldGame))
                {
                    // Welten und Einstellungen aus dem bisherigen Ordner mitnehmen.
                    await Task.Run(() => CopyFolder(oldGame, GameDir));
                }
                string loader = await Installer.FindLoader();
                File.WriteAllText(Path.Combine(instance, "mmc-pack.json"), Pack(loader), new UTF8Encoding(false));
                WriteIcon();
            }
            await new Installer(minecraft, GameDir).InstallGame(status);
            WriteConfig(config, memoryGb);
        }

        public void Launch(string exe, string server)
        {
            string arguments = "--launch " + InstanceId + (server == null ? "" : " --server \"" + server + "\"");
            Process.Start(new ProcessStartInfo(exe, arguments) { UseShellExecute = false });
        }

        private static string Pack(string loader)
        {
            return "{\n"
                + "  \"components\": [\n"
                + "    { \"important\": true, \"uid\": \"net.minecraft\", \"version\": \"" + Installer.Game + "\" },\n"
                + "    { \"dependencyOnly\": true, \"uid\": \"net.fabricmc.intermediary\", \"version\": \"" + Installer.Game + "\" },\n"
                + "    { \"uid\": \"net.fabricmc.fabric-loader\", \"version\": \"" + loader + "\" }\n"
                + "  ],\n"
                + "  \"formatVersion\": 1\n"
                + "}\n";
        }

        private void WriteIcon()
        {
            string icons = Path.Combine(data, "icons");
            Directory.CreateDirectory(icons);
            File.WriteAllBytes(Path.Combine(icons, "nxclient.png"), Installer.IconBytes());
        }

        private static void WriteConfig(string file, int memoryGb)
        {
            var values = new Dictionary<string, string>
            {
                ["OverrideMemory"] = "true",
                ["MinMemAlloc"] = "512",
                ["MaxMemAlloc"] = (memoryGb * 1024).ToString()
            };
            List<string> lines;
            if (File.Exists(file))
            {
                lines = File.ReadAllLines(file).ToList();
            }
            else
            {
                lines = new List<string>
                {
                    "[General]", "ConfigVersion=1.2", "InstanceType=OneSix", "iconKey=nxclient", "name=Nx Client"
                };
            }
            foreach (KeyValuePair<string, string> value in values)
            {
                int index = lines.FindIndex(l => l.StartsWith(value.Key + "=", StringComparison.Ordinal));
                string line = value.Key + "=" + value.Value;
                if (index >= 0)
                {
                    lines[index] = line;
                }
                else
                {
                    int general = lines.FindIndex(l => l.Trim() == "[General]");
                    lines.Insert(general + 1, line);
                }
            }
            File.WriteAllLines(file, lines, new UTF8Encoding(false));
        }

        private static void CopyFolder(string from, string to)
        {
            Directory.CreateDirectory(to);
            foreach (string file in Directory.GetFiles(from))
            {
                string name = Path.GetFileName(file);
                if (name != "launcher.json" && name != "nx-join.txt")
                {
                    File.Copy(file, Path.Combine(to, name), true);
                }
            }
            foreach (string folder in Directory.GetDirectories(from))
            {
                CopyFolder(folder, Path.Combine(to, Path.GetFileName(folder)));
            }
        }
    }
}
