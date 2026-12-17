package net.quantum.dungeons.puzzle;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.quantum.dungeons.combat.Enemigo;
import net.quantum.dungeons.core.Txt;
import net.quantum.dungeons.instance.Instancia;
import net.quantum.dungeons.instance.Sala;

import java.util.*;

/** Base de los puzles de sala. Cada tipo construye su sala, reacciona a clics, entidades o muertes y se resuelve o falla una sola vez. */
public abstract class Puzle {
    /** Entidades auxiliares (estatuas, carteles) vivas: lo que no esté aquí se borra al cargar. */
    public static final Set<UUID> AUXILIARES = new HashSet<>();
    public final Sala s;
    public boolean terminado;
    protected final List<Entity> aux = new ArrayList<>();
    protected Puzle(Sala s) { this.s = s; }

    public abstract String nombre();
    public abstract String instrucciones();
    /** Bloques de la sala (se llama al generar, antes de que llegue nadie). */
    public abstract void construir(int cx, int base, int cz, Random r);
    public void iniciar(Instancia in) {}
    public void tick(Instancia in) {}
    public boolean usar(Instancia in, ServerPlayerEntity p, BlockPos pos) { return false; }
    public boolean usarEntidad(Instancia in, ServerPlayerEntity p, Entity e) { return false; }
    public void muerte(Instancia in, Enemigo e) {}

    protected void registrar(Entity e) { if (e != null) { aux.add(e); AUXILIARES.add(e.getUuid()); } }
    public void limpiar() { for (Entity e : aux) { AUXILIARES.remove(e.getUuid()); net.quantum.dungeons.combat.Fx.quitar(e); e.discard(); } aux.clear(); }

    protected void resolver(Instancia in, ServerPlayerEntity quien) {
        if (terminado) return;
        terminado = true; s.estado = Sala.Estado.LIMPIA;
        in.avisoTodos("&d" + Txt.CHECK + " ¡Puzle resuelto! &7(" + nombre() + (quien != null ? " · " + quien.getGameProfile().getName() : "") + ")");
        in.puzlesResueltos++;
        in.bendicion();
        for (ServerPlayerEntity m : in.jugadores()) m.playSoundToPlayer(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 0.6f, 1.2f);
        limpiar();
    }
    protected void fallar(Instancia in, String motivo) {
        if (terminado) return;
        terminado = true; s.estado = Sala.Estado.LIMPIA;
        in.fallosPuzle++;
        in.avisoTodos("&c" + Txt.CRUZ + " Puzle fallido: &7" + motivo + " &8(sin bendición, -8 puntos)");
        for (ServerPlayerEntity m : in.jugadores()) m.playSoundToPlayer(SoundEvents.ENTITY_VILLAGER_NO, SoundCategory.MASTER, 0.8f, 0.8f);
        for (int i = 0; i < 2; i++) in.generarEnemigo(s, in.elegirEnemigo(), s.centro().up(), i == 0);
        limpiar();
    }

    public static Puzle crear(String tipo, Sala s) {
        return switch (tipo) {
            case "sabios" -> new Sabios(s);
            case "quiz" -> new Quiz(s);
            case "hielo" -> new Hielo(s);
            case "orden" -> new Orden(s);
            case "luces" -> new Luces(s);
            case "reflejos" -> new Reflejos(s);
            default -> null;
        };
    }
    public static final List<String> TIPOS = List.of("secuencia", "sabios", "quiz", "hielo", "orden", "luces", "reflejos");
}
