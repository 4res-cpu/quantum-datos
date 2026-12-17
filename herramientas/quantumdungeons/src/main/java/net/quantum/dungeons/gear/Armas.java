package net.quantum.dungeons.gear;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.*;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.SecureRandom;
import java.util.*;

/**
 * Armas físicas con identidad única.
 *
 * El objeto solo lleva custom_data {qdw:{u:uid, v:versión, m:modelo, s:firma}}. Todo lo demás (rareza, estadísticas,
 * estrellas, encantamientos, origen) vive en el registro del servidor (data/armas.json), así que no se puede falsificar
 * editando el objeto y viaja con él cuando se guarda, se vende o se cambia.
 *
 * Contra duplicados: la firma es un HMAC con una clave del servidor; al entrar en una expedición la versión del arma
 * que llevas sube y las copias que se hubieran quedado fuera dejan de valer; y cada 5 s se revisan los inventarios
 * conectados: si el mismo uid aparece dos veces, solo queda una copia. Todo queda en el registro del jugador.
 */
public final class Armas {
    private Armas() {}
    public static final String KEY = "qdw";
    static byte[] clave;

    // ------------------------------------------------------------------ registro
    public static Pieza get(String uid) { return uid == null ? null : Datos.armas.get(uid); }

    /** Da de alta una pieza nueva en el registro (siempre desde el servidor). */
    public static Pieza registrar(Pieza p, UUID dueno) {
        if (p.uid == null || Datos.armas.containsKey(p.uid)) p.uid = UUID.randomUUID().toString();
        p.ver = 1; p.dueno = dueno == null ? "" : dueno.toString(); p.visto = System.currentTimeMillis();
        Datos.armas.put(p.uid, p);
        Datos.marcarArmas();
        return p;
    }
    /** Retira una pieza (reciclaje, venta al sistema, anulación): el objeto físico deja de valer. Nunca se borra del registro. */
    public static void retirar(Pieza p, String motivo) {
        p.retirada = true; p.motivoRetiro = motivo; p.ver++;
        Datos.marcarArmas();
    }

