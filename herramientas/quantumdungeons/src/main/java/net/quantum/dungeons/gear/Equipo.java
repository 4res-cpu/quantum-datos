package net.quantum.dungeons.gear;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.classsystem.Clases;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import net.quantum.dungeons.security.Objetos;

import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Equipo persistente: arsenal, piezas equipadas, totales de estadísticas, conjuntos,
 * materiales y registro de transacciones. Todo se decide en el servidor.
 */
public final class Equipo {
    private Equipo() {}
    public static final int MAX_ARSENAL = 135;
    static final Identifier ID_VIDA = Identifier.of("quantumdungeons", "equipo_vida");
    static final Identifier ID_VEL = Identifier.of("quantumdungeons", "equipo_velocidad");

    public static class Totales {
        public final EnumMap<Stat, Double> v = new EnumMap<>(Stat.class);
        public final Set<String> efectos = new HashSet<>();
        public final List<String> bonosActivos = new ArrayList<>();
        public Catalogo.Def arma, orbe;
        public Pieza piezaArma, piezaOrbe;
        public final Map<String, Pieza> armadura = new TreeMap<>();
        public double get(Stat s) { return v.getOrDefault(s, 0.0); }
        public void sumar(Stat s, double x) { v.merge(s, x, Double::sum); }
        public boolean tiene(String efecto) { return efectos.contains(efecto); }
        /** Puntuación orientativa de poder (se muestra en las interfaces). */
        public int poder() {
            double p = get(Stat.DANIO_FISICO) * 2 + get(Stat.DANIO_ELEMENTAL) * 2 + get(Stat.DEFENSA) * 1.2 + get(Stat.VIDA)
                + (get(Stat.FUERZA) + get(Stat.PROB_CRITICO) + get(Stat.DANIO_CRITICO) * 0.5 + get(Stat.PODER_POKEMON) + get(Stat.CURACION) * 0.5 + get(Stat.REDUCCION_RECARGA) + get(Stat.ROBO_VIDA) * 2 + get(Stat.VELOCIDAD)) * 100
                + get(Stat.REGENERACION) * 6 + get(Stat.MANA) * 0.3;
            return (int) Math.round(p);
        }
    }

    static final Map<UUID, Totales> CACHE = new HashMap<>();
    static final Totales VACIO = new Totales();
    public static Totales de(UUID u) {
        Totales t = CACHE.get(u);
        if (t != null) return t;
        Perfil pf = Datos.perfilSiExiste(u);
        if (pf == null) return VACIO;
        t = calcular(pf);
        CACHE.put(u, t);
        return t;
    }
    public static void invalidar(UUID u) { CACHE.remove(u); }
    public static void recargar() { CACHE.clear(); }

