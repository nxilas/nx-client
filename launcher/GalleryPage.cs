using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Text;
using System.Web.Script.Serialization;
using System.Windows.Forms;

namespace NxLauncher
{
    /// <summary>Gemeinsame Seite für Capes und Skins: fertige und eigene Bilder als Kacheln.</summary>
    internal abstract class GalleryPage : Panel
    {
        protected readonly Func<string> GameDir;
        protected readonly Action<string> Status;
        private readonly string ownFolder;
        public readonly Stretch Stretch = new Stretch();
        private readonly FlowLayoutPanel list;

        protected GalleryPage(string title, string hint, string ownFolder, Func<string> gameDir, Action<string> status)
        {
            GameDir = gameDir;
            Status = status;
            this.ownFolder = ownFolder;
            BackColor = Theme.Back;
            Controls.Add(Theme.Text(title, Theme.Light, 22F, true, 24, 14, 300, 48));
            Controls.Add(Theme.Text(hint, Theme.Muted, 10F, false, 28, 62, 780, 24));
            list = new FlowLayoutPanel
            {
                AutoScroll = true, BackColor = Theme.Back, Bounds = new Rectangle(20, 92, 806, 404)
            };
            Theme.DarkScroll(list);
            Controls.Add(list);
            Stretch.Add(list, growX: true, growY: true);
        }

        /// <summary>"capes" oder "skins".</summary>
        protected abstract string Kind { get; }

        /// <summary>Kennung des aktuell ausgesuchten Bildes.</summary>
        protected abstract string Selected { get; }

        protected abstract Bitmap Preview(byte[] data);

        protected abstract byte[] Convert(byte[] data);

        protected abstract void Choose(string id, byte[] data);

        /// <summary>Zusätzliche Kachel am Anfang oder null.</summary>
        protected abstract Control FirstTile();

        public void Reload()
        {
            int scroll = -list.AutoScrollPosition.Y;
            list.SuspendLayout();
            foreach (Control old in list.Controls.Cast<Control>().ToList())
            {
                list.Controls.Remove(old);
                old.Dispose();
            }
            Panel add = Tile("+", L.T("Eigenes Bild", "Own image"), null, false);
            OnClick(add, AddOwn);
            list.Controls.Add(add);
            Control first = FirstTile();
            if (first != null)
            {
                list.Controls.Add(first);
            }
            string selected = Selected;
            if (Directory.Exists(ownFolder))
            {
                foreach (string file in Directory.GetFiles(ownFolder, "*.png").OrderBy(f => f))
                {
                    AddItem("file:" + Path.GetFileName(file), Path.GetFileNameWithoutExtension(file), File.ReadAllBytes(file), selected, file);
                }
            }
            foreach (Images.Entry entry in Images.BuiltIn(Kind))
            {
                AddItem(entry.Id, entry.Title, entry.Data, selected, null);
            }
            list.ResumeLayout();
            list.AutoScrollPosition = new Point(0, scroll);
        }

        private void AddItem(string id, string title, byte[] data, string selected, string file)
        {
            Bitmap preview;
            try
            {
                preview = Preview(data);
            }
            catch (Exception)
            {
                return;
            }
            Panel tile = Tile("", title, preview, id == selected);
            OnClick(tile, () => Try(() =>
            {
                Choose(id, data);
                BeginInvoke(new Action(Reload));
            }));
            if (file != null)
            {
                Button delete = Theme.Button("x", Theme.Card, 106, 4, 24, 24);
                delete.ForeColor = Theme.Muted;
                delete.Click += (s, e) => Try(() =>
                {
                    File.Delete(file);
                    BeginInvoke(new Action(Reload));
                });
                tile.Controls.Add(delete);
                delete.BringToFront();
            }
            list.Controls.Add(tile);
        }

