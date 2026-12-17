package net.quantum.dungeons.editor;

import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3i;
import net.minecraft.util.math.random.Random;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.room.RoomDef;
import net.quantum.dungeons.room.Salas;

import java.util.*;

/** Herramientas para builders: seleccionar, marcar, guardar como NBT, validar y probar salas sin tocar Java. */
public final class Editor {
    private Editor() {}
    static final Map<UUID, BlockPos[]> SEL = new HashMap<>();
    static final Map<UUID, RoomDef> EDIT = new HashMap<>();

    public static void pos(ServerPlayerEntity p, int i) {
        BlockPos[] s = SEL.computeIfAbsent(p.getUuid(), k -> new BlockPos[2]);
        s[i] = p.getBlockPos();
        Txt.msg(p, "&aPosición " + (i + 1) + ": &f" + s[i].toShortString() + (s[0] != null && s[1] != null ? " &7(" + tam(s)[0] + "x" + tam(s)[1] + "x" + tam(s)[2] + ")" : ""));
    }
    static int[] tam(BlockPos[] s) {
        return new int[]{Math.abs(s[0].getX() - s[1].getX()) + 1, Math.abs(s[0].getY() - s[1].getY()) + 1, Math.abs(s[0].getZ() - s[1].getZ()) + 1};
    }
    static BlockPos min(BlockPos[] s) { return new BlockPos(Math.min(s[0].getX(), s[1].getX()), Math.min(s[0].getY(), s[1].getY()), Math.min(s[0].getZ(), s[1].getZ())); }

