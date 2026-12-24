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
                    // Prüft auch, ob sich das Fenster mit allen Seiten aufbauen lässt.
                    using (var form = new MainForm(true))
                    {
                        form.BuildCheck();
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
            Application.Run(new MainForm(false));
            return 0;
        }
    }
}