        protected static Panel Tile(string symbol, string title, Bitmap preview, bool selected)
        {
            var tile = new Panel
            {
                BackColor = selected ? Theme.Row : Theme.Card, Size = new Size(134, 176),
                Margin = new Padding(8), Cursor = Cursors.Hand
            };
            if (selected)
            {
                tile.Paint += (s, e) =>
                {
                    using (var pen = new Pen(Theme.Accent, 2F))
                    {
                        e.Graphics.DrawRectangle(pen, 1, 1, tile.Width - 2, tile.Height - 2);
                    }
                };
            }
            if (preview != null)
            {
                tile.Controls.Add(new PictureBox { Image = preview, Bounds = new Rectangle(27, 10, 80, 128) });
            }
            else
            {
                Label sign = Theme.Text(symbol, Theme.Accent, 34F, true, 0, 40, 134, 70);
                sign.TextAlign = ContentAlignment.MiddleCenter;
                tile.Controls.Add(sign);
            }
            Label name = Theme.Text(title, Theme.Light, 10F, selected, 4, 146, 126, 22);
            name.TextAlign = ContentAlignment.MiddleCenter;
            name.AutoEllipsis = true;
            name.UseMnemonic = false;
            tile.Controls.Add(name);
            return tile;
        }

        protected static void OnClick(Panel tile, Action action)
        {
            tile.Click += (s, e) => action();
            foreach (Control child in tile.Controls)
            {
                child.Click += (s, e) => action();
            }
        }

        private void AddOwn()
        {
            using (var dialog = new OpenFileDialog
            {
                Title = L.T("Bild auswählen", "Choose an image"),
                Filter = L.T("Bilder", "Images") + "|*.png;*.jpg;*.jpeg;*.bmp;*.gif", Multiselect = true
            })
            {
                if (dialog.ShowDialog(FindForm()) != DialogResult.OK)
                {
                    return;
                }
                foreach (string file in dialog.FileNames)
                {
                    string source = file;
                    Try(() =>
                    {
                        byte[] data = Convert(File.ReadAllBytes(source));
                        Directory.CreateDirectory(ownFolder);
                        File.WriteAllBytes(Path.Combine(ownFolder, Path.GetFileNameWithoutExtension(source) + ".png"), data);
                        Status(L.T("Hinzugefügt. Klicke das Bild an, um es zu tragen.", "Added. Click the image to wear it."));
                    });
                }
            }
            Reload();
        }

        protected bool Try(Action action)
        {
            try
            {
                action();
                return true;
            }
            catch (Exception ex)
            {
                // Für Bilder meldet Windows bei kaputten Dateien nur "Nicht genügend Speicher" oder Ähnliches.
                Status(ex is InvalidDataException || ex is IOException ? ex.Message
                    : L.T("Das Bild kann nicht gelesen werden.", "The image cannot be read."));
                return false;
            }
        }
    }

    internal sealed class CapesPage : GalleryPage
    {
        private const string SharedPage = "https://github.com/nxilas/nx-client/upload/main/shared";
        private readonly Settings settings;
        private readonly Action save;

        public CapesPage(string dataFolder, Settings settings, Action save, Func<string> gameDir, Action<string> status)
            : base("Capes", L.T("Klicke ein Cape an. Du trägst es ab dem nächsten Spielstart.", "Click a cape. You wear it from the next game start."),
                Path.Combine(dataFolder, "capes"), gameDir, status)
        {
            this.settings = settings;
            this.save = save;
            Button share = Theme.Button(L.T("Für Freunde hochladen", "Upload for friends"), Theme.Accent, 604, 20, 200, 36);
            share.Click += (s, e) => Share();
            Controls.Add(share);
            Stretch.Add(share, moveX: true);
        }

        protected override string Kind
        {
            get { return "capes"; }
        }

        private string ConfigFile
        {
            get { return Path.Combine(GameDir(), "config", "nxcosmetics.json"); }
        }

        private Dictionary<string, object> Read()
        {
            try
            {
                if (File.Exists(ConfigFile))
                {
                    return new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(File.ReadAllText(ConfigFile))
                        ?? new Dictionary<string, object>();
                }
            }
            catch (Exception)
            {
                // Kaputte Datei wird beim Speichern ersetzt.
            }
            return new Dictionary<string, object>();
        }

