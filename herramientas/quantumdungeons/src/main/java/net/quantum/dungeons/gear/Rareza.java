package net.quantum.dungeons.gear;

/** Rarezas del equipo de mazmorra. El peso decide lo fácil que es que salga en el botín. */
public enum Rareza {
    COMUN("comun", "Común", "§f", 600, 1.00, 4, 0xC8C8C8),
    POCO_COMUN("poco_comun", "Poco común", "§a", 280, 1.25, 8, 0x55FF55),
    RARO("raro", "Raro", "§9", 120, 1.55, 16, 0x5555FF),
    EPICO("epico", "Épico", "§5", 40, 1.90, 32, 0xAA00AA),
    LEGENDARIO("legendario", "Legendario", "§6", 12, 2.35, 64, 0xFFAA00),
    MITICO("mitico", "Mítico", "§d", 3, 2.90, 128, 0xFF55FF);

    public final String id, nombre, color;
    public final int peso, esencia, rgb;
    public final double mult;
    Rareza(String id, String nombre, String color, int peso, double mult, int esencia, int rgb) {
        this.id = id; this.nombre = nombre; this.color = color; this.peso = peso; this.mult = mult; this.esencia = esencia; this.rgb = rgb;
    }
    public static Rareza de(String id) {
        if (id != null) for (Rareza r : values()) if (r.id.equalsIgnoreCase(id) || r.name().equalsIgnoreCase(id)) return r;
        return COMUN;
    }
    public boolean almenos(Rareza o) { return ordinal() >= o.ordinal(); }
    public String etiqueta() { return color + "§l" + nombre.toUpperCase(java.util.Locale.ROOT); }
}
