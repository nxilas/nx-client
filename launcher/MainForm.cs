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
        private const int SideWidth = 170;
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
        private readonly NxBox serverCard;
        private readonly NxBox serverField;
        private readonly Button serverAdd;
        private readonly Button play;
        private readonly Button direct;
        private readonly HeroPanel hero;
        private readonly ModsPage mods;
        private readonly CapesPage capes;
        private readonly SkinsPage skins;
        private readonly List<Panel> pages = new List<Panel>();
        private readonly List<NxTab> tabs = new List<NxTab>();
        private readonly Stretch stretch = new Stretch();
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
            MinimumSize = Size;
            StartPosition = FormStartPosition.CenterScreen;
            Theme.DarkTitle(this);
            BackColor = Theme.Side;
            ForeColor = Theme.Light;
            Font = new Font("Segoe UI", 10F);
            Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);

            var side = new Panel { BackColor = Theme.Side, Bounds = new Rectangle(0, 0, SideWidth, ClientSize.Height) };
            side.Controls.Add(new PictureBox
            {
                Image = Images.Embedded("logo.png"), SizeMode = PictureBoxSizeMode.CenterImage, BackColor = Theme.Side,
                Bounds = new Rectangle(0, 18, SideWidth, 48)
            });
            Controls.Add(side);
            stretch.Add(side, growY: true);

            status = Theme.Text(L.T("Bereit", "Ready"), Theme.Muted, 9.5F, false, SideWidth + 20, PageHeight + 2, PageWidth - 40, 40);
            status.TextAlign = ContentAlignment.MiddleLeft;
            Controls.Add(status);
            stretch.Add(status, moveY: true, growX: true);

            // Seite 1: Spielen
            hero = new HeroPanel();
            Panel home = AddPage(side, L.T("Spielen", "Play"), hero);
            play = Theme.Button(L.T("SPIELEN", "PLAY"), Theme.Accent, 28, 392, 300, 66);
            play.Font = new Font("Segoe UI", 18F, FontStyle.Bold);
            ((NxButton)play).Sub = "Nx Client 1.21.11";
            ((NxButton)play).Glow = true;
            play.Click += async (s, e) => await Start(null);
            home.Controls.Add(play);
            direct = Theme.Button(L.T("Direktstart einrichten", "Set up direct start"), Theme.Row, 28, 344, 300, 34);
            direct.Click += (s, e) => SetUpDirect();
            home.Controls.Add(direct);
            hero.Attach(play, direct);
            Activated += async (s, e) =>
            {
                ShowMode();
                await ShowFigure();
            };

            serverCard = new NxBox(Color.FromArgb(228, Theme.Side), 4) { Bounds = new Rectangle(524, 24, 282, 200) };
            serverCard.Controls.Add(Theme.Text(L.T("Schnell beitreten", "Quick Join"), Theme.Light, 12F, true, 11, 12, 170, 28));
            Button refresh = Theme.Button(L.T("Neu laden", "Refresh"), Theme.Row, 190, 12, 80, 26);
            refresh.Font = new Font("Segoe UI", 8.5F);
            refresh.Click += (s, e) => ShowServers();
            serverCard.Controls.Add(refresh);
            serverList = new Panel { BackColor = Color.Transparent, Bounds = new Rectangle(12, 50, 258, 58) };
            serverCard.Controls.Add(serverList);
            serverField = new NxBox(Theme.Card, 3) { Bounds = new Rectangle(12, 114, 212, 34) };
            serverInput = new TextBox
            {
                BackColor = Theme.Card, ForeColor = Theme.Light, BorderStyle = BorderStyle.None,
                Bounds = new Rectangle(11, 8, 190, 20), Font = new Font("Segoe UI", 10F), MaxLength = 100
            };
            Theme.Hint(serverInput, L.T("Server hinzufügen ...", "Add a server ..."));
            serverInput.KeyDown += (s, e) =>
            {
                if (e.KeyCode == Keys.Enter)
                {
                    e.SuppressKeyPress = true;
                    AddServer();
                }
            };
            serverField.Click += (s, e) => serverInput.Focus();
            serverField.Controls.Add(serverInput);
            serverCard.Controls.Add(serverField);
            serverAdd = Theme.Button("+", Theme.Accent, 230, 114, 40, 34);
            serverAdd.Font = new Font("Segoe UI", 14F, FontStyle.Bold);
            serverAdd.Click += (s, e) => AddServer();
            serverCard.Controls.Add(serverAdd);
            home.Controls.Add(serverCard);
            stretch.Add(serverCard, moveX: true);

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
            options.Controls.Add(Theme.Text("Nx Launcher " + typeof(MainForm).Assembly.GetName().Version.ToString(2) + "  Build " + Updater.CurrentBuild, Theme.Muted, 9.5F, false, 30, 460, 300, 24));

            Resize += (s, e) => Arrange();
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

        /// <summary>Verteilt alles neu, wenn das Fenster größer oder kleiner wird.</summary>
        private void Arrange()
        {
            if (WindowState == FormWindowState.Minimized)
            {
                return;
            }
            int dx = Math.Max(0, ClientSize.Width - SideWidth - PageWidth);
            int dy = Math.Max(0, ClientSize.Height - PageHeight - 44);
            SuspendLayout();
            stretch.Apply(dx, dy);
            mods.Stretch.Apply(dx, dy);
            capes.Stretch.Apply(dx, dy);
            skins.Stretch.Apply(dx, dy);
            ResumeLayout();
            hero.Invalidate(true);
        }

        /// <summary>F11: echtes Vollbild ohne Rahmen, noch einmal F11 oder ESC geht zurück.</summary>
        protected override bool ProcessCmdKey(ref Message msg, Keys keyData)
        {
            bool full = FormBorderStyle == FormBorderStyle.None;
            if (keyData == Keys.F11 || keyData == Keys.Escape && full)
            {
                // Erst normal, sonst bleibt die Taskleiste sichtbar.
                WindowState = FormWindowState.Normal;
                FormBorderStyle = full ? FormBorderStyle.Sizable : FormBorderStyle.None;
                WindowState = full ? FormWindowState.Normal : FormWindowState.Maximized;
                return true;
            }
            return base.ProcessCmdKey(ref msg, keyData);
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
            hero.Info = ready ? L.T("Direktstart ist an: Ein Klick und das Spiel startet.", "Direct start is on: one click starts the game.") : L.T("Startet über den Minecraft Launcher.", "Starts through the Minecraft Launcher.");
            direct.Visible = !ready;
            hero.PositionControls();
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

        /// <summary>Nur zum Anschauen: echtes Bildschirmfoto vom Fenster.</summary>
        public void Shot(string folder)
        {
            Directory.CreateDirectory(folder);
            StartPosition = FormStartPosition.Manual;
            Location = new Point(0, 0);
            ClientSize = new Size(1000, 590);
            Show();
            Arrange();
            hero.Figure.Check();
            foreach (string demo in new[] { "duelprac.net", "hugosmp.net", "pvphq.com", "donutsmp.net" })
            {
                if (!settings.Servers.Contains(demo))
                {
                    settings.Servers.Add(demo);
                }
            }
            ShowServers();
            for (int i = 0; i <= pages.Count; i++)
            {
                // Zuletzt noch einmal die Startseite in groß.
                if (i == pages.Count)
                {
                    ClientSize = new Size(1500, 850);
                    Arrange();
                }
                ShowPage(i % pages.Count);
                for (int t = 0; t < 8; t++)
                {
                    Application.DoEvents();
                    System.Threading.Thread.Sleep(120);
                }
                using (var image = new Bitmap(ClientSize.Width, ClientSize.Height))
                {
                    using (Graphics g = Graphics.FromImage(image))
                    {
                        g.CopyFromScreen(PointToScreen(Point.Empty), Point.Empty, ClientSize);
                    }
                    image.Save(System.IO.Path.Combine(folder, "p" + i + ".png"));
                }
            }
            Hide();
        }

        /// <summary>Nur für den Test beim Bauen: baut alle Seiten einmal auf.</summary>
        public void BuildCheck()
        {
            CreateControl();
            hero.Figure.Check();
            ShowServers();
            ClientSize = new Size(1500, 850);
            Arrange();
            for (int i = 0; i < pages.Count; i++)
            {
                ShowPage(i);
                using (var image = new Bitmap(pages[i].Width, pages[i].Height))
                {
                    pages[i].DrawToBitmap(image, new Rectangle(0, 0, pages[i].Width, pages[i].Height));
                }
            }
        }

        private Panel AddPage(Panel side, string name, Panel page)
        {
            int index = pages.Count;
            page.Bounds = new Rectangle(SideWidth, 0, PageWidth, PageHeight);
            page.Visible = false;
            pages.Add(page);
            Controls.Add(page);
            stretch.Add(page, growX: true, growY: true);

            var tab = new NxTab(name, index) { Bounds = new Rectangle(0, 92 + index * 48, SideWidth, 44) };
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
                tabs[i].Active = i == index;
            }
            if (pages[index] == hero)
            {
                await ShowFigure();
            }
            else if (pages[index] == capes)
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

        /// <summary>Zeigt Skin und Kosmetik sofort und holt danach den aktuellen Skin vom Konto.</summary>
        private async Task ShowFigure()
        {
            string folder = GameDir;
            hero.Figure.Load(folder);
            hero.Redraw();
            if (!testMode && await hero.Figure.Refresh(folder) && !hero.IsDisposed)
            {
                hero.Figure.Load(folder);
                hero.Redraw();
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
                    Theme.Muted, 10F, false, 4, 8, 250, 44));
            }
            // Der Kasten ist immer nur so hoch wie nötig.
            int list = Math.Max(58, y);
            serverList.Height = list;
            serverField.Top = serverAdd.Top = 50 + list + 2;
            serverCard.Height = 50 + list + 2 + 34 + 12;
            stretch.KeepHeight(serverCard);
        }

        private Panel ServerRow(string address, int y)
        {
            var row = new NxBox(Theme.Card, 3) { Bounds = new Rectangle(0, y, 258, 52) };
            var icon = new ServerIcon(address) { BackColor = Theme.Card, Bounds = new Rectangle(8, 8, 36, 36) };
            row.Controls.Add(icon);
            Label name = Theme.Text(address, Theme.Light, 10F, true, 48, 7, 118, 20);
            name.AutoEllipsis = true;
            name.UseMnemonic = false;
            row.Controls.Add(name);
            var bars = new PingBars { BackColor = Theme.Card, Location = new Point(51, 30) };
            row.Controls.Add(bars);
            Label info = Theme.Text(L.T("lädt ...", "loading ..."), Theme.Muted, 8.5F, false, 72, 28, 94, 18);
            info.AutoEllipsis = true;
            row.Controls.Add(info);

            Button join = Theme.Button(L.T("Beitreten", "Join"), Theme.Accent, 166, 11, 68, 30);
            join.Font = new Font("Segoe UI", 8.5F, FontStyle.Bold);
            join.Click += async (s, e) => await Start(address);
            row.Controls.Add(join);

            Label remove = Theme.Text("×", Theme.Muted, 12F, false, 235, 12, 22, 26);
            remove.TextAlign = ContentAlignment.MiddleCenter;
            remove.Cursor = Cursors.Hand;
            remove.MouseEnter += (s, e) => remove.ForeColor = Theme.Bad;
            remove.MouseLeave += (s, e) => remove.ForeColor = Theme.Muted;
            remove.Click += (s, e) =>
            {
                settings.Servers.Remove(address);
                SaveSettings();
                BeginInvoke(new Action(ShowServers));
            };
            row.Controls.Add(remove);

            if (!testMode)
            {
                LoadStatus(address, info, bars, icon);
            }
            return row;
        }

        private static async void LoadStatus(string address, Label info, PingBars bars, ServerIcon icon)
        {
            ServerStatus result = await ServerPing.Query(address);
            if (info.IsDisposed)
            {
                return;
            }
            if (result == null)
            {
                info.Text = "Offline";
                return;
            }
            info.Text = result.Online.ToString("N0") + " online";
            bars.SetPing(result.Ping);
            if (result.Icon != null)
            {
                try
                {
                    icon.SetImage(Images.Load(result.Icon));
                }
                catch (ArgumentException)
                {
                    // Kaputtes Logo: Der Buchstabe bleibt stehen.
                }
            }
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
                new ModManager(GameDir).ApplyWaiting();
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
            return ModManager.GameRunning(GameDir);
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
            bool installing = false;
            try
            {
                Updater.CleanUp();
                Updater.Update update = await Updater.Find();
                if (update == null)
                {
                    return;
                }
                if (busy)
                {
                    // Gerade startet das Spiel, dann lieber beim nächsten Mal.
                    return;
                }
                installing = true;
                busy = true;
                play.Enabled = false;
                status.Text = L.T("Neue Version wird geladen, der Launcher startet gleich neu ...", "Loading a new version, the launcher restarts in a moment ...");
                await Updater.Install(update);
            }
            catch (Exception ex)
            {
                // Ohne Internet soll der Launcher trotzdem normal laufen.
                status.Text = L.T("Update-Suche nicht möglich: ", "Could not check for updates: ") + ex.Message;
                if (installing)
                {
                    busy = false;
                    play.Enabled = true;
                }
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
