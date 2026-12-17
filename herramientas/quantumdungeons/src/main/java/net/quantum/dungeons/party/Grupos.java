package net.quantum.dungeons.party;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;

import java.util.*;

/** Grupos, invitaciones, Party Finder y confirmación de preparación. */
public final class Grupos {
    private Grupos() {}
    public static final Map<UUID, Grupo> DE = new HashMap<>();
    public static final List<Grupo> TODOS = new ArrayList<>();

    public static Grupo de(UUID u) { return DE.get(u); }
    public static Grupo crear(ServerPlayerEntity p) {
        Grupo g = de(p.getUuid());
        if (g != null) return g;
        g = new Grupo(p.getUuid());
        DE.put(p.getUuid(), g); TODOS.add(g);
        return g;
    }
    static String n(UUID u) { ServerPlayerEntity p = QuantumDungeons.jugador(u); return p != null ? p.getGameProfile().getName() : Datos.perfil(u, null).nombre; }
    public static void avisar(Grupo g, String m) { for (UUID u : g.miembros) { ServerPlayerEntity p = QuantumDungeons.jugador(u); if (p != null) Txt.msg(p, m); } }

    public static void invitar(ServerPlayerEntity p, ServerPlayerEntity o) {
        Grupo g = crear(p);
        if (!g.lider.equals(p.getUuid())) { Txt.msg(p, "&cSolo el líder puede invitar."); return; }
        if (g.miembros.size() >= Cfg.general.maxJugadoresGrupo) { Txt.msg(p, "&cEl grupo está lleno (" + Cfg.general.maxJugadoresGrupo + ")."); return; }
        if (de(o.getUuid()) != null) { Txt.msg(p, "&c" + o.getGameProfile().getName() + " ya está en un grupo."); return; }
        g.invitados.add(o.getUuid());
        Txt.msg(p, "&aInvitación enviada a &f" + o.getGameProfile().getName() + "&a.");
        o.sendMessage(Txt.t(Txt.P + "&f" + p.getGameProfile().getName() + " &7te invita a su grupo de mazmorras. ")
            .append(Txt.boton("&a&l[Aceptar]", "/dungeons party accept " + p.getGameProfile().getName(), "&7Unirte al grupo")), false);
    }
    public static void aceptar(ServerPlayerEntity p, ServerPlayerEntity lider) {
        Grupo g = de(lider.getUuid());
        if (g == null || (!g.invitados.contains(p.getUuid()) && !g.publico)) { Txt.msg(p, "&cNo tienes invitación de ese grupo."); return; }
        unir(p, g);
    }
    public static void unir(ServerPlayerEntity p, Grupo g) {
        if (de(p.getUuid()) != null) { Txt.msg(p, "&cYa estás en un grupo. Usa &e/dungeons party leave&c."); return; }
        if (g.miembros.size() >= Cfg.general.maxJugadoresGrupo) { Txt.msg(p, "&cEl grupo está lleno."); return; }
        if (Datos.perfil(p.getUuid(), null).nivel() < g.nivelMinimo) { Txt.msg(p, "&cEste grupo pide nivel de mazmorra " + g.nivelMinimo + "."); return; }
        if (QuantumDungeons.instancias.de(g.lider) != null) { Txt.msg(p, "&cEse grupo ya está en una expedición."); return; }
        g.invitados.remove(p.getUuid());
        g.miembros.add(p.getUuid()); DE.put(p.getUuid(), g); g.listos.clear();
        avisar(g, "&a" + p.getGameProfile().getName() + " se une al grupo &8(" + g.miembros.size() + "/" + Cfg.general.maxJugadoresGrupo + ")");
    }
    public static void salir(UUID u) {
        Grupo g = de(u);
        if (g == null) return;
        g.miembros.remove(u); DE.remove(u); g.listos.clear(); g.cuentaAtras = -1;
        if (g.miembros.isEmpty()) { TODOS.remove(g); return; }
        if (g.lider.equals(u)) g.lider = g.miembros.get(0);
        avisar(g, "&7" + n(u) + " ha salido del grupo. Líder: &f" + n(g.lider));
    }

