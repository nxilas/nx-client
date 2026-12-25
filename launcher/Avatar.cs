using System;
using System.Collections;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;
using System.Globalization;
using System.IO;
using System.Linq;
using System.Runtime.InteropServices;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Web.Script.Serialization;

namespace NxLauncher
{
    /// <summary>Die Figur auf der Startseite: eigener Skin mit der Kosmetik, die im Spiel ausgesucht ist.</summary>
    internal sealed class Avatar
    {
        public const int Width = 170;
        public const int Height = 208;

        // Gleiche Listen und Farben wie in Look.java im Spiel.
        private static readonly string[] Colors = { "violet", "red", "blue", "cyan", "green", "gold", "pink", "white", "black", "orange" };
        private static readonly int[] Rgb =
        {
            0x8E62BD, 0xBD4240, 0x4A7AB5, 0x58B0B8, 0x5B964F, 0xE0B24A, 0xDE8BAB, 0xF0ECE0, 0x35323D, 0xD97B3A
        };
        private static readonly string[] WingShapes = { "butterfly", "fairy", "dragon", "angel", "crystal", "leaf", "phoenix", "tech" };
        private static readonly string[] Cloths = { "felt", "metal", "fur", "knit" };

        private readonly Texture wingAtlas = ToTexture(Images.Embedded("wings.png"));
        private readonly Texture cloth = ToTexture(Images.Embedded("cloth.png"));
        private readonly Texture auraCircle = ToTexture(Images.Embedded("auracircle.png"));
        private readonly Texture auraParts = ToTexture(Images.Embedded("auraparts.png"));
        private readonly Dictionary<string, HatBox[]> hats = ReadHats();

        private Texture skin;
        private Texture cape;
        private bool slim;
        private string wings = "";
        private string hat = "";
        private string aura = "";
        private DateTime lastRequest = DateTime.MinValue;

        public Avatar()
        {
            skin = DefaultSkin();
        }

        private static Texture DefaultSkin()
        {
            return ToTexture(Images.Load(Images.BuiltIn("skins")[0].Data));
        }

        /// <summary>Liest Skin und Kosmetik aus dem Spielordner. Fehlt etwas, bleibt es einfach weg.</summary>
        public string Name = "";

        public void Load(string gameDir)
        {
            string found = PlayerName(gameDir);
            if (found != null)
            {
                Name = found;
            }
            try
            {
                LoadSkin(gameDir);
            }
            catch (Exception)
            {
                skin = DefaultSkin();
                slim = false;
            }
            try
            {
                LoadCosmetics(gameDir);
            }
            catch (Exception)
            {
                // Datei wird vielleicht gerade vom Spiel geschrieben, beim nächsten Mal klappt es.
            }
        }

        private void LoadSkin(string gameDir)
        {
            // Ein frisch ausgesuchter Skin zählt mehr als der vom Konto.
            foreach (string name in new[] { "nx-skin", "nx-player-skin" })
            {
                string file = Path.Combine(gameDir, name + ".png");
                if (File.Exists(file))
                {
                    string variant = Path.Combine(gameDir, name + ".txt");
                    Texture loaded = ToTexture(Images.Load(File.ReadAllBytes(file)));
                    if (loaded.Width != loaded.Height && loaded.Width != loaded.Height * 2)
                    {
                        continue;
                    }
                    skin = loaded;
                    slim = File.Exists(variant) && File.ReadAllText(variant).Trim() == "slim";
                    return;
                }
            }
            skin = DefaultSkin();
            slim = false;
        }

        private void LoadCosmetics(string gameDir)
        {
            string file = Path.Combine(gameDir, "config", "nxcosmetics.json");
            Dictionary<string, object> config = File.Exists(file)
                ? new JavaScriptSerializer().Deserialize<Dictionary<string, object>>(File.ReadAllText(file)) : null;
            config = config ?? new Dictionary<string, object>();
            wings = Text(config, "wings");
            hat = Text(config, "hat");
            aura = Text(config, "aura");
            string id = Text(config, "cape");
            byte[] image = null;
            if (id == "custom")
            {
                string own = Path.Combine(gameDir, "nx-cape.png");
                image = File.Exists(own) ? File.ReadAllBytes(own) : null;
            }
            else if (id != "")
            {
                Images.Entry entry = Images.BuiltIn("capes").FirstOrDefault(e => e.Id == id);
                image = entry == null ? null : entry.Data;
            }
            cape = image == null ? null : ToTexture(Images.Load(image));
        }

        private static string Text(Dictionary<string, object> values, string key)
        {
            object value;
            return values.TryGetValue(key, out value) ? value as string ?? "" : "";
        }

