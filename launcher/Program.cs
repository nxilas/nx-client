using System;
using System.IO;
using System.Net;
using System.Windows.Forms;

namespace NxLauncher
{
    internal static class Program
    {
        [STAThread]
        private static int Main(string[] args)
        {
            ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
            // Selbsttest für GitHub Actions: installiert in einen Testordner, ohne Fenster.
            if (args.Length == 2 && args[0] == "--test")
            {
                try
                {
                    new Installer(Path.Combine(args[1], "minecraft"), Path.Combine(args[1], "nx"))
                        .Run(4, null, s => { }).GetAwaiter().GetResult();
                    new Prism(Path.Combine(args[1], "prism"))
                        .Prepare(Path.Combine(args[1], "minecraft"), Path.Combine(args[1], "nx"), 4, s => { })
                        .GetAwaiter().GetResult();
                    var manager = new ModManager(new Prism(Path.Combine(args[1], "prism")).GameDir);
                    if (ModManager.Search(ContentKind.Mod, "sodium", "relevance", 0).GetAwaiter().GetResult().Hits.Count == 0)
                    {
                        throw new InvalidOperationException("Die Mod-Suche findet nichts.");
                    }
                    manager.Install("sodium").GetAwaiter().GetResult();
                    ModInfo sodium = manager.List().Find(m => m.Id == "sodium");
                    if (sodium == null)
                    {
                        throw new InvalidOperationException("Die Test-Mod wurde nicht installiert.");
                    }
                    manager.SetEnabled(sodium, false);
                    manager.SetEnabled(sodium, true);
                    // Ressourcenpakete und Shader: Suche, zweite Seite und eine Installation.
                    foreach (ContentKind kind in new[] { ContentKind.Pack, ContentKind.Shader })
                    {
                        if (ModManager.Search(kind, "", "downloads", 0).GetAwaiter().GetResult().Hits.Count == 0)
                        {
                            throw new InvalidOperationException("Die Suche findet nichts: " + kind);
                        }
                    }
                    if (ModManager.Search(ContentKind.Mod, "", "downloads", 5).GetAwaiter().GetResult().Hits.Count == 0)
                    {
                        throw new InvalidOperationException("Das Blättern in der Suche geht nicht.");
                    }
                    var packs = new ModManager(new Prism(Path.Combine(args[1], "prism")).GameDir, ContentKind.Pack);
                    packs.Install(ModManager.Search(ContentKind.Pack, "", "downloads", 0).GetAwaiter().GetResult().Hits[0].ProjectId)
                        .GetAwaiter().GetResult();
                    if (packs.List().Count != 1)
                    {
                        throw new InvalidOperationException("Das Test-Ressourcenpaket wurde nicht installiert.");
                    }
                    CurseForge.Check(args[1], new Prism(Path.Combine(args[1], "prism")).GameDir);
                    // Eigenes Cape und Skin-Prüfung mit einem eingebauten Bild ausprobieren.
                    byte[] skin = Images.BuiltIn("skins")[0].Data;
                    Images.CheckSkin(skin);
                    Images.CapePreview(Images.MakeCape(skin)).Dispose();
                    // Prüft auch, ob sich das Fenster mit allen Seiten aufbauen lässt.
                    using (var form = new MainForm(true))
                    {
                        form.BuildCheck();
                    }
                    string link = Path.Combine(args[1], "test.lnk");
                    SelfInstall.Shortcut(link, Application.ExecutablePath, Application.ExecutablePath);
                    if (!File.Exists(link))
                    {
                        throw new InvalidOperationException("Das Desktop-Symbol geht nicht.");
                    }
                    return 0;
                }
                catch (Exception e)
                {
                    File.WriteAllText(Path.Combine(args[1], "fehler.txt"), e.ToString());
                    return 1;
                }
            }
            Application.EnableVisualStyles();
            Application.SetCompatibleTextRenderingDefault(false);
            if (args.Length == 2 && args[0] == "--shot")
            {
                using (var form = new MainForm(true))
                {
                    form.Shot(args[1]);
                }
                return 0;
            }
            if (args.Length == 1 && args[0] == "--uninstall")
            {
                SelfInstall.Uninstall();
                return 0;
            }
            if (SelfInstall.Run())
            {
                return 0;
            }
            SelfInstall.RefreshIcon();
            Application.Run(new MainForm(false));
            return 0;
        }
    }
}
