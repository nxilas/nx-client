using System;
using System.Collections.Generic;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace NxLauncher
{
    /// <summary>Schalter in Lila.</summary>
    internal sealed class Switch : Control
    {
        public bool On;

        public Switch()
        {
            DoubleBuffered = true;
            Size = new Size(38, 20);
            Cursor = Cursors.Hand;
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            using (var back = new SolidBrush(On ? Theme.Accent : Color.FromArgb(84, 80, 91)))
            using (var knob = new SolidBrush(Theme.Light))
            {
                e.Graphics.Clear(BackColor);
                Theme.Round(e.Graphics, back, new RectangleF(0, 0, Width, Height), Height / 2F);
                Theme.Round(e.Graphics, knob, new RectangleF(On ? Width - 17 : 3, 3, Height - 6, Height - 6), Height / 2F);
            }
        }
    }

    /// <summary>Liste, die beim Scrollen nicht flackert.</summary>
    internal sealed class SmoothList : FlowLayoutPanel
    {
        public SmoothList()
        {
            DoubleBuffered = true;
        }

        protected override CreateParams CreateParams
        {
            get
            {
                // WS_EX_COMPOSITED: Windows zeichnet erst alles fertig und zeigt es dann.
                CreateParams values = base.CreateParams;
                values.ExStyle |= 0x02000000;
                return values;
            }
        }
    }

    /// <summary>Mods, Ressourcenpakete und Shader suchen, installieren, ein- und ausschalten und löschen.</summary>
    internal sealed class ModsPage : Panel
    {
        private static readonly string[] Sorts = { "relevance", "downloads", "newest", "updated" };

        private readonly Func<string> gameDir;
        private readonly Action<string> status;
        private readonly Button[] kinds = new Button[3];
        private readonly Button installedTab;
        private readonly Button addTab;
        private readonly TextBox search;
        private readonly ComboBox sort;
        private readonly SmoothList list;
        private readonly Button previous;
        private readonly Button next;
        private readonly Label pageText;
        public readonly Stretch Stretch = new Stretch();
        private ContentKind kind = ContentKind.Mod;
        private bool adding;
        private int page;
        private int request;
        private readonly CurseForge curse = new CurseForge(CurseForge.Downloads());
        private readonly Button curseButton;
        private readonly Timer watch = new Timer { Interval = 1200 };
        private bool collecting;

        public ModsPage(Func<string> gameDir, Action<string> status)
        {
            this.gameDir = gameDir;
            this.status = status;
            BackColor = Theme.Back;

            string[] names = { "Mods", L.T("Ressourcenpakete", "Resource packs"), "Shader" };
            int[] widths = { 90, 160, 90 };
            int x = 24;
            for (int i = 0; i < kinds.Length; i++)
            {
                var value = (ContentKind)i;
                kinds[i] = Theme.Button(names[i], Theme.Row, x, 16, widths[i], 34);
                kinds[i].Click += async (s, e) =>
                {
                    kind = value;
                    page = 0;
                    await Reload();
                };
                Controls.Add(kinds[i]);
                x += widths[i] + 6;
            }
            Button import = Theme.Button(L.T("Datei wählen", "Choose file"), Theme.Row, 556, 16, 120, 34);
            import.Click += async (s, e) => await Import();
            Controls.Add(import);
            curseButton = Theme.Button("CurseForge", Theme.Row, 430, 16, 120, 34);
            curseButton.Click += (s, e) => OpenCurseForge();
            Controls.Add(curseButton);
            watch.Tick += async (s, e) => await Collect();
            Disposed += (s, e) => watch.Dispose();
            Button open = Theme.Button(L.T("Ordner", "Folder"), Theme.Row, 682, 16, 122, 34);
            open.Click += (s, e) =>
            {
                string path = ModManager.Folder(gameDir(), kind);
                Directory.CreateDirectory(path);
                System.Diagnostics.Process.Start("explorer.exe", "\"" + path + "\"");
            };
            Controls.Add(open);

            installedTab = Theme.Button(L.T("Installiert", "Installed"), Theme.DarkAccent, 24, 60, 100, 32);
            installedTab.Click += async (s, e) => await ShowInstalled();
            Controls.Add(installedTab);
            addTab = Theme.Button(L.T("Entdecken", "Discover"), Theme.Row, 130, 60, 104, 32);
            addTab.Click += async (s, e) =>
            {
                page = 0;
                await ShowSearch();
            };
            Controls.Add(addTab);

            search = new TextBox
            {
                BackColor = Theme.Row, ForeColor = Theme.Light, BorderStyle = BorderStyle.None,
                Bounds = new Rectangle(12, 7, 256, 20), Font = new Font("Segoe UI", 10F), MaxLength = 80,
                Anchor = AnchorStyles.Left | AnchorStyles.Top | AnchorStyles.Right
            };
            search.KeyDown += async (s, e) =>
            {
                if (e.KeyCode == Keys.Enter)
                {
                    e.SuppressKeyPress = true;
                    page = 0;
                    await Reload();
                }
            };
            Theme.Hint(search, L.T("Suchen ...", "Search ..."));
            var field = new NxBox(Theme.Row, 10) { Bounds = new Rectangle(244, 60, 280, 32) };
            field.Click += (s, e) => search.Focus();
            field.Controls.Add(search);
            Controls.Add(field);
            sort = new NxCombo
            {
                Bounds = new Rectangle(532, 60, 144, 32), Font = new Font("Segoe UI", 10F)
            };
            sort.Items.AddRange(new object[]
            {
                L.T("Passend", "Best match"), L.T("Beliebt", "Popular"), L.T("Neu", "New"), L.T("Aktualisiert", "Updated")
            });
            sort.SelectedIndex = 1;
            sort.SelectedIndexChanged += async (s, e) =>
            {
                page = 0;
                await ShowSearch();
            };
            Controls.Add(sort);
            Button go = Theme.Button(L.T("Suchen", "Search"), Theme.Accent, 682, 60, 122, 32);
            go.Click += async (s, e) =>
            {
                page = 0;
                await Reload();
            };
            Controls.Add(go);

            list = new SmoothList { AutoScroll = true, BackColor = Theme.Back, Bounds = new Rectangle(20, 102, 806, 350) };
            Theme.DarkScroll(list);
            Controls.Add(list);

            previous = Theme.Button(L.T("Zurück", "Back"), Theme.Row, 24, 460, 110, 32);
            previous.Click += async (s, e) =>
            {
                page--;
                await ShowSearch();
            };
            Controls.Add(previous);
            next = Theme.Button(L.T("Weiter", "Next"), Theme.Row, 694, 460, 110, 32);
            next.Click += async (s, e) =>
            {
                page++;
                await ShowSearch();
            };
            Controls.Add(next);
            pageText = Theme.Text("", Theme.Muted, 10F, false, 140, 460, 548, 32);
            pageText.TextAlign = ContentAlignment.MiddleCenter;
            Controls.Add(pageText);

            Stretch.Add(import, moveX: true);
            Stretch.Add(curseButton, moveX: true);
            Stretch.Add(open, moveX: true);
            Stretch.Add(field, growX: true);
            Stretch.Add(sort, moveX: true);
            Stretch.Add(go, moveX: true);
            Stretch.Add(list, growX: true, growY: true);
            Stretch.Add(previous, moveY: true);
            Stretch.Add(next, moveX: true, moveY: true);
            Stretch.Add(pageText, moveY: true, growX: true);
        }

        private ModManager Manager()
        {
            return new ModManager(gameDir(), kind);
        }

        public Task Reload()
        {
            return adding ? ShowSearch() : ShowInstalled();
        }

        private void Clear(string message)
        {
            for (int i = 0; i < kinds.Length; i++)
            {
                kinds[i].BackColor = i == (int)kind ? Theme.DarkAccent : Theme.Row;
            }
            installedTab.BackColor = adding ? Theme.Row : Theme.DarkAccent;
            addTab.BackColor = adding ? Theme.DarkAccent : Theme.Row;
            sort.Visible = adding;
            previous.Visible = adding && page > 0;
            next.Visible = false;
            pageText.Text = "";
            foreach (Control old in list.Controls.Cast<Control>().ToList())
            {
                list.Controls.Remove(old);
                old.Dispose();
            }
            if (message != null)
            {
                list.Controls.Add(Theme.Text(message, Theme.Muted, 11F, false, 0, 0, 760, 60));
            }
        }

        private async Task ShowInstalled()
        {
            adding = false;
            int id = ++request;
            Clear(L.T("Wird gelesen ...", "Reading ..."));
            ModManager manager = Manager();
            List<ModInfo> mods;
            try
            {
                mods = await Task.Run(() => manager.List());
            }
            catch (Exception ex)
            {
                status(L.T("Fehler: ", "Error: ") + ex.Message);
                return;
            }
            if (id != request || IsDisposed)
            {
                return;
            }
            string text = search.Text.Trim();
            mods = mods.Where(m => m.Name.IndexOf(text, StringComparison.CurrentCultureIgnoreCase) >= 0).ToList();
            Clear(mods.Count > 0 ? null : text != "" ? L.T("Nichts davon passt zu \"", "None of these match \"") + text + "\"."
                : L.T("Hier ist noch nichts. Klicke auf \"Entdecken\".", "Nothing here yet. Click \"Discover\"."));
            list.Controls.AddRange(mods.Select(m => (Control)InstalledRow(manager, m)).ToArray());
        }

        private async Task ShowSearch()
        {
            adding = true;
            int id = ++request;
            Clear(L.T("Wird gesucht ...", "Searching ..."));
            ModManager manager = Manager();
            ModPage result;
            HashSet<string> present;
            try
            {
                present = manager.InstalledProjects();
                bool suggest = search.Text.Trim() == "" && page == 0;
                result = suggest
                    ? await ModManager.Suggested(kind)
                    : await ModManager.Search(kind, search.Text.Trim(), Sorts[sort.SelectedIndex], page);
            }
            catch (Exception ex)
            {
                if (id == request)
                {
                    Clear(L.T("Die Suche hat nicht geklappt. Prüfe dein Internet und versuche es noch einmal.", "The search failed. Check your internet and try again."));
                    status(L.T("Fehler: ", "Error: ") + ex.Message);
                }
                return;
            }
            if (id != request || IsDisposed)
            {
                return;
            }
            bool suggesting = search.Text.Trim() == "" && page == 0 && kind == ContentKind.Mod;
            Clear(result.Hits.Count == 0 ? L.T("Nichts gefunden für Minecraft ", "Nothing found for Minecraft ") + Installer.Game + "." : null);
            if (suggesting && result.Hits.Count > 0)
            {
                status(L.T("Empfohlen für alle Spieler", "Recommended for all players"));
            }
            list.Controls.AddRange(result.Hits.Select(h => (Control)HitRow(manager, h, present.Contains(h.ProjectId))).ToArray());
            int pages = Math.Max(1, (result.Total + ModManager.PageSize - 1) / ModManager.PageSize);
            next.Visible = page + 1 < pages;
            pageText.Text = L.T("Seite ", "Page ") + (page + 1) + L.T(" von ", " of ") + pages + "   (" + result.Total.ToString("N0")
                + L.T(" gefunden)", " found)");
        }

        private static Panel Row(string title, string info, Bitmap icon, out PictureBox picture)
        {
            var row = new NxBox(Theme.Card, 14) { Size = new Size(384, 68), Margin = new Padding(4) };
            picture = new PictureBox
            {
                Bounds = new Rectangle(12, 12, ModManager.IconSize, ModManager.IconSize),
                BackColor = Theme.DarkAccent, Image = icon
            };
            string letter = string.IsNullOrEmpty(title) ? "?" : title.Substring(0, 1).ToUpperInvariant();
            picture.Paint += (s, e) =>
            {
                if (((PictureBox)s).Image == null)
                {
                    TextRenderer.DrawText(e.Graphics, letter, new Font("Segoe UI", 18F, FontStyle.Bold),
                        new Rectangle(0, 0, ModManager.IconSize, ModManager.IconSize), Theme.Light,
                        TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter);
                }
            };
            row.Controls.Add(picture);
            Label name = Theme.Text(title, Theme.Light, 10.5F, true, 66, 12, 208, 22);
            name.AutoEllipsis = true;
            name.UseMnemonic = false;
            row.Controls.Add(name);
            Label line = Theme.Text(info, Theme.Muted, 9F, false, 66, 36, 208, 20);
            line.AutoEllipsis = true;
            line.UseMnemonic = false;
            row.Controls.Add(line);
            return row;
        }

        private Panel InstalledRow(ModManager manager, ModInfo mod)
        {
            PictureBox picture;
            Panel row = Row(mod.Name, mod.Version, mod.Icon, out picture);
            if (mod.Locked)
            {
                row.Controls.Add(Theme.Text(L.T("Immer an", "Always on"), Theme.Muted, 9F, false, 300, 24, 74, 20));
                return row;
            }

            var toggle = new Switch { On = mod.Enabled, Location = new Point(292, 24), Visible = mod.CanToggle };
            toggle.Click += (s, e) => Try(() =>
            {
                manager.SetEnabled(mod, !mod.Enabled);
                toggle.On = mod.Enabled;
                toggle.Invalidate();
                status(mod.Name + (mod.Enabled ? L.T(" ist an.", " is on.") : L.T(" ist aus.", " is off.")) + L.T(" Gilt ab dem nächsten Start.", " Applies from the next start."));
            });
            row.Controls.Add(toggle);

            Button delete = Theme.Button("x", Theme.Card, 342, 18, 32, 32);
            delete.ForeColor = Theme.Muted;
            delete.Click += async (s, e) =>
            {
                DialogResult answer = MessageBox.Show(FindForm(), mod.Name + L.T(" löschen?", ": delete?"), "Nx Launcher",
                    MessageBoxButtons.YesNo, MessageBoxIcon.Question);
                if (answer == DialogResult.Yes && Try(() => manager.Delete(mod)))
                {
                    status(mod.Name + L.T(" wurde gelöscht.", " was deleted."));
                    await ShowInstalled();
                }
            };
            row.Controls.Add(delete);
            return row;
        }

        private Panel HitRow(ModManager manager, ModHit hit, bool present)
        {
            PictureBox picture;
            Panel row = Row(hit.Title, hit.Description, null, out picture);
            LoadPicture(hit.IconUrl, picture);
            Button install = Theme.Button(present ? L.T("Installiert", "Installed") : L.T("Installieren", "Install"),
                present ? Theme.DarkAccent : Theme.Accent, 280, 18, 94, 32);
            install.Enabled = !present;
            install.Font = new Font("Segoe UI", 9F, FontStyle.Bold);
            install.Click += async (s, e) =>
            {
                install.Enabled = false;
                install.Text = L.T("Lädt ...", "Loading ...");
                status(hit.Title + L.T(" wird installiert ...", " is being installed ..."));
                try
                {
                    bool ready = await manager.Install(hit.ProjectId);
                    install.Text = L.T("Installiert", "Installed");
                    install.BackColor = Theme.DarkAccent;
                    status(hit.Title + (ready ? L.T(" ist installiert. Gilt ab dem nächsten Start.", " is installed. Applies from the next start.")
                        : L.T(" wird fertig installiert, wenn du das Spiel neu startest.", " will be finished when you restart the game.")));
                }
                catch (Exception ex)
                {
                    install.Enabled = true;
                    install.Text = L.T("Installieren", "Install");
                    status(Explain(ex));
                }
            };
            row.Controls.Add(install);
            return row;
        }

        private static async void LoadPicture(string url, PictureBox picture)
        {
            Bitmap icon = await ModManager.LoadIcon(url);
            if (icon != null && !picture.IsDisposed)
            {
                picture.Image = icon;
            }
        }

        /// <summary>Öffnet CurseForge im Browser und sammelt ab jetzt ein, was dort geladen wird.</summary>
        private void OpenCurseForge()
        {
            curse.Start();
            watch.Start();
            curseButton.BackColor = Theme.DarkAccent;
            System.Diagnostics.Process.Start(CurseForge.Page(kind, search.Text.Trim()));
            status(L.T("Suche die Mod, klick auf CurseForge auf den grünen Download-Knopf (Fabric!). Der Launcher baut sie dann von selbst ein. Geht es nicht, nimm \"Datei wählen\".",
                "Find the mod, click the green Download button on CurseForge (Fabric!). The launcher then adds it by itself. If not, use \"Choose file\"."));
        }

        private async Task Collect()
        {
            if (!curse.Active)
            {
                watch.Stop();
                curseButton.BackColor = Theme.Row;
                return;
            }
            if (collecting)
            {
                // Es wartet gerade noch eine Nachfrage auf Antwort.
                return;
            }
            collecting = true;
            try
            {
                foreach (string file in curse.Scan())
                {
                    await Collect(file);
                }
            }
            catch (Exception ex)
            {
                status(Explain(ex));
            }
            finally
            {
                collecting = false;
            }
        }

        private async Task Collect(string file)
        {
            string name = Path.GetFileName(file);
            ContentKind? found = CurseForge.KindOf(file);
            bool sure = CurseForge.IsFrom(file);
            if (found == null)
            {
                if (sure)
                {
                    // Fast alle solchen Dateien sind für Forge. Die laufen im Nx Client nicht.
                    MessageBox.Show(FindForm(),
                        name + L.T(" ist für Forge, nicht für Fabric – damit läuft die Mod im Nx Client nicht.\n\nGeh auf CurseForge zurück, wähle links bei \"Game Version\" bzw. \"Mod Loader\" die Fabric-Datei für ",
                            " is for Forge, not Fabric, so it will not run in the Nx Client.\n\nGo back to CurseForge and pick the Fabric file for ") + Installer.Game + L.T(" und lade die herunter.", " and download that one."),
                        "Nx Launcher", MessageBoxButtons.OK, MessageBoxIcon.Information);
                }
                return;
            }
            if (!sure && MessageBox.Show(FindForm(), name + L.T(" wurde gerade geladen, aber nicht sicher von CurseForge. Trotzdem einbauen?",
                    " was just downloaded, but not clearly from CurseForge. Add it anyway?"), "Nx Launcher",
                    MessageBoxButtons.YesNo, MessageBoxIcon.Question) != DialogResult.Yes)
            {
                return;
            }
            var manager = new ModManager(gameDir(), found.Value);
            bool ready = true;
            if (!Try(() => ready = manager.Import(file)))
            {
                return;
            }
            string text = name + (ready ? L.T(" ist drin. Gilt ab dem nächsten Start.", " was added. Applies from the next start.")
                : L.T(" wird eingebaut, wenn du das Spiel neu startest.", " will be added when you restart the game."));
            if (found == ContentKind.Mod)
            {
                var have = new HashSet<string>(manager.List().Select(m => m.Id));
                List<string> missing = ModManager.Needs(file).Where(id => !have.Contains(id)).ToList();
                if (missing.Count > 0)
                {
                    text += L.T(" Braucht vielleicht noch: ", " May also need: ") + string.Join(", ", missing);
                }
            }
            status(text);
            MessageBox.Show(FindForm(), text, "Nx Launcher", MessageBoxButtons.OK, MessageBoxIcon.Information);
            kind = found.Value;
            search.Text = "";
            await ShowInstalled();
        }

        private async Task Import()
        {
            ModManager manager = Manager();
            bool mods = kind == ContentKind.Mod;
            using (var dialog = new OpenFileDialog
            {
                Title = L.T("Dateien auswählen", "Choose files"),
                Filter = mods ? "Fabric-Mods (*.jar)|*.jar" : "ZIP (*.zip)|*.zip", Multiselect = true
            })
            {
                if (dialog.ShowDialog(FindForm()) != DialogResult.OK)
                {
                    return;
                }
                string[] files = dialog.FileNames;
                bool ready = true;
                bool ok = Try(() =>
                {
                    foreach (string file in files)
                    {
                        ready &= manager.Import(file);
                    }
                });
                if (ok)
                {
                    status(ready ? L.T("Hinzugefügt. Gilt ab dem nächsten Start.", "Added. Applies from the next start.")
                        : L.T("Wird fertig hinzugefügt, wenn du das Spiel neu startest.", "Will be finished when you restart the game."));
                }
            }
            search.Text = "";
            await ShowInstalled();
        }

        private static string Explain(Exception ex)
        {
            return ex is IOException || ex is UnauthorizedAccessException
                ? L.T("Minecraft benutzt die Datei gerade. Schließe das Spiel und versuche es noch einmal.", "The file is locked. Close Minecraft and try again.")
                : L.T("Fehler: ", "Error: ") + ex.Message;
        }

        private bool Try(Action action)
        {
            try
            {
                action();
                return true;
            }
            catch (Exception ex)
            {
                status(Explain(ex));
                return false;
            }
        }
    }
}
