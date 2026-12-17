package net.quantum.dungeons.gear;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.entity.Entity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.quantum.dungeons.combat.Fx;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import org.joml.Vector3f;

import java.util.*;
import net.minecraft.item.ItemStack;

/**
 * Orbes de apoyo: entidad flotante que gira y sube y baja, con anillo de partículas, área y temporizador.
 * Curan a los jugadores y a sus Pokémon aliados. No se acumulan: cada objetivo recibe solo el orbe más fuerte.
 */
public final class Orbes {
    private Orbes() {}

    public static class Activo {
        public UUID dueno; public String def;
        public Vec3d pos; public Entity objeto, etiqueta;
        public double cura, radio; public int fin, inicio, rgb;
        public String uid = UUID.randomUUID().toString(), duenoNombre = "";
    }
    /** Recarga global por jugador (milisegundos): salir y volver a entrar no la reinicia. */
    static final Map<UUID, Long> RECARGA = new HashMap<>();
    /** Quita el orbe de un jugador que sale de la expedición. */
    public static void quitarDe(Instancia in, UUID u) { in.orbes.removeIf(o -> { if (o.dueno.equals(u)) { quitar(o); return true; } return false; }); }

    /** Coloca el orbe equipado del jugador (tecla G o /dungeons orbe). */
    public static void colocar(Instancia in, ServerPlayerEntity p) {
        if (in.fantasmas.contains(p.getUuid())) return;
        Equipo.Totales t = Equipo.de(p.getUuid());
        Catalogo.Def d = t.orbe;
        if (d == null) { Txt.bar(p, "§7No llevas un orbe equipado. §8(El Orbe Vital sale en la Entrada.)"); return; }
        long ahora = System.currentTimeMillis();
        Long hasta = RECARGA.get(p.getUuid());
        if (hasta != null && hasta > ahora) { Txt.bar(p, "§b" + d.nombre + " §7listo en §f" + ((hasta - ahora + 999) / 1000) + " s"); return; }
        if (!in.gastarMana(p, d.orbeMana)) return;
        double curPieza = t.piezaOrbe == null ? 0 : t.piezaOrbe.valor(Stat.CURACION);
        int dur = d.orbeDuracion;
        in.orbes.removeIf(o -> { if (o.dueno.equals(p.getUuid())) { quitar(o); return true; } return false; });
        Activo a = new Activo();
        a.dueno = p.getUuid(); a.def = d.id;
        Vec3d mira = p.getRotationVector().multiply(1, 0, 1);
        if (mira.lengthSquared() < 1e-4) mira = new Vec3d(1, 0, 0);
        a.pos = p.getPos().add(mira.normalize().multiply(1.5)).add(0, 1.6, 0);
        // afinidad: el Sanador cura un 25% más con su orbe; las estrellas suben la curación (estadística principal)
        boolean afin = d.clase != null && d.clase.equals(in.clases.getOrDefault(p.getUuid(), ""));
        a.cura = d.orbeCura * (1 + curPieza + t.get(Stat.CURACION) * 0.5) * (t.piezaOrbe == null ? 1 : Pieza.multEstrellas(t.piezaOrbe.estrellas)) * (afin ? 1.25 : 1.0);
        a.duenoNombre = p.getGameProfile().getName();
        a.radio = d.orbeRadio;
        a.inicio = in.tick; a.fin = in.tick + dur;
        a.rgb = d.rar().rgb;
        ServerWorld w = in.mundo();
        ItemStack vista = d.pila();
        if (!d.modelo.isEmpty()) {
            var n = new net.minecraft.nbt.NbtCompound(); var q = new net.minecraft.nbt.NbtCompound();
            q.putString("m", d.modelo); q.putString("u", a.uid); n.put("qdv", q);
            vista.set(net.minecraft.component.DataComponentTypes.CUSTOM_DATA, net.minecraft.component.type.NbtComponent.of(n));
        }
        a.objeto = Fx.objeto(w, a.pos.x, a.pos.y, a.pos.z, vista, 1.0f, "fixed", 0);
        a.etiqueta = Fx.etiqueta(w, a.pos.x, a.pos.y + 1.0, a.pos.z, "§b§l" + d.nombre + "\n§7de §f" + a.duenoNombre + " §8· §f" + dur / 20 + " s");
        in.orbes.add(a);
        // recarga fija (45 s): no se reduce con estadísticas ni se reinicia al salir
        in.cdOrbe.put(p.getUuid(), in.tick + d.orbeRecarga);
        RECARGA.put(p.getUuid(), ahora + d.orbeRecarga * 50L);
        net.quantum.dungeons.red.Red.animArma(p, a.uid, "cast");
        w.playSound(null, p.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.7f, 1.6f);
        Txt.bar(p, "§a" + d.nombre + " §7colocado §8(" + dur / 20 + " s)");
    }

