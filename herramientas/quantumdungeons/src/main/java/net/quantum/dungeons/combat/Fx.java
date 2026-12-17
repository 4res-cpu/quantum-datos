package net.quantum.dungeons.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Txt;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.cobblemon.mod.common.net.messages.client.animation.PlayPosableAnimationPacket;
import java.util.*;

/** Efectos visibles: animaciones reales de Cobblemon, números de daño flotantes y parpadeo de golpe. */
public final class Fx {
    private Fx() {}
    private static long avisoAnimacion;
    static final List<Object[]> NUMEROS = new ArrayList<>(); // {DisplayEntity, Integer ticksRestantes}

    /** Reutiliza el paquete nativo, verificado en Cobblemon 1.8.4. Un fallo no desactiva futuros clips. */
    public static void animar(ServerWorld w, Entity e, String anim) {
        if (!(e instanceof PokemonEntity) || anim == null || anim.isBlank()) return;
        try {
            var packet = new PlayPosableAnimationPacket(e.getId(), Set.of(anim), List.of());
            for (ServerPlayerEntity p : w.getPlayers()) if (p.squaredDistanceTo(e) < 64 * 64) {
                try { packet.sendToPlayer(p); }
                catch (RuntimeException | LinkageError x) { avisarAnimacion(x); }
            }
        } catch (RuntimeException | LinkageError x) { avisarAnimacion(x); }
    }
    /** Limita mensajes de error, nunca los intentos de reproducir otra animación. */
    private static void avisarAnimacion(Throwable x) {
        long now = System.nanoTime();
        if (avisoAnimacion == 0 || now - avisoAnimacion >= 0) {
            avisoAnimacion = now + 60_000_000_000L;
            QuantumDungeons.LOG.warn("[Dungeons] animación de Cobblemon omitida; se seguirá intentando: {}", x.toString());
        }
    }

    /** Parpadeo rojo y sonido de golpe en el cliente (los Pokémon salvajes no reciben daño real). */
    public static void golpe(ServerWorld w, Entity e) {
        try { w.getChunkManager().sendToNearbyPlayers(e, new EntityDamageS2CPacket(e, w.getDamageSources().generic())); } catch (Throwable ignored) {}
    }

