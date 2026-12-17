package net.quantum.dungeons.gear;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.village.VillagerProfession;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.progression.Creditos;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import java.util.*;

/**
 * Forjador de Esencias: estrellas, encantamientos, reciclaje y mercado de armas.
 *
 * Todo pasa en el servidor y sobre el arma que el jugador tiene en la mano principal (el objeto físico demuestra
 * que es suya). Cada operación es una transacción: se comprueba, se cobra, se aplica y se guarda; si el guardado
 * falla, se deshace. Las esencias y los Créditos de Expedición son virtuales (perfil), nunca objetos.
 */
public final class Forja {
    private Forja() {}

    // ------------------------------------------------------------------ configuración (data/forja.json)
    public static class Config {
        public int version = 1;
        /** Coste de la estrella n (1..5): esencia del piso del arma y CE, multiplicado por la rareza. */
        public int[] estrellaEsencia = {8, 16, 28, 45, 70};
        public int[] estrellaCE = {40, 90, 160, 260, 400};
        public Map<String, Double> factorRareza = new LinkedHashMap<>(Map.of("comun", 1.0, "poco_comun", 1.3, "raro", 1.7, "epico", 2.2, "legendario", 2.8, "mitico", 3.5));
        /** Coste de encantar por nivel: [esencia, CE] según la categoría. */
        public Map<String, int[]> encantar = new LinkedHashMap<>(Map.of("basico", new int[]{6, 80}, "avanzado", new int[]{15, 200}, "especial", new int[]{40, 500}));
        /** Reciclar: esencia = rareza.esencia × (1 + estrellas) × este factor. */
        public double reciclaje = 1.0;
        /** Mercado: precio mínimo por rareza (CE) y comisión que se destruye (sumidero de CE). */
        public Map<String, Integer> precioMinimo = new LinkedHashMap<>(Map.of("comun", 20, "poco_comun", 50, "raro", 120, "epico", 300, "legendario", 800, "mitico", 2000));
        public double estrellaPrecio = 0.25;
        public double comision = 0.05;
        public int maxOfertas = 10;
    }
    public static Config C = new Config();
    public static class Oferta { public String id, uid, vendedor, nombreVendedor; public long precio, fecha; }
    public static List<Oferta> mercado = new ArrayList<>();

    public static void cargar() {
        C = Datos.leer("forja.json", Config.class, new Config());
        Datos.escribir("forja.json", C);
        mercado = Datos.leer("mercado.json", new com.google.gson.reflect.TypeToken<List<Oferta>>() {}.getType(), new ArrayList<>());
        // una oferta cuya arma ya no existe (o se retiró) se descarta
        mercado.removeIf(o -> { Pieza p = Armas.get(o.uid); return p == null || p.retirada; });
    }
    static boolean guardarMercado() { return Datos.escribir("mercado.json", mercado); }

    // ------------------------------------------------------------------ costes
    public static String tipoEsencia(Pieza p) { Catalogo.Def d = p.d(); return Migracion.esenciaDePiso(d == null ? "" : d.piso); }
    static double factor(Pieza p) { return C.factorRareza.getOrDefault(p.rar().id, 1.0); }
    public static long[] costoEstrella(Pieza p) {
        return Reglas.costoEstrella(p.estrellas, C.estrellaEsencia, C.estrellaCE, factor(p));
    }
    public static long[] costoEncanto(String id, int nivel) {
        Encantamientos.Def d = Encantamientos.get(id); if (d == null) return null;
        int[] c = C.encantar.getOrDefault(d.categoria, new int[]{10, 100});
        return new long[]{(long) c[0] * nivel, (long) c[1] * nivel};
    }
    public static long rendimiento(Pieza p) { return Reglas.rendimiento(p.rar().esencia, p.estrellas, C.estrellaEsencia, factor(p), Math.min(1.0, C.reciclaje)); }
    public static long precioMinimo(Pieza p) { return Math.round(C.precioMinimo.getOrDefault(p.rar().id, 20) * (1 + C.estrellaPrecio * p.estrellas)); }
    public static String nombreEsencia(String t) { return switch (t) { case "silvestre" -> "§aEsencia Silvestre"; case "telurica" -> "§6Esencia Telúrica"; default -> "§dEsencia Espectral"; }; }

