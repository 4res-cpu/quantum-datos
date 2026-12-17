package net.quantum.dungeons.gear;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.quantum.dungeons.core.Cfg;

import java.util.*;

/**
 * Catálogo del equipo de la alpha (Entrada a F3). Se escribe en config/quantumdungeons/equipo.json
 * y se puede ajustar ahí sin recompilar. Cada definición es una "plantilla": la pieza que recibe
 * el jugador tira sus estadísticas dentro de los rangos (ver Pieza).
 */
public final class Catalogo {
    private Catalogo() {}

    public static final List<String> ARMAS = List.of("espada", "daga", "hacha", "martillo", "lanza", "arco", "ballesta", "baculo", "guantelete");
    public static final List<String> PIEZAS = List.of("casco", "pechera", "grebas", "botas");
    public static final List<String> PISOS = List.of("inicio", "f1", "f2", "f3");
    public static final List<String> RANURAS = List.of("arma", "secundaria", "casco", "pechera", "grebas", "botas", "accesorio1", "accesorio2", "reliquia", "orbe");

    public static class Def {
        public String id, nombre, tipo, clase = "", rareza = "comun", set = "", piso = "entrada", item = "minecraft:iron_sword";
        public String habilidad = "", efecto = "", evoluciona = "";
        /** Modelo 3D del cliente (id de qd_modelos.json); vacío = modelo del pack por custom_model_data. */
        public String modelo = "";
        /** Habilidad propia del arma (ver gear.Habilidades) y su recarga en ticks. */
        public String habilidadId = "";
        public int cdHabilidad = 0;
        public int nivel = 0, cmd = 0, peso = 10, costoEsencia = 0;
        public double valor = 0;
        public boolean fabricable = true;
        public Map<String, double[]> stats = new LinkedHashMap<>();
        public Map<String, Integer> receta = new LinkedHashMap<>();
        /** Orbes: curación por segundo, radio, duración y recarga en ticks, coste de maná. */
        public double orbeCura, orbeRadio;
        public int orbeDuracion, orbeRecarga, orbeMana;
        public Def() {}
        public Rareza rar() { return Rareza.de(rareza); }
        public boolean equipable() { return !tipo.equals("material") && !tipo.equals("consumible") && !tipo.equals("esencia") && !tipo.equals("talisman"); }
        public boolean armadura() { return PIEZAS.contains(tipo); }
        public boolean arma() { return ARMAS.contains(tipo); }
        public boolean distancia() { return tipo.equals("arco") || tipo.equals("ballesta") || tipo.equals("baculo"); }
        public String ranura() {
            if (arma()) return "arma";
            return switch (tipo) { case "escudo" -> "secundaria"; case "accesorio" -> "accesorio1"; case "casco", "pechera", "grebas", "botas", "reliquia", "orbe" -> tipo; default -> ""; };
        }
        public Item icono() {
            Identifier i = Identifier.tryParse(item);
            Item it = i == null ? Items.PAPER : Registries.ITEM.get(i);
            return it == Items.AIR ? Items.PAPER : it;
        }
        public ItemStack pila() {
            ItemStack s = new ItemStack(icono());
            if (cmd > 0) s.set(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA, new net.minecraft.component.type.CustomModelDataComponent(cmd));
            // solo para mostrar (suelo, cofres, menús): el cliente dibuja el modelo 3D; no es un arma válida (sin uid ni firma)
            if (modelo != null && !modelo.isEmpty()) { var n = new net.minecraft.nbt.NbtCompound(); var q = new net.minecraft.nbt.NbtCompound(); q.putString("m", modelo); n.put("qdv", q); s.set(net.minecraft.component.DataComponentTypes.CUSTOM_DATA, net.minecraft.component.type.NbtComponent.of(n)); }
            return s;
        }
    }
    public static class Bono { public int piezas; public Map<String, Double> stats = new LinkedHashMap<>(); public String efecto = "", texto = ""; }
    public static class SetDef { public String id, nombre, clase = ""; public List<Bono> bonos = new ArrayList<>(); }
    public static class Datos { public int version = 4; public Map<String, Def> objetos = new LinkedHashMap<>(); public Map<String, SetDef> sets = new LinkedHashMap<>(); }

