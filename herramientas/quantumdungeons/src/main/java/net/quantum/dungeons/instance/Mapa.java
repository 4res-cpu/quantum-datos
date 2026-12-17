package net.quantum.dungeons.instance;

import net.minecraft.block.MapColor;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.MapIdComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.FilledMapItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.map.MapState;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.security.Objetos;

/** Mapa real (objeto de mapa) de la mazmorra: se pinta a mano solo con lo descubierto. Llévalo en la mano izquierda. */
public final class Mapa {
    private Mapa() {}
    static final int CELDA = 9, OFF = 5;

    public static ItemStack crear(Instancia in, ServerWorld w) {
        ItemStack s = FilledMapItem.createMap(w, 29_000_000 - in.slot * 4096, 29_000_000, (byte) 0, false, false);
        s.set(DataComponentTypes.CUSTOM_NAME, Txt.t("§r§e§lMapa de la mazmorra"));
        NbtCompound n = new NbtCompound(); n.putString(Objetos.KEY, "mapa");
        s.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(n));
        in.mapaId = s.get(DataComponentTypes.MAP_ID);
        pintar(in, w);
        return s;
    }

    static byte c(MapColor m, MapColor.Brightness b) { return m.getRenderColorByte(b); }

    public static void pintar(Instancia in, ServerWorld w) {
        MapIdComponent id = in.mapaId;
        if (id == null) return;
        MapState st = FilledMapItem.getMapState(id, w);
        if (st == null) return;
        byte fondo = c(MapColor.BLACK, MapColor.Brightness.LOW);
        for (int x = 0; x < 128; x++) for (int z = 0; z < 128; z++) st.setColor(x, z, fondo);
        for (Sala s : in.salas.values()) {
            if (s.estado == Sala.Estado.OCULTA) continue;
            MapColor col = switch (s.tipo) {
                case ENTRADA -> MapColor.GREEN; case PUZLE -> MapColor.PURPLE; case SECRETO -> MapColor.LIGHT_BLUE; case MINIBOSS -> MapColor.ORANGE;
                case GUARDIAN -> MapColor.DARK_RED; case JEFE -> MapColor.RED; default -> MapColor.STONE_GRAY;
            };
            if (s.estado == Sala.Estado.DESCUBIERTA) col = MapColor.GRAY;
            if (s.estado == Sala.Estado.LIMPIA) col = MapColor.EMERALD_GREEN;
            MapColor.Brightness b = s.estado == Sala.Estado.LIMPIA ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL;
            int x0 = OFF + s.gx * CELDA, z0 = OFF + s.gz * CELDA;
            for (int x = 1; x < CELDA - 1; x++) for (int z = 1; z < CELDA - 1; z++) st.setColor(x0 + x, z0 + z, c(col, b));
            if (s.estado == Sala.Estado.LIMPIA) {
                byte marca = c(MapColor.WHITE_GRAY, MapColor.Brightness.HIGH);
                for (int[] k : new int[][]{{2,4},{3,5},{4,4},{5,3},{6,2}}) st.setColor(x0+k[0], z0+k[1], marca);
            }
            for (Sala v : s.vecinos) {
                if (v.estado == Sala.Estado.OCULTA) continue;
                int mx = OFF + (s.gx + v.gx) * CELDA / 2 + CELDA / 2, mz = OFF + (s.gz + v.gz) * CELDA / 2 + CELDA / 2;
                st.setColor(mx, mz, c(MapColor.WHITE_GRAY, MapColor.Brightness.NORMAL));
            }
        }
        int C = net.quantum.dungeons.core.Cfg.general.tamCelda;
        for (ServerPlayerEntity p : in.jugadores()) {
            double fx = (p.getX() - in.origen.getX()) / C, fz = (p.getZ() - in.origen.getZ()) / C;
            int px = OFF + (int) (fx * CELDA), pz = OFF + (int) (fz * CELDA);
            byte col = in.fantasmas.contains(p.getUuid()) ? c(MapColor.WHITE_GRAY, MapColor.Brightness.LOW) : c(MapColor.YELLOW, MapColor.Brightness.HIGH);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                int x = px + dx, z = pz + dz;
                if (x >= 0 && z >= 0 && x < 128 && z < 128) st.setColor(x, z, col);
            }
        }
    }
}
