package net.quantum.dungeons.gui;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.gear.*;
import net.quantum.dungeons.progression.Creditos;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import java.util.*;

/**
 * Menús del equipo RPG: resumen, mis armas, Forjador de Esencias (estrellas, encantamientos, reciclaje),
 * mercado de armas, cartera de Créditos de Expedición, bolsa de consumibles y colección.
 * Las armas son objetos físicos; la forja siempre trabaja sobre la que tienes en la mano principal.
 */
public final class MenusEquipo {
    private MenusEquipo() {}
    static Perfil pf(ServerPlayerEntity p) { return Datos.perfil(p.getUuid(), p.getGameProfile().getName()); }
    static void sonar(ServerPlayerEntity p, boolean bien) { p.playSoundToPlayer(bien ? SoundEvents.BLOCK_SMITHING_TABLE_USE : SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.PLAYERS, 0.7f, bien ? 1.1f : 0.6f); }
    static void resultado(ServerPlayerEntity p, String r, String bien) { boolean ok = !r.startsWith("&"); sonar(p, ok); Txt.msg(p, ok ? bien : r); }
    static int descubiertos(Perfil pf) { int n = 0; for (String id : pf.descubiertos) if (Catalogo.get(id) != null) n++; return n; }
    static String esencias(Perfil pf) { return Forja.nombreEsencia("espectral") + " §f" + pf.esencia("espectral") + "  " + Forja.nombreEsencia("silvestre") + " §f" + pf.esencia("silvestre") + "  " + Forja.nombreEsencia("telurica") + " §f" + pf.esencia("telurica"); }

    // ------------------------------------------------------------------ resumen
    public static void equipo(ServerPlayerEntity p) {
        Perfil pf = pf(p);
        Pieza mano = Armas.enMano(p);
        Menu m = new Menu("§8Equipo de mazmorra", 5).marco(Items.BLACK_STAINED_GLASS_PANE);
        m.poner(4, mano == null ? Menu.icono(Items.BARRIER, "§7Sin arma de mazmorra en la mano", "§7Toma una de tus armas para ver", "§7sus estadísticas y forjarla.")
            : Equipo.icono(mano, null, "§7Nivel de clase " + pf.nivelClase(pf.clase) + " · nivel de mazmorra " + pf.nivel()), null);
        var tot = Equipo.de(p.getUuid());
        int[] huecos = {10, 11, 15, 16};
        String[] nombres = {"Casco", "Pechera", "Grebas", "Botas"};
        for (int i = 0; i < 4; i++) {
            Pieza x = tot.armadura.get(Catalogo.PIEZAS.get(i));
            m.poner(huecos[i], x == null ? Menu.icono(Items.GRAY_STAINED_GLASS_PANE, "§7" + nombres[i] + ": vacío", "§7Ponte una pieza de armadura", "§7de mazmorra en este hueco.") : Equipo.icono(x, null, "§7Puesta"), null);
        }
        List<String> bl = new ArrayList<>();
        if (tot.bonosActivos.isEmpty()) bl.add("§7Ponte 2 o 4 piezas del mismo conjunto.");
        for (String b : tot.bonosActivos) bl.add("§a✔ §f" + b);
        m.poner(13, Menu.icono(Items.NETHER_STAR, "§e§lBonos de conjunto", bl.toArray(new String[0])), null);
        m.poner(19, Menu.icono(Items.CHEST, "§b§lMis armas", "§7Todas las armas a tu nombre:", "§7dónde están y cómo van.", "", "§eClic para ver"), (pl, a, b) -> arsenal(pl, 0, null));
        m.poner(21, Menu.icono(Items.SMITHING_TABLE, "§5§lForjador de Esencias", "§7Estrellas, encantamientos y reciclaje", "§7del arma que tienes en la mano.", "", "§eClic para abrir"), (pl, a, b) -> forja(pl));
        m.poner(23, Menu.icono(Items.EMERALD, "§a§lMercado de armas", "§7Compra y vende armas por", "§7Créditos de Expedición.", "", "§eClic para abrir"), (pl, a, b) -> mercado(pl, 0));
        m.poner(25, Menu.icono(Items.GOLD_INGOT, "§6§lCartera: §f" + Creditos.fmt(pf.creditos), "§7" + esencias(pf).replace("  ", "\n§7"), "", "§eClic: historial"), (pl, a, b) -> bolsa2(pl));
        m.poner(30, Menu.icono(Items.RECOVERY_COMPASS, "§dMedidor RNG", "§7El arma que persigues en cada piso."), (pl, a, b) -> net.quantum.dungeons.reward.Medidor.menu(pl));
        m.poner(32, Menu.icono(Items.ENDER_CHEST, "§5Recompensas pendientes"), (pl, a, b) -> CofresFinales.pendientes(pl));
        m.poner(38, Menu.icono(Items.BUNDLE, "§7Consumibles"), (pl, a, b) -> bolsa(pl));
        m.poner(42, Menu.icono(Items.BOOK, "§7Colección §8(" + descubiertos(pf) + ")"), (pl, a, b) -> coleccion(pl, 0));
        m.abrir(p);
    }