    public static Datos D = new Datos();
    public static Def get(String id) { return id == null ? null : D.objetos.get(id); }

    public static void cargar() {
        Datos def = defecto();
        Datos l = Cfg.leer(Cfg.DIR.resolve("equipo.json"), Datos.class, def);
        if (l == null || l.objetos == null || l.objetos.isEmpty()) { l = def; Cfg.escribir(Cfg.DIR.resolve("equipo.json"), def); }
        else if (l.version < def.version) {
            // catálogo antiguo (armas 2D, armaduras, accesorios, reliquias, orbes): se guarda una copia y se sustituye.
            // Las piezas que ya tienen los jugadores no se borran: las migra gear.Migracion.
            try {
                var ruta = Cfg.DIR.resolve("equipo.json"); var respaldo = ruta.resolveSibling("equipo.pre-rpg.json.bak");
                if (java.nio.file.Files.exists(ruta) && !java.nio.file.Files.exists(respaldo)) java.nio.file.Files.copy(ruta, respaldo);
            } catch (Exception ex) { Cfg.ERRORES.add("copia de equipo.json: " + ex.getMessage()); }
            l = def; Cfg.escribir(Cfg.DIR.resolve("equipo.json"), def);
        }
        for (var e : l.objetos.entrySet()) if (e.getValue().id == null) e.getValue().id = e.getKey();
        D = l;
    }

