package net.quantum.dungeons.instance;

import net.minecraft.block.*;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.structure.StructurePlacementData;
import net.minecraft.structure.StructureTemplate;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.quantum.dungeons.core.Cfg;
import net.quantum.dungeons.room.RoomDef;
import net.quantum.dungeons.room.Salas;

import java.util.*;

/** Genera el grafo de salas a partir de una semilla y lo construye (salas NBT de builders o salas de prueba generadas). */
public final class Generador {
    private Generador() {}
    static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    public static BlockState bloque(String id, BlockState def) {
        try { Block b = Registries.BLOCK.get(Identifier.of(id)); return b == Blocks.AIR ? def : b.getDefaultState(); } catch (Exception e) { return def; }
    }

    /** Recorrido principal sin cruces + ramas de puzle y secreto. Reproducible por semilla. */
    public static void trazar(Instancia in) {
        java.util.Random r = new java.util.Random(in.semilla);
        FloorDef f = in.piso;
        int largo = 1 + Math.max(1, f.salasCombate) + 3; // entrada + combates + miniboss + guardián + jefe
        List<int[]> camino = null;
        for (int intento = 0; intento < 300 && camino == null; intento++) camino = paseo(r, largo);
        if (camino == null) { camino = new ArrayList<>(); for (int i = 0; i < largo; i++) camino.add(new int[]{i, 6}); }
        for (int i = 0; i < camino.size(); i++) {
            Sala.Tipo t = i == 0 ? Sala.Tipo.ENTRADA : i == largo - 1 ? Sala.Tipo.JEFE : i == largo - 2 ? Sala.Tipo.GUARDIAN : i == largo - 3 ? Sala.Tipo.MINIBOSS : Sala.Tipo.COMBATE;
            Sala s = new Sala(camino.get(i)[0], camino.get(i)[1], t);
            in.salas.put(clave(s.gx, s.gz), s);
            in.orden.add(s);
            if (i > 0) { Sala a = in.orden.get(i - 1); a.vecinos.add(s); s.vecinos.add(a); }
        }
        List<Sala> padres = new ArrayList<>();
        for (Sala s : in.orden) if (s.tipo == Sala.Tipo.COMBATE || s.tipo == Sala.Tipo.ENTRADA) padres.add(s);
        int puzles = f.salasPuzle, secretas = f.salasSecretas;
        for (int k = 0; k < puzles + secretas; k++) {
            Collections.shuffle(padres, r);
            boolean puesto = false;
            for (Sala p : padres) {
                for (int[] d : DIRS) {
                    int x = p.gx + d[0], z = p.gz + d[1];
                    if (x < 0 || z < 0 || x > 12 || z > 12 || in.salas.containsKey(clave(x, z))) continue;
                    Sala s = new Sala(x, z, k < puzles ? Sala.Tipo.PUZLE : Sala.Tipo.SECRETO);
                    in.salas.put(clave(x, z), s); p.vecinos.add(s); s.vecinos.add(p);
                    puesto = true; break;
                }
                if (puesto) break;
            }
        }
    }
    static List<int[]> paseo(java.util.Random r, int largo) {
        List<int[]> c = new ArrayList<>(); Set<String> usado = new HashSet<>();
        int x = 6, z = 6; c.add(new int[]{x, z}); usado.add(clave(x, z));
        while (c.size() < largo) {
            List<int[]> op = new ArrayList<>();
            for (int[] d : DIRS) {
                int nx = x + d[0], nz = z + d[1];
                if (nx < 0 || nz < 0 || nx > 12 || nz > 12 || usado.contains(clave(nx, nz))) continue;
                int vec = 0; for (int[] e : DIRS) if (usado.contains(clave(nx + e[0], nz + e[1]))) vec++;
                if (vec <= 1) op.add(new int[]{nx, nz}); // evita bucles: así el recorrido es un camino real
            }
            if (op.isEmpty()) return null;
            int[] n = op.get(r.nextInt(op.size())); x = n[0]; z = n[1]; c.add(n); usado.add(clave(x, z));
        }
        return c;
    }
    public static String clave(int x, int z) { return x + ":" + z; }

