package net.quantum.dungeons.instance;

import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.world.GameMode;
import net.minecraft.world.World;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.party.Grupo;
import net.quantum.dungeons.progression.Datos;
import net.quantum.dungeons.security.Objetos;

import java.util.*;

/** Ciclo de vida de las instancias: huecos, cola, creación, cierre y limpieza. */
public class Instancias {
    public final Map<Integer, Instancia> activas = new LinkedHashMap<>();
    public final Deque<Object[]> cola = new ArrayDeque<>(); // {Grupo, FloorDef}
    int siguienteId = 1;
    public long msGeneracion;

    public Instancia de(UUID jugador) {
        for (Instancia in : activas.values()) if (in.miembros.contains(jugador)) return in;
        return null;
    }
    int hueco() {
        Set<Integer> ocupados = new HashSet<>();
        for (Instancia in : activas.values()) ocupados.add(in.slot);
        for (Datos.Limpieza l : Datos.limpiezas) ocupados.add(l.slot);
        for (int i = 0; i < Cfg.general.maxInstancias; i++) if (!ocupados.contains(i)) return i;
        return -1;
    }

    public void pedir(Grupo g, FloorDef piso, Map<UUID, String> clases) {
        int slot = hueco();
        if (slot < 0) {
            cola.add(new Object[]{g, piso, clases});
            for (UUID u : g.miembros) { ServerPlayerEntity p = QuantumDungeons.jugador(u); if (p != null) Txt.msg(p, "&eTodas las mazmorras están ocupadas. &7Estás en la cola (posición " + cola.size() + ")."); }
            return;
        }
        crear(g, piso, clases, slot);
    }

    void crear(Grupo g, FloorDef piso, Map<UUID, String> clases, int slot) {
        ServerWorld w = QuantumDungeons.mundo();
        if (w == null) { for (UUID u : g.miembros) { ServerPlayerEntity p = QuantumDungeons.jugador(u); if (p != null) Txt.msg(p, "&cLa dimensión de mazmorras no está cargada. Avisa al staff."); } return; }
        long t0 = System.currentTimeMillis();
        Instancia in = new Instancia(siguienteId++, slot, piso, g.miembros, clases, new Random().nextLong());
        in.dificultad = Dificultad.de(g.dificultad);
        activas.put(in.id, in);
        Generador.trazar(in);
        Generador.construir(in, w);
        Datos.Limpieza l = new Datos.Limpieza(); l.slot = slot; l.cajas.addAll(in.cajas);
        Datos.limpiezas.add(l); Datos.guardarLimpiezas();
        msGeneracion = System.currentTimeMillis() - t0;
        for (UUID u : g.miembros) { ServerPlayerEntity p = QuantumDungeons.jugador(u); if (p != null) Txt.msg(p, "&7Generando &f" + piso.nombre + "&7 (" + in.salas.size() + " salas)..."); }
    }

    public void tick() {
        for (Instancia in : new ArrayList<>(activas.values())) {
            try { in.tick(); } catch (Throwable t) { QuantumDungeons.LOG.error("[Dungeons] error en la instancia " + in.id, t); in.avisoTodos("&cError interno en la mazmorra; se cierra de forma segura."); cerrar(in); }
        }
        if (!cola.isEmpty() && hueco() >= 0) {
            Object[] o = cola.poll();
            @SuppressWarnings("unchecked") Map<UUID, String> cl = (Map<UUID, String>) o[2];
            crear((Grupo) o[0], (FloorDef) o[1], cl, hueco());
        }
    }

    public void cerrar(Instancia in) {
        if (!activas.containsKey(in.id)) return;
        activas.remove(in.id);
        for (UUID u : in.miembros) { ServerPlayerEntity p = QuantumDungeons.jugador(u); if (p != null) salir(p); }
        in.liberar();
        limpiarSlot(in.slot, in.cajas);
    }

    public void limpiarSlot(int slot, List<int[]> cajas) {
        for (int[] c : cajas) Obras.caja(new net.minecraft.util.math.BlockPos(c[0], c[1], c[2]), new net.minecraft.util.math.BlockPos(c[3], c[4], c[5]), Blocks.AIR.getDefaultState(), true);
        Obras.tarea(() -> { Datos.limpiezas.removeIf(l -> l.slot == slot); Datos.guardarLimpiezas(); });
    }

    /** Devuelve al jugador a donde estaba antes de entrar, con su modo de juego, y retira los objetos de mazmorra. */
    public void salir(ServerPlayerEntity p) {
        Instancia in = de(p.getUuid());
        if (in != null && in.estado != Instancia.Estado.FIN) {
            in.miembros.remove(p.getUuid());
            in.fantasmas.remove(p.getUuid());
            net.quantum.dungeons.gear.Orbes.quitarDe(in, p.getUuid());
            in.avisoTodos("&7" + p.getGameProfile().getName() + " ha abandonado la expedición.");
            if (in.miembros.isEmpty()) { in.terminar(false); }
        }
        net.quantum.dungeons.red.Red.limpiar(p);
        // Después de la victoria abandonar también debe desechar la pertenencia y el HUD.
        if (in != null && in.estado == Instancia.Estado.FIN) in.miembros.remove(p.getUuid());
        Objetos.retirar(p);
        net.quantum.dungeons.gear.Equipo.quitarAtributos(p);
        try { for (com.cobblemon.mod.common.pokemon.Pokemon pk : com.cobblemon.mod.common.Cobblemon.INSTANCE.getStorage().getParty(p)) Instancia.restaurarEscala(pk); } catch (Throwable ignored) {}
        Datos.Retorno r = Datos.retornos.remove(p.getUuid());
        Datos.guardarRetornos();
        if (r != null) {
            ServerWorld w = QuantumDungeons.server.getWorld(RegistryKey.of(RegistryKeys.WORLD, Identifier.of(r.dim)));
            if (w == null) w = QuantumDungeons.server.getOverworld();
            p.teleport(w, r.x, r.y, r.z, r.yaw, r.pitch);
            GameMode m = GameMode.byName(r.modo, GameMode.SURVIVAL);
            p.changeGameMode(m == GameMode.SPECTATOR ? GameMode.SURVIVAL : m);
        } else if (p.getServerWorld() == QuantumDungeons.mundo()) {
            ServerWorld w = QuantumDungeons.server.getOverworld();
            var sp = w.getSpawnPos();
            p.teleport(w, sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, 0, 0);
            p.changeGameMode(GameMode.SURVIVAL);
        }
    }
    public static RegistryKey<World> clave() { return RegistryKey.of(RegistryKeys.WORLD, Identifier.of(Cfg.general.dimension)); }
}