    public static void finder(ServerPlayerEntity p) {
        Txt.raw(p, "&8&m          &r &f" + Txt.LUPA + " &5&lParty Finder &8&m          ");
        int n = 0;
        for (Grupo g : TODOS) {
            if (!g.publico || QuantumDungeons.instancias.de(g.lider) != null) continue;
            FloorDef f = net.quantum.dungeons.core.Cfg.PISOS.get(g.piso);
            Set<String> clases = new TreeSet<>();
            for (UUID u : g.miembros) clases.add(Datos.perfil(u, null).clase);
            MutableText t = Txt.t(" &f" + n(g.lider) + " &8· &d" + (f == null ? g.piso : f.nombre) + " &8· &7" + g.miembros.size() + "/" + Cfg.general.maxJugadoresGrupo
                + " &8· &7nivel " + g.nivelMinimo + "+ &8· &7" + String.join(", ", clases) + (g.descripcion.isEmpty() ? "" : " &8· &f" + g.descripcion) + " ");
            t.append(Txt.boton("&a[Unirse]", "/dungeons party accept " + n(g.lider), "&7Entrar a este grupo"));
            p.sendMessage(t, false);
            n++;
        }
        if (n == 0) Txt.raw(p, " &7No hay grupos públicos. Crea uno con &e/dungeons party public [descripción]&7.");
    }

    public static void info(ServerPlayerEntity p) {
        Grupo g = de(p.getUuid());
        if (g == null) { Txt.msg(p, "&7No estás en un grupo. Puedes entrar solo con &e/dungeons join <piso>&7."); return; }
        FloorDef f = Cfg.PISOS.get(g.piso);
        Txt.raw(p, "&8&m        &r &5&lTu grupo &8&m        ");
        Txt.raw(p, " &7Piso: &d" + (f == null ? g.piso : f.nombre) + " &8· &7" + (g.publico ? "&aPúblico" : "&7Privado"));
        for (UUID u : g.miembros) {
            Perfil pf = Datos.perfil(u, null);
            Txt.raw(p, "  " + (u.equals(g.lider) ? "&6★ " : "&7• ") + "&f" + n(u) + " &8· &7" + pf.clase + " &8· &bNv " + pf.nivel() + (g.listos.contains(u) ? " &a✔ listo" : ""));
        }
    }

    /** Confirmación de preparación: el líder la lanza, todos pulsan [Listo] y empieza la cuenta atrás. */
    public static void pedirListos(ServerPlayerEntity lider, Grupo g) {
        g.listos.clear(); g.listos.add(lider.getUuid());
        for (UUID u : g.miembros) {
            ServerPlayerEntity p = QuantumDungeons.jugador(u);
            if (p == null || u.equals(lider.getUuid())) continue;
            p.sendMessage(Txt.t(Txt.P + "&f¿Listo para la expedición? ").append(Txt.boton("&a&l[LISTO]", "/dungeons ready", "&7Confirmar")), false);
        }
        comprobar(g);
    }
    public static void listo(ServerPlayerEntity p) {
        Grupo g = de(p.getUuid());
        if (g == null) return;
        g.listos.add(p.getUuid());
        avisar(g, "&a" + p.getGameProfile().getName() + " está listo &8(" + g.listos.size() + "/" + g.miembros.size() + ")");
        comprobar(g);
    }
    static void comprobar(Grupo g) {
        if (g.listos.containsAll(g.miembros) && g.cuentaAtras < 0) { g.cuentaAtras = Cfg.general.segundosPreparacion * 20; avisar(g, "&e¡Todos listos! &7La expedición empieza en " + Cfg.general.segundosPreparacion + " s."); }
    }
    /** Desconectados fuera de expedición: si no vuelven en 60 s salen del grupo. */
    public static final Map<UUID, Long> AUSENTES = new HashMap<>();
    public static void desconectado(UUID u) { if (de(u) != null) { AUSENTES.put(u, System.currentTimeMillis() + 60_000); avisar(de(u), "&e" + n(u) + " &7se desconectó. Tiene &f60 s&7 para volver o saldrá del grupo."); } }
    public static void conectado(UUID u) { if (AUSENTES.remove(u) != null && de(u) != null) avisar(de(u), "&a" + n(u) + " &7volvió al grupo."); }
    public static void tick() {
        if (!AUSENTES.isEmpty()) {
            long ahora = System.currentTimeMillis();
            for (var e : new ArrayList<>(AUSENTES.entrySet())) if (ahora > e.getValue()) { AUSENTES.remove(e.getKey()); if (QuantumDungeons.instancias.de(e.getKey()) == null) salir(e.getKey()); }
        }
        for (Grupo g : new ArrayList<>(TODOS)) {
            if (g.cuentaAtras < 0) continue;
            g.cuentaAtras--;
            if (g.cuentaAtras > 0 && g.cuentaAtras % 20 == 0 && g.cuentaAtras <= 100) avisar(g, "&e" + g.cuentaAtras / 20 + "...");
            if (g.cuentaAtras == 0) { g.cuentaAtras = -1; QuantumDungeons.empezar(g); }
        }
    }
}