    /**
     * Totales de combate. Solo cuentan el arma física que llevas en la mano y el orbe de tu inventario
     * (ver Armas y Perfil.armaActiva/orbeActivo), con la afinidad de clase y los niveles.
     * El equipo virtual antiguo (armaduras, accesorios, reliquias) ya no suma: se migró a esencias.
     */
    public static Totales calcular(Perfil pf) {
        Totales t = new Totales();
        Pieza arma = Armas.get(pf.armaActiva);
        if (arma != null && !arma.retirada && arma.d() != null && puedeUsar(pf, arma.d()) == null) {
            Catalogo.Def d = arma.d();
            double m = multiplicador(pf, d);
            for (Stat s : Stat.values()) { double x = arma.valor(s); if (x != 0) t.sumar(s, s.principal ? x * m : x); }
            Encantamientos.aplicar(arma, t);
            t.arma = d; t.piezaArma = arma;
        }
        // armadura puesta: cada pieza suma una vez; el bono de conjunto cuenta piezas distintas del mismo conjunto
        List<String[]> puestas = new ArrayList<>();
        if (pf.armaduraActiva != null) for (var e : pf.armaduraActiva.entrySet()) {
            Pieza x = Armas.get(e.getValue());
            if (x == null || x.retirada || x.d() == null || puedeUsar(pf, x.d()) != null) continue;
            puestas.add(new String[]{e.getKey(), x.d().tipo, x.d().set, x.uid});
        }
        Map<String, Integer> conjuntos = Reglas.contarConjuntos(puestas);
        Set<String> vistas = new HashSet<>();
        for (String[] pz : puestas) {
            if (!pz[0].equals(pz[1]) || !vistas.add(pz[3]) || t.armadura.containsKey(pz[0])) continue;
            Pieza x = Armas.get(pz[3]);
            Catalogo.Def d = x.d();
            double m = multiplicador(pf, d);
            for (Stat s : Stat.values()) { double v = x.valor(s); if (v != 0) t.sumar(s, s.principal ? v * m : v); }
            Encantamientos.aplicar(x, t);
            t.armadura.put(pz[0], x);
        }
        for (var e : conjuntos.entrySet()) {
            Catalogo.SetDef sd = Catalogo.D.sets.get(e.getKey());
            if (sd == null) continue;
            for (Catalogo.Bono b : sd.bonos) {
                if (e.getValue() < b.piezas) continue;
                for (var st : b.stats.entrySet()) { Stat s = Stat.de(st.getKey()); if (s != null) t.sumar(s, st.getValue()); }
                if (b.efecto != null && !b.efecto.isEmpty()) t.efectos.add(b.efecto);
                t.bonosActivos.add(sd.nombre + " (" + b.piezas + ")" + (b.texto == null || b.texto.isEmpty() ? "" : ": " + b.texto));
            }
        }
        Pieza orbe = Armas.get(pf.orbeActivo);
        if (orbe != null && !orbe.retirada && orbe.d() != null) {
            t.orbe = orbe.d(); t.piezaOrbe = orbe;
            for (Stat s : Stat.values()) { double x = orbe.valor(s); if (x != 0) t.sumar(s, x); }
        }
        // nivel de mazmorra: bono moderado y con tope (+0,5 de vida por nivel, máximo +10)
        t.sumar(Stat.VIDA, Math.min(10, pf.nivel() * 0.5));
        return t;
    }
    /** Afinidad (+15%) y nivel de la clase (+1% por nivel, máximo +15%) sobre las estadísticas principales del arma. */
    public static double multiplicador(Perfil pf, Catalogo.Def d) {
        double m = 1 + Math.min(0.15, 0.01 * pf.nivelClase(pf.clase));
        if (d.clase != null && d.clase.equals(pf.clase)) m *= 1.15;
        return m;
    }

    public static Pieza buscar(Perfil pf, String uid) {
        if (uid == null) return null;
        for (Pieza p : pf.arsenal) if (uid.equals(p.uid)) return p;
        return null;
    }
    public static String ranuraDe(Perfil pf, Pieza p) {
        for (var e : pf.equipado.entrySet()) if (p.uid.equals(e.getValue())) return e.getKey();
        return null;
    }

    /** null si el jugador puede usar la pieza; si no, el motivo. */
    public static String puedeUsar(Perfil pf, Catalogo.Def d) {
        if (d == null) return "Objeto desconocido.";
        if (!d.equipable()) return "No es equipable.";
        // cualquier clase puede usar cualquier arma (la afinidad solo da un bono); manda el nivel de mazmorra
        if (pf.nivel() < d.nivel) return "Necesitas nivel de mazmorra " + d.nivel + ".";
        return null;
    }
    static String nombrePiso(String id) { var f = net.quantum.dungeons.core.Cfg.PISOS.get(id); return f == null ? id : f.nombre; }

    /** Equipa una pieza. Devuelve el mensaje para el jugador. */
    public static String equipar(ServerPlayerEntity pl, Pieza p) {
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        if (buscar(pf, p.uid) == null) return "&cEsa pieza ya no está en tu arsenal.";
        Catalogo.Def d = p.d();
        String motivo = puedeUsar(pf, d);
        if (motivo != null) return "&c" + Txt.CRUZ + " " + motivo;
        String r = d.ranura();
        if (r.equals("accesorio1")) {
            String a1 = pf.equipado.get("accesorio1"), a2 = pf.equipado.get("accesorio2");
            if (p.uid.equals(a1) || p.uid.equals(a2)) return "&7Ya lo llevas puesto.";
            r = a1 == null || buscar(pf, a1) == null ? "accesorio1" : a2 == null || buscar(pf, a2) == null ? "accesorio2" : "accesorio1";
        }
        pf.equipado.values().removeIf(u -> u.equals(p.uid));
        pf.equipado.put(r, p.uid);
        pf.descubiertos.add(d.id);
        cambio(pl, pf);
        return "&a" + Txt.CHECK + " Equipado: " + p.nombre();
    }
    public static void desequipar(ServerPlayerEntity pl, String ranura) {
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        if (pf.equipado.remove(ranura) != null) cambio(pl, pf);
    }
    /** Tras cambiar el equipo: recalcula, guarda y, si está en una expedición, actualiza atributos y arma. */
    public static void cambio(ServerPlayerEntity pl, Perfil pf) {
        invalidar(pl.getUuid());
        Datos.marcar();
        var in = QuantumDungeons.instancias.de(pl.getUuid());
        if (in != null && in.miembros.contains(pl.getUuid())) { aplicarAtributos(pl, de(pl.getUuid())); darArma(pl); }
    }

