package de.nxclient;

/** Alle Funktionen des Clients. fx/fy = Startposition im HUD (0 = links/oben, 1 = rechts/unten). */
public enum Module {
    FPS("FPS", "Bilder pro Sekunde", Category.HUD, true, 0.01, 0.02),
    COORDS("Koordinaten", "Deine Position und Blickrichtung", Category.HUD, true, 0.01, 0.09),
    PING("Ping", "Verbindung zum Server", Category.HUD, true, 0.01, 0.16),
    KEYS("Tastenanzeige", "WASD, Maus und Leertaste", Category.HUD, true, 0.01, 0.45),
    ARMOR("Rüstung", "Rüstung mit Haltbarkeit", Category.HUD, true, 0.99, 0.95),
    POTIONS("Tränke", "Aktive Effekte mit Restzeit", Category.HUD, true, 0.99, 0.35),

    ZOOM("Zoom", "Taste V halten", Category.OPTIK, true),
    FULLBRIGHT("Fullbright", "Alles hell, auch in Höhlen", Category.OPTIK, false),
    TITLE("Startbildschirm", "Nx-Startbildschirm statt Original", Category.OPTIK, true),

    P_TOTEM("Totem-Partikel", "Beim Totem-Pop", Category.PARTICLES, true),
    P_TOTEM_ITEM("Totem-Animation", "Großes Totem auf dem Bildschirm", Category.PARTICLES, true),
    P_ROCKET("Raketen", "Spur und Feuerwerk", Category.PARTICLES, true),
    P_EXPLOSION("Explosionen", "TNT, Kristalle, Windkugeln", Category.PARTICLES, true),
    P_HIT("Treffer", "Crits, Schaden, Schwerthieb", Category.PARTICLES, true),
    P_POTION("Trank-Partikel", "Blasen von Effekten", Category.PARTICLES, true),

    FLY("Fliegen", "2x Leertaste, wie im Kreativmodus", Category.MOVE, false),
    SPEED("Speed", "Doppelt so schnell laufen", Category.MOVE, false),
    JUMP("Hoch springen", "Fast 3 Blöcke hoch", Category.MOVE, false),
    NOFALL("Kein Fallschaden", "Aus jeder Höhe landen", Category.MOVE, false),

    GOD("Unsterblich", "Kein Schaden, wie Kreativ", Category.FIGHT, false),
    REACH("Mehr Reichweite", "3 Blöcke weiter schlagen", Category.FIGHT, false),
    MACE("Mace durch Netze", "Durch Spinnweben schlagen", Category.FIGHT, false),
    BREAK("Schnell abbauen", "5x so schnell", Category.FIGHT, false);

    public enum Category {
        HUD("HUD", false), OPTIK("Optik", false), PARTICLES("Partikel", false), MOVE("Bewegung", true), FIGHT("Kampf", true);

        public final String title;
        /** Wahr bei Cheats, die nur in der eigenen Welt laufen. */
        public final boolean solo;

        Category(String title, boolean solo) {
            this.title = title;
            this.solo = solo;
        }
    }

    public final String title;
    public final String info;
    public final Category category;
    public final double defaultX;
    public final double defaultY;

    public boolean enabled;
    public double x;
    public double y;

    Module(String title, String info, Category category, boolean enabled) {
        this(title, info, category, enabled, 0, 0);
    }

    Module(String title, String info, Category category, boolean enabled, double x, double y) {
        this.title = title;
        this.info = info;
        this.category = category;
        this.enabled = enabled;
        this.defaultX = x;
        this.defaultY = y;
        this.x = x;
        this.y = y;
    }
}
