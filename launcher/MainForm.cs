using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace NxLauncher
{
    internal sealed class MainForm : Form
    {
        private const int SideWidth = 130;
        private const int PageWidth = 830;
        private const int PageHeight = 500;
        private const int MaxServers = 6;

        private static readonly string[][] Extras =
        {
            new[] { "sodium", "Sodium", "Deutlich mehr FPS" },
            new[] { "lithium", "Lithium", "Das Spiel rechnet schneller" },
            new[] { "ferrite-core", "FerriteCore", "Braucht weniger Arbeitsspeicher" }
        };

        private readonly string minecraft;
        private readonly string game;
        private readonly string settingsFile;
        private readonly Settings settings;
        private readonly Prism prism;
        private readonly bool testMode;

        private readonly Label status;
        private readonly Panel serverList;
        private readonly TextBox serverInput;
        private readonly Button play;
        private readonly Button direct;
        private readonly Label mode;
        private readonly List<Panel> pages = new List<Panel>();
        private readonly List<Button> tabs = new List<Button>();
        private bool busy;

        public MainForm(bool testMode)
        {
            this.testMode = testMode;
            string appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
            minecraft = Path.Combine(appData, ".minecraft");
            game = Path.Combine(appData, ".nxclient");
            settingsFile = Path.Combine(game, "launcher.json");
            settings = Settings.Load(settingsFile);
            prism = new Prism(Path.Combine(appData, "PrismLauncher"));

            Text = "Nx Launcher";
            AutoScaleMode = AutoScaleMode.None;
            ClientSize = new Size(SideWidth + PageWidth, PageHeight + 44);
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = Theme.Back;
            ForeColor = Theme.Light;
            Font = new Font("Segoe UI", 10F);
            Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);

            var side = new Panel { BackColor = Theme.Side, Bounds = new Rectangle(0, 0, SideWidth, ClientSize.Height) };
            Label logo = Theme.Text("NX", Theme.Accent, 30F, true, 0, 14, SideWidth, 60);
            logo.TextAlign = ContentAlignment.MiddleCenter;
            side.Controls.Add(logo);
            Controls.Add(side);

            status = Theme.Text("Bereit", Theme.Muted, 9.5F, false, SideWidth + 20, PageHeight + 2, PageWidth - 40, 40);
            status.TextAlign = ContentAlignment.MiddleLeft;
            Controls.Add(status);

            // Seite 1: Spielen
            Panel home = AddPage(side, "Spielen", new HeroPanel());
            var title = new FlowLayoutPanel
            {
                AutoSize = true, WrapContents = false, Location = new Point(28, 36), BackColor = Color.Transparent
            };
            title.Controls.Add(TitleLabel("NX", Theme.Accent));
            title.Controls.Add(TitleLabel("CLIENT", Theme.Light));
            home.Controls.Add(title);
            home.Controls.Add(Theme.Text("Minecraft Java 1.21.11", Theme.Muted, 11F, false, 36, 118, 300, 26));
            play = Theme.Button("SPIELEN", Theme.Accent, 36, 290, 400, 74);
            play.Font = new Font("Segoe UI", 20F, FontStyle.Bold);
            play.Click += async (s, e) => await Start(null);
            home.Controls.Add(play);
            mode = Theme.Text("", Theme.Muted, 10F, false, 36, 256, 420, 26);
            home.Controls.Add(mode);
            direct = Theme.Button("Direktstart einrichten", Theme.DarkAccent, 36, 376, 400, 40);
            direct.Click += (s, e) => SetUpDirect();
            home.Controls.Add(direct);
            Activated += (s, e) => ShowMode();

            var card = new Panel { BackColor = Theme.Card, Bounds = new Rectangle(480, 24, 330, 452) };
            card.Controls.Add(Theme.Text("SCHNELL BEITRETEN", Theme.Light, 11F, true, 14, 12, 220, 26));
            Button refresh = Theme.Button("Neu laden", Theme.Row, 232, 10, 86, 28);
            refresh.Font = new Font("Segoe UI", 8.5F);
            refresh.Click += (s, e) => ShowServers();
            card.Controls.Add(refresh);
            serverList = new Panel { BackColor = Theme.Card, Bounds = new Rectangle(12, 48, 306, 352) };
            card.Controls.Add(serverList);
            serverInput = new TextBox
            {
                BackColor = Theme.Row, ForeColor = Theme.Light, BorderStyle = BorderStyle.FixedSingle,
                Bounds = new Rectangle(12, 410, 196, 28), Font = new Font("Segoe UI", 11F), MaxLength = 100
            };
            serverInput.KeyDown += (s, e) =>
            {
                if (e.KeyCode == Keys.Enter)
                {
                    e.SuppressKeyPress = true;
                    AddServer();
                }
            };
            card.Controls.Add(serverInput);
            Button add = Theme.Button("Hinzufügen", Theme.DarkAccent, 216, 409, 102, 30);
            add.Click += (s, e) => AddServer();
            card.Controls.Add(add);
            home.Controls.Add(card);

            // Seite 2: Mods
            Panel mods = AddPage(side, "Mods", new Panel { BackColor = Theme.Back });
            mods.Controls.Add(Theme.Text("Mods", Theme.Light, 22F, true, 28, 20, 300, 48));
            mods.Controls.Add(Theme.Text("Zusätzliche Mods für mehr Leistung. Minecraft muss dafür geschlossen sein.",
                Theme.Muted, 10F, false, 30, 70, 700, 26));
            for (int i = 0; i < Extras.Length; i++)
            {
                mods.Controls.Add(ExtraRow(Extras[i], 30, 112 + i * 72));
            }
            Button modFolder = Theme.Button("Mods-Ordner öffnen", Theme.Row, 30, 344, 200, 40);
            modFolder.Click += (s, e) => OpenFolder(Path.Combine(GameDir, "mods"));
            mods.Controls.Add(modFolder);

            // Seite 3: Einstellungen
            Panel options = AddPage(side, "Einstellungen", new Panel { BackColor = Theme.Back });
            options.Controls.Add(Theme.Text("Einstellungen", Theme.Light, 22F, true, 28, 20, 400, 48));
            options.Controls.Add(Theme.Text("Arbeitsspeicher für Minecraft", Theme.Light, 11F, false, 30, 92, 260, 28));
            var memory = new ComboBox
            {
                DropDownStyle = ComboBoxStyle.DropDownList, FlatStyle = FlatStyle.Flat,
                BackColor = Theme.Row, ForeColor = Theme.Light, Bounds = new Rectangle(300, 90, 100, 28)
            };
            memory.Items.AddRange(new object[] { "2 GB", "4 GB", "6 GB", "8 GB" });
            memory.SelectedIndex = Math.Max(0, Math.Min(3, settings.MemoryGb / 2 - 1));
            memory.SelectedIndexChanged += (s, e) =>
            {
                settings.MemoryGb = (memory.SelectedIndex + 1) * 2;
                SaveSettings();
            };
            options.Controls.Add(memory);
            options.Controls.Add(Theme.Text("4 GB reichen fast immer. Nimm höchstens die Hälfte von deinem PC.",
                Theme.Muted, 9.5F, false, 30, 124, 700, 26));
            Button folder = Theme.Button("Spielordner öffnen", Theme.Row, 30, 170, 200, 40);
            folder.Click += (s, e) => OpenFolder(GameDir);
            options.Controls.Add(folder);

            ShowMode();
            ShowPage(0);
            if (!testMode)
            {
                Shown += (s, e) => ShowServers();
            }
        }

        /// <summary>Direktstart geht, wenn Prism installiert und einmal geöffnet wurde.</summary>
        private bool DirectReady
        {
            get { return Prism.FindExe() != null && prism.SetUp; }
        }

        private string GameDir
        {
            get { return DirectReady && Directory.Exists(prism.GameDir) ? prism.GameDir : game; }
        }

        private Installer CurrentInstaller()
        {
            return new Installer(minecraft, GameDir);
        }

        private void ShowMode()
        {
            bool ready = DirectReady;
            mode.Text = ready ? "Direktstart ist an: Ein Klick und das Spiel startet." : "Startet über den Minecraft Launcher.";
            direct.Visible = !ready;
        }

        private void SetUpDirect()
        {
            string exe = Prism.FindExe();
            if (exe == null)
            {
                Process.Start(Prism.DownloadPage);
                status.Text = "Schritt 1: Lade im Browser den Prism Launcher herunter und installiere ihn. Klicke danach noch einmal auf \"Direktstart einrichten\".";
            }
            else
            {
                Process.Start(exe);
                status.Text = "Schritt 2: Melde dich in Prism mit deinem Microsoft-Konto an und schließe Prism. Danach startet SPIELEN sofort das Spiel.";
            }
        }

        /// <summary>Nur für den Test beim Bauen: baut alle Seiten einmal auf.</summary>
        public void BuildCheck()
        {
            CreateControl();
            ShowServers();
            for (int i = 0; i < pages.Count; i++)
            {
                ShowPage(i);
                using (var image = new Bitmap(PageWidth, PageHeight))
                {
                    pages[i].DrawToBitmap(image, new Rectangle(0, 0, PageWidth, PageHeight));
                }
            }
        }

        private static Label TitleLabel(string text, Color color)
        {
            return new Label
            {
                Text = text, ForeColor = color, Font = new Font("Segoe UI", 42F, FontStyle.Bold),
                AutoSize = true, Margin = Padding.Empty, BackColor = Color.Transparent
            };
        }

        private Panel AddPage(Panel side, string name, Panel page)
        {
            int index = pages.Count;
            page.Bounds = new Rectangle(SideWidth, 0, PageWidth, PageHeight);
            page.Visible = false;
            pages.Add(page);
            Controls.Add(page);

            Button tab = Theme.Button(name, Theme.Side, 0, 100 + index * 54, SideWidth, 48);
            tab.Click += (s, e) => ShowPage(index);
            tabs.Add(tab);
            side.Controls.Add(tab);
            return page;
        }

        private void ShowPage(int index)
        {
            for (int i = 0; i < pages.Count; i++)
            {
                pages[i].Visible = i == index;
                tabs[i].BackColor = i == index ? Theme.DarkAccent : Theme.Side;
            }
        }

        // ---------- Server ----------

        private void ShowServers()
        {
            foreach (Control old in serverList.Controls.Cast<Control>().ToList())
            {
                serverList.Controls.Remove(old);
                old.Dispose();
            }
            int y = 0;
            foreach (string address in settings.Servers.Take(MaxServers).ToList())
            {
                serverList.Controls.Add(ServerRow(address, y));
                y += 58;
            }
            if (y == 0)
            {
                serverList.Controls.Add(Theme.Text("Noch kein Server. Gib unten eine Adresse ein.",
                    Theme.Muted, 10F, false, 4, 8, 290, 44));
            }
        }

        private Panel ServerRow(string address, int y)
        {
            var row = new Panel { BackColor = Theme.Row, Bounds = new Rectangle(0, y, 306, 52) };
            Label name = Theme.Text(address, Theme.Light, 10.5F, true, 10, 6, 176, 22);
            name.AutoEllipsis = true;
            row.Controls.Add(name);
            Label info = Theme.Text("Wird geprüft ...", Theme.Muted, 9F, false, 10, 28, 176, 20);
            row.Controls.Add(info);

            Button join = Theme.Button("Beitreten", Theme.Accent, 190, 11, 80, 30);
            join.Font = new Font("Segoe UI", 9F, FontStyle.Bold);
            join.Click += async (s, e) => await Start(address);
            row.Controls.Add(join);

            Button remove = Theme.Button("x", Theme.Row, 274, 11, 28, 30);
            remove.ForeColor = Theme.Muted;
            remove.Click += (s, e) =>
            {
                settings.Servers.Remove(address);
                SaveSettings();
                BeginInvoke(new Action(ShowServers));
            };
            row.Controls.Add(remove);

            if (!testMode)
            {
                LoadStatus(address, info);
            }
            return row;
        }

        private static async void LoadStatus(string address, Label info)
        {
            ServerStatus result = await ServerPing.Query(address);
            if (info.IsDisposed)
            {
                return;
            }
            if (result == null)
            {
                info.Text = "Offline";
                info.ForeColor = Theme.Muted;
                return;
            }
            info.Text = result.Online + " / " + result.Max + "   " + result.Ping + " ms";
            info.ForeColor = result.Ping < 80 ? Theme.Good : result.Ping < 180 ? Theme.Middle : Theme.Bad;
        }

        private void AddServer()
        {
            string address = serverInput.Text.Trim().ToLowerInvariant();
            if (!Regex.IsMatch(address, @"^[a-z0-9]([a-z0-9.\-]*[a-z0-9])?(:[0-9]{1,5})?$"))
            {
                status.Text = "Das ist keine gültige Serveradresse. Beispiel: hugosmp.net";
                return;
            }
            if (settings.Servers.Contains(address))
            {
                status.Text = address + " ist schon in der Liste.";
                return;
            }
            if (settings.Servers.Count >= MaxServers)
            {
                status.Text = "Es passen höchstens " + MaxServers + " Server in die Liste. Entferne zuerst einen mit x.";
                return;
            }
            settings.Servers.Add(address);
            SaveSettings();
            serverInput.Text = "";
            status.Text = address + " wurde hinzugefügt.";
            ShowServers();
        }

        // ---------- Mods ----------

        private Panel ExtraRow(string[] extra, int x, int y)
        {
            string slug = extra[0];
            var row = new Panel { BackColor = Theme.Card, Bounds = new Rectangle(x, y, 560, 62) };
            row.Controls.Add(Theme.Text(extra[1], Theme.Light, 12F, true, 16, 8, 360, 26));
            row.Controls.Add(Theme.Text(extra[2], Theme.Muted, 9.5F, false, 16, 34, 360, 22));
            Button toggle = Theme.Button("", Theme.Accent, 420, 14, 124, 34);
            Action refresh = () =>
            {
                bool on = CurrentInstaller().HasExtra(slug);
                toggle.Text = on ? "Entfernen" : "Installieren";
                toggle.BackColor = on ? Theme.Row : Theme.Accent;
            };
            refresh();
            toggle.Click += async (s, e) =>
            {
                toggle.Enabled = false;
                Installer installer = CurrentInstaller();
                bool install = !installer.HasExtra(slug);
                status.Text = extra[1] + (install ? " wird installiert ..." : " wird entfernt ...");
                try
                {
                    await installer.SetExtra(slug, install);
                    status.Text = extra[1] + (install ? " ist installiert." : " wurde entfernt.");
                }
                catch (IOException)
                {
                    status.Text = "Die Datei ist gesperrt. Schließe Minecraft und versuche es noch einmal.";
                }
                catch (Exception ex)
                {
                    status.Text = "Fehler: " + ex.Message;
                }
                refresh();
                toggle.Enabled = true;
            };
            row.Controls.Add(toggle);
            return row;
        }

        // ---------- Starten ----------

        private async Task Start(string server)
        {
            if (busy)
            {
                return;
            }
            busy = true;
            play.Enabled = false;
            try
            {
                string exe = Prism.FindExe();
                if (exe != null && prism.SetUp)
                {
                    await prism.Prepare(minecraft, game, settings.MemoryGb, s => status.Text = s);
                    prism.Launch(exe, server);
                    status.Text = server == null ? "Minecraft startet ..." : "Minecraft startet und geht auf " + server + " ...";
                    return;
                }
                if (!await CloseMinecraftLauncher())
                {
                    return;
                }
                await new Installer(minecraft, game).Run(settings.MemoryGb, server, s => status.Text = s);
                StartMinecraftLauncher();
                status.Text = "Fertig! Klicke im Minecraft Launcher bei \"Minecraft: Java Edition\" mit \"Nx Client\" auf den grünen Knopf."
                    + (server == null ? "" : " Danach kommst du direkt auf " + server + ".");
            }
            catch (IOException ex)
            {
                status.Text = "Eine Datei ist gesperrt. Schließe Minecraft und versuche es noch einmal. (" + ex.Message + ")";
            }
            catch (Exception ex)
            {
                status.Text = "Fehler: " + ex.Message;
            }
            finally
            {
                busy = false;
                play.Enabled = true;
            }
        }

        private static List<Process> LauncherProcesses()
        {
            return Process.GetProcessesByName("MinecraftLauncher").Concat(Process.GetProcessesByName("Minecraft")).ToList();
        }

        /// <summary>Ein offener Minecraft Launcher würde das neue Profil wieder überschreiben.</summary>
        private async Task<bool> CloseMinecraftLauncher()
        {
            if (LauncherProcesses().Count == 0)
            {
                return true;
            }
            DialogResult answer = MessageBox.Show(this,
                "Der Minecraft Launcher ist noch offen. Soll ich ihn schließen?",
                "Nx Launcher", MessageBoxButtons.YesNo, MessageBoxIcon.Question);
            if (answer != DialogResult.Yes)
            {
                status.Text = "Schließe zuerst den Minecraft Launcher.";
                return false;
            }
            foreach (Process process in LauncherProcesses())
            {
                try
                {
                    process.CloseMainWindow();
                }
                catch (InvalidOperationException)
                {
                    // Ist schon beendet.
                }
            }
            for (int i = 0; i < 20 && LauncherProcesses().Count > 0; i++)
            {
                await Task.Delay(250);
            }
            if (LauncherProcesses().Count > 0)
            {
                status.Text = "Der Minecraft Launcher ließ sich nicht schließen. Schließe ihn bitte selbst.";
                return false;
            }
            return true;
        }

        private static void StartMinecraftLauncher()
        {
            string programs = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86);
            string classic = Path.Combine(programs, "Minecraft Launcher", "MinecraftLauncher.exe");
            if (File.Exists(classic))
            {
                Process.Start(classic);
            }
            else
            {
                Process.Start("explorer.exe", @"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft");
            }
        }

        // ---------- Sonstiges ----------

        private void OpenFolder(string path)
        {
            Directory.CreateDirectory(path);
            Process.Start("explorer.exe", "\"" + path + "\"");
        }

        private void SaveSettings()
        {
            try
            {
                settings.Save(settingsFile);
            }
            catch (Exception ex)
            {
                status.Text = "Einstellungen konnten nicht gespeichert werden: " + ex.Message;
            }
        }
    }
}
