package de.nxclient;

/** Alle Funktionen des Clients. fx/fy = Startposition im HUD (0 = links/oben, 1 = rechts/unten). */
public enum Module {
    FPS("FPS", "Bilder pro Sekunde",
            "FPS", "Frames per second", Category.HUD, true, 0.01, 0.02),
    COORDS("Koordinaten", "Deine Position und Blickrichtung",
            "Coordinates", "Your position and direction", Category.HUD, true, 0.01, 0.09),
    PING("Ping", "Verbindung zum Server",
            "Ping", "Connection to the server", Category.HUD, true, 0.01, 0.16),
    KEYS("Tastenanzeige", "WASD, Maus und Leertaste",
            "Keystrokes", "WASD, mouse and space", Category.HUD, true, 0.01, 0.45),
    ARMOR("Rüstung", "Rüstung mit Haltbarkeit",
            "Armor", "Armor with durability", Category.HUD, true, 0.99, 0.8),
    POTIONS("Effekt-Zeiten", "Restzeit unter den Effekt-Bildern",
            "Effect times", "Time left below the effect icons", Category.HUD, true, 0.99, 0.35),
    TOTEMS("Totem-Zähler", "Wie viele Totems du noch hast",
            "Totem counter", "How many totems you have left", Category.HUD, true, 0.5, 0.75),
    MUSIC("Musik", "Dein Lied im Spiel",
            "Music", "Your song in the game", Category.HUD, true, 0.99, 0.98),
    INVENTORY("Inventar", "Dein Inventar auf dem Bildschirm",
            "Inventory", "Your inventory on the screen", Category.HUD, false, 0.99, 0.82),

    ZOOM("Zoom", "Taste halten",
            "Zoom", "Hold the key", Category.OPTIK, true),
    FULLBRIGHT("Fullbright", "Alles hell, auch in Höhlen",
            "Fullbright", "Everything bright, even caves", Category.OPTIK, false),
    TITLE("Startbildschirm", "Nx-Startbildschirm statt Original",
            "Title screen", "Nx title screen", Category.OPTIK, true),
    NO_SHAKE("Kein Wackeln", "Bild bleibt ruhig bei Schaden",
            "No shaking", "Steady view when hurt", Category.OPTIK, true),
    LOW_FIRE("Low Fire", "Feuer nur unten im Bild",
            "Low fire", "Fire only at the bottom", Category.OPTIK, true),
    HITBOX("Mace-Hitboxen", "Wenn ein Mace in der Hotbar ist",
            "Mace hitboxes", "When a mace is in your hotbar", Category.OPTIK, true),
    CROSSHAIR("Eigenes Fadenkreuz", "Aussuchen und selber malen",
            "Custom crosshair", "Pick one or draw your own", Category.OPTIK, false),
    DANCE("Tänze", "Taste öffnet die Auswahl",
            "Dances", "The key opens the selection", Category.OPTIK, true),
    SHULKER("Shulker-Vorschau", "Inhalt sehen beim Draufzeigen",
            "Shulker preview", "See the contents on hover", Category.OPTIK, true),
    CHUNKS("Chunk-Grenzen", "Grenzen der Chunks, Farbe wählbar",
            "Chunk borders", "Edges of the chunks, pick the color", Category.OPTIK, false),
    HITBOXES("Hitboxen", "Hitboxen aller Spieler, Farbe wählbar",
            "Hitboxes", "Hitboxes of all players, pick the color", Category.OPTIK, false),
    HEARTS("Leben über Kopf", "Lebenspunkte anderer Spieler anzeigen",
            "Health above head", "Show other players' health", Category.OPTIK, false),
    SMALL_ITEMS("Kleine Items", "Item in der Hand kleiner", "Small items", "Smaller held item", Category.OPTIK, false),