    // ------------------------------------------------------------------ contenido por defecto
    /**
     * Catálogo RPG (plan maestro del 17-12-2026): solo armas con modelo 3D entregado por Quantum.
     * Las estadísticas son las de rareza Común; la rareza de cada pieza las multiplica (Rareza.mult).
     * "clase" es la afinidad: cualquier clase puede usar cualquier arma, la afinidad da un bono.
     */
    static Datos defecto() {
        Datos d = new Datos();
        d.version = 4;
        // ---- equipo inicial (pack Quantum, custom_model_data)
        w(d, "espada_gladiador", "Espada del Gladiador", "espada", "asesino", "inicio", "minecraft:netherite_sword", 72001, "", "danio_fisico:5-6,prob_critico:0.03-0.05", "corte_gladiador", "Golpe giratorio: daña a todo lo que te rodea.", 200);
        w(d, "baculo_vacio", "Báculo del Vacío", "baculo", "mago", "inicio", "minecraft:blaze_rod", 72002, "", "danio_elemental:5-6,mana:10-15", "esfera_vacio", "Esfera del vacío que atrae a los enemigos.", 280);
        w(d, "lanza_ignea", "Lanza Ígnea", "lanza", "tanque", "inicio", "minecraft:netherite_axe", 72004, "", "danio_fisico:4-5,defensa:2-3", "embestida_ignea", "Embestida que quema a quien atraviesas.", 240);
        w(d, "arco_tormentas", "Arco de Tormentas", "arco", "arquero", "inicio", "minecraft:bow", 72003, "", "danio_fisico:4-5,prob_critico:0.04-0.06", "flecha_tormenta", "Flecha cargada: un rayo salta entre 3 enemigos.", 240);
        w(d, "espada_arbol", "Espada del Árbol", "espada", "sanador", "inicio", "minecraft:golden_hoe", 72005, "", "danio_fisico:3-4,curacion:0.05-0.08", "savia", "Savia: cura al grupo cercano y a sus Pokémon.", 360);
        // ---- F1
        w(d, "gravewake_blade", "Gravewake Blade", "espada", "asesino", "f1", "minecraft:netherite_sword", 0, "gravewake_blade", "danio_fisico:8-10,danio_critico:0.10-0.15", "tumba", "Marca a un enemigo: recibe un 25% más de daño 6 s.", 280);
        w(d, "dreaded_blade", "Dreaded Blade", "espada", "asesino", "f1", "minecraft:netherite_sword", 0, "weapon_dreaded_blade_animated", "danio_fisico:8-10,robo_vida:0.02-0.03", "terror", "Terror: ralentiza a los enemigos cercanos 3 s.", 300);
        w(d, "sable_vigilante", "Sable del Vigilante", "espada", "asesino", "f1", "minecraft:netherite_sword", 72015, "", "danio_fisico:8-9,defensa:1-2", "guardia", "Guardia: recibes un 40% menos de daño 4 s.", 320);
        w(d, "espada_nigromante", "Espada del Nigromante", "espada", "asesino", "f1", "minecraft:netherite_sword", 72013, "", "danio_fisico:7-9,danio_elemental:2-3", "drenaje", "Drena vida a los 3 enemigos más cercanos.", 320);
        w(d, "rimefrost_wand", "Rimefrost Wand", "baculo", "mago", "f1", "minecraft:blaze_rod", 0, "rimefrost_wand", "danio_elemental:8-10,mana:15-20", "escarcha", "Cono de escarcha que congela a los enemigos.", 280);
        w(d, "grimhew_axe", "Grimhew Axe", "hacha", "tanque", "f1", "minecraft:netherite_axe", 0, "grimhew_axe", "danio_fisico:9-11,defensa:3-4,vida:2-3", "hachazo", "Hachazo pesado que aturde 1,5 s.", 280);
        w(d, "nightfall_bow", "Nightfall Bow", "arco", "arquero", "f1", "minecraft:bow", 0, "nightfall_bow", "danio_fisico:7-9,prob_critico:0.05-0.07", "lluvia_noche", "Lluvia de cinco flechas sobre la zona apuntada.", 320);
        // ---- F2
        w(d, "stormfold_katana", "Stormfold Katana", "espada", "asesino", "f2", "minecraft:netherite_sword", 0, "stormfold_katana", "danio_fisico:12-14,velocidad:0.03-0.05", "corte_relampago", "Corte relámpago: avanzas atravesando enemigos.", 240);
        w(d, "death_sword", "Death Sword", "espada", "asesino", "f2", "minecraft:netherite_sword", 0, "death_sword", "danio_fisico:13-15,robo_vida:0.03-0.04", "segador", "Segador: +40% de daño a enemigos con poca vida 6 s.", 360);
        w(d, "daga_ninja", "Daga Ninja", "daga", "asesino", "f2", "minecraft:netherite_sword", 72014, "", "danio_fisico:10-12,prob_critico:0.06-0.08", "sombra", "Sombra: invisible 3 s y tu siguiente golpe es crítico.", 320);
        w(d, "emberheart_fire_staff", "Emberheart Fire Staff", "baculo", "mago", "f2", "minecraft:blaze_rod", 0, "emberheart_fire_staff", "danio_elemental:12-15,mana:20-30", "llamarada", "Bola de fuego que explota al impactar.", 280);
        w(d, "anvilfall_warhammer", "Anvilfall Warhammer", "martillo", "tanque", "f2", "minecraft:netherite_axe", 0, "anvilfall_warhammer", "danio_fisico:14-16,defensa:4-6", "yunque", "Golpe de yunque: onda de choque que derriba.", 320);
        w(d, "boltfeeder_crossbow", "Boltfeeder Crossbow", "ballesta", "arquero", "f2", "minecraft:crossbow", 0, "boltfeeder_crossbow", "danio_fisico:12-14,prob_critico:0.05-0.07", "rafaga", "Ráfaga de cinco virotes rápidos.", 280);
        w(d, "espada_enredaderas", "Espada de Enredaderas", "espada", "sanador", "f2", "minecraft:netherite_sword", 72011, "", "danio_fisico:8-10,curacion:0.10-0.14,regeneracion:0.3-0.5", "raices", "Raíces: inmoviliza enemigos 2 s y cura a los aliados.", 360);
        // ---- F3
        w(d, "frostfang_greatsword", "Frostfang Greatsword", "espada", "asesino", "f3", "minecraft:netherite_sword", 0, "frostfang_greatsword", "danio_fisico:18-21,danio_critico:0.15-0.20", "giro_glacial", "Giro glacial: daño en área y lentitud.", 320);
        w(d, "filo_de_resonancia", "Filo de Resonancia", "espada", "asesino", "f3", "minecraft:netherite_sword", 72010, "", "danio_fisico:17-20,prob_critico:0.06-0.08", "resonar", "Resonancia: tus próximos golpes se repiten al 50% 5 s.", 300);
        w(d, "tidebreaker_trident", "Tidebreaker Trident", "baculo", "mago", "f3", "minecraft:blaze_rod", 0, "tidebreaker_trident", "danio_elemental:18-22,mana:30-40,poder_pokemon:0.05-0.08", "marea", "Marea: ola que empuja a los enemigos y cura al grupo.", 360);
        w(d, "sword_of_daylight", "Sword of Daylight", "espada", "tanque", "f3", "minecraft:netherite_sword", 0, "trollhunters_sword_of_daylight", "danio_fisico:16-19,defensa:6-8,vida:4-6", "amanecer", "Amanecer: escudo de absorción para todo el grupo.", 440);
        w(d, "death_crossbow", "Death Crossbow", "ballesta", "arquero", "f3", "minecraft:crossbow", 0, "death_crossbow", "danio_fisico:18-21,danio_critico:0.12-0.18", "virote_muerte", "Virote de la muerte: atraviesa a todos en línea.", 300);
        // ---- orbe de apoyo físico (afinidad sanador): 20 s, recarga 45 s, radio 8
        Def o = w(d, "orbe_stormcall", "Stormcall Rune Orb", "orbe", "sanador", "inicio", "minecraft:heart_of_the_sea", 0, "stormcall_rune_orb", "curacion:0.04-0.06", "", "Colócalo con G: cura a los jugadores y Pokémon aliados en 8 bloques.", 0);
        o.orbeCura = 1.0; o.orbeRadio = 8; o.orbeDuracion = 400; o.orbeRecarga = 900; o.orbeMana = 0;

        // ---- armaduras 3D (12 conjuntos de 4 piezas). Solo estadísticas y efectos que ya existen.
        // Entrada: sin afinidad. F1-F3: una por clase, con su estadística secundaria (ver armadura()).
        armadura(d, "peasant", "del Campesino", "", "inicio", "vida:2", "", "regeneracion:0.3", "escudo_inicial", "Escudo inicial: tras 30 s sin recibir golpes ganas absorción.");
        armadura(d, "valheim_padded", "Acolchado del Norte", "", "inicio", "defensa:2", "", "vida:2", "espinas", "Espinas: devuelves el 20% del daño cuerpo a cuerpo.");
        armadura(d, "thief", "del Ladrón", "asesino", "f1", "prob_critico:0.03", "", "danio_critico:0.08", "furia_baja", "Furia: +30% de daño con menos del 40% de vida.");
        armadura(d, "templar", "del Templario", "tanque", "f1", "defensa:4", "", "vida:4", "egida", "Égida: un escudo de absorción cada cierto tiempo.");
        armadura(d, "primalist", "del Primalista", "sanador", "f1", "curacion:0.05", "", "regeneracion:0.4", "mana", "Fuente: regeneras el maná un 50% más rápido.");
        armadura(d, "raider", "del Saqueador", "arquero", "f2", "danio_critico:0.08", "", "prob_critico:0.03", "ceniza", "Marca: tus disparos marcan al enemigo 5 s.");
        armadura(d, "legacy_templar", "del Templario Antiguo", "mago", "f2", "danio_elemental:2", "", "mana:20", "eco", "Eco: 15% de que tu habilidad se repita.");
        armadura(d, "kintsugi", "Kintsugi", "asesino", "f2", "robo_vida:0.02", "", "prob_critico:0.04", "filo", "Filo: cada crítico acorta 1 s la recarga de tu habilidad.");
        armadura(d, "juggernaut", "del Coloso", "tanque", "f3", "vida:6", "", "defensa:8", "matagigantes", "Matagigantes: +15% de daño a los jefes.");
        armadura(d, "artillerist", "del Artillero", "arquero", "f3", "danio_critico:0.12", "", "danio_fisico:3", "cazador", "Cazador: +20% de daño a los enemigos élite.");
        armadura(d, "warded_reaver", "del Segador Custodio", "mago", "f3", "danio_elemental:3", "", "reduccion_recarga:0.05", "solar", "Ascuas: tus habilidades queman a los enemigos.");
        armadura(d, "reverent_warplate", "de la Placa Reverente", "sanador", "f3", "curacion:0.08", "", "poder_pokemon:0.06", "orden", "Vínculo: tus Pokémon reciben un 20% menos de daño.");

        // ---- talismanes y artefactos: objetos de colección (sin ranura, estadísticas, efectos ni habilidades)
        t(d, "talisman_01", "Máscara de Hueso", "comun", "inicio");
        t(d, "talisman_02", "Corona de Brasas", "comun", "inicio");
        t(d, "talisman_03", "Cáliz Azur", "poco_comun", "inicio");
        t(d, "talisman_04", "Ídolo de Piedra", "comun", "inicio");
        t(d, "talisman_05", "Orbe del Vacío", "raro", "inicio");
        t(d, "talisman_06", "Farol Esmeralda", "poco_comun", "inicio");
        t(d, "talisman_07", "Altar Carmesí", "poco_comun", "f1");
        t(d, "talisman_08", "Astas del Bosque", "comun", "f1");
        t(d, "talisman_09", "Estrella Abisal", "raro", "f1");
        t(d, "talisman_10", "Máscara Espectral", "raro", "f1");
        t(d, "talisman_11", "Pedestal de Amatista", "poco_comun", "f1");
        t(d, "talisman_12", "Marco del Portal", "epico", "f1");
        t(d, "talisman_13", "Brasero Real", "raro", "f1");
        t(d, "talisman_14", "Campana Musgosa", "poco_comun", "f1");
        t(d, "talisman_15", "Garra de Cobre", "poco_comun", "f2");
        t(d, "talisman_16", "Candelabro Gemelo", "raro", "f2");
        t(d, "talisman_17", "Tótem de Amatista", "epico", "f2");
        t(d, "talisman_18", "Grilletes Olvidados", "raro", "f2");
        t(d, "talisman_19", "Máscara Tribal", "raro", "f2");
        t(d, "talisman_20", "Anillo Sombrío", "epico", "f2");
        t(d, "talisman_21", "Faro de Cristal", "raro", "f2");
        t(d, "talisman_22", "Cetro Abisal", "epico", "f2");
        t(d, "talisman_23", "Altar de Velas", "raro", "f3");
        t(d, "talisman_24", "Medallón Dorado", "legendario", "f3");
        t(d, "talisman_25", "Cristal Violeta", "epico", "f3");
        t(d, "talisman_26", "Pergamino Antiguo", "raro", "f3");
        t(d, "talisman_27", "Lágrima del Vacío", "legendario", "f3");
        t(d, "talisman_28", "Ojo del Abismo", "epico", "f3");
        t(d, "talisman_29", "Mano Musgosa", "raro", "f3");
        t(d, "talisman_30", "Reliquia Atada", "legendario", "f3");

        // ---- esencias (virtuales: viven en el perfil; se ven en el suelo al soltarse)
        e(d, "esencia_espectral", "Esencia Espectral", "f1", "minecraft:echo_shard", "Del Piso 1. Sirve para estrellas y encantamientos en el Forjador de Esencias.");
        e(d, "esencia_silvestre", "Esencia Silvestre", "f2", "minecraft:glow_berries", "Del Piso 2. Sirve para estrellas y encantamientos en el Forjador de Esencias.");
        e(d, "esencia_telurica", "Esencia Telúrica", "f3", "minecraft:emerald", "Del Piso 3. Sirve para estrellas y encantamientos en el Forjador de Esencias.");

        // ---- consumibles (viven en el perfil y se usan dentro de la mazmorra)
        c(d, "pocion_menor", "Poción Menor", "comun", "entrada", "minecraft:honey_bottle", "curar", 8, "Cura 4 corazones.");
        c(d, "pocion_mayor", "Poción Mayor", "raro", "f1", "minecraft:experience_bottle", "curar", 16, "Cura 8 corazones.");
        c(d, "elixir_mana", "Elixir de Maná", "poco_comun", "f1", "minecraft:glass_bottle", "mana", 50, "Recupera 50 de maná.");
        c(d, "tonico_fuerza", "Tónico de Fuerza", "raro", "f1", "minecraft:blaze_powder", "fuerza", 0.25, "+25% de fuerza durante 30 s.");
        c(d, "tonico_acero", "Tónico de Piel de Acero", "raro", "f2", "minecraft:iron_nugget", "defensa", 20, "+20 de defensa durante 30 s.");
        c(d, "pluma_renacer", "Pluma de Renacer", "epico", "f1", "minecraft:feather", "revivir", 1, "Reanima a un compañero caído cercano.");
        c(d, "baya_aranja", "Baya Aranja", "poco_comun", "entrada", "minecraft:sweet_berries", "curar_aliado", 0.4, "Cura el 40% de la vida de tu Pokémon.");
        c(d, "bomba_humo", "Bomba de Humo", "raro", "f2", "minecraft:gray_dye", "humo", 5, "Los enemigos te pierden de vista 5 s.");
        return d;
    }
    /** Nivel de mazmorra que pide cada piso. */
    public static int nivelPiso(String piso) { return switch (piso) { case "f1" -> 3; case "f2" -> 6; case "f3" -> 10; default -> 0; }; }
    static Def w(Datos d, String id, String nombre, String tipo, String afinidad, String piso, String item, int cmd, String modelo, String stats, String hab, String texto, int cdTicks) {
        Def x = a(d, id, nombre, tipo, afinidad, "comun", piso, item, stats, texto);
        x.cmd = cmd; x.modelo = modelo; x.habilidadId = hab; x.cdHabilidad = cdTicks; x.nivel = nivelPiso(piso); x.fabricable = false;
        return x;
    }

