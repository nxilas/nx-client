using System;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Linq;
using System.Windows.Forms;

namespace NxLauncher
{
    internal sealed class MainForm : Form
    {
        private static readonly Color Back = Color.FromArgb(14, 9, 11);
        private static readonly Color Card = Color.FromArgb(29, 25, 31);
        private static readonly Color Red = Color.FromArgb(229, 38, 58);
        private static readonly Color Light = Color.FromArgb(244, 240, 241);
        private static readonly Color Muted = Color.FromArgb(171, 160, 164);

        private readonly string minecraft;
        private readonly string game;
        private readonly Button play;
        private readonly Label status;
        private readonly ComboBox memory;

        public MainForm()
        {
            string appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
            minecraft = Path.Combine(appData, ".minecraft");
            game = Path.Combine(appData, ".nxclient");

            Text = "Nx Launcher";
            AutoScaleDimensions = new SizeF(96F, 96F);
            AutoScaleMode = AutoScaleMode.Dpi;
            ClientSize = new Size(560, 340);
            FormBorderStyle = FormBorderStyle.FixedSingle;
            MaximizeBox = false;
            StartPosition = FormStartPosition.CenterScreen;
            BackColor = Back;
            ForeColor = Light;
            Font = new Font("Segoe UI", 10F);
            Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath);

            Controls.Add(new Panel { BackColor = Red, Bounds = new Rectangle(0, 0, 560, 4) });
            var title = new FlowLayoutPanel
            {
                AutoSize = true, WrapContents = false, Location = new Point(30, 22), BackColor = Back
            };
            title.Controls.Add(TitleLabel("NX", Red));
            title.Controls.Add(TitleLabel("CLIENT", Light));
            Controls.Add(title);
            Controls.Add(new Label
            {
                Text = "Minecraft Java 1.21.11", ForeColor = Muted, Bounds = new Rectangle(38, 92, 300, 24)
            });

            Controls.Add(new Label { Text = "Arbeitsspeicher", Bounds = new Rectangle(38, 140, 130, 24) });
            memory = new ComboBox
            {
                DropDownStyle = ComboBoxStyle.DropDownList, FlatStyle = FlatStyle.Flat,
                BackColor = Card, ForeColor = Light, Bounds = new Rectangle(172, 137, 90, 28)
            };
            memory.Items.AddRange(new object[] { "2 GB", "4 GB", "6 GB", "8 GB" });
            memory.SelectedIndex = 1;
            Controls.Add(memory);

            var folder = MakeButton("Ordner öffnen", Card, new Rectangle(392, 134, 130, 34));
            folder.Click += (s, e) =>
            {
                Directory.CreateDirectory(game);
                Process.Start("explorer.exe", "\"" + game + "\"");
            };
            Controls.Add(folder);

            play = MakeButton("SPIELEN", Red, new Rectangle(38, 194, 484, 62));
            play.Font = new Font("Segoe UI", 17F, FontStyle.Bold);
            play.Click += OnPlay;
            Controls.Add(play);

            status = new Label
            {
                Text = "Bereit", ForeColor = Muted, Bounds = new Rectangle(38, 268, 484, 54)
            };
            Controls.Add(status);
        }

        /// <summary>Passt seine Breite selbst an, damit kein Buchstabe umbricht.</summary>
        private static Label TitleLabel(string text, Color color)
        {
            return new Label
            {
                Text = text, ForeColor = color, Font = new Font("Segoe UI", 34F, FontStyle.Bold),
                AutoSize = true, Margin = Padding.Empty
            };
        }

        private static Button MakeButton(string text, Color color, Rectangle bounds)
        {
            var button = new Button
            {
                Text = text, BackColor = color, ForeColor = Light, FlatStyle = FlatStyle.Flat,
                Bounds = bounds, Cursor = Cursors.Hand
            };
            button.FlatAppearance.BorderSize = 0;
            return button;
        }

        private async void OnPlay(object sender, EventArgs e)
        {
            // Ein offener Launcher würde das neue Profil beim Beenden wieder überschreiben.
            if (Process.GetProcessesByName("MinecraftLauncher").Any() || Process.GetProcessesByName("Minecraft").Any())
            {
                status.Text = "Bitte schließe zuerst den Minecraft Launcher und klicke dann noch einmal auf SPIELEN.";
                return;
            }
            play.Enabled = false;
            try
            {
                int gb = int.Parse(memory.Text.Split(' ')[0]);
                await new Installer(minecraft, game).Run(gb, s => status.Text = s);
                status.Text = StartLauncher()
                    ? "Fertig! Klicke im Minecraft Launcher links auf \"Minecraft: Java Edition\", wähle \"Nx Client\" und klicke auf Spielen."
                    : "Fertig! Öffne den Minecraft Launcher, wähle \"Nx Client\" und klicke auf Spielen.";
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
                play.Enabled = true;
            }
        }

        private static bool StartLauncher()
        {
            string programs = Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86);
            string classic = Path.Combine(programs, "Minecraft Launcher", "MinecraftLauncher.exe");
            try
            {
                if (File.Exists(classic))
                {
                    Process.Start(classic);
                }
                else
                {
                    Process.Start("explorer.exe", @"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft");
                }
                return true;
            }
            catch (Exception)
            {
                return false;
            }
        }
    }
}