        /// <summary>Holt den Skin vom Minecraft-Konto. Dafür reicht der Spielername, ohne Anmeldung.</summary>
        public async Task<bool> Refresh(string gameDir)
        {
            if (DateTime.Now - lastRequest < TimeSpan.FromMinutes(2))
            {
                return false;
            }
            string player = PlayerName(gameDir);
            if (player == null)
            {
                return false;
            }
            lastRequest = DateTime.Now;
            try
            {
                var json = new JavaScriptSerializer();
                var account = json.Deserialize<Dictionary<string, object>>(
                    await Installer.Http.GetStringAsync("https://api.mojang.com/users/profiles/minecraft/" + player));
                string id = account["id"] as string ?? "";
                if (!Regex.IsMatch(id, "^[0-9a-f]{32}$"))
                {
                    return false;
                }
                var profile = json.Deserialize<Dictionary<string, object>>(
                    await Installer.Http.GetStringAsync("https://sessionserver.mojang.com/session/minecraft/profile/" + id));
                foreach (object item in (IEnumerable)profile["properties"])
                {
                    var property = (Dictionary<string, object>)item;
                    if (property["name"] as string != "textures")
                    {
                        continue;
                    }
                    string text = Encoding.UTF8.GetString(Convert.FromBase64String((string)property["value"]));
                    var textures = (Dictionary<string, object>)json.Deserialize<Dictionary<string, object>>(text)["textures"];
                    object found;
                    if (!textures.TryGetValue("SKIN", out found))
                    {
                        return false;
                    }
                    var info = (Dictionary<string, object>)found;
                    var address = new Uri((string)info["url"]);
                    if (address.Host != "textures.minecraft.net")
                    {
                        return false;
                    }
                    byte[] data = await Installer.Http.GetByteArrayAsync("https://" + address.Host + address.AbsolutePath);
                    ToTexture(Images.Load(data));
                    object metadata;
                    bool thin = info.TryGetValue("metadata", out metadata)
                        && Text((Dictionary<string, object>)metadata, "model") == "slim";
                    File.WriteAllBytes(Path.Combine(gameDir, "nx-player-skin.png"), data);
                    File.WriteAllText(Path.Combine(gameDir, "nx-player-skin.txt"), thin ? "slim" : "classic");
                    return true;
                }
            }
            catch (Exception)
            {
                // Ohne Internet bleibt der zuletzt geladene Skin.
            }
            return false;
        }

        /// <summary>Der Name steht in nx-player.txt (schreibt das Spiel) oder im letzten Spielprotokoll.</summary>
        private static string PlayerName(string gameDir)
        {
            try
            {
                string file = Path.Combine(gameDir, "nx-player.txt");
                if (File.Exists(file))
                {
                    string name = File.ReadAllText(file).Trim();
                    if (Regex.IsMatch(name, "^[A-Za-z0-9_]{1,16}$"))
                    {
                        return name;
                    }
                }
                string log = Path.Combine(gameDir, "logs", "latest.log");
                if (File.Exists(log))
                {
                    using (var stream = new FileStream(log, FileMode.Open, FileAccess.Read, FileShare.ReadWrite | FileShare.Delete))
                    using (var reader = new StreamReader(stream))
                    {
                        string line;
                        for (int i = 0; i < 400 && (line = reader.ReadLine()) != null; i++)
                        {
                            Match match = Regex.Match(line, "Setting user: ([A-Za-z0-9_]{1,16})");
                            if (match.Success)
                            {
                                return match.Groups[1].Value;
                            }
                        }
                    }
                }
            }
            catch (Exception)
            {
                // Dann eben ohne eigenen Skin.
            }
            return null;
        }

        /// <summary>Zeichnet die Figur in das Bild. time zählt 20 Schritte pro Sekunde, wie im Spiel.</summary>
        public readonly FigurePose Pose = new FigurePose();