    // ------------------------------------------------------------------ construcción
    public static void construir(Instancia in, ServerWorld w) {
        java.util.Random r = new java.util.Random(in.semilla ^ 0x5DEECE66DL);
        FloorDef f = in.piso;
        int C = Cfg.general.tamCelda, base = in.origen.getY();
        BlockState pared = bloque(f.bloquePared, Blocks.DEEPSLATE_BRICKS.getDefaultState());
        BlockState suelo = bloque(f.bloqueSuelo, Blocks.POLISHED_DEEPSLATE.getDefaultState());
        BlockState luz = bloque(f.bloqueLuz, Blocks.SEA_LANTERN.getDefaultState());
        for (Sala s : in.salas.values()) {
            int X = in.origen.getX() + s.gx * C, Z = in.origen.getZ() + s.gz * C;
            s.min = new BlockPos(X + 5, base + 1, Z + 5);
            s.max = new BlockPos(X + C - 6, base + 9, Z + C - 6);
            s.bx0 = X + 4; s.bx1 = X + C - 5; s.bz0 = Z + 4; s.bz1 = Z + C - 5;
            in.cajas.add(new int[]{X, base - 4, Z, X + C - 1, base + 44, Z + C - 1});
            Set<String> lados = new HashSet<>();
            for (Sala v : s.vecinos) lados.add(v.gx > s.gx ? "E" : v.gx < s.gx ? "W" : v.gz > s.gz ? "S" : "N");
            Salas.Eleccion el = Salas.elegir(s.tipo.name().toLowerCase(Locale.ROOT), f.id, lados, r);
            if (el != null && colocarNbt(in, w, s, el.def(), el.rot(), X, base, Z)) continue;
            caja(new BlockPos(X + 4, base, Z + 4), new BlockPos(X + C - 5, base, Z + C - 5), suelo);
            caja(new BlockPos(X + 4, base + 10, Z + 4), new BlockPos(X + C - 5, base + 10, Z + C - 5), pared);
            caja(new BlockPos(X + 4, base + 1, Z + 4), new BlockPos(X + C - 5, base + 9, Z + 4), pared);
            caja(new BlockPos(X + 4, base + 1, Z + C - 5), new BlockPos(X + C - 5, base + 9, Z + C - 5), pared);
            caja(new BlockPos(X + 4, base + 1, Z + 4), new BlockPos(X + 4, base + 9, Z + C - 5), pared);
            caja(new BlockPos(X + C - 5, base + 1, Z + 4), new BlockPos(X + C - 5, base + 9, Z + C - 5), pared);
            for (int i = 8; i <= 40; i += 8) for (int j = 8; j <= 40; j += 8) Obras.bloque(new BlockPos(X + i, base + 10, Z + j), luz);
            decorar(in, s, X, base, Z, r, pared, luz);
        }
        // pasillos y puertas entre salas conectadas
        Set<String> hechos = new HashSet<>();
        for (Sala a : in.salas.values()) for (Sala b : a.vecinos) {
            String k = a.gx < b.gx || (a.gx == b.gx && a.gz < b.gz) ? clave(a.gx, a.gz) + "|" + clave(b.gx, b.gz) : clave(b.gx, b.gz) + "|" + clave(a.gx, a.gz);
            if (!hechos.add(k)) continue;
            final Sala fa = a, fb = b; final String fk = k;
            Obras.tarea(() -> pasillo(in, w, fa, fb, fk, fa.muro != null ? fa.muro : pared, fa.sueloB != null ? fa.sueloB : suelo, luz, base, C));
        }
        Obras.tarea(in::construida);
    }

    static void caja(BlockPos a, BlockPos b, BlockState s) { Obras.caja(a, b, s, false); }