        protected override string Selected
        {
            get
            {
                object cape;
                string id = Read().TryGetValue("cape", out cape) ? cape as string : "";
                return id == "custom" ? settings.CustomCape : id;
            }
        }

        protected override Bitmap Preview(byte[] data)
        {
            return Images.CapePreview(data);
        }

        protected override byte[] Convert(byte[] data)
        {
            return Images.MakeCape(data);
        }

        protected override Control FirstTile()
        {
            Panel none = Tile("–", L.T("Kein Cape", "No cape"), null, string.IsNullOrEmpty(Selected));
            OnClick(none, () => Try(() =>
            {
                Choose("", null);
                BeginInvoke(new Action(Reload));
            }));
            return none;
        }

        protected override void Choose(string id, byte[] data)
        {
            bool custom = id.StartsWith("file:", StringComparison.Ordinal);
            if (custom)
            {
                Directory.CreateDirectory(GameDir());
                File.WriteAllBytes(Path.Combine(GameDir(), "nx-cape.png"), data);
                settings.CustomCape = id;
                save();
            }
            Dictionary<string, object> config = Read();
            config["cape"] = custom ? "custom" : id;
            Directory.CreateDirectory(Path.GetDirectoryName(ConfigFile));
            File.WriteAllText(ConfigFile, new JavaScriptSerializer().Serialize(config), new UTF8Encoding(false));
            Status(id == "" ? L.T("Du trägst kein Cape mehr.", "You no longer wear a cape.")
                : L.T("Cape ausgesucht. Du trägst es ab dem nächsten Start.", "Cape chosen. You wear it from the next start."));
        }

        private void Share()
        {
            string folder = Path.Combine(GameDir(), "nx-freigabe");
            if (!Directory.Exists(folder) || Directory.GetFiles(folder).Length == 0)
            {
                Status(L.T("Klicke zuerst im Spiel unter Kosmetik auf \"Freigeben\".", "First click \"Share\" under Cosmetics in the game."));
                return;
            }
            Process.Start("explorer.exe", "\"" + folder + "\"");
            Process.Start(SharedPage);
            Status(L.T("Ziehe die Dateien aus dem Ordner in den Browser und klicke auf \"Commit changes\". Danach kann sie jeder sehen.",
                "Drag the files from the folder into the browser and click \"Commit changes\". Everyone can see them afterwards."));
        }
    }

    internal sealed class SkinsPage : GalleryPage
    {
        private readonly CheckBox slim;
        private string chosen = "";

        public SkinsPage(string dataFolder, Func<string> gameDir, Action<string> status)
            : base("Skins", L.T("Klicke einen Skin an. Beim nächsten Spielstart wird er bei deinem Minecraft-Konto gesetzt.",
                "Click a skin. It is set on your Minecraft account at the next game start."),
                Path.Combine(dataFolder, "skins"), gameDir, status)
        {
            slim = new CheckBox
            {
                Text = L.T("Schmale Arme (Slim)", "Slim arms"), ForeColor = Theme.Light, BackColor = Theme.Back,
                Bounds = new Rectangle(620, 24, 190, 28)
            };
            slim.CheckedChanged += (s, e) => Reload();
            Controls.Add(slim);
            Stretch.Add(slim, moveX: true);
        }

        protected override string Kind
        {
            get { return "skins"; }
        }

        protected override string Selected
        {
            get { return chosen; }
        }

        protected override Bitmap Preview(byte[] data)
        {
            return Images.SkinPreview(data, slim.Checked);
        }

        protected override byte[] Convert(byte[] data)
        {
            return Images.CheckSkin(data);
        }

        protected override Control FirstTile()
        {
            return null;
        }

        protected override void Choose(string id, byte[] data)
        {
            Directory.CreateDirectory(GameDir());
            File.WriteAllText(Path.Combine(GameDir(), "nx-skin.txt"), slim.Checked ? "slim" : "classic");
            File.WriteAllBytes(Path.Combine(GameDir(), "nx-skin.png"), data);
            chosen = id;
            Status(L.T("Skin ausgesucht. Er wird beim nächsten Spielstart gesetzt.", "Skin chosen. It is set at the next game start."));
        }
    }
}