    // ------------------------------------------------------------------ firma
    static synchronized byte[] clave() {
        if (clave != null) return clave;
        try {
            var f = Cfg.DIR.resolve("data").resolve("armas.clave");
            if (Files.exists(f)) clave = Files.readAllBytes(f);
            if (clave == null || clave.length < 32) {
                clave = new byte[32]; new SecureRandom().nextBytes(clave);
                Files.createDirectories(f.getParent()); Files.write(f, clave);
            }
        } catch (Exception e) {
            QuantumDungeons.LOG.error("[Dungeons] No se pudo leer ni crear la clave de las armas: {}", e.toString());
            if (clave == null) { clave = new byte[32]; new SecureRandom().nextBytes(clave); }
        }
        return clave;
    }
    public static String firma(String uid, int ver, String def) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(clave(), "HmacSHA256"));
            byte[] h = m.doFinal((uid + "|" + ver + "|" + def).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 12; i++) sb.append(String.format("%02x", h[i]));
            return sb.toString();
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    // ------------------------------------------------------------------ objeto físico
    public static NbtCompound marca(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        NbtComponent c = s.get(DataComponentTypes.CUSTOM_DATA);
        if (c == null || !c.contains(KEY)) return null;
        return c.copyNbt().getCompound(KEY);
    }
    public static String uid(ItemStack s) { NbtCompound n = marca(s); return n == null ? null : n.getString("u"); }
    public static boolean esArma(ItemStack s) { return marca(s) != null; }

    public enum Estado { VALIDA, NO_ES, DESCONOCIDA, FIRMA, VERSION, RETIRADA }
    public static Estado estado(ItemStack s) {
        NbtCompound n = marca(s);
        if (n == null) return Estado.NO_ES;
        Pieza p = get(n.getString("u"));
        if (p == null) return Estado.DESCONOCIDA;
        if (p.retirada) return Estado.RETIRADA;
        if (n.getInt("v") != p.ver) return Estado.VERSION;
        if (!firma(p.uid, p.ver, p.def).equals(n.getString("s"))) return Estado.FIRMA;
        return Estado.VALIDA;
    }
    /** La pieza del objeto si es auténtica y está al día; si no, null. */
    public static Pieza validar(ItemStack s) { return estado(s) == Estado.VALIDA ? get(uid(s)) : null; }

    /** Crea el objeto físico de una pieza (con su versión actual). */
    public static ItemStack crear(Pieza p) {
        Catalogo.Def d = p.d();
        ItemStack s = d == null ? new ItemStack(net.minecraft.item.Items.BARRIER) : new ItemStack(d.icono());
        escribir(s, p);
        return s;
    }
    /** Reescribe marca, nombre, descripción y atributos básicos del objeto según el registro. */
    public static void escribir(ItemStack s, Pieza p) {
        Catalogo.Def d = p.d();
        NbtCompound q = new NbtCompound();
        q.putString("u", p.uid); q.putInt("v", p.ver); q.putString("s", firma(p.uid, p.ver, p.def));
        q.putString("m", d == null ? "" : d.modelo);
        boolean arm = d != null && d.armadura();
        if (arm) q.putString("r", d.tipo);
        NbtComponent prev = s.get(DataComponentTypes.CUSTOM_DATA);
        NbtCompound raiz = prev == null ? new NbtCompound() : prev.copyNbt();
        raiz.put(KEY, q);
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(raiz));
        s.set(DataComponentTypes.MAX_STACK_SIZE, 1);
        if (d != null && d.cmd > 0) s.set(DataComponentTypes.CUSTOM_MODEL_DATA, new CustomModelDataComponent(d.cmd));
        s.set(DataComponentTypes.CUSTOM_NAME, Txt.t("§r" + p.nombre()));
        List<Text> l = new ArrayList<>();
        for (String x : Equipo.lore(p, null)) l.add(Txt.t("§r" + x));
        l.add(Txt.t(arm ? "§r§8Armadura de Quantum Dungeons · sus estadísticas solo cuentan en la mazmorra" : "§r§8Arma de Quantum Dungeons · sus estadísticas solo cuentan en la mazmorra"));
        s.set(DataComponentTypes.LORE, new LoreComponent(l));
        s.set(DataComponentTypes.UNBREAKABLE, new UnbreakableComponent(false));
        if (p.rar().almenos(Rareza.EPICO)) s.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        else s.remove(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        // la armadura conserva la protección vanilla de su cota de malla (fuera de la mazmorra); dentro manda la Defensa
        if (d != null && !arm) s.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, basicos(d));
    }
    /** Fuera de la mazmorra el arma solo tiene capacidad básica (como un arma de hierro), sin importar rareza ni estrellas. */
    static AttributeModifiersComponent basicos(Catalogo.Def d) {
        double dano = switch (d.tipo) { case "daga" -> 3.5; case "hacha" -> 7; case "martillo" -> 7.5; case "lanza" -> 5.5; case "arco", "ballesta", "orbe" -> 0; case "baculo" -> 2; default -> 5; };
        double vel = switch (d.tipo) { case "daga" -> -1.6; case "hacha" -> -3.0; case "martillo" -> -3.2; case "lanza" -> -2.7; case "baculo" -> -2.2; default -> -2.4; };
        var b = AttributeModifiersComponent.builder();
        if (dano > 0) b.add(EntityAttributes.GENERIC_ATTACK_DAMAGE, new EntityAttributeModifier(Identifier.of("quantumdungeons", "arma_dano"), dano, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND);
        if (!d.tipo.equals("orbe")) b.add(EntityAttributes.GENERIC_ATTACK_SPEED, new EntityAttributeModifier(Identifier.of("quantumdungeons", "arma_vel"), vel, EntityAttributeModifier.Operation.ADD_VALUE), AttributeModifierSlot.MAINHAND);
        return b.build();
    }

    // ------------------------------------------------------------------ entrega y renovación
    /** Entrega las armas pendientes de un jugador en su inventario (las que quepan). Devuelve cuántas entregó. */
    public static int entregar(ServerPlayerEntity pl) {
        Perfil pf = Datos.perfilSiExiste(pl.getUuid());
        if (pf == null || pf.entregas.isEmpty()) return 0;
        int n = 0;
        for (Iterator<String> it = pf.entregas.iterator(); it.hasNext(); ) {
            Pieza p = get(it.next());
            if (p == null || p.retirada) { it.remove(); continue; }
            int libre = pl.getInventory().getEmptySlot();
            if (libre < 0) break;
            p.ver++; p.dueno = pl.getUuidAsString(); p.visto = System.currentTimeMillis();
            pl.getInventory().setStack(libre, crear(p));
            it.remove(); n++;
            Equipo.registro(pf, "entregada " + p.uid + " " + p.def + " " + p.rareza + " (" + p.origen + ")");
            Txt.msg(pl, "&aRecibes " + p.nombre() + "&a.");
        }
        if (n > 0) { Datos.marcar(); Datos.marcarArmas(); }
        else if (!pf.entregas.isEmpty() && pl.age % 1200 == 0) Txt.bar(pl, "§eTienes " + pf.entregas.size() + " armas esperando: libera espacio en tu inventario.");
        return n;
    }
    /** Al entrar en una expedición: sube la versión de las armas que llevas encima; cualquier otra copia deja de valer. */
    public static void renovar(ServerPlayerEntity pl) {
        var inv = pl.getInventory();
        boolean cambio = false;
        for (int i = 0; i < inv.size(); i++) {
            ItemStack s = inv.getStack(i);
            Pieza p = validar(s);
            if (p == null) continue;
            p.ver++; p.dueno = pl.getUuidAsString(); p.visto = System.currentTimeMillis();
            escribir(s, p); cambio = true;
        }
        if (cambio) Datos.marcarArmas();
    }

    // ------------------------------------------------------------------ vigilancia de duplicados
    record Sitio(ServerPlayerEntity p, Inventory inv, int slot, boolean cursor) {}
    /** Revisa los inventarios conectados (inventario, cofre de ender y cursor). */
    public static void vigilar(MinecraftServer server) {
        Map<String, List<Sitio>> vistos = new HashMap<>();
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            for (Inventory inv : List.<Inventory>of(p.getInventory(), p.getEnderChestInventory()))
                for (int i = 0; i < inv.size(); i++) revisar(vistos, new Sitio(p, inv, i, false), inv.getStack(i));
            revisar(vistos, new Sitio(p, null, -1, true), p.currentScreenHandler.getCursorStack());
        }
        for (var e : vistos.entrySet()) {
            List<Sitio> l = e.getValue();
            if (l.size() < 2) continue;
            Pieza p = get(e.getKey());
            // se queda la copia de quien figura como dueño (o la primera); las demás se anulan
            Sitio queda = l.stream().filter(x -> p != null && x.p().getUuidAsString().equals(p.dueno)).findFirst().orElse(l.get(0));
            for (Sitio x : l) if (x != queda) anular(x, "duplicado de " + e.getKey());
        }
    }
    static void revisar(Map<String, List<Sitio>> vistos, Sitio si, ItemStack s) {
        if (s == null || s.isEmpty()) return;
        Estado e = estado(s);
        if (e == Estado.NO_ES) return;
        if (e != Estado.VALIDA) { anular(si, "copia no válida (" + e.name().toLowerCase(Locale.ROOT) + ") " + uid(s)); return; }
        vistos.computeIfAbsent(uid(s), k -> new ArrayList<>()).add(si);
        Pieza p = get(uid(s));
        if (si.inv() == si.p().getInventory() || si.cursor()) { p.dueno = si.p().getUuidAsString(); p.visto = System.currentTimeMillis(); }
    }
    static void anular(Sitio x, String motivo) {
        if (x.cursor()) x.p().currentScreenHandler.setCursorStack(ItemStack.EMPTY);
        else x.inv().setStack(x.slot(), ItemStack.EMPTY);
        Perfil pf = Datos.perfil(x.p().getUuid(), x.p().getGameProfile().getName());
        Equipo.registro(pf, "anulada " + motivo);
        QuantumDungeons.LOG.warn("[Dungeons] {}: arma anulada ({})", x.p().getGameProfile().getName(), motivo);
        Txt.msg(x.p(), "&cSe retiró una copia no válida de un arma de mazmorra. Si crees que es un error, avisa al staff (queda registrado).");
        Datos.marcar();
    }

    /** ¿El jugador ya tiene (o tiene pendiente de entrega) una pieza viva con esa definición? */
    public static boolean tiene(java.util.UUID jugador, String def) {
        String u = jugador.toString();
        for (Pieza p : net.quantum.dungeons.progression.Datos.armas.values())
            if (!p.retirada && def.equals(p.def) && u.equals(p.dueno)) return true;
        var pf = net.quantum.dungeons.progression.Datos.perfilSiExiste(jugador);
        if (pf != null) for (String id : pf.entregas) { Pieza p = net.quantum.dungeons.progression.Datos.armas.get(id); if (p != null && !p.retirada && def.equals(p.def)) return true; }
        return false;
    }

    /** Actualiza el arma en mano y el orbe activos del perfil. Devuelve true si cambiaron (hay que recalcular). */
    public static boolean activa(ServerPlayerEntity p) {
        Perfil pf = Datos.perfilSiExiste(p.getUuid());
        if (pf == null) return false;
        Pieza a = enMano(p), o = orbe(p);
        if (a != null && a.d() != null && (a.d().tipo.equals("orbe") || a.d().armadura())) a = null;
        String ua = a == null ? null : a.uid, uo = o == null ? null : o.uid;
        Map<String, String> arm = armaduraPuesta(p);
        if (Objects.equals(ua, pf.armaActiva) && Objects.equals(uo, pf.orbeActivo) && arm.equals(pf.armaduraActiva)) return false;
        pf.armaActiva = ua; pf.orbeActivo = uo; pf.armaduraActiva = arm;
        return true;
    }
    static final net.minecraft.entity.EquipmentSlot[] HUECOS = {net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET};
    /** Armadura válida puesta: solo cuenta la pieza firmada, del dueño correcto (validar) y en su hueco. */
    public static Map<String, String> armaduraPuesta(ServerPlayerEntity p) {
        Map<String, String> m = new TreeMap<>();
        for (int i = 0; i < 4; i++) {
            Pieza x = validar(p.getEquippedStack(HUECOS[i]));
            if (x == null || x.retirada || x.d() == null || !x.d().tipo.equals(Catalogo.PIEZAS.get(i))) continue;
            if (m.containsValue(x.uid)) continue;
            m.put(Catalogo.PIEZAS.get(i), x.uid);
        }
        return m;
    }
    /** Arma válida en la mano principal (o null). */
    public static Pieza enMano(ServerPlayerEntity p) { return validar(p.getMainHandStack()); }
    /** Primer orbe válido del inventario (o null). */
    public static Pieza orbe(ServerPlayerEntity p) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.size(); i++) { Pieza x = validar(inv.getStack(i)); if (x != null && x.d() != null && x.d().tipo.equals("orbe")) return x; }
        return null;
    }
}