    P_TOTEM("Totem-Partikel", "Beim Totem-Pop",
            "Totem particles", "When a totem pops", Category.PARTICLES, true),
    P_TOTEM_ITEM("Totem-Animation", "Großes Totem auf dem Bildschirm",
            "Totem animation", "Big totem on your screen", Category.PARTICLES, true),
    P_ROCKET("Raketen", "Spur und Feuerwerk",
            "Rockets", "Trail and fireworks", Category.PARTICLES, true),
    P_EXPLOSION("Explosionen", "TNT, Kristalle, Windkugeln",
            "Explosions", "TNT, crystals, wind charges", Category.PARTICLES, true),
    P_HIT("Treffer", "Crits, Schaden, Schwerthieb",
            "Hits", "Crits, damage, sweeping", Category.PARTICLES, true),
    P_POTION("Trank-Partikel", "Blasen von Effekten",
            "Potion particles", "Effect bubbles", Category.PARTICLES, true),

    FLY("Fliegen", "2x Leertaste, wie im Kreativmodus",
            "Fly", "Double-tap space, like creative", Category.MOVE, false),
    SPEED("Speed", "Doppelt so schnell laufen",
            "Speed", "Run twice as fast", Category.MOVE, false),
    JUMP("Hoch springen", "Fast 3 Blöcke hoch",
            "High jump", "Almost 3 blocks high", Category.MOVE, false),
    NOFALL("Kein Fallschaden", "Aus jeder Höhe landen",
            "No fall damage", "Land from any height", Category.MOVE, false),

    GOD("Unsterblich", "Kein Schaden, wie Kreativ",
            "Invincible", "No damage, like creative", Category.FIGHT, false),
    REACH("Mehr Reichweite", "3 Blöcke weiter schlagen",
            "More reach", "Hit 3 blocks further", Category.FIGHT, false),
    MACE("Mace durch Netze", "Durch Spinnweben schlagen",
            "Mace through webs", "Hit through cobwebs", Category.FIGHT, false),
    BREAK("Schnell abbauen", "5x so schnell",
            "Fast mining", "5x as fast", Category.FIGHT, false),

    HOPPER("Schnelle Trichter", "Tempo rechts einstellen",
            "Fast hoppers", "Set the speed on the right", Category.WORLD, false),

    GROWTH("Wachstum", "Pflanzen in der Liste rechts", "Growth", "Plants in the list on the right", Category.WORLD, false),

    BLOCKS("Blöcke umfärben", "Blöcke aus der Liste einfärben", "Recolor blocks", "Recolor the blocks from the list", Category.OPTIK, false);

    public enum Category {
        HUD("HUD", "HUD", false), OPTIK("Optik", "Visuals", false), PARTICLES("Partikel", "Particles", false),
        MOVE("Bewegung", "Movement", true), FIGHT("Kampf", "Combat", true),
        WORLD("Welt", "World", true);

        private final String de;
        private final String en;
        /** Wahr bei Cheats, die nur in der eigenen Welt laufen. */
        public final boolean solo;

        Category(String de, String en, boolean solo) {
            this.de = de;
            this.en = en;
            this.solo = solo;
        }

        public String title() {
            return Lang.t(de, en);
        }
    }

    private final String title;
    private final String info;
    private final String titleEn;
    private final String infoEn;
    public final Category category;
    public final double defaultX;
    public final double defaultY;

    public boolean enabled;
    public double x;
    public double y;

    Module(String title, String info, String titleEn, String infoEn, Category category, boolean enabled) {
        this(title, info, titleEn, infoEn, category, enabled, 0, 0);
    }

    Module(String title, String info, String titleEn, String infoEn, Category category, boolean enabled, double x, double y) {
        this.title = title;
        this.info = info;
        this.titleEn = titleEn;
        this.infoEn = infoEn;
        this.category = category;
        this.enabled = enabled;
        this.defaultX = x;
        this.defaultY = y;
        this.x = x;
        this.y = y;
    }

    public String title() {
        return Lang.t(title, titleEn);
    }

    public String info() {
        return Lang.t(info, infoEn);
    }
}
