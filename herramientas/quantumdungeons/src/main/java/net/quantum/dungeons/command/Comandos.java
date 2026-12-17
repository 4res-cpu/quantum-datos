package net.quantum.dungeons.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.MutableText;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.classsystem.Clases;
import net.quantum.dungeons.combat.Enemigo;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.editor.Editor;
import net.quantum.dungeons.instance.*;
import net.quantum.dungeons.party.Grupo;
import net.quantum.dungeons.party.Grupos;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import net.quantum.dungeons.room.RoomDef;
import net.quantum.dungeons.room.Salas;
import net.quantum.dungeons.security.Objetos;

import java.util.*;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

/** /dungeons y /dungeons admin. */
public final class Comandos {
    private Comandos() {}
    interface Acc { void run(ServerPlayerEntity p, CommandContext<ServerCommandSource> c) throws Exception; }
    static int j(CommandContext<ServerCommandSource> c, Acc a) {
        try { a.run(c.getSource().getPlayerOrThrow(), c); } catch (Exception e) { c.getSource().sendError(Txt.t("§c" + e.getMessage())); }
        return 1;
    }
    static final SuggestionProvider<ServerCommandSource> PISOS = (c, b) -> CommandSource.suggestMatching(Cfg.PISOS.keySet(), b);
    static final SuggestionProvider<ServerCommandSource> CLASES = (c, b) -> CommandSource.suggestMatching(Clases.DEFS.keySet(), b);
    static final SuggestionProvider<ServerCommandSource> SALAS = (c, b) -> CommandSource.suggestMatching(Salas.SALAS.keySet(), b);