    /** Coloca una sala de builders centrada en su celda, rotada para que sus salidas coincidan con los vecinos. */
    static boolean colocarNbt(Instancia in, ServerWorld w, Sala s, RoomDef def, net.minecraft.util.BlockRotation rot, int X, int base, int Z) {
        StructureTemplate t = w.getStructureTemplateManager().getTemplate(Identifier.of("quantumdungeons", def.id)).orElse(null);
        if (t == null) return false;
        var tam = t.getSize();
        BlockPos pivote = new BlockPos(tam.getX() / 2, 0, tam.getZ() / 2);
        BlockPos a = StructureTemplate.transformAround(BlockPos.ORIGIN, net.minecraft.util.BlockMirror.NONE, rot, pivote);
        BlockPos b = StructureTemplate.transformAround(new BlockPos(tam.getX() - 1, 0, tam.getZ() - 1), net.minecraft.util.BlockMirror.NONE, rot, pivote);
        int minX = Math.min(a.getX(), b.getX()), minZ = Math.min(a.getZ(), b.getZ());
        int sx = Math.abs(a.getX() - b.getX()) + 1, sz = Math.abs(a.getZ() - b.getZ()) + 1;
        int C2 = Cfg.general.tamCelda / 2, ox = X + C2 - sx / 2, oz = Z + C2 - sz / 2, oy = base - def.sueloY;
        BlockPos o = new BlockPos(ox - minX, oy, oz - minZ); // posición que deja la esquina mínima en (ox, oz)
        s.plantilla = def.id;
        s.bx0 = ox; s.bx1 = ox + sx - 1; s.bz0 = oz; s.bz1 = oz + sz - 1;
        s.min = new BlockPos(ox + 1, base + 1, oz + 1);
        s.max = new BlockPos(ox + sx - 2, Math.max(base + 4, oy + tam.getY() - 2), oz + sz - 2);
        StructurePlacementData pd = new StructurePlacementData().setIgnoreEntities(true).setRotation(rot).setPosition(pivote);
        Obras.tarea(() -> t.place(w, o, o, pd, Random.create(in.semilla), Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS));
        final int y0 = oy, y1 = oy + tam.getY();
        final BlockState muro = bloque(in.piso.bloquePared, Blocks.DEEPSLATE_BRICKS.getDefaultState());
        // sala tal cual la entregó el builder, pero sellada: sin carteles, sin huecos al exterior y cofres solo donde hay barriles reales
        Obras.tarea(() -> sellar(w, s, y0, y1, base, muro));
        Obras.tarea(() -> complementar(in, w, s, base));
        java.util.function.Function<int[], BlockPos> tr = p -> o.add(StructureTemplate.transformAround(new BlockPos(p[0], p[1], p[2]), net.minecraft.util.BlockMirror.NONE, rot, pivote));
        for (int[] p : def.spawns) s.spawns.add(tr.apply(p));
        for (int[] p : def.secretos) s.secretos.add(tr.apply(p));
        for (int[] p : def.cofres) s.secretos.add(tr.apply(p));
        for (int[] p : def.cristales) s.cristales.add(tr.apply(p));
        prepararPuzle(in, s);
        return true;
    }

