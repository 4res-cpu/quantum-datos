package net.quantum.dungeons.classsystem;

import java.util.LinkedHashMap;
import java.util.Map;

/** Las cinco clases. Sus números se pueden ajustar en config/quantumdungeons/classes.json. */
public final class Clases {
    private Clases() {}
    public static class Def {
        public String id, nombre, color, descripcion, activa, definitiva, pasiva;
        public double danio = 1, reduccion = 1, robo = 0, critico = 0.05, curacion = 1, amenaza = 1;
        public int cdActiva = 300, cdDefinitiva = 1800;
        public Def() {}
    }
    public static Map<String, Def> DEFS = new LinkedHashMap<>();
    static Def d(String id, String n, String c, String desc, String act, String def, String pas, double dan, double red, double robo, double crit, double cur, double am, int cda, int cdd) {
        Def x = new Def(); x.id = id; x.nombre = n; x.color = c; x.descripcion = desc; x.activa = act; x.definitiva = def; x.pasiva = pas;
        x.danio = dan; x.reduccion = red; x.robo = robo; x.critico = crit; x.curacion = cur; x.amenaza = am; x.cdActiva = cda; x.cdDefinitiva = cdd; return x;
    }
    /** Ids antiguos → nuevos (migración de perfiles). */
    /** Ids antiguos → clases del RPG. "mago", "tanque", "arquero" y "sanador" vuelven a ser clases propias. */
    public static final Map<String, String> MIGRAR = Map.of("berserker", "asesino", "duelista", "asesino", "canalizador", "mago", "guardian", "tanque", "explorador", "arquero", "vinculo", "sanador");
    public static Map<String, Def> defecto() {
        Map<String, Def> m = new LinkedHashMap<>();
        m.put("tanque", d("tanque", "Tanque", "§7", "Defensa, escudos y control de amenaza.", "Provocar: todos los enemigos cercanos te atacan 6 s", "Bastión: escudo de absorción para todo el grupo", "-35% de daño recibido y triple de amenaza", 0.85, 0.65, 0, 0.05, 1, 3, 240, 1500));
        m.put("asesino", d("asesino", "Asesino", "§c", "Cuerpo a cuerpo, combos y críticos.", "Furia: +60% de daño durante 8 s", "Torbellino: golpe en área enorme a tu alrededor", "Robo de vida 8%, +30% de daño y combos (cada 3 golpes seguidos, crítico)", 1.3, 0.95, 0.08, 0.10, 1, 1.1, 360, 1600));
        m.put("mago", d("mago", "Mago", "§d", "Daño elemental, áreas y control.", "Orbe arcano: proyectil que explota en área", "Meteoro: lluvia de impactos sobre los enemigos", "Tus Pokémon de ataque especial pegan un 20% más", 1.0, 1.0, 0, 0.05, 1, 1, 120, 1500));
        m.put("arquero", d("arquero", "Arquero", "§a", "Distancia, precisión y secretos.", "Lluvia de flechas: golpea a 3 enemigos y los marca", "Disparo perforante: rayo que atraviesa la sala", "25% de crítico, +50% con arco y detecta secretos cercanos", 1.0, 1.0, 0, 0.25, 1, 0.9, 200, 1400));
        m.put("sanador", d("sanador", "Sanador", "§e", "Curación, apoyo y sinergia con los Pokémon.", "Curación: cura al grupo y a sus Pokémon y quita efectos", "Renacer: reanima a todos los fantasmas", "Regeneración del grupo y +25% de daño de los Pokémon aliados", 0.9, 0.9, 0, 0.05, 1.5, 0.8, 300, 2400));
        return m;
    }
}