    // ------------------------------------------------------------------ mis armas
    /** Armas a nombre del jugador según el registro (inventario, cofres, entregas pendientes y mercado). */
    public static void arsenal(ServerPlayerEntity p, int pagina, String modo) {
        Perfil pf = pf(p);
        String yo = p.getUuidAsString();
        Set<String> encima = new HashSet<>();
        for (int i = 0; i < p.getInventory().size(); i++) { String u = Armas.uid(p.getInventory().getStack(i)); if (u != null) encima.add(u); }
        List<Pieza> l = new ArrayList<>();
        for (Pieza x : Datos.armas.values()) if (!x.retirada && (yo.equals(x.dueno) || pf.entregas.contains(x.uid))) l.add(x);
        l.sort(Comparator.comparing((Pieza x) -> -x.rar().ordinal()).thenComparing(x -> -x.estrellas).thenComparing(x -> x.def));
        int porPag = 36, pags = Math.max(1, (l.size() + porPag - 1) / porPag);
        pagina = Math.max(0, Math.min(pagina, pags - 1));
        Menu m = new Menu("§8Mis armas §7(" + l.size() + ")", 6).marco(Items.BLACK_STAINED_GLASS_PANE);
        int slot = 9; final int fp = pagina;
        for (int i = pagina * porPag; i < l.size() && i < (pagina + 1) * porPag; i++) {
            Pieza x = l.get(i);
            String donde = Forja.enVenta(x.uid) ? "§eEn el mercado" : pf.entregas.contains(x.uid) ? "§eEsperando hueco en tu inventario" : encima.contains(x.uid) ? "§aEn tu inventario" : "§7Guardada (cofre o cofre de ender)";
            m.poner(slot++, Equipo.icono(x, null, "§7Dónde: " + donde, x.bloqueada ? "§8Protegida" : ""), null);
        }
        if (l.isEmpty()) m.poner(22, Menu.icono(Items.BARRIER, "§7No tienes armas de mazmorra"), null);
        if (pagina > 0) m.poner(45, Menu.icono(Items.ARROW, "§7Anterior"), (pl, a, b) -> arsenal(pl, fp - 1, modo));
        if (pagina < pags - 1) m.poner(53, Menu.icono(Items.ARROW, "§7Siguiente"), (pl, a, b) -> arsenal(pl, fp + 1, modo));
        m.poner(49, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, a, b) -> equipo(pl));
        m.abrir(p);
    }

    // ------------------------------------------------------------------ Forjador de Esencias
    public static void forja(ServerPlayerEntity p) {
        Perfil pf = pf(p);
        String bl = Forja.bloqueo(p);
        if (bl != null) { Txt.msg(p, bl); return; }
        Pieza x = Armas.enMano(p);
        Menu m = new Menu("§5Forjador de Esencias", 5).marco(Items.PURPLE_STAINED_GLASS_PANE);
        m.poner(40, Menu.icono(Items.GOLD_INGOT, "§6" + Creditos.fmt(pf.creditos), "§7" + esencias(pf).replace("  ", "\n§7")), null);
        if (x == null || x.d() == null) {
            m.poner(22, Menu.icono(Items.BARRIER, "§7Toma un arma de mazmorra en la mano", "§7La forja trabaja con el arma que", "§7tienes en la mano principal."), null);
            m.abrir(p); return;
        }
        String uid = x.uid, t = Forja.tipoEsencia(x);
        m.poner(4, Equipo.icono(x, null), null);
        // estrellas
        long[] c = Forja.costoEstrella(x);
        if (c == null) m.poner(20, Menu.icono(Items.NETHER_STAR, "§e" + "★".repeat(x.estrellas) + " §7Máximo de estrellas"), null);
        else m.poner(20, Menu.icono(Items.NETHER_STAR, "§e§lSubir a " + (x.estrellas + 1) + "★",
            "§7Coste: " + Forja.nombreEsencia(t) + " §f" + c[0] + " §8(tienes " + pf.esencia(t) + ")", "§7      §6" + Creditos.fmt(c[1]) + " §8(tienes " + Creditos.fmt(pf.creditos) + ")",
            "", "§7Cada estrella: +12% a las estadísticas principales", "§7(daño, vida, defensa, daño elemental y fuerza),", "§7solo dentro de la mazmorra. No afecta a crítico,", "§7robo de vida, velocidad ni recarga.", "", "§eClic para confirmar"),
            (pl, a, b) -> { resultado(pl, Forja.estrella(pl, uid), "&e" + Txt.ESTRELLA + " ¡Estrella añadida!"); forja(pl); });
        // encantamientos
        m.poner(22, Menu.icono(Items.ENCHANTED_BOOK, "§b§lEncantamientos", "§7Huecos: §f" + x.encantos.size() + "/" + Encantamientos.huecos(x.rar()), "§7Aplica los que hayas desbloqueado.", "", "§eClic para ver"), (pl, a, b) -> encantar(pl));
        // reciclar
        long n = Forja.rendimiento(x);
        m.poner(24, x.bloqueada ? Menu.icono(Items.GRAY_DYE, "§7Reciclar", "§8Arma protegida") : Menu.icono(Items.GRINDSTONE, "§c§lReciclar", "§7Obtienes exactamente: " + Forja.nombreEsencia(t) + " §f" + n, "§7El arma desaparece para siempre.", "", "§eClic para revisar"), x.bloqueada ? null : (pl, a, b) -> confirmarReciclar(pl, uid));
        m.poner(31, Menu.icono(x.bloqueada ? Items.IRON_BARS : Items.TRIPWIRE_HOOK, x.bloqueada ? "§aProtegida" : "§7Sin proteger", "§7Protegida: no se puede reciclar ni vender.", "§eClic para cambiar"), (pl, a, b) -> { Txt.msg(pl, Forja.bloquear(pl, uid)); forja(pl); });
        m.poner(36, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, a, b) -> equipo(pl));
        m.abrir(p);
    }
    static void confirmarReciclar(ServerPlayerEntity p, String uid) {
        Pieza x = Armas.enMano(p);
        if (x == null || !x.uid.equals(uid)) { forja(p); return; }
        long n = Forja.rendimiento(x);
        Menu m = new Menu("§c¿Reciclar " + x.d().nombre + "?", 3).marco(Items.RED_STAINED_GLASS_PANE);
        m.poner(13, Equipo.icono(x, null), null);
        m.poner(11, Menu.icono(Items.LIME_CONCRETE, "§a§lSí, reciclar", "§7Recibes " + Forja.nombreEsencia(Forja.tipoEsencia(x)) + " §f" + n, "§cNo se puede deshacer."), (pl, a, b) -> {
            String r = Forja.reciclar(pl, uid); sonar(pl, !r.startsWith("&")); Txt.msg(pl, r.startsWith("&") ? r : "&d" + Txt.CRISTAL + " Reciclada: &f" + r); pl.closeHandledScreen(); });
        m.poner(15, Menu.icono(Items.RED_CONCRETE, "§cCancelar"), (pl, a, b) -> forja(pl));
        m.abrir(p);
    }
    static void encantar(ServerPlayerEntity p) {
        Perfil pf = pf(p);
        Pieza x = Armas.enMano(p);
        if (x == null) { forja(p); return; }
        String uid = x.uid, t = Forja.tipoEsencia(x);
        Menu m = new Menu("§bEncantar " + x.d().nombre, 4).marco(Items.CYAN_STAINED_GLASS_PANE);
        int slot = 10;
        for (Encantamientos.Def d : Encantamientos.DEFS.values()) {
            int des = pf.encantos.getOrDefault(d.id, 0), act = x.encanto(d.id);
            int nivel = Math.min(des, d.maximo);
            String col = switch (d.categoria) { case "especial" -> "§d"; case "avanzado" -> "§b"; default -> "§a"; };
            List<String> l = new ArrayList<>(List.of("§8" + d.categoria, "§7" + d.texto, "§7Máximo: " + Encantamientos.romano(d.maximo), "", "§7En el arma: §f" + (act == 0 ? "—" : Encantamientos.romano(act)), "§7Desbloqueado: §f" + (des == 0 ? "no" : Encantamientos.romano(nivel))));
            String motivo = des == 0 ? "Se desbloquea como recompensa de mazmorra." : Encantamientos.puede(x, d.id, nivel, des);
            if (motivo == null) { long[] c = Forja.costoEncanto(d.id, nivel); l.add(""); l.add("§7Coste: " + Forja.nombreEsencia(t) + " §f" + c[0] + " §7+ §6" + Creditos.fmt(c[1])); l.add("§eClic: aplicar " + Encantamientos.romano(nivel)); }
            else { l.add(""); l.add("§8" + motivo); }
            m.poner(slot++, Menu.icono(des == 0 ? Items.BOOK : Items.ENCHANTED_BOOK, col + d.nombre, l.toArray(new String[0])), motivo == null ? (pl, a, b) -> { resultado(pl, Forja.encantar(pl, uid, d.id, nivel), "&b✦ " + d.nombre + " " + Encantamientos.romano(nivel) + " aplicado."); encantar(pl); } : null);
            if (slot == 17) slot = 19;
        }
        m.poner(31, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, a, b) -> forja(pl));
        m.abrir(p);
    }

    // ------------------------------------------------------------------ mercado
    public static void mercado(ServerPlayerEntity p, int pagina) {
        Perfil pf = pf(p);
        List<Forja.Oferta> l = new ArrayList<>(Forja.mercado);
        l.sort(Comparator.comparingLong(o -> -o.fecha));
        int porPag = 36, pags = Math.max(1, (l.size() + porPag - 1) / porPag);
        pagina = Math.max(0, Math.min(pagina, pags - 1));
        Menu m = new Menu("§aMercado de armas §7(" + l.size() + ")", 6).marco(Items.GREEN_STAINED_GLASS_PANE);
        int slot = 9; final int fp = pagina;
        for (int i = pagina * porPag; i < l.size() && i < (pagina + 1) * porPag; i++) {
            Forja.Oferta o = l.get(i); Pieza x = Armas.get(o.uid);
            if (x == null) continue;
            boolean mia = o.vendedor.equals(p.getUuidAsString());
            m.poner(slot++, Equipo.icono(x, null, "§7Vende: §f" + o.nombreVendedor, "§7Precio: §6" + Creditos.fmt(o.precio), "", mia ? "§eClic: retirar del mercado" : "§eClic: comprar"),
                (pl, a, b) -> { if (mia) { String r = Forja.retirarOferta(pl, o.id); resultado(pl, r, "&aArma retirada del mercado; vuelve a tu inventario."); mercado(pl, fp); } else confirmarCompra(pl, o); });
        }
        if (l.isEmpty()) m.poner(22, Menu.icono(Items.BARRIER, "§7No hay armas a la venta"), null);
        Pieza mano = Armas.enMano(p);
        m.poner(49, mano == null ? Menu.icono(Items.GRAY_DYE, "§7Vender el arma en mano", "§8Toma un arma de mazmorra en la mano.") : Menu.icono(Items.GOLD_NUGGET, "§a§lVender " + mano.nombre(), "§7Precio mínimo: §6" + Creditos.fmt(Forja.precioMinimo(mano)), "§7Comisión: " + Math.round(Forja.C.comision * 100) + "%", "", "§eClic para poner precio"), mano == null ? null : (pl, a, b) -> precio(pl, mano.uid, Forja.precioMinimo(mano)));
        m.poner(48, Menu.icono(Items.GOLD_INGOT, "§6" + Creditos.fmt(pf.creditos)), null);
        if (pagina > 0) m.poner(45, Menu.icono(Items.ARROW, "§7Anterior"), (pl, a, b) -> mercado(pl, fp - 1));
        if (pagina < pags - 1) m.poner(53, Menu.icono(Items.ARROW, "§7Siguiente"), (pl, a, b) -> mercado(pl, fp + 1));
        m.poner(50, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, a, b) -> equipo(pl));
        m.abrir(p);
    }
    static void confirmarCompra(ServerPlayerEntity p, Forja.Oferta o) {
        Pieza x = Armas.get(o.uid); if (x == null) { mercado(p, 0); return; }
        Menu m = new Menu("§a¿Comprar por " + Creditos.fmt(o.precio) + "?", 3).marco(Items.GREEN_STAINED_GLASS_PANE);
        m.poner(13, Equipo.icono(x, null, "§7Vende: §f" + o.nombreVendedor), null);
        m.poner(11, Menu.icono(Items.LIME_CONCRETE, "§a§lComprar", "§7Pagas §6" + Creditos.fmt(o.precio), "§7Tienes §6" + Creditos.fmt(pf(p).creditos)), (pl, a, b) -> { pl.closeHandledScreen(); resultado(pl, Forja.comprar(pl, o.id), "&aCompra hecha. El arma está en tu inventario."); });
        m.poner(15, Menu.icono(Items.RED_CONCRETE, "§cCancelar"), (pl, a, b) -> mercado(pl, 0));
        m.abrir(p);
    }
    static void precio(ServerPlayerEntity p, String uid, long precio) {
        Pieza x = Armas.enMano(p); if (x == null || !x.uid.equals(uid)) { mercado(p, 0); return; }
        long min = Forja.precioMinimo(x);
        long pr = Math.max(min, precio);
        Menu m = new Menu("§aPrecio: " + Creditos.fmt(pr), 3).marco(Items.GREEN_STAINED_GLASS_PANE);
        long[] pasos = {-1000, -100, -10, 10, 100, 1000};
        int[] slots = {10, 11, 12, 14, 15, 16};
        for (int i = 0; i < pasos.length; i++) { long d = pasos[i]; m.poner(slots[i], Menu.icono(d < 0 ? Items.RED_DYE : Items.LIME_DYE, (d < 0 ? "§c" : "§a+") + d), (pl, a, b) -> precio(pl, uid, pr + d)); }
        m.poner(13, Equipo.icono(x, null, "§7Precio: §6" + Creditos.fmt(pr), "§7Mínimo: §6" + Creditos.fmt(min), "§7Recibirás: §6" + Creditos.fmt(Math.round(pr * (1 - Forja.C.comision)))), null);
        m.poner(22, Menu.icono(Items.EMERALD, "§a§lPoner a la venta", "§7El arma queda en custodia del mercado", "§7hasta que alguien la compre o la retires."), (pl, a, b) -> { pl.closeHandledScreen(); resultado(pl, Forja.vender(pl, uid, pr), "&aTu arma está a la venta por &6" + Creditos.fmt(pr) + "&a."); });
        m.poner(18, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, a, b) -> mercado(pl, 0));
        m.abrir(p);
    }

    // ------------------------------------------------------------------ cartera
    public static void bolsa2(ServerPlayerEntity p) {
        Perfil pf = pf(p);
        Txt.msg(p, "&6Cartera: &f" + Creditos.fmt(pf.creditos) + " &8· " + esencias(pf).replace("§", "&"));
        Txt.raw(p, "&7Últimos movimientos de Créditos de Expedición:");
        int desde = Math.max(0, pf.historialCE.size() - 12);
        for (int i = pf.historialCE.size() - 1; i >= desde; i--) Txt.raw(p, " &8" + pf.historialCE.get(i));
        if (pf.historialCE.isEmpty()) Txt.raw(p, " &8(vacío)");
        p.closeHandledScreen();
    }

    // ------------------------------------------------------------------ bolsa, colección, registro
    public static void bolsa(ServerPlayerEntity p) {
        Perfil pf = pf(p);
        boolean dentro = QuantumDungeons.instancias.de(p.getUuid()) != null;
        Menu m = new Menu("§8Bolsa", 6);
        int i = 0;
        List<String> ids = new ArrayList<>(pf.materiales.keySet());
        ids.sort(Comparator.comparing((String id) -> Catalogo.get(id) == null ? "z" : Catalogo.get(id).tipo).thenComparing(id -> id));
        for (String id : ids) {
            if (i >= 45) break;
            Catalogo.Def d = Catalogo.get(id); int n = pf.materiales.getOrDefault(id, 0);
            if (d == null || n <= 0 || !d.tipo.equals("consumible")) continue;
            boolean cons = d.tipo.equals("consumible");
            ItemStack ic = Equipo.iconoDef(d, Math.min(64, n), "§7Tienes: §f" + n, cons ? (dentro ? "§eClic: usar" : "§8Se usa dentro de la mazmorra (o /dungeons usar " + id + ")") : "§8Material de forja");
            m.poner(i++, ic, cons && dentro ? (pl, a, b) -> { var in = QuantumDungeons.instancias.de(pl.getUuid()); if (in != null) in.accion(pl, "usar:" + id); bolsa(pl); } : null);
        }
        if (i == 0) m.poner(22, Menu.icono(Items.BARRIER, "§7Bolsa vacía"), null);
        for (int k = 45; k < 54; k++) m.poner(k, Menu.vacio(), null);
        m.poner(49, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, a, b) -> equipo(pl));
        m.abrir(p);
    }
    public static void coleccion(ServerPlayerEntity p, int pagina) {
        Perfil pf = pf(p);
        List<Catalogo.Def> l = new ArrayList<>(); for (Catalogo.Def d : Catalogo.D.objetos.values()) if (d.equipable()) l.add(d);
        int porPag = 45, pags = Math.max(1, (l.size() + porPag - 1) / porPag);
        pagina = Math.max(0, Math.min(pagina, pags - 1));
        Menu m = new Menu("§8Colección §7(" + descubiertos(pf) + "/" + l.size() + ")", 6);
        final int fp = pagina;
        for (int i = 0; i < porPag && pagina * porPag + i < l.size(); i++) {
            Catalogo.Def d = l.get(pagina * porPag + i);
            boolean visto = pf.descubiertos.contains(d.id);
            m.poner(i, visto ? Equipo.iconoDef(d, 1) : Menu.icono(Items.GRAY_DYE, "§8???", "§7" + Equipo.tipoBonito(d.tipo) + " · " + d.rar().etiqueta(), "§8Piso: " + d.piso), null);
        }
        for (int k = 45; k < 54; k++) m.poner(k, Menu.vacio(), null);
        if (pagina > 0) m.poner(45, Menu.icono(Items.ARROW, "§7Anterior"), (pl, d, s) -> coleccion(pl, fp - 1));
        if (pagina < pags - 1) m.poner(53, Menu.icono(Items.ARROW, "§7Siguiente"), (pl, d, s) -> coleccion(pl, fp + 1));
        m.poner(49, Menu.icono(Items.OAK_DOOR, "§7Volver"), (pl, d, s) -> equipo(pl));
        m.abrir(p);
    }
    public static void registro(ServerPlayerEntity p) {
        Perfil pf = pf(p);
        Txt.msg(p, "&7Últimos movimientos de objetos:");
        int desde = Math.max(0, pf.registro.size() - 15);
        for (int i = desde; i < pf.registro.size(); i++) Txt.raw(p, " &8" + pf.registro.get(i));
        if (pf.registro.isEmpty()) Txt.raw(p, " &8(vacío)");
    }
}
