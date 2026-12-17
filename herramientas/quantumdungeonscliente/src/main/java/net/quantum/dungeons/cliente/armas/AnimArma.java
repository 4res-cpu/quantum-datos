package net.quantum.dungeons.cliente.armas;

import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.List;

/**
 * Estado de animación de un objeto 3D concreto (un arma con su uid, el orbe o el cofre).
 * Solo usa los clips que trae su archivo: un controlador "base" en bucle y los demás como disparables.
 */
public final class AnimArma implements GeoAnimatable {
    final String modelo;
    final List<String> clips;
    final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Clip en bucle de fondo (idle, block, channel, cocked_idle...) o null para la pose de reposo. */
    volatile String base;
    long ultimoUso = System.currentTimeMillis();
    int golpe;

    AnimArma(String modelo, List<String> clips) {
        this.modelo = modelo;
        this.clips = clips;
        this.base = clips.contains("idle") ? "idle" : null;
    }

    boolean tiene(String clip) { return clip != null && clips.contains(clip); }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar reg) {
        AnimationController<AnimArma> base = new AnimationController<>(this, "base", 4, st -> {
            String b = this.base;
            if (b == null || !clips.contains(b)) return PlayState.STOP;
            return st.setAndContinue(RawAnimation.begin().thenLoop(b));
        });
        AnimationController<AnimArma> accion = new AnimationController<>(this, "accion", 2, st -> PlayState.STOP);
        for (String c : clips) accion.triggerableAnim(c, RawAnimation.begin().thenPlay(c));
        reg.add(base);
        reg.add(accion);
    }

    /** Lanza un clip una vez (si existe en el archivo). */
    void disparar(String clip) {
        if (!tiene(clip)) return;
        ultimoUso = System.currentTimeMillis();
        cache.getManagerForId(0).tryTriggerAnimation("accion", clip);
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    /** Tiempo en ticks continuo: las animaciones avanzan aunque el objeto esté en el inventario. */
    @Override public double getTick(Object o) { return System.nanoTime() / 50_000_000.0; }
}