    public static void registrar(CommandDispatcher<ServerCommandSource> d) {
        var raiz = literal("dungeons").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.Menus.principal(p)))
            .then(literal("chat").executes(c -> j(c, (p, x) -> menu(p))))
            .then(literal("recycle").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.Menus.reciclador(p))))
            .then(literal("results").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.Menus.resultados(p))))
            .then(literal("join").executes(c -> j(c, (p, x) -> unirse(p, null))).then(argument("piso", StringArgumentType.word()).suggests(PISOS).executes(c -> j(c, (p, x) -> unirse(p, StringArgumentType.getString(x, "piso"))))))
            .then(literal("leave").executes(c -> j(c, (p, x) -> { if (QuantumDungeons.instancias.de(p.getUuid()) != null || Datos.retornos.containsKey(p.getUuid())) QuantumDungeons.instancias.salir(p); else { Grupos.salir(p.getUuid()); Txt.msg(p, "&7Has salido del grupo."); } })))
            .then(literal("ready").executes(c -> j(c, (p, x) -> Grupos.listo(p))))
            .then(literal("finder").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.Menus.finder(p))))
            .then(literal("map").executes(c -> j(c, (p, x) -> { Instancia in = QuantumDungeons.instancias.de(p.getUuid()); if (in == null) Txt.msg(p, "&7No estás en una expedición."); else in.mapa(p); })))
            .then(literal("profile").executes(c -> j(c, (p, x) -> perfil(p, p.getUuid(), p.getGameProfile().getName())))
                .then(argument("jugador", EntityArgumentType.player()).executes(c -> j(c, (p, x) -> { ServerPlayerEntity o = EntityArgumentType.getPlayer(x, "jugador"); perfil(p, o.getUuid(), o.getGameProfile().getName()); }))))
            .then(literal("classes").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.Menus.clases(p)))
                .then(argument("clase", StringArgumentType.word()).suggests(CLASES).executes(c -> j(c, (p, x) -> elegirClase(p, StringArgumentType.getString(x, "clase"))))))
            .then(literal("leaderboard").executes(c -> j(c, (p, x) -> ranking(p, null))).then(argument("piso", StringArgumentType.word()).suggests(PISOS).executes(c -> j(c, (p, x) -> ranking(p, StringArgumentType.getString(x, "piso"))))))
            .then(literal("rewards").executes(c -> j(c, (p, x) -> historial(p))))
            .then(literal("challenges").executes(c -> j(c, (p, x) -> net.quantum.dungeons.reward.Retos.mostrar(p))))
            .then(literal("journal").executes(c -> j(c, (p, x) -> diario(p))))
            .then(literal("collection").executes(c -> j(c, (p, x) -> coleccion(p))))
            .then(literal("pokemon").then(argument("orden", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(List.of("atacar", "seguir", "quieto"), b))
                .executes(c -> j(c, (p, x) -> { Instancia in = QuantumDungeons.instancias.de(p.getUuid()); String o = StringArgumentType.getString(x, "orden"); if (in != null && List.of("atacar", "seguir", "quieto").contains(o)) { in.modoAliado.put(p.getUuid(), o); Txt.bar(p, "§bOrden: §f" + o); } }))))
            .then(literal("habilidad").executes(c -> j(c, (p, x) -> accion(p, "habilidad"))))
            .then(literal("definitiva").executes(c -> j(c, (p, x) -> accion(p, "definitiva"))))
            .then(literal("orbe").executes(c -> j(c, (p, x) -> accion(p, "orbe"))))
            .then(literal("orden").executes(c -> j(c, (p, x) -> accion(p, "orden"))))
            .then(literal("usar").then(argument("objeto", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(consumibles(), b)).executes(c -> j(c, (p, x) -> accion(p, "usar:" + StringArgumentType.getString(x, "objeto"))))))
            .then(literal("equipo").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.equipo(p))))
            .then(literal("arsenal").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.arsenal(p, 0, null))))
            .then(literal("forja").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.forja(p))))
            .then(literal("mercado").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.mercado(p, 0))))
            .then(literal("cartera").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.bolsa2(p))))
            .then(literal("cofres").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gear.CofresFinales.pendientes(p))))
            .then(literal("bolsa").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.bolsa(p))))
            .then(literal("registro").executes(c -> j(c, (p, x) -> net.quantum.dungeons.gui.MenusEquipo.registro(p))))
            .then(party())
            .then(admin());
        d.register(raiz);
        d.register(literal("mazmorras").redirect(d.getRoot().getChild("dungeons")));
        // builders: mismo editor de salas sin ser admin
        var sala = d.getRoot().getChild("dungeons").getChild("admin").getChild("room");
        d.register(literal("dungeons").then(literal("builder").requires(Comandos::esBuilder).executes(c -> j(c, (p, x) -> ayudaEditor(p))).redirect(sala)));
    }

    static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> party() {
        return literal("party").executes(c -> j(c, (p, x) -> Grupos.info(p)))
            .then(literal("create").executes(c -> j(c, (p, x) -> { Grupos.crear(p); Txt.msg(p, "&aGrupo creado. Invita con &e/dungeons party invite <jugador>&a."); })))
            .then(literal("invite").then(argument("jugador", EntityArgumentType.player()).executes(c -> j(c, (p, x) -> Grupos.invitar(p, EntityArgumentType.getPlayer(x, "jugador"))))))
            .then(literal("accept").then(argument("lider", EntityArgumentType.player()).executes(c -> j(c, (p, x) -> Grupos.aceptar(p, EntityArgumentType.getPlayer(x, "lider"))))))
            .then(literal("kick").then(argument("jugador", EntityArgumentType.player()).executes(c -> j(c, (p, x) -> {
                Grupo g = Grupos.de(p.getUuid()); ServerPlayerEntity o = EntityArgumentType.getPlayer(x, "jugador");
                if (g == null || !g.lider.equals(p.getUuid()) || !g.miembros.contains(o.getUuid())) { Txt.msg(p, "&cNo puedes expulsar a ese jugador."); return; }
                Grupos.salir(o.getUuid()); Txt.msg(o, "&cHas sido expulsado del grupo.");
            }))))
            .then(literal("leave").executes(c -> j(c, (p, x) -> { Grupos.salir(p.getUuid()); Txt.msg(p, "&7Has salido del grupo."); })))
            .then(literal("transfer").then(argument("jugador", EntityArgumentType.player()).executes(c -> j(c, (p, x) -> {
                Grupo g = Grupos.de(p.getUuid()); ServerPlayerEntity o = EntityArgumentType.getPlayer(x, "jugador");
                if (g == null || !g.lider.equals(p.getUuid()) || !g.miembros.contains(o.getUuid())) { Txt.msg(p, "&cNo puedes hacer eso."); return; }
                g.lider = o.getUuid(); Grupos.avisar(g, "&e" + o.getGameProfile().getName() + " es el nuevo líder.");
            }))))
            .then(literal("public").executes(c -> j(c, (p, x) -> publico(p, ""))).then(argument("descripcion", StringArgumentType.greedyString()).executes(c -> j(c, (p, x) -> publico(p, StringArgumentType.getString(x, "descripcion"))))))
            .then(literal("private").executes(c -> j(c, (p, x) -> { Grupo g = Grupos.crear(p); g.publico = false; Txt.msg(p, "&7Grupo privado."); })))
            .then(literal("floor").then(argument("piso", StringArgumentType.word()).suggests(PISOS).executes(c -> j(c, (p, x) -> { Grupo g = Grupos.crear(p); String f = StringArgumentType.getString(x, "piso"); if (Cfg.PISOS.containsKey(f) && g.lider.equals(p.getUuid())) { g.piso = f; Grupos.avisar(g, "&7Piso: &d" + Cfg.PISOS.get(f).nombre); } }))))
            .then(literal("minlevel").then(argument("nivel", IntegerArgumentType.integer(0, 100)).executes(c -> j(c, (p, x) -> { Grupo g = Grupos.crear(p); g.nivelMinimo = IntegerArgumentType.getInteger(x, "nivel"); Txt.msg(p, "&7Nivel mínimo: " + g.nivelMinimo); }))));
    }

    static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> admin() {
        return literal("admin").requires(s -> s.hasPermissionLevel(3)).executes(c -> j(c, (p, x) -> ayudaAdmin(p)))
            .then(literal("forjador").executes(c -> j(c, (p, x) -> { var e = net.quantum.dungeons.gear.Forja.colocarNpc(p); Txt.msg(p, e == null ? "&cNo se pudo colocar." : "&aForjador de Esencias colocado aquí. Para quitarlo: /kill @e[tag=qd_forjador,distance=..3]"); })))
            .then(literal("darce").then(argument("jugador", EntityArgumentType.player()).then(argument("cantidad", IntegerArgumentType.integer(1, 1000000)).executes(c -> {
                ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "jugador");
                Perfil pf = Datos.perfil(t.getUuid(), t.getGameProfile().getName());
                net.quantum.dungeons.progression.Creditos.ganar(pf, IntegerArgumentType.getInteger(c, "cantidad"), "Ajuste del staff (" + c.getSource().getName() + ")");
                Datos.guardarPerfiles(); c.getSource().sendFeedback(() -> Txt.t("CE: " + pf.creditos), false); return 1; }))))
            .then(literal("setlevel").then(argument("jugador", EntityArgumentType.player()).then(argument("nivel", IntegerArgumentType.integer(0, 200)).executes(c -> {
                ServerPlayerEntity t = EntityArgumentType.getPlayer(c, "jugador");
                int n = IntegerArgumentType.getInteger(c, "nivel");
                Perfil pf = Datos.perfil(t.getUuid(), t.getGameProfile().getName());
                pf.xp = Perfil.xpPara(n);
                // desbloquea los pisos normales hasta ese nivel (como si los hubiera completado)
                for (FloorDef f : pisosOrdenados()) if (!f.master && f.nivelMinimo <= n && f.requisito != null) pf.completados.putIfAbsent(f.requisito, 1);
                Datos.guardarPerfiles();
                c.getSource().sendFeedback(() -> net.minecraft.text.Text.literal("[Dungeons] " + t.getGameProfile().getName() + " ahora es nivel " + n), true);
                Txt.msg(t, "&b" + Txt.ESTRELLA + " Tu nivel de mazmorra ahora es &f" + n);
                return 1;
            }))))
            .then(literal("reload").executes(c -> j(c, (p, x) -> { QuantumDungeons.recargar(); Txt.msg(p, "&aRecargado: " + Cfg.PISOS.size() + " pisos, " + Cfg.JEFES.size() + " jefes, " + Salas.SALAS.size() + " salas. Errores: " + Cfg.ERRORES.size()); for (String e : Cfg.ERRORES) Txt.raw(p, " &c- " + e); })))
            .then(literal("instances").executes(c -> j(c, (p, x) -> instancias(p))))
            .then(literal("stats").executes(c -> j(c, (p, x) -> instancias(p))))
            .then(literal("debug").executes(c -> j(c, (p, x) -> instancias(p))))
            .then(literal("stop").then(argument("id", IntegerArgumentType.integer(1)).executes(c -> j(c, (p, x) -> {
                Instancia in = QuantumDungeons.instancias.activas.get(IntegerArgumentType.getInteger(x, "id"));
                if (in == null) { Txt.msg(p, "&cNo existe."); return; }
                in.avisoTodos("&cUn administrador ha detenido la expedición."); QuantumDungeons.instancias.cerrar(in); Txt.msg(p, "&aInstancia detenida.");
            }))))
            .then(literal("cleanup").executes(c -> j(c, (p, x) -> { for (Instancia in : new ArrayList<>(QuantumDungeons.instancias.activas.values())) if (in.jugadoresOnline().isEmpty()) QuantumDungeons.instancias.cerrar(in); Txt.msg(p, "&aInstancias vacías cerradas. Obras pendientes: " + Obras.pendientes()); })))
            .then(literal("validate").executes(c -> j(c, (p, x) -> validar(p))))
            .then(literal("test").then(argument("piso", StringArgumentType.word()).suggests(PISOS).executes(c -> j(c, (p, x) -> {
                Grupo g = Grupos.crear(p); g.piso = StringArgumentType.getString(x, "piso"); QuantumDungeons.empezar(g);
            }))))
            .then(literal("spawn").then(argument("especie", StringArgumentType.word()).executes(c -> j(c, (p, x) -> {
                Instancia in = QuantumDungeons.instancias.de(p.getUuid());
                if (in == null) { Txt.msg(p, "&cEntra en una expedición para probar enemigos."); return; }
                Sala s = in.salaEn(p.getX(), p.getY(), p.getZ());
                Enemigo e = in.generarEnemigo(s, new FloorDef.EnemyDef(StringArgumentType.getString(x, "especie"), "melee", 1), p.getBlockPos().add(3, 0, 0), false);
                Txt.msg(p, e == null ? "&cNo se pudo crear (¿especie válida?)." : "&aEnemigo creado.");
            }))))
            .then(literal("give").then(argument("objeto", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(net.quantum.dungeons.gear.Catalogo.D.objetos.keySet(), b)).executes(c -> j(c, (p, x) -> {
                // registra la entrega en el perfil (queda en el historial de transacciones)
                String id = StringArgumentType.getString(x, "objeto");
                var pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
                String t = net.quantum.dungeons.gear.Equipo.otorgar(pf, id, 1, new java.util.Random(), "admin " + p.getGameProfile().getName());
                Datos.marcar(); net.quantum.dungeons.gear.Equipo.invalidar(p.getUuid());
                Txt.msg(p, t.isEmpty() ? "&cNo existe ese objeto en el catálogo." : "&aEntregado: " + t);
            }))))
            .then(literal("boss").then(argument("piso", StringArgumentType.word()).suggests(PISOS).executes(c -> j(c, (p, x) -> {
                FloorDef f = Cfg.PISOS.get(StringArgumentType.getString(x, "piso"));
                var b = f == null ? null : Cfg.JEFES.get(f.jefe);
                if (b == null) { Txt.msg(p, "&cSin jefe."); return; }
                Txt.raw(p, "&c" + b.nombre + " &8· &7" + b.especie + " nv " + b.nivel + " · " + (int) b.hp + " PV · furia " + b.enrageSegundos + " s");
                for (int i = 0; i < b.fases.size(); i++) Txt.raw(p, "  &7Fase " + (i + 1) + " (<" + (int) (b.fases.get(i).hpBajo * 100) + "%): &f" + b.fases.get(i).nombre + " &8· " + String.join(", ", b.fases.get(i).ataques));
            }))))
            .then(literal("editor").executes(c -> j(c, (p, x) -> ayudaEditor(p))))
            .then(literal("room").executes(c -> j(c, (p, x) -> ayudaEditor(p)))
                .then(literal("pos1").executes(c -> j(c, (p, x) -> Editor.pos(p, 0))))
                .then(literal("pos2").executes(c -> j(c, (p, x) -> Editor.pos(p, 1))))
                .then(literal("create").then(argument("id", StringArgumentType.word()).then(argument("tipo", StringArgumentType.word())
                    .suggests((c, b) -> CommandSource.suggestMatching(List.of("entrada", "combate", "puzle", "secreto", "miniboss", "guardian", "jefe"), b))
                    .executes(c -> j(c, (p, x) -> Editor.crear(p, StringArgumentType.getString(x, "id"), StringArgumentType.getString(x, "tipo"), null)))
                    .then(argument("pisos", StringArgumentType.word()).executes(c -> j(c, (p, x) -> Editor.crear(p, StringArgumentType.getString(x, "id"), StringArgumentType.getString(x, "tipo"), StringArgumentType.getString(x, "pisos"))))))))
                .then(literal("mark").then(argument("que", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(List.of("spawn", "secreto", "cofre", "cristal"), b))
                    .executes(c -> j(c, (p, x) -> Editor.marcar(p, StringArgumentType.getString(x, "que"))))))
                .then(literal("save").executes(c -> j(c, (p, x) -> Editor.guardar(p))))
                .then(literal("floors").then(argument("id", StringArgumentType.word()).suggests(SALAS).then(argument("pisos", StringArgumentType.greedyString()).executes(c -> j(c, (p, x) -> {
                    RoomDef d = Salas.SALAS.get(StringArgumentType.getString(x, "id"));
                    if (d == null) { Txt.msg(p, "&cNo existe esa sala."); return; }
                    d.pisos = new ArrayList<>(Arrays.asList(StringArgumentType.getString(x, "pisos").replace(" ", "").split(",")));
                    Salas.guardar(d);
                    Txt.msg(p, "&aLa sala &f" + d.id + " &asale en los pisos: &f" + String.join(", ", d.pisos) + " &8(* = todos)");
                })))))
                .then(literal("type").then(argument("id", StringArgumentType.word()).suggests(SALAS).then(argument("tipos", StringArgumentType.greedyString()).executes(c -> j(c, (p, x) -> {
                    RoomDef d = Salas.SALAS.get(StringArgumentType.getString(x, "id"));
                    if (d == null) { Txt.msg(p, "&cNo existe esa sala."); return; }
                    d.tipos = new ArrayList<>(Arrays.asList(StringArgumentType.getString(x, "tipos").replace(" ", "").split(",")));
                    d.tipo = d.tipos.get(0);
                    Salas.guardar(d);
                    Txt.msg(p, "&aLa sala &f" + d.id + " &aahora es: &f" + String.join(", ", d.tipos));
                })))))
                .then(literal("export").then(argument("id", StringArgumentType.word()).executes(c -> j(c, (p, x) -> Editor.exportar(p, StringArgumentType.getString(x, "id"))))))
                .then(literal("edit").then(argument("id", StringArgumentType.word()).suggests(SALAS).executes(c -> j(c, (p, x) -> Editor.editar(p, StringArgumentType.getString(x, "id"))))))
                .then(literal("enable").then(argument("id", StringArgumentType.word()).suggests(SALAS).executes(c -> j(c, (p, x) -> Editor.activar(p, StringArgumentType.getString(x, "id"), true)))))
                .then(literal("disable").then(argument("id", StringArgumentType.word()).suggests(SALAS).executes(c -> j(c, (p, x) -> Editor.activar(p, StringArgumentType.getString(x, "id"), false)))))
                .then(literal("list").executes(c -> j(c, (p, x) -> Editor.lista(p))))
                .then(literal("test").then(argument("id", StringArgumentType.word()).suggests(SALAS).executes(c -> j(c, (p, x) -> Editor.probar(p, StringArgumentType.getString(x, "id"))))))
                .then(literal("delete").then(argument("id", StringArgumentType.word()).suggests(SALAS).executes(c -> j(c, (p, x) -> Txt.msg(p, Salas.borrar(StringArgumentType.getString(x, "id")) ? "&aSala borrada del catálogo (el NBT se conserva)." : "&cNo existe."))))));
    }

    // ------------------------------------------------------------------ acciones
    static void menu(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Clases.Def c = Clases.DEFS.getOrDefault(pf.clase, Clases.DEFS.get("asesino"));
        Txt.raw(p, "&8&m                                        ");
        Txt.raw(p, " &f" + Txt.JEFE + " &5&lQUANTUM DUNGEONS &8· &bNivel " + pf.nivel() + " &8· &7Clase " + c.color + c.nombre);
        Txt.raw(p, "&8&m                                        ");
        for (FloorDef f : pisosOrdenados()) {
            boolean ok = QuantumDungeons.puedeEntrar(p, f) == null;
            String mejor = pf.mejorPuntuacion.containsKey(f.id) ? " &8· &7mejor " + pf.mejorPuntuacion.get(f.id) : "";
            MutableText t = Txt.t(" " + (f.master ? "&4" : "&d") + (ok ? "" : "&8") + f.nombre + (ok ? "" : " &8🔒") + mejor + " ");
            if (ok) t.append(Txt.boton("&a[Entrar]", "/dungeons join " + f.id, "&7" + f.tema + "\n&8Jefe: " + nombreJefe(f)));
            p.sendMessage(t, false);
        }
        p.sendMessage(Txt.t(" ").append(Txt.boton("&b[Grupo]", "/dungeons party", "&7Tu grupo")).append(Txt.t(" "))
            .append(Txt.boton("&e[Party Finder]", "/dungeons finder", "&7Grupos públicos")).append(Txt.t(" "))
            .append(Txt.boton("&d[Clases]", "/dungeons classes", "&7Elegir clase")).append(Txt.t(" "))
            .append(Txt.boton("&a[Perfil]", "/dungeons profile", "&7Tu progreso")).append(Txt.t(" "))
            .append(Txt.boton("&6[Ranking]", "/dungeons leaderboard", "&7Clasificación")).append(Txt.t(" "))
            .append(Txt.boton("&f[Diario]", "/dungeons journal", "&7Pisos y jefes")), false);
    }
    static List<FloorDef> pisosOrdenados() { List<FloorDef> l = new ArrayList<>(Cfg.PISOS.values()); l.sort(Comparator.comparingInt(f -> f.orden)); return l; }
    static String nombreJefe(FloorDef f) { var b = Cfg.JEFES.get(f.jefe); return b == null ? "?" : b.nombre; }

    public static void unirse(ServerPlayerEntity p, String piso) {
        if (QuantumDungeons.instancias.de(p.getUuid()) != null) { Txt.msg(p, "&cYa estás en una expedición."); return; }
        Grupo g = Grupos.de(p.getUuid());
        boolean solo = g == null;
        if (g == null) g = Grupos.crear(p);
        if (!g.lider.equals(p.getUuid())) { Txt.msg(p, "&cSolo el líder del grupo puede empezar. &7Haz clic en [LISTO] cuando te lo pida."); return; }
        if (piso != null) { if (!Cfg.PISOS.containsKey(piso)) { Txt.msg(p, "&cEse piso no existe."); return; } g.piso = piso; }
        FloorDef f = Cfg.PISOS.get(g.piso);
        String falta = f == null ? "piso inexistente" : QuantumDungeons.puedeEntrar(p, f);
        if (falta != null) { Txt.msg(p, "&c" + falta + "."); return; }
        if (solo || g.miembros.size() == 1) { g.listos.add(p.getUuid()); g.cuentaAtras = 60; Txt.msg(p, "&7Entrando en solitario a &d" + f.nombre + "&7 en 3 s..."); }
        else Grupos.pedirListos(p, g);
    }
    static void publico(ServerPlayerEntity p, String desc) {
        Grupo g = Grupos.crear(p);
        if (!g.lider.equals(p.getUuid())) { Txt.msg(p, "&cSolo el líder."); return; }
        g.publico = true; g.descripcion = desc.length() > 60 ? desc.substring(0, 60) : desc;
        Txt.msg(p, "&aTu grupo aparece en el &eParty Finder&a.");
    }
    static void perfil(ServerPlayerEntity p, UUID u, String n) {
        Perfil pf = Datos.perfil(u, n);
        long sig = Perfil.xpPara(pf.nivel() + 1);
        Txt.raw(p, "&8&m        &r &5&lPerfil de " + n + " &8&m        ");
        Txt.raw(p, " &bNivel de mazmorra " + pf.nivel() + " &8(" + pf.xp + "/" + sig + " XP)");
        StringBuilder cl = new StringBuilder();
        for (Clases.Def c : Clases.DEFS.values()) cl.append(c.color).append(c.nombre).append(" ").append(pf.nivelClase(c.id)).append("  ");
        Txt.raw(p, " &7Clases: " + cl);
        Txt.raw(p, " &7Partidas &f" + pf.partidas + " &8· &7Enemigos &f" + pf.enemigos + " &8· &7Secretos &f" + pf.secretos + " &8· &7Muertes &f" + pf.muertes + " &8· &7Reanimaciones &f" + pf.revividos);
        for (FloorDef f : pisosOrdenados()) if (pf.completados.containsKey(f.id)) {
            int t = pf.mejorTiempo.getOrDefault(f.id, 0);
            Txt.raw(p, "  &d" + f.nombre + " &8· &7x" + pf.completados.get(f.id) + " &8· &7mejor " + pf.mejorPuntuacion.getOrDefault(f.id, 0) + " pts &8· &7" + String.format("%02d:%02d", t / 60, t % 60));
        }
    }
    static void clases(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Txt.raw(p, "&8&m        &r &5&lClases &8&m        ");
        for (Clases.Def c : Clases.DEFS.values()) {
            MutableText t = Txt.t(" " + (c.id.equals(pf.clase) ? "&a▶ " : "  ") + c.color + "&l" + c.nombre + " &8(nv " + pf.nivelClase(c.id) + ") &7" + c.descripcion + " ");
            t.append(Txt.boton("&e[Elegir]", "/dungeons classes " + c.id, "&fHabilidad: &7" + c.activa + "\n&fDefinitiva: &7" + c.definitiva + "\n&fPasiva: &7" + c.pasiva));
            p.sendMessage(t, false);
        }
    }
    public static void elegirClase(ServerPlayerEntity p, String id) {
        Clases.Def c = Clases.DEFS.get(id);
        if (c == null) { Txt.msg(p, "&cEsa clase no existe."); return; }
        if (QuantumDungeons.instancias.de(p.getUuid()) != null) { Txt.msg(p, "&cNo puedes cambiar de clase en mitad de una expedición."); return; }
        Datos.perfil(p.getUuid(), p.getGameProfile().getName()).clase = id; Datos.marcar(); net.quantum.dungeons.gear.Migracion.iniciales(p);
        Txt.msg(p, "&aClase elegida: " + c.color + "&l" + c.nombre);
    }
    public static void ranking(ServerPlayerEntity p, String piso) {
        List<Map.Entry<UUID, Perfil>> l = new ArrayList<>(Datos.perfiles.entrySet());
        if (piso == null) l.sort((a, b) -> Long.compare(b.getValue().xp, a.getValue().xp));
        else l.sort((a, b) -> Integer.compare(b.getValue().mejorPuntuacion.getOrDefault(piso, 0), a.getValue().mejorPuntuacion.getOrDefault(piso, 0)));
        Txt.raw(p, "&8&m        &r &6&l" + Txt.TROFEO + " Ranking " + (piso == null ? "general" : piso) + " &8&m        ");
        for (int i = 0; i < Math.min(10, l.size()); i++) {
            Perfil pf = l.get(i).getValue();
            Txt.raw(p, " &e#" + (i + 1) + " &f" + pf.nombre + " &8· " + (piso == null ? "&bNivel " + pf.nivel() + " &8(" + pf.xp + " XP)" : "&7" + pf.mejorPuntuacion.getOrDefault(piso, 0) + " pts"));
        }
    }
    static void historial(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Txt.raw(p, "&8&m        &r &f" + Txt.REGALO + " &5&lHistorial &8&m        ");
        if (pf.historial.isEmpty()) Txt.raw(p, " &7Aún no has completado ninguna expedición.");
        for (String h : pf.historial) Txt.raw(p, " &7" + h);
    }
    public static void diario(ServerPlayerEntity p) {
        Txt.raw(p, "&8&m        &r &f" + Txt.LIBRO + " &5&lDiario de mazmorras &8&m        ");
        for (FloorDef f : pisosOrdenados()) {
            StringBuilder b = new StringBuilder();
            for (FloorDef.EnemyDef e : f.enemigos) b.append(e.especie).append(" ");
            Txt.raw(p, " " + (f.master ? "&4" : "&d") + f.nombre + " &8· &7" + f.tema);
            Txt.raw(p, "    &8Jefe: &c" + nombreJefe(f) + " &8· Bestiario: &7" + b.toString().trim());
        }
    }
    static void coleccion(ServerPlayerEntity p) {
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        Txt.raw(p, "&8&m        &r &f" + Txt.JEFE + " &5&lColección de jefes &8&m        ");
        for (var b : Cfg.JEFES.values()) {
            int n = pf.jefesDerrotados.getOrDefault(b.id, 0);
            Txt.raw(p, " " + (n > 0 ? "&a✔ &f" : "&8✘ &7") + b.nombre + " &8· &7x" + n + (n >= 10 ? " &6★" : "") + (n >= 50 ? "&6★" : ""));
        }
    }
    static void instancias(ServerPlayerEntity p) {
        var I = QuantumDungeons.instancias;
        Txt.raw(p, "&8&m        &r &5&lInstancias &8&m        ");
        Txt.raw(p, " &7Activas &f" + I.activas.size() + "/" + Cfg.general.maxInstancias + " &8· &7cola &f" + I.cola.size() + " &8· &7obras pendientes &f" + Obras.pendientes() + " &8· &7última generación &f" + I.msGeneracion + " ms");
        for (Instancia in : I.activas.values()) {
            List<String> n = new ArrayList<>(); for (UUID u : in.miembros) n.add(in.nombres.getOrDefault(u, u.toString().substring(0, 6)));
            Txt.raw(p, " &f#" + in.id + " &d" + in.piso.nombre + " &8· &7" + in.estado + " &8· &7" + in.segundos() + " s &8· &7enemigos " + in.enemigos.size() + " &8· &7proyectiles " + in.proyectiles.size() + " &8· &f" + String.join(", ", n));
        }
        if (!Cfg.ERRORES.isEmpty()) Txt.raw(p, " &cErrores de configuración: " + Cfg.ERRORES.size() + " (/dungeons admin reload para verlos)");
    }
    static void validar(ServerPlayerEntity p) {
        int errores = 0;
        for (FloorDef f : pisosOrdenados()) {
            List<String> e = new ArrayList<>();
            if (Cfg.JEFES.get(f.jefe) == null) e.add("jefe '" + f.jefe + "' no existe");
            else if (com.cobblemon.mod.common.api.pokemon.PokemonSpecies.getByName(Cfg.JEFES.get(f.jefe).especie) == null) e.add("especie del jefe no existe: " + Cfg.JEFES.get(f.jefe).especie);
            for (FloorDef.EnemyDef d : f.enemigos) if (com.cobblemon.mod.common.api.pokemon.PokemonSpecies.getByName(d.especie) == null) e.add("especie no existe: " + d.especie);
            if (f.requisito != null && !Cfg.PISOS.containsKey(f.requisito)) e.add("requisito inexistente: " + f.requisito);
            Txt.raw(p, (e.isEmpty() ? " &a✔ " : " &c✘ ") + "&f" + f.id + (e.isEmpty() ? "" : " &c" + String.join("; ", e)));
            errores += e.size();
        }
        for (RoomDef r : Salas.SALAS.values()) for (String e : Salas.validar(r)) { Txt.raw(p, " &e⚠ sala " + r.id + ": " + e); errores++; }
        Txt.msg(p, errores == 0 ? "&aTodo correcto." : "&e" + errores + " avisos.");
    }
    static void ayudaAdmin(ServerPlayerEntity p) {
        Txt.raw(p, "&5&lQuantum Dungeons · Admin");
        for (String s : List.of("reload", "instances", "stop <id>", "cleanup", "validate", "test <piso>", "spawn <especie>", "give <objeto>", "boss <piso>", "room ...", "editor"))
            Txt.raw(p, " &e/dungeons admin " + s);
    }
    public static boolean esBuilder(ServerCommandSource s) {
        if (s.hasPermissionLevel(3)) return true;
        ServerPlayerEntity p = s.getPlayer();
        if (p == null) return false;
        var t = p.getScoreboardTeam();
        return t != null && (t.getName().startsWith("i_") || t.getName().startsWith("j_"));
    }
    static void ayudaEditor(ServerPlayerEntity p) {
        Txt.raw(p, "&8&m       &r &5&lEditor de salas &8&m       ");
        Txt.raw(p, " &e/dungeons builder list &8· &7ver todas las salas");
        Txt.raw(p, " &e/dungeons builder edit <sala> &8· &7te lleva a tu copia de esa sala (modo creativo)");
        Txt.raw(p, " &e/dungeons builder mark spawn|secreto|cofre|cristal &8· &7marca donde estás parado");
        Txt.raw(p, " &e/dungeons builder save &8· &7guarda; sale en la siguiente mazmorra");
        Txt.raw(p, " &e/dungeons builder test <sala> &8· &7vuelve a colocar la sala guardada");
        Txt.raw(p, " &e/dungeons builder floors <sala> f1,f2,m3 &8· &7en qué pisos sale (&f*&7 = todos)");
        Txt.raw(p, " &e/dungeons builder type <sala> combate,puzle &8· &7qué tipo de sala es (entrada, combate, puzle, secreto, miniboss, guardian, jefe)");
        Txt.raw(p, " &7Sala nueva: &epos1&7, &epos2&7 y &ecreate <id> <tipo> [pisos]&7. Activar: &eenable <id> &7· desactivar: &edisable <id>");
    }
    static void accion(ServerPlayerEntity p, String a) {
        Instancia in = QuantumDungeons.instancias.de(p.getUuid());
        if (in == null) { Txt.msg(p, "&7Solo dentro de una expedición."); return; }
        in.accion(p, a);
    }
    static List<String> consumibles() {
        List<String> l = new ArrayList<>();
        for (var d : net.quantum.dungeons.gear.Catalogo.D.objetos.values()) if (d.tipo.equals("consumible")) l.add(d.id);
        return l;
    }
}
