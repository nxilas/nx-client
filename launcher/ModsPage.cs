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
            using (var back = new SolidBrush(On ? Theme.Accent : Color.FromArgb(70, 62, 84)))
            using (var knob = new SolidBrush(Theme.Light))
            {
                e.Graphics.FillRectangle(back, 0, 0, Width, Height);
                e.Graphics.FillRectangle(knob, On ? Width - 17 : 3, 3, 14, Height - 6);
            }
        }
    }

    /// <summary>Mods suchen, installieren, ein- und ausschalten und löschen.</summary>
    internal sealed class ModsPage : Panel
    {
        private readonly Func<string> gameDir;
        private readonly Action<string> status;
        private readonly Button installedTab;
        private readonly Button addTab;
        private readonly TextBox search;
        private readonly FlowLayoutPanel list;
        private bool adding;
        private int request;

        public ModsPage(Func<string> gameDir, Action<string> status)
        {
            this.gameDir = gameDir;
            this.status = status;
            BackColor = Theme.Back;

            installedTab = Theme.Button(L.T("Meine Mods", "My mods"), Theme.DarkAccent, 24, 20, 130, 36);
            installedTab.Click += async (s, e) => await ShowInstalled();
            Controls.Add(installedTab);
            addTab = Theme.Button(L.T("+ Mods hinzufügen", "+ Add mods"), Theme.Row, 160, 20, 170, 36);
            addTab.Click += async (s, e) => await ShowSearch();
            Controls.Add(addTab);
            Button import = Theme.Button(L.T("Datei wählen", "Choose file"), Theme.Row, 556, 20, 120, 36);
            import.Click += async (s, e) => await Import();
            Controls.Add(import);
            Button open = Theme.Button(L.T("Ordner", "Folder"), Theme.Row, 682, 20, 122, 36);
            open.Click += (s, e) =>
            {
                string path = Path.Combine(gameDir(), "mods");
                Directory.CreateDirectory(path);
                System.Diagnostics.Process.Start("explorer.exe", "\"" + path + "\"");
            };
            Controls.Add(open);

            search = new TextBox
            {
                BackColor = Theme.Row, ForeColor = Theme.Light, BorderStyle = BorderStyle.FixedSingle,
                Bounds = new Rectangle(24, 68, 650, 30), Font = new Font("Segoe UI", 12F), MaxLength = 80
            };
            search.KeyDown += async (s, e) =>
            {
                if (e.KeyCode == Keys.Enter)
                {
                    e.SuppressKeyPress = true;
                    await Reload();
                }
            };
            Controls.Add(search);
            Button go = Theme.Button(L.T("Suchen", "Search"), Theme.Accent, 682, 67, 122, 32);
            go.Click += async (s, e) => await Reload();
            Controls.Add(go);

            list = new FlowLayoutPanel
            {
                AutoScroll = true, BackColor = Theme.Back, Bounds = new Rectangle(20, 108, 806, 388)
            };
            Theme.DarkScroll(list);
            Controls.Add(list);
        }

        private ModManager Manager()
        {
            return new ModManager(gameDir());
        }

        public Task Reload()
        {
            return adding ? ShowSearch() : ShowInstalled();
        }

        private void Clear(string message)
        {
            installedTab.BackColor = adding ? Theme.Row : Theme.DarkAccent;
            addTab.BackColor = adding ? Theme.DarkAccent : Theme.Row;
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
            Clear(L.T("Mods werden gelesen ...", "Reading mods ..."));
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
            Clear(mods.Count > 0 ? null : text != "" ? L.T("Keine deiner Mods passt zu \"", "None of your mods match \"") + text + "\"."
                : L.T("Noch keine Mods. Klicke auf SPIELEN oder auf \"+ Mods hinzufügen\".", "No mods yet. Click PLAY or \"+ Add mods\"."));
            list.Controls.AddRange(mods.Select(m => (Control)InstalledRow(manager, m)).ToArray());
        }

        private async Task ShowSearch()
        {
            adding = true;
            int id = ++request;
            Clear(L.T("Mods werden gesucht ...", "Searching mods ..."));
            List<ModHit> hits;
            try
            {
                hits = await ModManager.Search(search.Text.Trim());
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
            Clear(hits.Count == 0 ? L.T("Nichts gefunden für Minecraft ", "Nothing found for Minecraft ") + Installer.Game + "." : null);
            list.Controls.AddRange(hits.Select(h => (Control)HitRow(h)).ToArray());
        }

        private static Panel Row(string title, string info, Bitmap icon, out PictureBox picture)
        {
            var row = new Panel { BackColor = Theme.Card, Size = new Size(384, 68), Margin = new Padding(4) };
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

            var toggle = new Switch { On = mod.Enabled, Location = new Point(292, 24) };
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

        private Panel HitRow(ModHit hit)
        {
            PictureBox picture;
            Panel row = Row(hit.Title, hit.Description, null, out picture);
            LoadPicture(hit.IconUrl, picture);
            Button install = Theme.Button(L.T("Installieren", "Install"), Theme.Accent, 280, 18, 94, 32);
            install.Font = new Font("Segoe UI", 9F, FontStyle.Bold);
            install.Click += async (s, e) =>
            {
                install.Enabled = false;
                install.Text = L.T("Lädt ...", "Loading ...");
                status(hit.Title + L.T(" wird installiert ...", " is being installed ..."));
                try
                {
                    await Manager().Install(hit.ProjectId);
                    install.Text = L.T("Fertig", "Done");
                    install.BackColor = Theme.DarkAccent;
                    status(hit.Title + L.T(" ist installiert. Gilt ab dem nächsten Start.", " is installed. Applies from the next start."));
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

        private async Task Import()
        {
            using (var dialog = new OpenFileDialog
            {
                Title = L.T("Mods auswählen", "Choose mods"), Filter = "Fabric-Mods (*.jar)|*.jar", Multiselect = true
            })
            {
                if (dialog.ShowDialog(FindForm()) != DialogResult.OK)
                {
                    return;
                }
                string[] files = dialog.FileNames;
                bool ok = Try(() =>
                {
                    foreach (string file in files)
                    {
                        Manager().Import(file);
                    }
                });
                if (ok)
                {
                    status(files.Length == 1 ? L.T("Die Mod wurde hinzugefügt.", "The mod was added.") : files.Length + L.T(" Mods wurden hinzugefügt.", " mods were added."));
                }
            }
            search.Text = "";
            await ShowInstalled();
        }

        private static string Explain(Exception ex)
        {
            return ex is IOException || ex is UnauthorizedAccessException
                ? L.T("Die Datei ist gesperrt. Schließe Minecraft und versuche es noch einmal.", "The file is locked. Close Minecraft and try again.")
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
