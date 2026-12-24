using System;
using System.Collections;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Security.Cryptography;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using System.Windows.Forms;

namespace NxLauncher
{
    /// <summary>Holt neue Versionen von den GitHub-Releases des eigenen Projekts.</summary>
    internal static class Updater
    {
        private const string Latest = "https://api.github.com/repos/nxilas/nx-client/releases/latest";
        private const string FileName = "Nx-Launcher.exe";

        public sealed class Update
        {
            public int Build;
            public string Url;
            public string Sha256;
        }

        /// <summary>Nummer dieser Version. 0 heißt: ohne Nummer gebaut.</summary>
        public static int CurrentBuild
        {
            get { return typeof(Updater).Assembly.GetName().Version.Revision; }
        }

        /// <summary>Räumt die alte Datei vom letzten Update weg.</summary>
        public static void CleanUp()
        {
            try
            {
                File.Delete(Application.ExecutablePath + ".old");
            }
            catch (Exception)
            {
                // Wird beim nächsten Start noch einmal versucht.
            }
        }

        /// <summary>Gibt null zurück, wenn es nichts Neues gibt.</summary>
        public static async Task<Update> Find()
        {
            if (CurrentBuild <= 0)
            {
                return null;
            }
            var root = new JavaScriptSerializer { MaxJsonLength = int.MaxValue }
                .Deserialize<Dictionary<string, object>>(await Installer.Http.GetStringAsync(Latest));
            int build;
            string tag = (string)root["tag_name"];
            if (!tag.StartsWith("build-", StringComparison.Ordinal) || !int.TryParse(tag.Substring(6), out build) || build <= CurrentBuild)
            {
                return null;
            }
            foreach (Dictionary<string, object> asset in (IEnumerable)root["assets"])
            {
                object digest;
                asset.TryGetValue("digest", out digest);
                string hash = digest as string;
                if ((string)asset["name"] == FileName && hash != null && hash.StartsWith("sha256:", StringComparison.Ordinal))
                {
                    return new Update { Build = build, Url = (string)asset["browser_download_url"], Sha256 = hash.Substring(7) };
                }
            }
            return null;
        }

        /// <summary>Tauscht das Programm aus und startet es neu.</summary>
        public static async Task Install(Update update)
        {
            byte[] data = await Installer.Http.GetByteArrayAsync(update.Url);
            using (SHA256 sha = SHA256.Create())
            {
                string actual = string.Concat(sha.ComputeHash(data).Select(b => b.ToString("x2")));
                if (!string.Equals(actual, update.Sha256, StringComparison.OrdinalIgnoreCase))
                {
                    throw new InvalidDataException(L.T("Das Update ist beschädigt. Versuche es später noch einmal.",
                        "The update is damaged. Try again later."));
                }
            }
            string exe = Application.ExecutablePath;
            File.WriteAllBytes(exe + ".new", data);
            // Ein laufendes Programm darf man umbenennen, aber nicht überschreiben.
            File.Delete(exe + ".old");
            File.Move(exe, exe + ".old");
            try
            {
                File.Move(exe + ".new", exe);
            }
            catch (Exception)
            {
                File.Move(exe + ".old", exe);
                throw;
            }
            Process.Start(exe);
            Application.Exit();
        }
    }
}