    public static void crear(ServerPlayerEntity p, String id, String tipo, String pisos) {
        BlockPos[] s = SEL.get(p.getUuid());
        if (s == null || s[0] == null || s[1] == null) { Txt.msg(p, "&cMarca antes las dos esquinas: &e/dungeons admin room pos1 &cy &epos2&c (el suelo es la capa más baja)."); return; }
        RoomDef d = new RoomDef(); d.id = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"); d.tipo = tipo; d.tam = tam(s); d.autor = p.getGameProfile().getName();
        if (pisos != null && !pisos.isBlank()) d.pisos = new ArrayList<>(List.of(pisos.split(",")));
        EDIT.put(p.getUuid(), d);
        Txt.msg(p, "&aEditando sala &f" + d.id + " &7(" + tipo + "). Colócate y usa &e/dungeons admin room mark <spawn|secreto|cofre|cristal>&7, luego &e/dungeons admin room save&7.");
        for (String e : Salas.validar(d)) Txt.msg(p, "&e⚠ " + e);
    }
    public static void marcar(ServerPlayerEntity p, String que) {
        RoomDef d = EDIT.get(p.getUuid()); BlockPos[] s = SEL.get(p.getUuid());
        if (d == null || s == null) { Txt.msg(p, "&cNo estás editando ninguna sala."); return; }
        BlockPos rel = p.getBlockPos().subtract(min(s));
        int[] r = {rel.getX(), rel.getY(), rel.getZ()};
        switch (que) {
            case "spawn" -> d.spawns.add(r);
            case "secreto" -> d.secretos.add(r);
            case "cofre" -> d.cofres.add(r);
            case "cristal" -> d.cristales.add(r);
            default -> { Txt.msg(p, "&cTipos: spawn, secreto, cofre, cristal"); return; }
        }
        Txt.msg(p, "&aMarcado &f" + que + " &7en " + Arrays.toString(r) + " &8(spawns " + d.spawns.size() + ", secretos " + d.secretos.size() + ", cofres " + d.cofres.size() + ", cristales " + d.cristales.size() + ")");
    }
    public static void guardar(ServerPlayerEntity p) {
        RoomDef d = EDIT.get(p.getUuid()); BlockPos[] s = SEL.get(p.getUuid());
        if (d == null || s == null) { Txt.msg(p, "&cNo estás editando ninguna sala."); return; }
        ServerWorld w = p.getServerWorld();
        StructureTemplateManager m = w.getStructureTemplateManager();
        Identifier id = Identifier.of("quantumdungeons", d.id);
        StructureTemplate t = m.getTemplateOrBlank(id);
        int[] tm = tam(s);
        t.saveFromWorld(w, min(s), new Vec3i(tm[0], tm[1], tm[2]), false, Blocks.STRUCTURE_VOID);
        boolean ok = m.saveTemplate(id);
        Salas.guardar(d);
        Txt.msg(p, ok ? "&aSala &f" + d.id + " &aguardada (" + tm[0] + "x" + tm[1] + "x" + tm[2] + "). Ya puede salir en las mazmorras." : "&cNo se pudo escribir el NBT; revisa el log.");
        for (String e : Salas.validar(d)) Txt.msg(p, "&e⚠ " + e);
    }
    /** Cada sala tiene su propio sitio de edición, así varios builders trabajan a la vez sin pisarse. */
    static BlockPos zona(String id) {
        java.util.List<String> ids = new java.util.ArrayList<>(Salas.SALAS.keySet()); java.util.Collections.sort(ids);
        int i = Math.max(0, ids.indexOf(id));
        return new BlockPos(8000, Cfg.general.alturaBase, -8000 + i * 80); // dentro del borde del mundo (±10000)
    }
    public static void probar(ServerPlayerEntity p, String id) {
        RoomDef d = Salas.SALAS.get(id);
        ServerWorld w = QuantumDungeons.mundo();
        if (d == null || w == null) { Txt.msg(p, "&cNo existe la sala " + id + "."); return; }
        StructureTemplate t = w.getStructureTemplateManager().getTemplate(Identifier.of("quantumdungeons", id)).orElse(null);
        if (t == null) { Txt.msg(p, "&cFalta el NBT de la sala."); return; }
        BlockPos o = zona(id);
        for (BlockPos b : BlockPos.iterate(o.add(-3, -2, -3), o.add(d.tam[0] + 3, d.tam[1] + 6, d.tam[2] + 3))) if (!w.isAir(b)) w.setBlockState(b, Blocks.AIR.getDefaultState(), 2 | 16 | 32);
        for (BlockPos b : BlockPos.iterate(o.add(-3, -1, -3), o.add(d.tam[0] + 3, -1, d.tam[2] + 3))) w.setBlockState(b, Blocks.BARRIER.getDefaultState(), 2 | 16 | 32);
        t.place(w, o, o, new StructurePlacementData().setIgnoreEntities(true), Random.create(), 2);
        for (int[] s : d.spawns) w.spawnParticles(ParticleTypes.FLAME, o.getX() + s[0] + 0.5, o.getY() + s[1] + 0.5, o.getZ() + s[2] + 0.5, 20, 0.2, 0.5, 0.2, 0);
        if (!net.quantum.dungeons.progression.Datos.retornos.containsKey(p.getUuid()) && p.getServerWorld() != w) {
            var r = new net.quantum.dungeons.progression.Datos.Retorno();
            r.dim = p.getServerWorld().getRegistryKey().getValue().toString(); r.x = p.getX(); r.y = p.getY(); r.z = p.getZ();
            r.yaw = p.getYaw(); r.pitch = p.getPitch(); r.modo = p.interactionManager.getGameMode().getName();
            net.quantum.dungeons.progression.Datos.retornos.put(p.getUuid(), r); net.quantum.dungeons.progression.Datos.guardarRetornos();
        }
        p.teleport(w, o.getX() + d.tam[0] / 2.0, o.getY() + 2, o.getZ() + d.tam[2] / 2.0, 0, 0);
        Txt.msg(p, "&aSala de prueba colocada. &7Llamas = spawns. &8(Zona de pruebas del staff)");
    }
    public static void lista(ServerPlayerEntity p) {
        Txt.raw(p, "&8&m       &r &5&lSalas de builders &8&m       ");
        if (Salas.SALAS.isEmpty()) Txt.raw(p, " &7Ninguna todavía: las mazmorras usan salas de prueba generadas.");
        for (RoomDef d : Salas.SALAS.values()) {
            List<String> e = Salas.validar(d);
            Txt.raw(p, " " + (e.isEmpty() ? "&a✔" : "&e⚠") + " &f" + d.id + " &8· &7" + d.tipo + " &8· &7pisos " + String.join(",", d.pisos) + " &8· &7" + d.tam[0] + "x" + d.tam[1] + "x" + d.tam[2] + (d.activa ? "" : " &c(desactivada)"));
        }
    }
    /** Contorno de partículas de la selección (cada segundo, solo para quien edita). */
    public static void tick() {
        if (QuantumDungeons.server == null) return;
        for (var e : SEL.entrySet()) {
            BlockPos[] s = e.getValue();
            if (s[0] == null || s[1] == null) continue;
            ServerPlayerEntity p = QuantumDungeons.jugador(e.getKey());
            if (p == null) continue;
            BlockPos a = min(s); int[] t = tam(s);
            for (int i = 0; i <= t[0]; i += 2) for (int k : new int[]{0, t[2]}) p.getServerWorld().spawnParticles(p, ParticleTypes.END_ROD, true, a.getX() + i, a.getY() + 0.1, a.getZ() + k, 1, 0, 0, 0, 0);
            for (int i = 0; i <= t[2]; i += 2) for (int k : new int[]{0, t[0]}) p.getServerWorld().spawnParticles(p, ParticleTypes.END_ROD, true, a.getX() + k, a.getY() + 0.1, a.getZ() + i, 1, 0, 0, 0, 0);
        }
    }
    /** Guarda la sala generada en la que estás como plantilla para que los builders la mejoren (queda desactivada). */
    public static void exportar(ServerPlayerEntity p, String id) {
        var in = QuantumDungeons.instancias.de(p.getUuid());
        var sala = in == null ? null : in.salaEn(p.getX(), p.getY(), p.getZ());
        if (sala == null) { Txt.msg(p, "&cColócate dentro de una sala de una expedición para exportarla."); return; }
        BlockPos a = sala.min.add(-1, -1, -1), b = sala.max.add(1, 1, 1);
        SEL.put(p.getUuid(), new BlockPos[]{a, b});
        RoomDef d = new RoomDef();
        d.id = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_"); d.tipo = sala.tipo.name().toLowerCase(Locale.ROOT);
        d.tam = tam(SEL.get(p.getUuid())); d.autor = "exportada:" + in.piso.id; d.activa = false;
        d.pisos = new ArrayList<>(List.of(in.piso.id));
        for (BlockPos s : sala.spawns) { BlockPos r = s.subtract(a); d.spawns.add(new int[]{r.getX(), r.getY(), r.getZ()}); }
        for (BlockPos s : sala.secretos) { BlockPos r = s.subtract(a); d.secretos.add(new int[]{r.getX(), r.getY(), r.getZ()}); }
        for (BlockPos s : sala.cristales) { BlockPos r = s.subtract(a); d.cristales.add(new int[]{r.getX(), r.getY(), r.getZ()}); }
        EDIT.put(p.getUuid(), d);
        guardar(p);
        Txt.msg(p, "&aExportada como &f" + d.id + " &7(desactivada). Un builder puede usar &e/dungeons admin room edit " + d.id + "&7, mejorarla, &esave&7 y &eenable&7.");
    }
    /** Coloca una sala en la zona de pruebas y la deja seleccionada para editarla y volver a guardarla. */
    public static void editar(ServerPlayerEntity p, String id) {
        RoomDef d = Salas.SALAS.get(id);
        if (d == null) { Txt.msg(p, "&cNo existe la sala " + id + "."); return; }
        probar(p, id);
        BlockPos o = zona(id);
        SEL.put(p.getUuid(), new BlockPos[]{o, o.add(d.tam[0] - 1, d.tam[1] - 1, d.tam[2] - 1)});
        EDIT.put(p.getUuid(), d);
        p.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
        Txt.msg(p, "&aEditando &f" + id + "&a. Constrúyela a tu gusto y usa &e/dungeons admin room save&a. Los marcadores existentes se conservan.");
    }
    public static void activar(ServerPlayerEntity p, String id, boolean on) {
        RoomDef d = Salas.SALAS.get(id);
        if (d == null) { Txt.msg(p, "&cNo existe la sala " + id + "."); return; }
        d.activa = on; Salas.guardar(d);
        Txt.msg(p, on ? "&aSala &f" + id + " &aactivada: ya aparece en las mazmorras." : "&7Sala &f" + id + " &7desactivada.");
    }
}