    static void decorar(Instancia in, Sala s, int X, int base, int Z, java.util.Random r, BlockState pared, BlockState luz) {
        int C = Cfg.general.tamCelda, cx = X + C / 2 - 1, cz = Z + C / 2 - 1;
        // ---- decoración ambiental (techo, paredes, suelo)
        BlockState cadena = Blocks.CHAIN.getDefaultState();
        BlockState farol = (in.piso.orden % 2 == 1 ? Blocks.SOUL_LANTERN : Blocks.LANTERN).getDefaultState().with(Properties.HANGING, true);
        for (int i = 0; i < 7; i++) {
            int x = X + 7 + r.nextInt(32), z = Z + 7 + r.nextInt(32);
            int largo = 1 + r.nextInt(3);
            for (int k = 0; k < largo; k++) Obras.bloque(new BlockPos(x, base + 9 - k, z), cadena);
            Obras.bloque(new BlockPos(x, base + 9 - largo, z), farol);
        }
        for (int[] e : new int[][]{{5, 5}, {42, 5}, {5, 42}, {42, 42}}) {
            Obras.bloque(new BlockPos(X + e[0], base + 9, Z + e[1]), Blocks.COBWEB.getDefaultState());
            Obras.bloque(new BlockPos(X + e[0], base + 1, Z + e[1]), pared);
            Obras.bloque(new BlockPos(X + e[0], base + 2, Z + e[1]), luz);
        }
        BlockState[] props = {Blocks.CANDLE.getDefaultState().with(Properties.CANDLES, 3).with(Properties.LIT, true), Blocks.DECORATED_POT.getDefaultState(),
            Blocks.SKELETON_SKULL.getDefaultState(), Blocks.FLOWER_POT.getDefaultState(), Blocks.BOOKSHELF.getDefaultState(), Blocks.CHISELED_BOOKSHELF.getDefaultState()};
        for (int k = 8; k <= 39; k += 5) {
            if (k >= 20 && k <= 28) continue; // libre el centro de cada pared (puertas)
            for (int lado = 0; lado < 4; lado++) {
                if (r.nextInt(3) != 0) continue;
                BlockPos pp = switch (lado) { case 0 -> new BlockPos(X + 5, base + 1, Z + k); case 1 -> new BlockPos(X + C - 6, base + 1, Z + k); case 2 -> new BlockPos(X + k, base + 1, Z + 5); default -> new BlockPos(X + k, base + 1, Z + C - 6); };
                Obras.bloque(pp, props[r.nextInt(props.length)]);
            }
        }
        if (s.tipo != Sala.Tipo.PUZLE) {
            BlockState acento = luz;
            for (int i = 0; i < 24; i++) {
                double ang = Math.PI * 2 * i / 24;
                Obras.bloque(new BlockPos(cx + (int) Math.round(Math.cos(ang) * 6), base, cz + (int) Math.round(Math.sin(ang) * 6)), pared);
            }
            if (s.tipo == Sala.Tipo.JEFE || s.tipo == Sala.Tipo.GUARDIAN) {
                for (int i = 0; i < 24; i++) { double ang = Math.PI * 2 * i / 24; Obras.bloque(new BlockPos(cx + (int) Math.round(Math.cos(ang) * 12), base, cz + (int) Math.round(Math.sin(ang) * 12)), acento); }
                for (int[] e : new int[][]{{-12, -12}, {12, -12}, {-12, 12}, {12, 12}}) caja(new BlockPos(cx + e[0], base + 1, cz + e[1]), new BlockPos(cx + e[0], base + 4, cz + e[1]), pared);
            }
        }
        if (s.tipo == Sala.Tipo.COMBATE || s.tipo == Sala.Tipo.MINIBOSS) {
            int n = 2 + r.nextInt(3);
            for (int i = 0; i < n; i++) {
                int px = X + 10 + r.nextInt(26), pz = Z + 10 + r.nextInt(26);
                if (Math.abs(px - cx) < 5 || Math.abs(pz - cz) < 5) continue; // libre el centro y las líneas de puertas
                caja(new BlockPos(px, base + 1, pz), new BlockPos(px + 1, base + 9, pz + 1), pared);
            }
        }
        if (s.tipo == Sala.Tipo.PUZLE && in.piso.orden > 0) {
            List<String> tipos = new ArrayList<>(net.quantum.dungeons.puzzle.Puzle.TIPOS);
            String t = tipos.get(r.nextInt(tipos.size()));
            s.puzle = net.quantum.dungeons.puzzle.Puzle.crear(t, s);
            if (s.puzle != null) s.puzle.construir(cx, base, cz, r);
        }
        if (s.tipo == Sala.Tipo.COMBATE && r.nextInt(100) < 55) {
            int px = X + 9 + r.nextInt(30), pz = Z + 9 + r.nextInt(30);
            if (Math.abs(px - cx) > 4 || Math.abs(pz - cz) > 4) {
                BlockPos c = new BlockPos(px, base + 1, pz);
                Obras.bloque(c, Blocks.POLISHED_BLACKSTONE_BRICKS.getDefaultState());
                Obras.bloque(c.up(), Blocks.WITHER_SKELETON_SKULL.getDefaultState());
                s.criptas.add(c.up());
            }
        }
        if (s.tipo == Sala.Tipo.PUZLE && s.puzle == null) {
            BlockState[] lanas = {Blocks.RED_WOOL.getDefaultState(), Blocks.BLUE_WOOL.getDefaultState(), Blocks.LIME_WOOL.getDefaultState(), Blocks.YELLOW_WOOL.getDefaultState()};
            for (int i = 0; i < 4; i++) {
                BlockPos p = new BlockPos(cx - 6 + i * 4, base + 1, cz);
                Obras.bloque(p.down(0), Blocks.POLISHED_BLACKSTONE.getDefaultState());
                Obras.bloque(p.up(), lanas[i]);
                s.cristales.add(p.up());
            }
            prepararPuzle(in, s);
        }
        if (s.tipo == Sala.Tipo.SECRETO) {
            for (int i = 0; i < 3; i++) {
                BlockPos p = new BlockPos(X + 10 + r.nextInt(24), base + 1, Z + 10 + r.nextInt(24));
                Obras.bloque(p, Blocks.BARREL.getDefaultState());
                s.secretos.add(p);
            }
        }
        if (s.tipo == Sala.Tipo.COMBATE || s.tipo == Sala.Tipo.PUZLE) {
            // botón escondido en una pared lejos de las puertas
            int lado = r.nextInt(4), off = 8 + r.nextInt(8) * (r.nextBoolean() ? 1 : -1) + 15;
            off = Math.max(7, Math.min(40, off));
            if (Math.abs(off - 24) < 4) off = 10;
            BlockPos p; Direction mira;
            switch (lado) {
                case 0 -> { p = new BlockPos(X + C - 6, base + 1 + r.nextInt(3), Z + off); mira = Direction.WEST; }
                case 1 -> { p = new BlockPos(X + 5, base + 1 + r.nextInt(3), Z + off); mira = Direction.EAST; }
                case 2 -> { p = new BlockPos(X + off, base + 1 + r.nextInt(3), Z + C - 6); mira = Direction.NORTH; }
                default -> { p = new BlockPos(X + off, base + 1 + r.nextInt(3), Z + 5); mira = Direction.SOUTH; }
            }
            Obras.bloque(p, boton(mira));
            s.secretos.add(p);
            if (r.nextInt(3) == 0) {
                BlockPos b = new BlockPos(X + 6 + r.nextInt(2) * 35, base + 1, Z + 6 + r.nextInt(2) * 35);
                Obras.bloque(b, Blocks.BARREL.getDefaultState());
                s.secretos.add(b);
            }
        }
    }
    static BlockState boton(Direction mira) {
        return Blocks.POLISHED_BLACKSTONE_BUTTON.getDefaultState().with(Properties.HORIZONTAL_FACING, mira).with(Properties.BLOCK_FACE, BlockFace.WALL);
    }
    /** Lo que se agrega a las salas de los builders: puzles en el centro y criptas en suelo libre. */
    static void complementar(Instancia in, ServerWorld w, Sala s, int base) {
        java.util.Random r = new java.util.Random(in.semilla + s.gx * 131L + s.gz * 7L);
        int cx = (s.bx0 + s.bx1) / 2, cz = (s.bz0 + s.bz1) / 2;
        if (s.tipo == Sala.Tipo.PUZLE && in.piso.orden > 0 && s.cristales.size() < 3) {
            int dim = Math.min(s.bx1 - s.bx0, s.bz1 - s.bz0) - 1, rad = Math.max(2, Math.min(8, dim / 2 - 2));
            // se despeja solo el interior del centro (nunca las paredes de la sala)
            for (int x = Math.max(s.bx0 + 2, cx - rad); x <= Math.min(s.bx1 - 2, cx + rad); x++) for (int z = Math.max(s.bz0 + 2, cz - rad); z <= Math.min(s.bz1 - 2, cz + rad); z++) {
                for (int y = base + 1; y <= base + 6; y++) w.setBlockState(new BlockPos(x, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
                if (w.isAir(new BlockPos(x, base, z))) w.setBlockState(new BlockPos(x, base, z), Blocks.POLISHED_DEEPSLATE.getDefaultState(), Block.NOTIFY_LISTENERS);
            }
            List<String> tipos = new ArrayList<>(net.quantum.dungeons.puzzle.Puzle.TIPOS);
            tipos.remove("secuencia");
            if (dim < 17) tipos.remove("reflejos");
            if (dim < 11) tipos.retainAll(List.of("orden", "sabios"));
            s.puzle = net.quantum.dungeons.puzzle.Puzle.crear(tipos.get(r.nextInt(tipos.size())), s);
            if (s.puzle != null) s.puzle.construir(cx, base, cz, r);
        }
        // secretos y criptas con lo que ya trae la sala (sin agregar bloques propios)
        List<BlockPos> decor = new ArrayList<>(), calaveras = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = s.bx0 + 1; x < s.bx1; x++) for (int z = s.bz0 + 1; z < s.bz1; z++) for (int y = base + 1; y <= base + 6; y++) {
            var st = w.getBlockState(m.set(x, y, z));
            String n = net.minecraft.registry.Registries.BLOCK.getId(st.getBlock()).getPath();
            if (n.contains("skull") || n.contains("head")) calaveras.add(m.toImmutable());
            else if (n.equals("lever") || n.equals("lectern") || n.equals("chiseled_bookshelf") || n.equals("decorated_pot") || n.equals("brushable_block") || n.startsWith("suspicious_") || n.equals("composter") || n.equals("cauldron")) decor.add(m.toImmutable());
        }
        java.util.Collections.shuffle(decor, r);
        for (int k = 0; k < Math.min(2, decor.size()); k++) if (!s.secretos.contains(decor.get(k))) s.secretos.add(decor.get(k));
        if ((s.tipo == Sala.Tipo.COMBATE || s.tipo == Sala.Tipo.MINIBOSS) && !calaveras.isEmpty() && r.nextInt(100) < 60) s.criptas.add(calaveras.get(r.nextInt(calaveras.size())));
    }

    /** Caparazón de toda la celda: muros, techo y suelo. Los pasillos se abren después a través de él. */
    static void cascaron(ServerWorld w, int X, int Z, int base, int top, BlockState muro) {
        int f = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int x = X; x <= X + Cfg.general.tamCelda - 1; x++) for (int z = Z; z <= Z + Cfg.general.tamCelda - 1; z++) {
            boolean borde = x == X || x == X + Cfg.general.tamCelda - 1 || z == Z || z == Z + Cfg.general.tamCelda - 1;
            for (int y = base - 1; y <= top; y++) {
                if (!borde && y != top && y > base) continue;
                m.set(x, y, z);
                if (w.getBlockState(m).isAir()) w.setBlockState(m, muro, f);
            }
        }
    }