    static Map<String, double[]> stats(String s) {
        Map<String, double[]> m = new LinkedHashMap<>();
        if (s == null || s.isBlank()) return m;
        for (String p : s.split(",")) {
            String[] kv = p.trim().split(":");
            if (kv.length != 2 || Stat.de(kv[0]) == null) continue;
            String[] r = kv[1].split("-");
            double a = Double.parseDouble(r[0]), b = r.length > 1 ? Double.parseDouble(r[1]) : a;
            m.put(kv[0], new double[]{a, b});
        }
        return m;
    }
    static void modelo(Datos d,String id,String item,int cmd) { Def x=d.objetos.get(id); if(x!=null){x.item=item;x.cmd=cmd;} }
    static Def a(Datos d, String id, String nombre, String tipo, String clase, String rareza, String piso, String item, String stats, String hab) {
        Def x = new Def();
        x.id = id; x.nombre = nombre; x.tipo = tipo; x.clase = clase; x.rareza = rareza; x.piso = piso; x.item = item; x.habilidad = hab;
        x.stats = stats(stats);
        x.nivel = switch (piso) { case "f1" -> 2; case "f2" -> 5; case "f3" -> 8; default -> 0; };
        x.peso = Rareza.de(rareza).peso;
        d.objetos.put(id, x);
        return x;
    }
    static void r(Datos d, String id, String nombre, String rareza, String piso, String item, String stats, String efecto, String texto) {
        Def x = a(d, id, nombre, "reliquia", "", rareza, piso, item, stats, texto); x.efecto = efecto;
    }
    static void m(Datos d, String id, String nombre, String rareza, String piso, String item) {
        Def x = a(d, id, nombre, "material", "", rareza, piso, item, "", ""); x.nivel = 0; x.fabricable = false;
    }
    static void e(Datos d, String id, String nombre, String piso, String item, String texto) {
        Def x = a(d, id, nombre, "esencia", "", "poco_comun", piso, item, "", texto); x.nivel = 0; x.fabricable = false;
    }
    /** Talismán: solo objeto de colección. No es equipable ni da estadísticas; el cliente lo dibuja con su icono. */
    static void t(Datos d, String id, String nombre, String rareza, String piso) {
        String donde = switch (piso) { case "f1" -> "Piso 1"; case "f2" -> "Piso 2"; case "f3" -> "Piso 3"; default -> "la Entrada"; };
        Def x = a(d, id, nombre, "talisman", "", rareza, piso, "minecraft:paper", "", "Artefacto de colección de " + donde + ". No se equipa ni da estadísticas.");
        x.modelo = id; x.nivel = 0; x.fabricable = false;
    }
    /** Tipo de esencia de un objeto "esencia_xxx" (espectral, silvestre, telurica). */
    public static String tipoEsencia(String id) { return id != null && id.startsWith("esencia_") ? id.substring(8) : null; }
    static void c(Datos d, String id, String nombre, String rareza, String piso, String item, String efecto, double valor, String texto) {
        Def x = a(d, id, nombre, "consumible", "", rareza, piso, item, "", texto); x.efecto = efecto; x.valor = valor; x.nivel = 0; x.fabricable = false;
    }
    static void o(Datos d, String id, String nombre, String rareza, String piso, String item, double cura, double radio, int dur, int rec, int mana, String evo, Map<String, Integer> receta) {
        Def x = a(d, id, nombre, "orbe", "", rareza, piso, item, "curacion:0.00-0.05", "Tecla G (o /dungeons orbe): coloca el orbe. Cura a tu grupo y a sus Pokémon.");
        x.orbeCura = cura; x.orbeRadio = radio; x.orbeDuracion = dur; x.orbeRecarga = rec; x.orbeMana = mana; x.evoluciona = evo;
        x.receta.putAll(receta); x.fabricable = false;
    }
    /**
     * Conjunto de armadura 3D: 4 piezas (casco, pechera, grebas, botas) con el modelo del cliente "modelo" (qd_armaduras.json).
     * Defensa y vida por pieza según el piso (inicio 1,5/1 · f1 3/2 · f2 4,5/3 · f3 6/4, por la proporción de la pieza):
     * un conjunto Común completo de F3 da unos 22 de defensa (30% menos daño con def/(def+50)) y 15 de vida.
     * Tanque: +30% de defensa. Las demás clases llevan su secundaria (crítico, curación, daño crítico, maná) en lugar de más defensa.
     */
    static void armadura(Datos d, String modelo, String nombre, String clase, String piso, String bono2, String efecto2, String bono4, String efecto4, String texto4) {
        String[][] piezas = {{"casco", "Yelmo", "helmet"}, {"pechera", "Coraza", "chestplate"}, {"grebas", "Grebas", "leggings"}, {"botas", "Botas", "boots"}};
        double[] f = {0.8, 1.2, 1.0, 0.7};
        int idx = Math.max(0, PISOS.indexOf(piso));
        double def = new double[]{1.5, 3, 4.5, 6}[idx] * (clase.equals("tanque") ? 1.3 : 1), vida = new double[]{1, 2, 3, 4}[idx];
        String id = "armadura_" + modelo;
        for (int i = 0; i < 4; i++) {
            double dm = Math.max(1, Math.round(def * f[i] * 2) / 2.0), vm = Math.max(0.5, Math.round(vida * f[i] * 2) / 2.0);
            String sec = switch (clase) {
                case "asesino" -> ",prob_critico:0.01-0.02";
                case "sanador" -> ",curacion:0.02-0.03";
                case "arquero" -> ",danio_critico:0.02-0.04";
                case "mago" -> ",mana:3-5";
                case "tanque" -> "";
                default -> ",regeneracion:0.1-0.2";
            };
            Def x = a(d, id + "_" + piezas[i][0], piezas[i][1] + " " + nombre, piezas[i][0], clase, "comun", piso,
                "minecraft:chainmail_" + piezas[i][2], "defensa:" + Math.max(0.5, dm - 1) + "-" + dm + ",vida:" + Math.max(0.5, vm - 0.5) + "-" + vm + sec, "");
            x.set = id; x.modelo = modelo; x.nivel = nivelPiso(piso); x.fabricable = false; x.peso = 200;
        }
        SetDef s = new SetDef(); s.id = id; s.nombre = "Conjunto " + nombre; s.clase = clase;
        Bono b2 = new Bono(); b2.piezas = 2; b2.efecto = efecto2; b2.texto = "";
        for (var e : stats(bono2).entrySet()) b2.stats.put(e.getKey(), e.getValue()[0]);
        Bono b4 = new Bono(); b4.piezas = 4; b4.efecto = efecto4; b4.texto = texto4;
        for (var e : stats(bono4).entrySet()) b4.stats.put(e.getKey(), e.getValue()[0]);
        s.bonos.add(b2); s.bonos.add(b4);
        d.sets.put(id, s);
    }

