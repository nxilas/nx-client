using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;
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
                    Shortcut(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory), LinkName), Target);
                    Shortcut(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs), LinkName), Target);
                    Register();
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

        public static void Shortcut(string file, string target)
        {
            Type type = Type.GetTypeFromProgID("WScript.Shell");
            object shell = Activator.CreateInstance(type);
            object link = type.InvokeMember("CreateShortcut", BindingFlags.InvokeMethod, null, shell, new object[] { file });
            Type linkType = link.GetType();
            linkType.InvokeMember("TargetPath", BindingFlags.SetProperty, null, link, new object[] { target });
            linkType.InvokeMember("WorkingDirectory", BindingFlags.SetProperty, null, link, new object[] { Path.GetDirectoryName(target) });
            linkType.InvokeMember("IconLocation", BindingFlags.SetProperty, null, link, new object[] { target + ",0" });
            linkType.InvokeMember("Save", BindingFlags.InvokeMethod, null, link, null);
        }

        private static void Register()
        {
            using (RegistryKey key = Registry.CurrentUser.CreateSubKey(Key))
            {
                key.SetValue("DisplayName", "Nx Client");
                key.SetValue("DisplayIcon", Target);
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