    // ------------------------------------------------------------------ atributos (solo dentro de la mazmorra)
    public static void aplicarAtributos(ServerPlayerEntity p, Totales t) {
        EntityAttributeInstance hp = p.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(ID_VIDA);
            double v = t == null ? 0 : t.get(Stat.VIDA);
            if (v > 0) hp.addTemporaryModifier(new EntityAttributeModifier(ID_VIDA, v, EntityAttributeModifier.Operation.ADD_VALUE));
        }
        EntityAttributeInstance vel = p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        if (vel != null) {
            vel.removeModifier(ID_VEL);
            double v = t == null ? 0 : Math.min(0.4, t.get(Stat.VELOCIDAD));
            if (v > 0) vel.addTemporaryModifier(new EntityAttributeModifier(ID_VEL, v, EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }
    public static void quitarAtributos(ServerPlayerEntity p) { aplicarAtributos(p, null); }

    /** Antes daba una copia visual del arma virtual. Ahora las armas son físicas: solo se retiran las copias antiguas. */
    public static void darArma(ServerPlayerEntity p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) if ("arma_qd".equals(Objetos.tipo(inv.getStack(i)))) inv.setStack(i, ItemStack.EMPTY);
        Armas.entregar(p);
    }
    public static ItemStack armaVisual(Pieza p, Catalogo.Def d) {
        List<String> lore = new ArrayList<>(lore(p, null));
        ItemStack s = Objetos.crear(d.icono(), "arma_qd", p.nombre(), lore.toArray(new String[0]));
        if (d.cmd > 0) s.set(DataComponentTypes.CUSTOM_MODEL_DATA, new net.minecraft.component.type.CustomModelDataComponent(d.cmd));
        s.set(DataComponentTypes.UNBREAKABLE, new net.minecraft.component.type.UnbreakableComponent(false));
        double vel = switch (d.tipo) { case "daga" -> -1.6; case "guantelete" -> -1.2; case "hacha" -> -3.0; case "martillo" -> -3.2; case "lanza" -> -2.7; default -> -2.4; };
        s.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.builder()
            .add(EntityAttributes.GENERIC_ATTACK_SPEED, new EntityAttributeModifier(Identifier.of("quantumdungeons", "velocidad"), vel, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND)
            .build().withShowInTooltip(false));
        if (p.rar().almenos(Rareza.EPICO)) s.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    // ------------------------------------------------------------------ textos e iconos
    public static List<String> lore(Pieza p, Pieza comparar) {
        Catalogo.Def d = p.d();
        List<String> l = new ArrayList<>();
        if (d == null) { l.add("§cObjeto retirado del catálogo"); return l; }
        l.add(p.rar().etiqueta() + " §8· §7" + tipoBonito(d.tipo) + (d.clase.isEmpty() ? "" : " §8· §7afinidad " + nombreClase(d.clase)));
        l.add("§e" + "★".repeat(p.estrellas) + "§8" + "☆".repeat(Pieza.MAX_ESTRELLAS - p.estrellas) + (p.estrellas > 0 ? " §7(+" + Math.round((Pieza.multEstrellas(p.estrellas) - 1) * 100) + "% principales)" : ""));
        for (Stat s : Stat.values()) {
            double v = p.valor(s);
            if (v == 0) continue;
            String linea = "§7" + s.nombre + ": " + s.color + s.valor(v);
            if (comparar != null) {
                double o = comparar.valor(s), dif = v - o;
                if (Math.abs(dif) > 1e-6) linea += dif > 0 ? " §a(▲" + s.valor(dif).replace("+", "") + ")" : " §c(▼" + s.valor(-dif).replace("+", "") + ")";
            }
            l.add(linea);
        }
        if (comparar != null) for (Stat s : Stat.values()) if (p.valor(s) == 0 && comparar.valor(s) != 0) l.add("§7" + s.nombre + ": §c(▼" + s.valor(comparar.valor(s)).replace("+", "") + ")");
        for (var e : p.encantos.entrySet()) { Encantamientos.Def en = Encantamientos.get(e.getKey()); if (en != null) l.add("§b" + en.nombre + " " + Encantamientos.romano(e.getValue())); }
        if (!d.habilidad.isEmpty()) l.add("§6Habilidad: §f" + d.habilidad + (d.cdHabilidad > 0 ? " §8(" + d.cdHabilidad / 20 + " s)" : ""));
        if (d.tipo.equals("orbe")) l.add("§bCura en " + (int) d.orbeRadio + " bloques · dura " + d.orbeDuracion / 20 + " s · recarga " + d.orbeRecarga / 20 + " s");
        if (d.nivel > 0) l.add("§8Requiere nivel de mazmorra " + d.nivel);
        l.add("§8Calidad " + p.calidad() + "%" + (p.bloqueada ? " · §6bloqueada" : ""));
        if (!p.origen.isEmpty()) l.add("§8Origen: " + p.origen);
        l.add("§8ID " + p.uid.substring(0, 8));
        return l;
    }
    public static String tipoBonito(String t) {
        return switch (t) {
            case "espada" -> "Espada"; case "daga" -> "Daga"; case "hacha" -> "Hacha"; case "martillo" -> "Martillo"; case "lanza" -> "Lanza";
            case "arco" -> "Arco"; case "ballesta" -> "Ballesta"; case "baculo" -> "Báculo"; case "guantelete" -> "Guantelete"; case "escudo" -> "Escudo";
            case "casco" -> "Casco"; case "pechera" -> "Pechera"; case "grebas" -> "Grebas"; case "botas" -> "Botas"; case "accesorio" -> "Accesorio";
            case "reliquia" -> "Reliquia"; case "orbe" -> "Orbe de apoyo"; case "material" -> "Material"; case "talisman" -> "Talismán"; case "consumible" -> "Consumible"; default -> t;
        };
    }
    static String nombreClase(String id) { Clases.Def c = Clases.DEFS.get(id); return c == null ? id : c.color + c.nombre; }
    public static ItemStack icono(Pieza p, Pieza comparar, String... extra) {
        Catalogo.Def d = p.d();
        ItemStack s = d == null ? new ItemStack(net.minecraft.item.Items.BARRIER) : d.pila();
        List<String> l = new ArrayList<>(lore(p, comparar));
        if (extra.length > 0) { l.add(""); l.addAll(Arrays.asList(extra)); }
        s.set(DataComponentTypes.CUSTOM_NAME, Txt.t("§r" + p.nombre()));
        List<Text> t = new ArrayList<>();
        for (String x : l) t.add(Txt.t("§r" + x));
        s.set(DataComponentTypes.LORE, new LoreComponent(t));
        s.set(DataComponentTypes.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        if (p.rar().almenos(Rareza.EPICO)) s.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }
    public static ItemStack iconoDef(Catalogo.Def d, int cantidad, String... lore) {
        ItemStack s = d.pila();
        if (cantidad > 1) s.setCount(Math.min(64, cantidad));
        List<Text> t = new ArrayList<>();
        t.add(Txt.t("§r" + d.rar().etiqueta() + " §8· §7" + tipoBonito(d.tipo)));
        if (!d.habilidad.isEmpty()) t.add(Txt.t("§r§7" + d.habilidad));
        for (String x : lore) for (String y : x.split("\n")) t.add(Txt.t("§r" + y));
        s.set(DataComponentTypes.CUSTOM_NAME, Txt.t("§r" + d.rar().color + d.nombre));
        s.set(DataComponentTypes.LORE, new LoreComponent(t));
        s.set(DataComponentTypes.HIDE_ADDITIONAL_TOOLTIP, net.minecraft.util.Unit.INSTANCE);
        return s;
    }

    // ------------------------------------------------------------------ materiales y transacciones
    public static int material(Perfil pf, String id) { return pf.materiales.getOrDefault(id, 0); }
    public static boolean tieneMateriales(Perfil pf, Map<String, Integer> receta) {
        for (var e : receta.entrySet()) {
            Catalogo.Def d = Catalogo.get(e.getKey());
            if (d != null && d.tipo.equals("orbe")) continue; // el orbe anterior se comprueba aparte
            if (material(pf, e.getKey()) < e.getValue()) return false;
        }
        return true;
    }
    public static void quitarMateriales(Perfil pf, Map<String, Integer> receta) {
        for (var e : receta.entrySet()) {
            Catalogo.Def d = Catalogo.get(e.getKey());
            if (d != null && d.tipo.equals("orbe")) continue;
            int n = material(pf, e.getKey()) - e.getValue();
            if (n <= 0) pf.materiales.remove(e.getKey()); else pf.materiales.put(e.getKey(), n);
        }
    }
    public static void sumarMaterial(Perfil pf, String id, int n) { if (n > 0) pf.materiales.merge(id, n, Integer::sum); }

    static final SimpleDateFormat FECHA = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
    public static void registro(Perfil pf, String linea) {
        synchronized (FECHA) { pf.registro.add(FECHA.format(new Date()) + " " + linea); }
        while (pf.registro.size() > 400) pf.registro.remove(0);
        QuantumDungeons.LOG.info("[Dungeons] {}: {}", pf.nombre, linea);
    }

    /**
     * Entrega un objeto del catálogo a un perfil. Las piezas se tiran aquí (servidor) y van al arsenal,
     * o a pendientes si está lleno. Devuelve el texto de lo entregado.
     */
    public static String otorgar(Perfil pf, String defId, int cantidad, Random r, String origen) {
        Catalogo.Def d = Catalogo.get(defId);
        if (d == null || cantidad <= 0) return "";
        pf.descubiertos.add(d.id);
        String es = Catalogo.tipoEsencia(d.id);
        if (es != null) {
            pf.esencias.merge(es, (long) cantidad, Long::sum);
            registro(pf, "+" + cantidad + " esencia " + es + " (" + origen + ")");
            Datos.marcar();
            return d.rar().color + d.nombre + (cantidad > 1 ? " §7x" + cantidad : "");
        }
        if (!d.equipable()) {
            sumarMaterial(pf, d.id, cantidad);
            registro(pf, "+" + cantidad + " " + d.id + " (" + origen + ")");
            return d.rar().color + d.nombre + (cantidad > 1 ? " §7x" + cantidad : "");
        }
        Pieza p = Pieza.tirar(d, r, origen);
        return otorgarPieza(pf, p);
    }
    /**
     * Entrega una pieza: se da de alta en el registro de armas y queda en "entregas" hasta que el jugador
     * tenga hueco en el inventario (Armas.entregar la convierte en objeto físico).
     */
    public static String otorgarPieza(Perfil pf, Pieza p) { return otorgarPieza(pf, p, null); }
    public static String otorgarPieza(Perfil pf, Pieza p, UUID dueno) {
        if (p == null || p.uid == null) return "";
        Pieza ya = Armas.get(p.uid);
        if (ya != null) return ya.nombre();
        Catalogo.Def d = p.d();
        if (d != null) pf.descubiertos.add(d.id);
        Armas.registrar(p, dueno);
        pf.entregas.add(p.uid);
        registro(pf, "+arma " + p.uid + " " + p.def + " " + p.rareza + " (" + p.origen + ")");
        Datos.marcar();
        if (dueno != null) { ServerPlayerEntity pl = QuantumDungeons.jugador(dueno); if (pl != null) Armas.entregar(pl); }
        return p.nombre();
    }
    /** Recicla una pieza: esencia y materiales según rareza y mejoras. Devuelve la esencia obtenida o -1. */
    public static int reciclar(Perfil pf, Pieza p) {
        if (p.bloqueada || ranuraDe(pf, p) != null || !pf.arsenal.remove(p)) return -1;
        Rareza ra = p.rar();
        int es = ra.esencia * (1 + p.estrellas);
        pf.esencia += es;
        Catalogo.Def d = p.d();
        if (d != null) {
            String mat = switch (d.piso) { case "f1" -> "polvo_espectral"; case "f2" -> "escama_ceniza"; case "f3" -> "celula_zygarde"; default -> "fragmento_ruina"; };
            sumarMaterial(pf, mat, 1 + ra.ordinal());
            if (ra.almenos(Rareza.RARO)) sumarMaterial(pf, "piedra_mejora", ra.ordinal() - 1);
            if (ra.almenos(Rareza.LEGENDARIO)) sumarMaterial(pf, "cristal_prismatico", 1);
        }
        pf.reciclados++;
        registro(pf, "-pieza " + p.uid + " " + p.def + " reciclada +" + es + " esencia");
        return es;
    }
    public static int costoMejora(Pieza p) { return p.rar().esencia * 3 * (p.estrellas + 1); }
    public static int piedrasMejora(Pieza p) { return 1 + p.estrellas * 2; }
}