    /** Conjunto de 4 piezas. def/vida son los máximos de defensa y vida por pieza. */
    static void set(Datos d, String id, String nombre, String clase, String piso, String rareza, String material, int def, int vida,
                    String bono2, String efecto2, String bono4, String efecto4, String texto4) {
        String[][] piezas = {{"casco", "Casco", "helmet"}, {"pechera", "Pechera", "chestplate"}, {"grebas", "Grebas", "leggings"}, {"botas", "Botas", "boots"}};
        double[] f = {0.8, 1.2, 1.0, 0.7};
        for (int i = 0; i < 4; i++) {
            int dmax = (int) Math.max(1, Math.round(def * f[i])), vmax = (int) Math.max(1, Math.round(vida * f[i]));
            String extra = switch (id) {
                case "filo_espectral" -> ",prob_critico:0.01-0.02";
                case "llama_solar" -> ",danio_elemental:1-3";
                case "alas_de_ceniza" -> ",velocidad:0.01-0.02";
                case "nucleo_del_orden" -> ",poder_pokemon:0.03-0.05";
                case "egida" -> ",regeneracion:0.2-0.4";
                default -> "";
            };
            Def x = a(d, id + "_" + piezas[i][0], piezas[i][1] + " " + nombre.replaceFirst("^Conjunto ", "").replaceFirst("^del ", "del ").trim(), piezas[i][0], clase, rareza, piso,
                "minecraft:" + material + "_" + piezas[i][2], "defensa:" + Math.max(1, dmax - 2) + "-" + dmax + ",vida:" + Math.max(1, vmax - 2) + "-" + vmax + extra, "");
            x.set = id;
        }
        SetDef s = new SetDef(); s.id = id; s.nombre = nombre; s.clase = clase;
        Bono b2 = new Bono(); b2.piezas = 2; b2.efecto = efecto2; b2.texto = "";
        for (var e : stats(bono2).entrySet()) b2.stats.put(e.getKey(), e.getValue()[0]);
        Bono b4 = new Bono(); b4.piezas = 4; b4.efecto = efecto4; b4.texto = texto4;
        for (var e : stats(bono4).entrySet()) b4.stats.put(e.getKey(), e.getValue()[0]);
        s.bonos.add(b2); s.bonos.add(b4);
        d.sets.put(id, s);
    }
}
