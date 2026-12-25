using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using Microsoft.Win32;

namespace NxLauncher
{
    /// <summary>
    /// Macht aus der heruntergeladenen Datei eine richtige App: fester Platz auf dem PC, Symbol auf dem Desktop
    /// und im Startmenü, und ein Eintrag bei den installierten Apps zum Entfernen. Braucht keine Admin-Rechte.
    /// </summary>
    internal static class SelfInstall
    {
        private const string Key = @"Software\Microsoft\Windows\CurrentVersion\Uninstall\NxLauncher";
        private const string LinkName = "Nx Client.lnk";
        /// <summary>Bei jedem neuen Symbol hochzählen. Windows merkt sich Bilder pro Dateiname und zeigt sonst das alte.</summary>
        private const string IconName = "nx-symbol-2.ico";

        private static string Folder
        {
            get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Programs", "Nx Client"); }
        }

        private static string Target
        {
            get { return Path.Combine(Folder, "Nx-Launcher.exe"); }
        }

        /// <summary>Gibt true zurück, wenn die installierte App gestartet wurde und diese Datei fertig ist.</summary>
        public static bool Run()
        {
            string self = Application.ExecutablePath;
            if (Updater.CurrentBuild <= 0 || string.Equals(self, Target, StringComparison.OrdinalIgnoreCase))
            {
                return false;
            }
            try
            {
                bool first = !File.Exists(Target);
                if (first || FileVersionInfo.GetVersionInfo(Target).FilePrivatePart < Updater.CurrentBuild)
                {
                    Directory.CreateDirectory(Folder);
                    File.WriteAllBytes(Target, File.ReadAllBytes(self));
                }
                if (first)
                {
                    string icon = WriteIcon();
                    Shortcut(DesktopLink, Target, icon);
                    Shortcut(MenuLink, Target, icon);
                    Register(icon);
                }
                Process.Start(Target);
                return true;
            }
            catch (Exception)
            {
                // Dann läuft der Launcher eben wie bisher direkt aus dieser Datei.
                return false;
            }
        }

        private static string DesktopLink
        {
            get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), LinkName); }
        }

        private static string MenuLink
        {
            get { return Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), LinkName); }
        }

        [DllImport("shell32.dll")]
        private static extern void SHChangeNotify(int change, int flags, IntPtr first, IntPtr second);

        private static string WriteIcon()
        {
            string file = Path.Combine(Folder, IconName);
            using (Stream source = typeof(SelfInstall).Assembly.GetManifestResourceStream("icon.ico"))
            using (FileStream target = File.Create(file))
            {
                source.CopyTo(target);
            }
            return file;
        }

        /// <summary>Tauscht nach einem Update das Symbol auf dem Desktop und im Startmenü aus.</summary>
        public static void RefreshIcon()
        {
            try
            {
                if (!string.Equals(Application.ExecutablePath, Target, StringComparison.OrdinalIgnoreCase)
                    || File.Exists(Path.Combine(Folder, IconName)))
                {
                    return;
                }
                string icon = WriteIcon();
                // Wer das Symbol gelöscht hat, bekommt es nicht wieder.
                foreach (string link in new[] { DesktopLink, MenuLink })
                {
                    if (File.Exists(link))
                    {
                        Shortcut(link, Target, icon);
                    }
                }
                Register(icon);
                foreach (string old in Directory.GetFiles(Folder, "nx-symbol-*.ico"))
                {
                    if (!string.Equals(old, icon, StringComparison.OrdinalIgnoreCase))
                    {
                        File.Delete(old);
                    }
                }
                // Sagt Windows, dass es die Symbole neu zeichnen soll.
                SHChangeNotify(0x08000000, 0, IntPtr.Zero, IntPtr.Zero);
            }
            catch (Exception)
            {
                // Nur Aussehen, darf nie den Start verhindern.
            }
        }

        public static void Shortcut(string file, string target, string icon)
        {
            Type type = Type.GetTypeFromProgID("WScript.Shell");
            object shell = Activator.CreateInstance(type);
            object link = type.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { file });
            Type linkType = link.GetType();
            linkType.InvokeMember("TargetPath", BindingFlags.SetProperty, null, link, new object[] { target });
            linkType.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, link, new object[] { Path.GetDirectoryName(target) });
            linkType.InvokeMember("IconLocation", BindingFlags.SetProperty, null, link, new object[] { icon + ",0" });
            linkType.InvokeMember("Save", BindingFlags.InvokeMethod, null, link, null);
        }

        private static void Register(string icon)
        {
            using (RegistryKey key = Registry.CurrentUser.CreateSubKey(Key))
            {
                key.SetValue("DisplayName", "Nx Client");
                key.SetValue("DisplayIcon", icon);
                key.SetValue("Publisher", "nxilas");
                key.SetValue("InstallLocation", Folder);
                key.SetValue("UninstallString", "\"" + Target + "\" --uninstall");
                key.SetValue("NoModify", 1);
                key.SetValue("NoRepair", 1);
            }
        }

        /// <summary>Entfernt die App. Welten, Mods und Einstellungen bleiben.</summary>
        public static void Uninstall()
        {
            if (MessageBox.Show(L.T("Nx Client entfernen? Deine Welten und Mods bleiben auf dem PC.", "Remove Nx Client? Your worlds and mods stay on the PC."),
                    "Nx Client", MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes)
            {
                return;
            }
            File.Delete(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), LinkName));
            File.Delete(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), LinkName));
            Registry.CurrentUser.DeleteSubKeyTree(Key, false);
            File.Delete(Path.Combine(Folder, IconName));
            if (string.Equals(Application.ExecutablePath, Target, StringComparison.OrdinalIgnoreCase))
            {
                // Ein laufendes Programm kann sich nicht selbst löschen, darum kurz danach.
                Process.Start(new ProcessStartInfo("cmd.exe", "/c ping -n 3 127.0.0.1 >nul & del \"" + Target + "\"")
                {
                    CreateNoWindow = true, UseShellExecute = false
                });
            }
        }
    }
}