        public void Render(Bitmap target, float time)
        {
            // Größeres Bild = schärfere Figur, die Aufteilung bleibt gleich.
            float zoom = target.Width / (float)Width;
            var mesh = new FigureMesh(target.Width, target.Height, Pose.Yaw, 0.06F, 62F * zoom, 85F * zoom, 99F * zoom);
            FigureParts.Skin(mesh, skin, slim, Pose);
            if (cape != null)
            {
                FigureParts.Cape(mesh, cape, time);
            }
            int shape = Array.IndexOf(WingShapes, Shape(wings));
            int color = Array.IndexOf(Colors, wings.Substring(wings.IndexOf('_') + 1));
            if (shape >= 0 && color >= 0)
            {
                // Pro Form gibt es fünf Farben, die Reihe beginnt bei jeder Form drei Farben weiter.
                int place = (color - shape * 3 % 10 + 10) % 10;
                if (place < 5)
                {
                    FigureParts.Wings(mesh, wingAtlas, shape * 5 + place, Shape(wings) == "tech", time);
                }
            }
            HatBox[] boxes;
            if (hats.TryGetValue(Shape(hat), out boxes))
            {
                FigureParts.Head(mesh, Pose);
                FigureParts.Hat(mesh, cloth, boxes, ColorOf(hat));
                mesh.Straight();
            }
            if (Shape(aura) == "feet")
            {
                FigureAura.Circle(mesh, auraCircle, aura.EndsWith("_black", StringComparison.Ordinal) ? 0x5C5866 : ColorOf(aura), time);
            }
            else if (aura != "")
            {
                FigureAura.Draw(mesh, auraParts, Shape(aura), aura.EndsWith("_black", StringComparison.Ordinal) ? 0x5C5866 : ColorOf(aura), time);
            }
            BitmapData data = target.LockBits(new Rectangle(0, 0, target.Width, target.Height), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
            try
            {
                Marshal.Copy(mesh.Pixels, 0, data.Scan0, mesh.Pixels.Length);
            }
            finally
            {
                target.UnlockBits(data);
            }
        }

        /// <summary>Nur für den Test beim Bauen: zeichnet jede Form einmal.</summary>
        public void Check()
        {
            using (Bitmap image = NewImage())
            {
                foreach (string name in WingShapes)
                {
                    wings = name + "_" + Colors[Array.IndexOf(WingShapes, name) * 3 % 10];
                    Render(image, 10F);
                }
                wings = "";
                foreach (string name in hats.Keys.ToList())
                {
                    hat = name + "_red";
                    Render(image, 20F);
                }
                hat = "";
                foreach (string name in new[] { "orbit", "helix", "feet", "rain", "cloud", "sparks", "crown", "double" })
                {
                    aura = name + "_blue";
                    Render(image, 137F);
                }
                foreach (string name in new[] { "hearts", "flames", "snow", "petals", "sparkle" })
                {
                    aura = name;
                    Render(image, 137F);
                }
                aura = "";
                if (hats.Count != 10)
                {
                    throw new InvalidDataException("Hüte fehlen: " + hats.Count);
                }
            }
        }

        public static Bitmap NewImage(float zoom = 1F)
        {
            return new Bitmap((int)(Width * zoom), (int)(Height * zoom), PixelFormat.Format32bppArgb);
        }

        /// <summary>Höhe der Füße im Bild.</summary>
        public const int Feet = 192;

        /// <summary>Oberkante der Figur im Bild, je nach Hut und Aura.</summary>
        public int Top
        {
            get
            {
                string shape = Shape(aura);
                return shape == "cloud" || shape == "rain" ? 0 : hat != "" || shape == "crown" ? 38 : 66;
            }
        }

        private static string Shape(string id)
        {
            int cut = id.IndexOf('_');
            return cut < 0 ? id : id.Substring(0, cut);
        }

        private static int ColorOf(string id)
        {
            int index = Array.IndexOf(Colors, id.Substring(id.IndexOf('_') + 1));
            return index < 0 ? 0xFFFFFF : Rgb[index];
        }

        private static Texture ToTexture(Bitmap image)
        {
            using (image)
            {
                var texture = new Texture { Width = image.Width, Height = image.Height, Data = new int[image.Width * image.Height] };
                BitmapData data = image.LockBits(new Rectangle(0, 0, image.Width, image.Height), ImageLockMode.ReadOnly, PixelFormat.Format32bppArgb);
                try
                {
                    Marshal.Copy(data.Scan0, texture.Data, 0, texture.Data.Length);
                }
                finally
                {
                    image.UnlockBits(data);
                }
                return texture;
            }
        }

        /// <summary>Gleiches Format wie im Spiel: Farbe, Stoff, Maße und acht Ecken.</summary>
        private static Dictionary<string, HatBox[]> ReadHats()
        {
            var result = new Dictionary<string, HatBox[]>();
            var boxes = new List<HatBox>();
            string current = null;
            foreach (string line in Images.EmbeddedText("hats.txt").Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries))
            {
                string[] p = line.Trim().Split(' ');
                if (p.Length == 1)
                {
                    if (current != null)
                    {
                        result[current] = boxes.ToArray();
                    }
                    current = p[0];
                    boxes = new List<HatBox>();
                    continue;
                }
                var box = new HatBox
                {
                    UsesColor = p[0][0] == 'c',
                    Factor = p[0].StartsWith("c*", StringComparison.Ordinal) ? Number(p[0].Substring(2)) : 1F,
                    Fixed = p[0][0] == '#' ? FigureMesh.Rgb(int.Parse(p[0].Substring(1), NumberStyles.HexNumber, CultureInfo.InvariantCulture)) : 0,
                    Cloth = Math.Max(0, Array.IndexOf(Cloths, p[1])),
                    W = Number(p[2]),
                    H = Number(p[3]),
                    D = Number(p[4]),
                    P = p.Skip(5).Take(24).Select(Number).ToArray()
                };
                boxes.Add(box);
            }
            if (current != null)
            {
                result[current] = boxes.ToArray();
            }
            return result;
        }

        private static float Number(string text)
        {
            return float.Parse(text, NumberStyles.Float, CultureInfo.InvariantCulture);
        }
    }
}
