package net.quantum.dungeons;

import com.cobblemon.mod.common.api.Priority;
import com.cobblemon.mod.common.api.events.CobblemonEvents;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.TypedActionResult;
import net.quantum.dungeons.classsystem.Clases;
import net.quantum.dungeons.combat.Enemigo;
import net.quantum.dungeons.combat.Spawner;
import net.quantum.dungeons.command.Comandos;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.editor.Editor;
import net.quantum.dungeons.instance.FloorDef;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Instancias;
import net.quantum.dungeons.instance.Obras;
import net.quantum.dungeons.party.Grupo;
import net.quantum.dungeons.party.Grupos;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.progression.Perfil;
import net.quantum.dungeons.room.Salas;
import net.quantum.dungeons.security.Objetos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/** Quantum Dungeons: mazmorras cooperativas con combate híbrido en tiempo real. */
public class QuantumDungeons implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("quantumdungeons");
    public static MinecraftServer server;
    public static final Instancias instancias = new Instancias();

    public static ServerWorld mundo() { return server == null ? null : server.getWorld(Instancias.clave()); }
    public static ServerPlayerEntity jugador(UUID u) { return server == null ? null : server.getPlayerManager().getPlayer(u); }
    public static boolean admin(ServerPlayerEntity p) { return p.hasPermissionLevel(3); }

    public static void recargar() {
        Cfg.cargar();
        Clases.DEFS = leerClases();
        Salas.cargar();
        net.quantum.dungeons.reward.Botin.cargar();
        net.quantum.dungeons.gear.Catalogo.cargar();
        net.quantum.dungeons.gear.Drops.cargar();
        net.quantum.dungeons.gear.Equipo.recargar();
        Obras.presupuesto = Math.max(2000, Obras.presupuesto);
        LOG.info("[Dungeons] {} pisos, {} jefes, {} salas de builders, {} errores de configuración", Cfg.PISOS.size(), Cfg.JEFES.size(), Salas.SALAS.size(), Cfg.ERRORES.size());
        for (String e : Cfg.ERRORES) LOG.warn("[Dungeons] {}", e);
    }
    static Map<String, Clases.Def> leerClases() {
        try {
            var p = Cfg.DIR.resolve("classes.json");
            if (java.nio.file.Files.exists(p)) {
                Map<String, Clases.Def> m = Cfg.G.fromJson(java.nio.file.Files.readString(p), new TypeToken<LinkedHashMap<String, Clases.Def>>() {}.getType());
                if (m != null && m.size() >= 5 && m.containsKey("asesino") && m.containsKey("sanador")) return m;
                java.nio.file.Path b = p.resolveSibling("classes.pre-rpg.json.bak");
                if (!java.nio.file.Files.exists(b)) java.nio.file.Files.copy(p, b);
            }
        } catch (Exception e) { Cfg.ERRORES.add("classes.json: " + e.getMessage()); }
        Map<String, Clases.Def> d = Clases.defecto();
        Cfg.escribir(Cfg.DIR.resolve("classes.json"), d);
        return d;
    }

    /** Comprueba requisitos de todo el grupo y crea la instancia. */
    public static void empezar(Grupo g) {
        FloorDef f = Cfg.PISOS.get(g.piso);
        if (f == null) { Grupos.avisar(g, "&cEse piso no existe."); return; }
        Map<UUID, String> clases = new HashMap<>();
        for (UUID u : new ArrayList<>(g.miembros)) {
            ServerPlayerEntity p = jugador(u);
            if (p == null) { Grupos.avisar(g, "&cUn miembro no está conectado."); return; }
            String falta = puedeEntrar(p, f);
            if (falta != null) { Grupos.avisar(g, "&c" + p.getGameProfile().getName() + ": " + falta); return; }
            if (instancias.de(u) != null) { Grupos.avisar(g, "&c" + p.getGameProfile().getName() + " ya está en una expedición."); return; }
            clases.put(u, Datos.perfil(u, p.getGameProfile().getName()).clase);
        }
        instancias.pedir(g, f, clases);
    }
    public static String puedeEntrar(ServerPlayerEntity p, FloorDef f) {
        if (admin(p)) return null;
        if (f.master || f.orden > Cfg.general.pisoMaximoAlpha) return "Próximamente";
        Perfil pf = Datos.perfil(p.getUuid(), p.getGameProfile().getName());
        if (f.requisito != null && !pf.completados.containsKey(f.requisito)) {
            FloorDef r = Cfg.PISOS.get(f.requisito);
            return "necesita completar " + (r == null ? f.requisito : r.nombre);
        }
        if (pf.nivel() < f.nivelMinimo) return "necesita nivel de mazmorra " + f.nivelMinimo;
        if (com.cobblemon.mod.common.battles.BattleRegistry.getBattleByParticipatingPlayer(p) != null) return "está en un combate Pokémon";
        return null;
    }

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            server = s;
            recargar();
            Datos.cargar();
            net.quantum.dungeons.gear.Forja.cargar(); net.quantum.dungeons.gear.Migracion.ejecutar();
            for (Datos.Limpieza l : new ArrayList<>(Datos.limpiezas)) instancias.limpiarSlot(l.slot, l.cajas);
            if (mundo() == null) LOG.warn("[Dungeons] No existe la dimensión {}: añade el datapack de la dimensión de mazmorras.", Cfg.general.dimension);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> {
            for (Instancia in : new ArrayList<>(instancias.activas.values())) {
                for (UUID u : in.miembros) { ServerPlayerEntity p = jugador(u); if (p != null) instancias.salir(p); }
                in.liberar();
            }
            Datos.guardarPerfiles();
            Datos.guardarArmas();
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> {
            Obras.tick(mundo());
            net.quantum.dungeons.combat.Fx.tick();
            instancias.tick();
            Grupos.tick();
            if (s.getTicks() % 20 == 0) Editor.tick();
            if (s.getTicks() % 600 == 0) Datos.guardarSiSucio();
            if (s.getTicks() % 100 == 0) net.quantum.dungeons.gear.Armas.vigilar(s);
            if (s.getTicks() % 5 == 0) for (Instancia in : instancias.activas.values()) for (UUID u : in.miembros) {
                ServerPlayerEntity p = jugador(u);
                if (p != null && net.quantum.dungeons.gear.Armas.activa(p)) { net.quantum.dungeons.gear.Equipo.invalidar(u); net.quantum.dungeons.gear.Equipo.aplicarAtributos(p, net.quantum.dungeons.gear.Equipo.de(u)); }
            }
            if (s.getTicks() % 40 == 0) for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) if (instancias.de(p.getUuid()) == null) net.quantum.dungeons.gear.Armas.entregar(p);
        });
        net.quantum.dungeons.red.Red.registrar();
        CommandRegistrationCallback.EVENT.register((d, reg, env) -> Comandos.registrar(d));

        ServerPlayConnectionEvents.JOIN.register((h, sender, s) -> {
            ServerPlayerEntity p = h.getPlayer();
            s.execute(() -> {
                Grupos.conectado(p.getUuid());
                Instancia in = instancias.de(p.getUuid());
                if (in != null) in.ausentes.remove(p.getUuid());
                if (in == null) try { for (com.cobblemon.mod.common.pokemon.Pokemon pk : com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(p)) Instancia.restaurarEscala(pk); } catch (Throwable ignored) {}
                if (in != null && in.estado == Instancia.Estado.JUGANDO) { in.entrarJugador(p, in.orden.get(0).centro()); Txt.msg(p, "&aHas vuelto a tu expedición."); return; }
                net.quantum.dungeons.gear.Equipo.quitarAtributos(p);
                net.quantum.dungeons.gear.Equipo.invalidar(p.getUuid());
                net.quantum.dungeons.gear.CofresFinales.recordar(p);
                net.quantum.dungeons.gear.Migracion.iniciales(p);
                net.quantum.dungeons.gear.Armas.entregar(p);
                if (Datos.retornos.containsKey(p.getUuid()) || p.getServerWorld() == mundo()) { instancias.salir(p); Txt.msg(p, "&7Tu expedición terminó mientras estabas fuera. Te hemos devuelto a tu sitio."); }
                else if (Objetos.retirar(p) > 0) LOG.info("[Dungeons] retirados objetos de mazmorra a {}", p.getGameProfile().getName());
            });
        });
        ServerPlayConnectionEvents.DISCONNECT.register((h, s) -> {
            UUID u = h.getPlayer().getUuid();
            Instancia in = instancias.de(u);
            if (in != null) in.desconectado(u);
            else Grupos.desconectado(u);
        });

        AttackEntityCallback.EVENT.register((pl, world, hand, entity, hit) -> {
            if (world.isClient || !(pl instanceof ServerPlayerEntity p)) return ActionResult.PASS;
            Instancia in = instancias.de(p.getUuid());
            if (Spawner.esEnemigo(entity)) {
                if (in == null) return ActionResult.FAIL;
                Enemigo en = in.enemigos.get(entity.getUuid());
                if (en != null) in.golpeJugador(p, en);
                return ActionResult.SUCCESS;
            }
            if (in != null && (entity instanceof ServerPlayerEntity || in.aliados.containsKey(entity.getUuid()))) return ActionResult.FAIL; // sin fuego amigo
            return ActionResult.PASS;
        });
        UseItemCallback.EVENT.register((pl, world, hand) -> {
            ItemStack st = pl.getStackInHand(hand);
            if (world.isClient || !(pl instanceof ServerPlayerEntity p)) return TypedActionResult.pass(st);
            if (net.quantum.dungeons.gear.Armas.esArma(st)) {
                Instancia ia = instancias.de(p.getUuid());
                net.quantum.dungeons.gear.Pieza pz = net.quantum.dungeons.gear.Armas.validar(st);
                if (ia == null || pz == null || pz.d() == null || pz.d().armadura()) return TypedActionResult.pass(st);
                if (pz.d().tipo.equals("orbe")) { ia.accion(p, "orbe"); return TypedActionResult.fail(st); }
                if (p.isSneaking() || !pz.d().distancia()) { ia.accion(p, "arma"); return TypedActionResult.fail(st); }
                ia.accion(p, "disparar");
                return TypedActionResult.fail(st);
            }
            String t = Objetos.tipo(st);
            if (t == null) return TypedActionResult.pass(st);
            Instancia in = instancias.de(p.getUuid());
            if (in == null) { p.getInventory().removeOne(st); return TypedActionResult.fail(st); }
            switch (t) {
                case "mapa" -> in.mapa(p);
                case "arma_qd" -> { in.accion(p, "disparar"); return TypedActionResult.fail(st); }   // armas de distancia: proyectil del servidor
                // objetos de kits antiguos: ya no existen, se retiran
                case "nucleo", "silbato", "pluma", "pocion" -> { p.getInventory().removeOne(st); Txt.bar(p, "§7Ese objeto ya no se usa: ahora todo va con teclas (Z, X, V, G) o con F."); return TypedActionResult.fail(st); }
                default -> { return TypedActionResult.pass(st); }
            }
            return TypedActionResult.success(st);
        });
        UseBlockCallback.EVENT.register((pl, world, hand, hit) -> {
            if (world.isClient || !(pl instanceof ServerPlayerEntity p)) return ActionResult.PASS;
            Instancia in = instancias.de(p.getUuid());
            if (in == null || p.getServerWorld() != mundo()) return ActionResult.PASS;
            return in.usarBloque(p, hit.getBlockPos()) ? ActionResult.SUCCESS : ActionResult.PASS;
        });
        net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((pl, world, hand, ent, hit) -> {
            if (!world.isClient && pl instanceof ServerPlayerEntity fp && net.quantum.dungeons.gear.Forja.esNpc(ent)) {
                if (hand == net.minecraft.util.Hand.MAIN_HAND) net.quantum.dungeons.gui.MenusEquipo.forja(fp);
                return ActionResult.SUCCESS;
            }
            if (world.isClient || !(pl instanceof ServerPlayerEntity p) || !ent.getCommandTags().contains("qd_npc")) return ActionResult.PASS;
            Instancia in = instancias.de(p.getUuid());
            if (in == null) return ActionResult.FAIL;
            for (var s : in.salas.values()) if (s.puzle != null && s.puzle.usarEntidad(in, p, ent)) return ActionResult.SUCCESS;
            return ActionResult.FAIL;
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((ent, src, amount) -> {
            if (!(ent instanceof ServerPlayerEntity p)) return true;
            Instancia in = instancias.de(p.getUuid());
            if (in == null || in.estado != Instancia.Estado.JUGANDO) return true;
            in.morir(p);
            return false;
        });
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((ent, src, amount) -> {
            if (ent instanceof ServerPlayerEntity p && src.getAttacker() instanceof ServerPlayerEntity a && instancias.de(p.getUuid()) != null && instancias.de(p.getUuid()) == instancias.de(a.getUuid())) return false;
            return true;
        });
        ServerEntityEvents.ENTITY_LOAD.register((ent, world) -> {
            if (ent.getCommandTags().contains("qd_fx") && !net.quantum.dungeons.combat.Fx.propio(ent)) { ent.discard(); return; }
            if (ent.getCommandTags().contains("qd_npc") && !net.quantum.dungeons.puzzle.Puzle.AUXILIARES.contains(ent.getUuid())) { ent.discard(); return; }
            if (Spawner.creando || !Spawner.esEnemigo(ent)) return;
            for (Instancia in : instancias.activas.values()) if (in.enemigos.containsKey(ent.getUuid())) return;
            ent.discard(); // enemigo huérfano (p. ej. tras un reinicio): nunca escapa de la mazmorra
        });
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
            if (to != mundo() || admin(p) || net.quantum.dungeons.command.Comandos.esBuilder(p.getCommandSource())) return;
            Instancia in = instancias.de(p.getUuid());
            if (in == null) server.execute(() -> instancias.salir(p));
        });
        // Los enemigos de mazmorra no se capturan ni se combaten por turnos
        CobblemonEvents.THROWN_POKEBALL_HIT.subscribe(Priority.HIGHEST, e -> {
            Entity t = e.getPokemon();
            if (Spawner.esEnemigo(t)) {
                e.cancel();
                if (e.getPokeBall().getOwner() instanceof ServerPlayerEntity p) Txt.bar(p, "§cLos Pokémon de mazmorra no se pueden capturar.");
            }
        });
        CobblemonEvents.BATTLE_STARTED_PRE.subscribe(Priority.HIGHEST, e -> {
            boolean bloquear = false;
            for (var a : e.getBattle().getActors()) for (var bp : a.getPokemonList()) if (bp.getEntity() != null && Spawner.esEnemigo(bp.getEntity())) bloquear = true;
            for (ServerPlayerEntity p : e.getBattle().getPlayers()) if (instancias.de(p.getUuid()) != null) bloquear = true;
            if (bloquear) e.cancel();
        });
        LOG.info("[Dungeons] Quantum Dungeons cargado.");
    }
}