    // ------------------------------------------------------------------ transacciones
    /** null si puede usar la forja ahora (fuera de expediciones). */
    public static String bloqueo(ServerPlayerEntity p) {
        if (QuantumDungeons.instancias.de(p.getUuid()) != null) return "&cNo puedes usar la forja durante una expedición.";
        return null;
    }
    /** El arma en la mano principal, si es válida y es la que se eligió en el menú. */
    static Pieza enMano(ServerPlayerEntity p, String uid) {
        Pieza x = Armas.enMano(p);
        return x != null && x.uid.equals(uid) ? x : null;
    }
    static boolean guardarTodo() { return Datos.guardarPerfilesSeguro() & Datos.guardarArmas(); }

    public static synchronized String estrella(ServerPlayerEntity pl, String uid) {
        String b = bloqueo(pl); if (b != null) return b;
        Pieza x = enMano(pl, uid); if (x == null) return "&cTen el arma en la mano principal.";
        long[] c = costoEstrella(x); if (c == null) return "&7Esta arma ya tiene el máximo de estrellas.";
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        String t = tipoEsencia(x);
        if (pf.esencia(t) < c[0]) return "&cTe faltan " + (c[0] - pf.esencia(t)) + " de " + nombreEsencia(t) + "&c.";
        if (pf.creditos < c[1]) return "&cTe faltan " + Creditos.fmt(c[1] - pf.creditos) + ".";
        long antesE = pf.esencia(t), antesC = pf.creditos; int antesH = pf.historialCE.size();
        pf.esencias.put(t, antesE - c[0]);
        Creditos.gastar(pf, c[1], "Estrella " + (x.estrellas + 1) + " para " + x.d().nombre);
        x.estrellas++;
        if (!guardarTodo()) {
            x.estrellas--; pf.esencias.put(t, antesE); pf.creditos = antesC; while (pf.historialCE.size() > antesH) pf.historialCE.remove(pf.historialCE.size() - 1);
            return "&cNo se pudo guardar. No se cobró nada.";
        }
        Armas.escribir(pl.getMainHandStack(), x);
        Equipo.registro(pf, "estrella " + x.uid + " -> " + x.estrellas + " (" + c[0] + " " + t + ", " + c[1] + " CE)");
        return "ok";
    }
    public static synchronized String encantar(ServerPlayerEntity pl, String uid, String id, int nivel) {
        String b = bloqueo(pl); if (b != null) return b;
        Pieza x = enMano(pl, uid); if (x == null) return "&cTen el arma en la mano principal.";
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        String motivo = Encantamientos.puede(x, id, nivel, pf.encantos.getOrDefault(id, 0));
        if (motivo != null) return "&c" + motivo;
        long[] c = costoEncanto(id, nivel);
        String t = tipoEsencia(x);
        if (pf.esencia(t) < c[0]) return "&cTe faltan " + (c[0] - pf.esencia(t)) + " de " + nombreEsencia(t) + "&c.";
        if (pf.creditos < c[1]) return "&cTe faltan " + Creditos.fmt(c[1] - pf.creditos) + ".";
        long antesE = pf.esencia(t), antesC = pf.creditos; int antesH = pf.historialCE.size(); Integer antesN = x.encantos.get(id);
        pf.esencias.put(t, antesE - c[0]);
        Creditos.gastar(pf, c[1], "Encantar " + x.d().nombre + " con " + Encantamientos.get(id).nombre + " " + Encantamientos.romano(nivel));
        x.encantos.put(id, nivel);
        if (!guardarTodo()) {
            if (antesN == null) x.encantos.remove(id); else x.encantos.put(id, antesN);
            pf.esencias.put(t, antesE); pf.creditos = antesC; while (pf.historialCE.size() > antesH) pf.historialCE.remove(pf.historialCE.size() - 1);
            return "&cNo se pudo guardar. No se cobró nada.";
        }
        Armas.escribir(pl.getMainHandStack(), x);
        Equipo.registro(pf, "encanto " + x.uid + " " + id + " " + nivel);
        return "ok";
    }
    /** Recicla el arma en mano: se retira del registro (no se puede reciclar dos veces) y da esencia de su piso. */
    public static synchronized String reciclar(ServerPlayerEntity pl, String uid) {
        String b = bloqueo(pl); if (b != null) return b;
        Pieza x = enMano(pl, uid); if (x == null) return "&cTen el arma en la mano principal.";
        if (x.bloqueada) return "&cEsta arma está protegida (las iniciales y las que bloqueas no se reciclan).";
        if (enVenta(x.uid)) return "&cEsa arma está en el mercado.";
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        long n = rendimiento(x); String t = tipoEsencia(x);
        ItemStack antes = pl.getMainHandStack().copy();
        Armas.retirar(x, "reciclada por " + pl.getGameProfile().getName());
        pl.getInventory().setStack(pl.getInventory().selectedSlot, ItemStack.EMPTY);
        pf.esencias.merge(t, n, Long::sum);
        if (!guardarTodo()) {
            x.retirada = false; x.motivoRetiro = null; x.ver--; pf.esencias.merge(t, -n, Long::sum);
            pl.getInventory().setStack(pl.getInventory().selectedSlot, antes);
            return "&cNo se pudo guardar. El arma sigue contigo.";
        }
        Equipo.registro(pf, "reciclada " + x.uid + " " + x.def + " +" + n + " " + t);
        return "+" + n + " " + nombreEsencia(t);
    }
    public static synchronized String bloquear(ServerPlayerEntity pl, String uid) {
        Pieza x = enMano(pl, uid); if (x == null) return "&cTen el arma en la mano principal.";
        if (x.origen != null && x.origen.contains("inicial")) return "&7Las armas iniciales siempre están protegidas.";
        x.bloqueada = !x.bloqueada; Datos.marcarArmas();
        Armas.escribir(pl.getMainHandStack(), x);
        return x.bloqueada ? "&aArma protegida: no se puede reciclar ni vender." : "&eArma desprotegida.";
    }