    /** Número flotante sobre la entidad. */
    public static void numero(ServerWorld w, Entity e, String texto) {
        if (NUMEROS.size() > 80) return;
        texto(w, e.getX() + (w.random.nextDouble() - 0.5) * 0.8, e.getY() + e.getHeight() + 0.3 + w.random.nextDouble() * 0.3, e.getZ() + (w.random.nextDouble() - 0.5) * 0.8, texto, 22, true);
    }
    /** Cartel de texto fijo (puzles). Se borra con quitar(). */
    public static Entity cartel(ServerWorld w, double x, double y, double z, String texto) { return texto(w, x, y, z, texto, Integer.MAX_VALUE, false); }
    /** Cofre decorativo con modelo propio (paquete de recursos Quantum, papel con custom_model_data). */
    public static Entity cofre(ServerWorld w, net.minecraft.util.math.BlockPos pos, int modelo, float giro) {
        try {
            DisplayEntity.ItemDisplayEntity d = EntityType.ITEM_DISPLAY.create(w);
            if (d == null) return null;
            net.minecraft.item.ItemStack it = new net.minecraft.item.ItemStack(net.minecraft.item.Items.PAPER);
            it.set(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA, new net.minecraft.component.type.CustomModelDataComponent(modelo));
            NbtCompound n = new NbtCompound();
            d.writeNbt(n);
            n.put("item", it.encode(w.getRegistryManager()));
            n.putString("item_display", "fixed");
            d.readNbt(n);
            d.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, giro, 0);
            d.addCommandTag("qd_fx");
            NUMEROS.add(new Object[]{d, Integer.MAX_VALUE, false});
            if (!w.spawnEntity(d)) { NUMEROS.removeIf(o -> o[0] == d); return null; }
            return d;
        } catch (Throwable t) { return null; }
    }

    /** Objeto flotante (ItemDisplay) con escala y modo de vista. Se borra con quitar(). */
    public static Entity objeto(ServerWorld w, double x, double y, double z, net.minecraft.item.ItemStack it, float escala, String modo, float giro) {
        try {
            DisplayEntity.ItemDisplayEntity d = EntityType.ITEM_DISPLAY.create(w);
            if (d == null) return null;
            NbtCompound n = new NbtCompound();
            d.writeNbt(n);
            n.put("item", it.copyWithCount(1).encode(w.getRegistryManager()));
            n.putString("item_display", modo == null ? "ground" : modo);
            n.putInt("teleport_duration", 3);
            NbtCompound tr = new NbtCompound();
            tr.put("left_rotation", flotantes(0, 0, 0, 1));
            tr.put("right_rotation", flotantes(0, 0, 0, 1));
            tr.put("translation", flotantes(0, 0, 0));
            tr.put("scale", flotantes(escala, escala, escala));
            n.put("transformation", tr);
            d.readNbt(n);
            d.refreshPositionAndAngles(x, y, z, giro, 0);
            d.addCommandTag("qd_fx");
            NUMEROS.add(new Object[]{d, Integer.MAX_VALUE, false});
            if (!w.spawnEntity(d)) { NUMEROS.removeIf(o -> o[0] == d); return null; }
            return d;
        } catch (Throwable t) { return null; }
    }
    static net.minecraft.nbt.NbtList flotantes(float... v) { net.minecraft.nbt.NbtList l = new net.minecraft.nbt.NbtList(); for (float f : v) l.add(net.minecraft.nbt.NbtFloat.of(f)); return l; }
    /** Etiqueta de texto sin fondo que no caduca (botín, cofres, orbes). Se borra con quitar(). */
    public static Entity etiqueta(ServerWorld w, double x, double y, double z, String texto) { return texto(w, x, y, z, texto, Integer.MAX_VALUE, false, 0); }
    /** Cambia el texto de una etiqueta. */
    public static void cambiarTexto(Entity e, String texto) {
        if (!(e instanceof DisplayEntity.TextDisplayEntity d)) return;
        try {
            NbtCompound n = new NbtCompound(); d.writeNbt(n);
            n.putString("text", Text.Serialization.toJsonString(Txt.t(texto), d.getWorld().getRegistryManager()));
            d.readNbt(n);
        } catch (Throwable ignored) {}
    }
    static Entity texto(ServerWorld w, double x, double y, double z, String texto, int vida, boolean sube) { return texto(w, x, y, z, texto, vida, sube, sube ? 0 : 0x88000000); }
    public static void quitar(Entity e) { if (e != null) { e.discard(); NUMEROS.removeIf(o -> o[0] == e); } }
    static Entity texto(ServerWorld w, double x, double y, double z, String texto, int vida, boolean sube, int fondo) {
        try {
            DisplayEntity.TextDisplayEntity d = EntityType.TEXT_DISPLAY.create(w);
            if (d == null) return null;
            d.refreshPositionAndAngles(x, y, z, 0, 0);
            NbtCompound n = new NbtCompound();
            d.writeNbt(n);
            n.putString("text", Text.Serialization.toJsonString(Txt.t(texto), w.getRegistryManager()));
            n.putString("billboard", "center");
            n.putInt("background", fondo);
            n.putBoolean("shadow", true);
            n.putInt("teleport_duration", 10);
            n.putInt("line_width", 220);
            d.readNbt(n);
            d.refreshPositionAndAngles(x, y, z, 0, 0);
            d.addCommandTag("qd_fx");
            NUMEROS.add(new Object[]{d, vida, sube});
            if (!w.spawnEntity(d)) { NUMEROS.removeIf(o -> o[0] == d); return null; }
            return d;
        } catch (Throwable ignored) { return null; }
    }
    static void numeroViejo(ServerWorld w, Entity e, String texto) {
        try {
            DisplayEntity.TextDisplayEntity d = EntityType.TEXT_DISPLAY.create(w);
            if (d == null) return;
            double x = e.getX() + (w.random.nextDouble() - 0.5) * 0.8, y = e.getY() + e.getHeight() + 0.3 + w.random.nextDouble() * 0.3, z = e.getZ() + (w.random.nextDouble() - 0.5) * 0.8;
            d.refreshPositionAndAngles(x, y, z, 0, 0);
            NbtCompound n = new NbtCompound();
            d.writeNbt(n);
            n.putString("text", Text.Serialization.toJsonString(Txt.t(texto), w.getRegistryManager()));
            n.putString("billboard", "center");
            n.putInt("background", 0);
            n.putBoolean("shadow", true);
            n.putInt("teleport_duration", 10);
            d.readNbt(n);
            d.refreshPositionAndAngles(x, y, z, 0, 0);
            d.addCommandTag("qd_fx");
            NUMEROS.add(new Object[]{d, 22});
            if (!w.spawnEntity(d)) NUMEROS.removeIf(o -> o[0] == d);
        } catch (Throwable ignored) {}
    }
    public static boolean propio(Entity e) { for (Object[] o : NUMEROS) if (o[0] == e) return true; return false; }
    public static void tick() {
        for (Iterator<Object[]> it = NUMEROS.iterator(); it.hasNext(); ) {
            Object[] o = it.next();
            Entity d = (Entity) o[0];
            int t = (Integer) o[1]; if (t != Integer.MAX_VALUE) { t--; o[1] = t; }
            if (t == 20 && o.length > 2 && Boolean.TRUE.equals(o[2])) d.requestTeleport(d.getX(), d.getY() + 0.9, d.getZ());
            if (t <= 0 || d.isRemoved()) { d.discard(); it.remove(); }
        }
    }
}