    static void sellar(ServerWorld w, Sala s, int y0, int y1, int base, BlockState muro) {
        List<BlockPos> barriles = new ArrayList<>();
        BlockPos.Mutable m = new BlockPos.Mutable();
        // material de la propia sala para cerrar huecos y hacer los pasillos (nada de bloques ajenos)
        Map<BlockState, Integer> bordeC = new HashMap<>(), piso = new HashMap<>();
        for (int x = s.bx0; x <= s.bx1; x++) for (int z = s.bz0; z <= s.bz1; z++) for (int y = y0; y <= y1; y++) {
            BlockState st = w.getBlockState(m.set(x, y, z));
            if (!st.isFullCube(w, m) || st.hasBlockEntity()) continue;
            if (y == base) piso.merge(st, 1, Integer::sum);
            else if (x == s.bx0 || x == s.bx1 || z == s.bz0 || z == s.bz1) bordeC.merge(st, 1, Integer::sum);
        }
        bordeC.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e -> s.muro = e.getKey());
        piso.entrySet().stream().max(Map.Entry.comparingByValue()).ifPresent(e -> s.sueloB = e.getKey());
        if (s.muro != null) muro = s.muro;
        for (int x = s.bx0; x <= s.bx1; x++) for (int z = s.bz0; z <= s.bz1; z++) for (int y = y0; y <= y1; y++) {
            m.set(x, y, z);
            BlockState st = w.getBlockState(m);
            if (st.getBlock() instanceof net.minecraft.block.AbstractSignBlock) { w.setBlockState(m, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS); continue; }
            if (st.isOf(Blocks.BARREL)) barriles.add(m.toImmutable());
            boolean borde = x == s.bx0 || x == s.bx1 || z == s.bz0 || z == s.bz1;
            if (y == y1 || (borde && y > base) || (y == base && st.isAir()))
                if (st.isAir() || st.isReplaceable() || st.getBlock() instanceof net.minecraft.block.StairsBlock && borde)
                    w.setBlockState(m, muro, Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS);
        }
        // techo extra por si la sala es más baja que los muros vecinos
        for (int x = s.bx0; x <= s.bx1; x++) for (int z = s.bz0; z <= s.bz1; z++) { m.set(x, y1, z); if (w.isAir(m)) w.setBlockState(m, muro, Block.NOTIFY_LISTENERS); }
        // un cofre solo va donde se vea entero: barril real, aire encima y al menos dos lados libres
        java.util.function.Predicate<BlockPos> libre = b -> {
            if (!w.getBlockState(b).isOf(Blocks.BARREL) || !w.getBlockState(b.up()).isAir()) return false;
            int n = 0; for (var d : net.minecraft.util.math.Direction.Type.HORIZONTAL) if (w.getBlockState(b.offset(d)).isAir()) n++;
            return n >= 2;
        };
        // Antes se borraban aquí TODOS los secretos que no fueran barriles libres (botones, palancas y vasijas que marcó
        // el builder desaparecían). Ahora solo se quitan las posiciones que no tienen nada con lo que interactuar.
        s.secretos.removeIf(b -> !interactuable(w.getBlockState(b)));
        for (BlockPos b : barriles) if (!s.secretos.contains(b) && s.secretos.size() < 3 && libre.test(b)) s.secretos.add(b);
    }

    /** Bloques que cuentan como secreto (se pueden pulsar o abrir). */
    public static boolean interactuable(BlockState st) {
        if (st.isOf(Blocks.BARREL) || st.isOf(Blocks.BARRIER) || st.isOf(Blocks.CHEST) || st.isOf(Blocks.TRAPPED_CHEST)) return true;
        String n = net.minecraft.registry.Registries.BLOCK.getId(st.getBlock()).getPath();
        return n.endsWith("_button") || n.equals("lever") || n.equals("lectern") || n.equals("chiseled_bookshelf") || n.equals("decorated_pot")
            || n.equals("brushable_block") || n.startsWith("suspicious_") || n.equals("composter") || n.equals("cauldron") || n.contains("skull") || n.contains("head")
            || n.equals("note_block") || n.equals("jukebox") || n.equals("bell") || n.endsWith("shulker_box") || n.equals("ender_chest");
    }

    static void prepararPuzle(Instancia in, Sala s) {
        if (s.cristales.isEmpty()) return;
        java.util.Random r = new java.util.Random(in.semilla + s.gx * 31L + s.gz);
        int largo = 4 + (in.piso.orden >= 4 ? 2 : in.piso.orden >= 2 ? 1 : 0);
        for (int i = 0; i < largo; i++) s.secuencia.add(r.nextInt(s.cristales.size()));
    }

    /** Abre el paso desde el borde de la celda hacia dentro de la sala hasta encontrar su interior (salas con la puerta movida). */
    static void tunel(ServerWorld w, int x, int base, int z, int dx, int dz, BlockState suelo) {
        int f = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
        for (int d = 1; d <= 12; d++) {
            int cx = x + dx * d, cz = z + dz * d;
            if (w.isAir(new BlockPos(cx, base + 1, cz)) && w.isAir(new BlockPos(cx, base + 2, cz)) && d > 1) return;
            for (int k = -1; k <= 1; k++) {
                int px = cx + (dz != 0 ? k : 0), pz = cz + (dx != 0 ? k : 0);
                for (int y = 1; y <= 3; y++) w.setBlockState(new BlockPos(px, base + y, pz), Blocks.AIR.getDefaultState(), f);
                if (w.isAir(new BlockPos(px, base, pz))) w.setBlockState(new BlockPos(px, base, pz), suelo, f);
            }
        }
    }

    static final int F = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
    static void poner(ServerWorld w, BlockPos p, BlockState st) { w.setBlockState(p, st, F); }
    static void rellenar(ServerWorld w, BlockPos a, BlockPos b, BlockState st) {
        for (BlockPos q : BlockPos.iterate(a, b)) w.setBlockState(q, st, F);
    }
    static void pasillo(Instancia in, ServerWorld w, Sala a, Sala b, String clave, BlockState pared, BlockState suelo, BlockState luz, int base, int C) {
        Sala o = a.gx < b.gx || a.gz < b.gz ? a : b; // la sala "menor"
        Sala d = o == a ? b : a;
        int X = in.origen.getX() + o.gx * C, Z = in.origen.getZ() + o.gz * C, h = C / 2;
        List<BlockPos> puerta = new ArrayList<>();
        BlockState aire = Blocks.AIR.getDefaultState();
        if (d.gx > o.gx) { // este: de la pared este de o a la pared oeste de d
            int xa = o.bx1, xb = d.bx0, xm = (xa + xb) / 2;
            rellenar(w, new BlockPos(xa + 1, base, Z + h - 2), new BlockPos(xb - 1, base + 6, Z + h + 2), pared);
            rellenar(w, new BlockPos(xa, base + 1, Z + h - 1), new BlockPos(xb, base + 4, Z + h + 1), aire);
            rellenar(w, new BlockPos(xa, base, Z + h - 1), new BlockPos(xb, base, Z + h + 1), suelo);
            poner(w, new BlockPos(xm, base + 6, Z + h), luz);
            final int fz = Z + h, fxa = xa, fxb = xb;
            tunel(w, fxa, base, fz, -1, 0, suelo); tunel(w, fxb, base, fz, 1, 0, suelo);
            for (int y = 1; y <= 4; y++) for (int z = h - 1; z <= h + 1; z++) puerta.add(new BlockPos(xm, base + y, Z + z));
        } else { // sur
            int za = o.bz1, zb = d.bz0, zm = (za + zb) / 2;
            rellenar(w, new BlockPos(X + h - 2, base, za + 1), new BlockPos(X + h + 2, base + 6, zb - 1), pared);
            rellenar(w, new BlockPos(X + h - 1, base + 1, za), new BlockPos(X + h + 1, base + 4, zb), aire);
            rellenar(w, new BlockPos(X + h - 1, base, za), new BlockPos(X + h + 1, base, zb), suelo);
            poner(w, new BlockPos(X + h, base + 6, zm), luz);
            final int fx = X + h, fza = za, fzb = zb;
            tunel(w, fx, base, fza, 0, -1, suelo); tunel(w, fx, base, fzb, 0, 1, suelo);
            for (int y = 1; y <= 4; y++) for (int x = h - 1; x <= h + 1; x++) puerta.add(new BlockPos(X + x, base + y, zm));
        }
        in.puertas.put(clave, puerta);
        // puertas especiales
        Sala.Tipo ta = a.tipo, tb = b.tipo;
        if (ta == Sala.Tipo.SECRETO || tb == Sala.Tipo.SECRETO) {
            for (BlockPos p : puerta) poner(w, p, Blocks.CRACKED_DEEPSLATE_BRICKS.getDefaultState());
            Sala secreta = ta == Sala.Tipo.SECRETO ? a : b, padre = secreta == a ? b : a;
            secreta.paredFalsa = puerta.get(0);
            // botón escondido junto a la puerta, del lado de la sala padre
            int PX = in.origen.getX() + padre.gx * C, PZ = in.origen.getZ() + padre.gz * C;
            BlockPos bt; Direction mira;
            if (secreta.gx > padre.gx) { bt = new BlockPos(padre.bx1 - 1, base + 3, PZ + h - 4); mira = Direction.WEST; }
            else if (secreta.gx < padre.gx) { bt = new BlockPos(padre.bx0 + 1, base + 3, PZ + h - 4); mira = Direction.EAST; }
            else if (secreta.gz > padre.gz) { bt = new BlockPos(PX + h - 4, base + 3, padre.bz1 - 1); mira = Direction.NORTH; }
            else { bt = new BlockPos(PX + h - 4, base + 3, padre.bz0 + 1); mira = Direction.SOUTH; }
            poner(w, bt, boton(mira));
            secreta.botonSecreto = bt;
        } else if ((ta == Sala.Tipo.MINIBOSS && tb == Sala.Tipo.GUARDIAN) || (tb == Sala.Tipo.MINIBOSS && ta == Sala.Tipo.GUARDIAN)) {
            for (BlockPos p : puerta) poner(w, p, Blocks.RED_STAINED_GLASS.getDefaultState());
            in.puertaMiniboss = clave;
        } else if ((ta == Sala.Tipo.GUARDIAN && tb == Sala.Tipo.JEFE) || (tb == Sala.Tipo.GUARDIAN && ta == Sala.Tipo.JEFE)) {
            for (BlockPos p : puerta) poner(w, p, Blocks.BLACK_STAINED_GLASS.getDefaultState());
            in.puertaJefe = clave;
        }
    }
}