    // ------------------------------------------------------------------ mercado
    public static boolean enVenta(String uid) { for (Oferta o : mercado) if (o.uid.equals(uid)) return true; return false; }
    public static synchronized String vender(ServerPlayerEntity pl, String uid, long precio) {
        String b = bloqueo(pl); if (b != null) return b;
        Pieza x = enMano(pl, uid); if (x == null) return "&cTen el arma en la mano principal.";
        if (x.bloqueada) return "&cEsta arma está protegida. Desprotégela primero.";
        if (precio < precioMinimo(x)) return "&cEl precio mínimo para esta arma es " + Creditos.fmt(precioMinimo(x)) + ".";
        if (precio > 10_000_000) return "&cPrecio demasiado alto.";
        long mias = mercado.stream().filter(o -> o.vendedor.equals(pl.getUuidAsString())).count();
        if (mias >= C.maxOfertas) return "&cYa tienes " + C.maxOfertas + " armas a la venta.";
        if (enVenta(x.uid)) return "&cEsa arma ya está a la venta.";
        ItemStack antes = pl.getMainHandStack().copy();
        Oferta o = new Oferta(); o.id = UUID.randomUUID().toString(); o.uid = x.uid; o.vendedor = pl.getUuidAsString(); o.nombreVendedor = pl.getGameProfile().getName(); o.precio = precio; o.fecha = System.currentTimeMillis();
        // el objeto se queda en custodia del servidor: el que tenías deja de valer
        pl.getInventory().setStack(pl.getInventory().selectedSlot, ItemStack.EMPTY);
        x.ver++; mercado.add(o);
        if (!guardarMercado() || !Datos.guardarArmas()) {
            mercado.remove(o); x.ver--; guardarMercado();
            pl.getInventory().setStack(pl.getInventory().selectedSlot, antes);
            return "&cNo se pudo guardar. El arma sigue contigo.";
        }
        Equipo.registro(Datos.perfil(pl.getUuid(), pl.getGameProfile().getName()), "a la venta " + x.uid + " por " + precio + " CE");
        return "ok";
    }
    public static synchronized String comprar(ServerPlayerEntity pl, String ofertaId) {
        String b = bloqueo(pl); if (b != null) return b;
        Oferta o = null; for (Oferta x : mercado) if (x.id.equals(ofertaId)) o = x;
        if (o == null) return "&cEsa oferta ya no está.";
        if (o.vendedor.equals(pl.getUuidAsString())) return "&cNo puedes comprar tu propia arma.";
        Pieza x = Armas.get(o.uid);
        if (x == null || x.retirada) { mercado.remove(o); guardarMercado(); return "&cEsa arma ya no existe."; }
        Perfil comp = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        if (comp.creditos < o.precio) return "&cTe faltan " + Creditos.fmt(o.precio - comp.creditos) + ".";
        Perfil vend = Datos.perfil(UUID.fromString(o.vendedor), o.nombreVendedor);
        long neto = Math.max(0, Math.round(o.precio * (1 - C.comision)));
        long cAntes = comp.creditos, vAntes = vend.creditos; int ch = comp.historialCE.size(), vh = vend.historialCE.size(); String dAntes = x.dueno;
        Creditos.gastar(comp, o.precio, "Compra de " + x.d().nombre + " a " + o.nombreVendedor);
        Creditos.ganar(vend, neto, "Venta de " + x.d().nombre + " a " + pl.getGameProfile().getName() + " (comisión " + Math.round(C.comision * 100) + "%)");
        mercado.remove(o);
        x.dueno = pl.getUuidAsString(); x.ver++; comp.entregas.add(x.uid);
        if (!guardarMercado() || !guardarTodo()) {
            comp.entregas.remove(x.uid); x.dueno = dAntes; x.ver--; mercado.add(o); guardarMercado();
            comp.creditos = cAntes; vend.creditos = vAntes;
            while (comp.historialCE.size() > ch) comp.historialCE.remove(comp.historialCE.size() - 1);
            while (vend.historialCE.size() > vh) vend.historialCE.remove(vend.historialCE.size() - 1);
            return "&cNo se pudo guardar. No se cobró nada.";
        }
        Equipo.registro(comp, "comprada " + x.uid + " a " + o.nombreVendedor + " por " + o.precio);
        Equipo.registro(vend, "vendida " + x.uid + " a " + pl.getGameProfile().getName() + " por " + o.precio + " (neto " + neto + ")");
        Armas.entregar(pl);
        var v = QuantumDungeons.server.getPlayerManager().getPlayer(UUID.fromString(o.vendedor));
        if (v != null) Txt.msg(v, "&6" + Txt.REGALO + " &f" + pl.getGameProfile().getName() + " &7compró tu " + x.nombre() + " &7por &6" + Creditos.fmt(o.precio) + " &8(recibes " + Creditos.fmt(neto) + ")");
        return "ok";
    }
    public static synchronized String retirarOferta(ServerPlayerEntity pl, String ofertaId) {
        Oferta o = null; for (Oferta x : mercado) if (x.id.equals(ofertaId)) o = x;
        if (o == null) return "&cEsa oferta ya no está.";
        if (!o.vendedor.equals(pl.getUuidAsString())) return "&cNo es tu oferta.";
        Perfil pf = Datos.perfil(pl.getUuid(), pl.getGameProfile().getName());
        mercado.remove(o); pf.entregas.add(o.uid);
        if (!guardarMercado() || !Datos.guardarPerfilesSeguro()) { pf.entregas.remove(o.uid); mercado.add(o); guardarMercado(); return "&cNo se pudo guardar."; }
        Armas.entregar(pl);
        return "ok";
    }

    // ------------------------------------------------------------------ NPC
    public static final String TAG = "qd_forjador";
    public static Entity colocarNpc(ServerPlayerEntity admin) {
        ServerWorld w = admin.getServerWorld();
        VillagerEntity v = EntityType.VILLAGER.create(w);
        if (v == null) return null;
        v.refreshPositionAndAngles(admin.getX(), admin.getY(), admin.getZ(), admin.getYaw(), 0);
        v.setVillagerData(v.getVillagerData().withProfession(VillagerProfession.WEAPONSMITH).withLevel(5));
        v.setAiDisabled(true); v.setInvulnerable(true); v.setSilent(true); v.setPersistent();
        v.setCustomName(Txt.t("§5§lForjador de Esencias")); v.setCustomNameVisible(true);
        v.addCommandTag(TAG);
        w.spawnEntity(v);
        return v;
    }
    public static boolean esNpc(Entity e) { return e != null && e.getCommandTags().contains(TAG); }
}
