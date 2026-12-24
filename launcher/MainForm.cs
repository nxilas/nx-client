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

        private static readonly string[] Colors =
        {
            "#8F42F5", "#5B7CFF", "#17A8E3", "#14B8A0", "#22B35E", "#F2A20C", "#F56B1B", "#E5263A", "#EC3F8C", "#75829A"
        };
        private const int MaxServers = 6;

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
        private readonly ModsPage mods;
        private readonly CapesPage capes;
        private readonly SkinsPage skins;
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
            L.English = settings.Language == "en";
            Theme.SetAccent(settings.AccentColor());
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

            status = Theme.Text(L.T("Bereit", "Ready"), Theme.Muted, 9.5F, false, SideWidth + 20, PageHeight + 2, PageWidth - 40, 40);
            status.TextAlign = ContentAlignment.MiddleLeft;
            Controls.Add(status);

            // Seite 1: Spielen
            Panel home = AddPage(side, L.T("Spielen", "Play"), new HeroPanel());
            var title = new FlowLayoutPanel
            {
                AutoSize = true, WrapContents = false, Location = new Point(28, 36), BackColor = Color.Transparent
            };
            title.Controls.Add(TitleLabel("NX", Theme.Accent));
            title.Controls.Add(TitleLabel("CLIENT", Theme.Light));
            home.Controls.Add(title);
            home.Controls.Add(Theme.Text("Minecraft Java 1.21.11", Theme.Muted, 11F, false, 36, 118, 300, 26));
            play = Theme.Button(L.T("SPIELEN", "PLAY"), Theme.Accent, 36, 290, 400, 74);
            play.Font = new Font("Segoe UI", 20F, FontStyle.Bold);
            play.Click += async (s, e) => await Start(null);
            home.Controls.Add(play);
            mode = Theme.Text("", Theme.Muted, 10F, false, 36, 256, 420, 26);
            home.Controls.Add(mode);
            direct = Theme.Button(L.T("Direktstart einrichten", "Set up direct start"), Theme.DarkAccent, 36, 376, 400, 40);
            direct.Click += (s, e) => SetUpDirect();
            home.Controls.Add(direct);
            Activated += (s, e) => ShowMode();

            var card = new Panel { BackColor = Theme.Card, Bounds = new Rectangle(480, 24, 330, 452) };
            card.Controls.Add(Theme.Text(L.T("SCHNELL BEITRETEN", "QUICK JOIN"), Theme.Light, 11F, true, 14, 12, 220, 26));
            Button refresh = Theme.Button(L.T("Neu laden", "Refresh"), Theme.Row, 232, 10, 86, 28);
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
            Button add = Theme.Button(L.T("Hinzufügen", "Add"), Theme.DarkAccent, 216, 409, 102, 30);
            add.Click += (s, e) => AddServer();
            card.Controls.Add(add);
            home.Controls.Add(card);

            // Seite 2: Mods
            mods = new ModsPage(() => GameDir, text => status.Text = text);
            AddPage(side, "Mods", mods);

            capes = new CapesPage(game, settings, SaveSettings, () => GameDir, text => status.Text = text);
            AddPage(side, "Capes", capes);
            skins = new SkinsPage(game, () => GameDir, text => status.Text = text);
            AddPage(side, "Skins", skins);

            // Letzte Seite: Einstellungen
            Panel options = AddPage(side, L.T("Einstellungen", "Settings"), new Panel { BackColor = Theme.Back });
            options.Controls.Add(Theme.Text(L.T("Einstellungen", "Settings"), Theme.Light, 22F, true, 28, 20, 400, 48));
            options.Controls.Add(Theme.Text(L.T("Arbeitsspeicher für Minecraft", "Memory for Minecraft"), Theme.Light, 11F, false, 30, 92, 260, 28));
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
            options.Controls.Add(Theme.Text(L.T("4 GB reichen fast immer. Nimm höchstens die Hälfte von deinem PC.", "4 GB is almost always enough. Use at most half of what your PC has."),
                Theme.Muted, 9.5F, false, 30, 124, 700, 26));
            Button folder = Theme.Button(L.T("Spielordner öffnen", "Open game folder"), Theme.Row, 30, 170, 200, 40);
            folder.Click += (s, e) => OpenFolder(GameDir);
            options.Controls.Add(folder);

            options.Controls.Add(Theme.Text(L.T("Sprache", "Language"), Theme.Light, 11F, false, 30, 236, 260, 28));
            var language = new ComboBox
            {
                DropDownStyle = ComboBoxStyle.DropDownList, FlatStyle = FlatStyle.Flat,
                BackColor = Theme.Row, ForeColor = Theme.Light, Bounds = new Rectangle(300, 234, 140, 28)
            };
            language.Items.AddRange(new object[] { "Deutsch", "English" });
            language.SelectedIndex = L.English ? 1 : 0;
            language.SelectedIndexChanged += (s, e) =>
            {
                settings.Language = language.SelectedIndex == 1 ? "en" : "de";
                SaveAndRestart();
            };
            options.Controls.Add(language);

            options.Controls.Add(Theme.Text(L.T("Farbe für Launcher und Spiel", "Color for launcher and game"), Theme.Light, 11F, false, 30, 292, 300, 28));
            for (int i = 0; i < Colors.Length; i++)
            {
                string hex = Colors[i];
                bool on = string.Equals(hex, settings.Accent, StringComparison.OrdinalIgnoreCase);
                Button swatch = Theme.Button(on ? "✓" : "", ColorTranslator.FromHtml(hex), 30 + i * 50, 326, 42, 42);
                swatch.Click += (s, e) =>
                {
                    settings.Accent = hex;
                    SaveAndRestart();
                };
                options.Controls.Add(swatch);
            }
            Button custom = Theme.Button(L.T("Eigene Farbe", "Custom color"), Theme.Row, 540, 326, 150, 42);
            custom.Click += (s, e) =>
            {
                using (var dialog = new ColorDialog { FullOpen = true, Color = Theme.Accent })
                {
                    if (dialog.ShowDialog(this) == DialogResult.OK)
                    {
                        settings.Accent = "#" + dialog.Color.R.ToString("X2") + dialog.Color.G.ToString("X2") + dialog.Color.B.ToString("X2");
                        SaveAndRestart();
                    }
                }
            };
            options.Controls.Add(custom);
            options.Controls.Add(Theme.Text("Nx Launcher 2.1  Build " + Updater.CurrentBuild, Theme.Muted, 9.5F, false, 30, 460, 300, 24));

            ShowMode();
            ShowPage(0);
            if (!testMode)
            {
                Shown += async (s, e) =>
                {
                    ShowServers();
                    await CheckUpdate();
                };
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

        private void ShowMode()
        {
            bool ready = DirectReady;
            mode.Text = ready ? L.T("Direktstart ist an: Ein Klick und das Spiel startet.", "Direct start is on: one click starts the game.") : L.T("Startet über den Minecraft Launcher.", "Starts through the Minecraft Launcher.");
            direct.Visible = !ready;
        }

        private void SetUpDirect()
        {
            string exe = Prism.FindExe();
            if (exe == null)
            {
                Process.Start(Prism.DownloadPage);
                status.Text = L.T("Schritt 1: Lade im Browser den Prism Launcher herunter und installiere ihn. Klicke danach noch einmal auf \"Direktstart einrichten\".", "Step 1: Download Prism Launcher in the browser and install it. Then click \"Set up direct start\" again.");
            }
            else
            {
                Process.Start(exe);
                status.Text = L.T("Schritt 2: Melde dich in Prism mit deinem Microsoft-Konto an und schließe Prism. Danach startet SPIELEN sofort das Spiel.", "Step 2: Sign in to Prism with your Microsoft account and close Prism. PLAY then starts the game right away.");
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

            Button tab = Theme.Button(name, Theme.Side, 0, 92 + index * 52, SideWidth, 46);
            tab.Click += (s, e) => ShowPage(index);
            tabs.Add(tab);
            side.Controls.Add(tab);
            return page;
        }

        private async void ShowPage(int index)
        {
            for (int i = 0; i < pages.Count; i++)
            {
                pages[i].Visible = i == index;
                tabs[i].BackColor = i == index ? Theme.DarkAccent : Theme.Side;
            }
            if (pages[index] == capes)
            {
                capes.Reload();
            }
            else if (pages[index] == skins)
            {
                skins.Reload();
            }
            else if (pages[index] == mods && !testMode)
            {
                await mods.Reload();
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
                serverList.Controls.Add(Theme.Text(L.T("Noch kein Server. Gib unten eine Adresse ein.", "No server yet. Enter an address below."),
                    Theme.Muted, 10F, false, 4, 8, 290, 44));
            }
        }

        private Panel ServerRow(string address, int y)
        {
            var row = new Panel { BackColor = Theme.Row, Bounds = new Rectangle(0, y, 306, 52) };
            Label name = Theme.Text(address, Theme.Light, 10.5F, true, 10, 6, 176, 22);
            name.AutoEllipsis = true;
            row.Controls.Add(name);
            Label info = Theme.Text(L.T("Wird geprüft ...", "Checking ..."), Theme.Muted, 9F, false, 10, 28, 176, 20);
            row.Controls.Add(info);

            Button join = Theme.Button(L.T("Beitreten", "Join"), Theme.Accent, 190, 11, 80, 30);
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
                status.Text = L.T("Das ist keine gültige Serveradresse. Beispiel: hugosmp.net", "This is not a valid server address. Example: hugosmp.net");
                return;
            }
            if (settings.Servers.Contains(address))
            {
                status.Text = address + L.T(" ist schon in der Liste.", " is already in the list.");
                return;
            }
            if (settings.Servers.Count >= MaxServers)
            {
                status.Text = L.T("Es passen höchstens ", "The list holds at most ") + MaxServers + L.T(" Server in die Liste. Entferne zuerst einen mit x.", " servers. Remove one with x first.");
                return;
            }
            settings.Servers.Add(address);
            SaveSettings();
            serverInput.Text = "";
            status.Text = address + L.T(" wurde hinzugefügt.", " was added.");
            ShowServers();
        }

        // ---------- Starten ----------

        private async Task Start(string server)
        {
            if (busy)
            {
                return;
            }
            if (GameRunning())
            {
                status.Text = L.T("Minecraft läuft schon. Schau unten in der Taskleiste nach dem Spiel.", "Minecraft is already running. Look for it in the taskbar.");
                return;
            }
            busy = true;
            play.Enabled = false;
            try
            {
                string exe = Prism.FindExe();
                settings.WriteForGame(game);
                if (exe != null && prism.SetUp)
                {
                    await prism.Prepare(minecraft, game, settings.MemoryGb, s => status.Text = s);
                    settings.WriteForGame(prism.GameDir);
                    prism.Launch(exe, server);
                    status.Text = server == null ? L.T("Minecraft startet ...", "Minecraft is starting ...") : L.T("Minecraft startet und geht auf ", "Minecraft is starting and joins ") + server + " ...";
                    return;
                }
                if (!await CloseMinecraftLauncher())
                {
                    return;
                }
                await new Installer(minecraft, game).Run(settings.MemoryGb, server, s => status.Text = s);
                StartMinecraftLauncher();
                status.Text = L.T("Fertig! Klicke im Minecraft Launcher bei \"Minecraft: Java Edition\" mit \"Nx Client\" auf den grünen Knopf.", "Done! In the Minecraft Launcher choose \"Minecraft: Java Edition\" and \"Nx Client\", then click the green button.")
                    + (server == null ? "" : L.T(" Danach kommst du direkt auf ", " You then join directly: ") + server + ".");
            }
            catch (IOException ex)
            {
                status.Text = L.T("Eine Datei ist gesperrt. Schließe Minecraft und versuche es noch einmal. (", "A file is locked. Close Minecraft and try again. (") + ex.Message + ")";
            }
            catch (Exception ex)
            {
                status.Text = L.T("Fehler: ", "Error: ") + ex.Message;
            }
            finally
            {
                busy = false;
                play.Enabled = true;
            }
        }

        /// <summary>Solange das Spiel läuft, ist die Mod-Datei gesperrt.</summary>
        private bool GameRunning()
        {
            string file = Path.Combine(GameDir, "mods", "nx-client.jar");
            if (!File.Exists(file))
            {
                return false;
            }
            try
            {
                using (File.Open(file, FileMode.Open, FileAccess.ReadWrite, FileShare.None))
                {
                    return false;
                }
            }
            catch (IOException)
            {
                return true;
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
                L.T("Der Minecraft Launcher ist noch offen. Soll ich ihn schließen?", "The Minecraft Launcher is still open. Close it?"),
                "Nx Launcher", MessageBoxButtons.YesNo, MessageBoxIcon.Question);
            if (answer != DialogResult.Yes)
            {
                status.Text = L.T("Schließe zuerst den Minecraft Launcher.", "Close the Minecraft Launcher first.");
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
                status.Text = L.T("Der Minecraft Launcher ließ sich nicht schließen. Schließe ihn bitte selbst.", "The Minecraft Launcher could not be closed. Please close it yourself.");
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

        private async Task CheckUpdate()
        {
            try
            {
                Updater.CleanUp();
                Updater.Update update = await Updater.Find();
                if (update == null)
                {
                    return;
                }
                DialogResult answer = MessageBox.Show(this,
                    L.T("Es gibt eine neue Version vom Nx Launcher. Jetzt installieren?", "There is a new version of the Nx Launcher. Install it now?"),
                    "Nx Launcher", MessageBoxButtons.YesNo, MessageBoxIcon.Question);
                if (answer == DialogResult.Yes)
                {
                    status.Text = L.T("Update wird geladen ...", "Downloading update ...");
                    await Updater.Install(update);
                }
            }
            catch (Exception ex)
            {
                // Ohne Internet soll der Launcher trotzdem normal laufen.
                status.Text = L.T("Update-Suche nicht möglich: ", "Could not check for updates: ") + ex.Message;
            }
        }

        private void SaveAndRestart()
        {
            SaveSettings();
            BeginInvoke(new Action(Application.Restart));
        }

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
                status.Text = L.T("Einstellungen konnten nicht gespeichert werden: ", "Settings could not be saved: ") + ex.Message;
            }
        }
    }
}