    public static void tick(Instancia in, ServerWorld w) {
        if (in.orbes.isEmpty()) return;
        for (Iterator<Activo> it = in.orbes.iterator(); it.hasNext(); ) {
            Activo a = it.next();
            if (in.tick >= a.fin) { quitar(a); it.remove(); w.playSound(null, net.minecraft.util.math.BlockPos.ofFloored(a.pos), SoundEvents.BLOCK_BEACON_DEACTIVATE, SoundCategory.PLAYERS, 0.5f, 1.6f); continue; }
            int vivo = in.tick - a.inicio;
            double y = a.pos.y + Math.sin(vivo * 0.12) * 0.18;
            if (a.objeto != null && vivo % 2 == 0) { a.objeto.refreshPositionAndAngles(a.pos.x, y, a.pos.z, (vivo * 6) % 360, 0); a.objeto.requestTeleport(a.pos.x, y, a.pos.z); }
            if (vivo % 10 == 0 && a.etiqueta != null) {
                Catalogo.Def d = Catalogo.get(a.def);
                Fx.cambiarTexto(a.etiqueta, "§b§l" + (d == null ? "Orbe" : d.nombre) + "\n§7de §f" + a.duenoNombre + " §8· §f" + ((a.fin - in.tick + 19) / 20) + " s");
            }
            if (vivo % 5 == 0) {
                DustParticleEffect pe = new DustParticleEffect(new Vector3f(((a.rgb >> 16) & 255) / 255f, ((a.rgb >> 8) & 255) / 255f, (a.rgb & 255) / 255f), 1.2f);
                int n = (int) (a.radio * 6);
                for (int i = 0; i < n; i++) {
                    double ang = Math.PI * 2 * i / n + vivo * 0.05;
                    w.spawnParticles(pe, a.pos.x + Math.cos(ang) * a.radio, a.pos.y - 1.5, a.pos.z + Math.sin(ang) * a.radio, 1, 0, 0, 0, 0);
                }
                w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, a.pos.x, y, a.pos.z, 1, 0.2, 0.2, 0.2, 0);
            }
        }
        if (in.tick % 20 != 0) return;
        // cada objetivo se cura solo con el orbe más fuerte que lo alcance
        for (ServerPlayerEntity p : in.vivos()) {
            double c = mejor(in, p.getPos());
            if (c > 0 && p.getHealth() < p.getMaxHealth()) { p.heal((float) c); w.spawnParticles(ParticleTypes.HEART, p.getX(), p.getY() + 2, p.getZ(), 1, 0.2, 0.1, 0.2, 0); }
        }
        for (PokemonEntity a : in.aliados.values()) {
            double[] hp = in.aliadoHp.get(a.getPokemon().getUuid());
            if (hp == null || in.aliadoDebilitado.contains(a.getPokemon().getUuid())) continue;
            double c = mejor(in, a.getPos());
            if (c > 0 && hp[0] < hp[1]) hp[0] = Math.min(hp[1], hp[0] + c * 1.5);
        }
    }
    static double mejor(Instancia in, Vec3d pos) {
        double m = 0;
        for (Activo a : in.orbes) if (pos.squaredDistanceTo(a.pos.x, a.pos.y - 1.5, a.pos.z) <= a.radio * a.radio + 2) m = Math.max(m, a.cura);
        return m;
    }
    public static void quitar(Activo a) { Fx.quitar(a.objeto); Fx.quitar(a.etiqueta); }
    public static void quitarTodos(Instancia in) { for (Activo a : in.orbes) quitar(a); in.orbes.clear(); }
}
