package net.quantum.peluches;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class PeluchBlockEntity extends BlockEntity implements GeoBlockEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int espera = 600;

    public PeluchBlockEntity(BlockPos pos, BlockState state) {
        super(QuantumPeluches.PELUCHE_BE, pos, state);
    }

    public String nombre() {
        return ((PeluchBlock) getBlockState().getBlock()).nombre;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String n = "animation.peluche_" + nombre() + ".";
        controllers.add(new AnimationController<>(this, "main", 4,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop(n + "idle")))
                .triggerableAnim("squish", RawAnimation.begin().thenPlay(n + "squish"))
                .triggerableAnim("special", RawAnimation.begin().thenPlay(n + "special")));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    /** Animación especial cada 45–90 s si hay un jugador cerca. */
    public static void tickServidor(Level level, BlockPos pos, BlockState state, PeluchBlockEntity be) {
        if (--be.espera > 0) return;
        be.espera = 900 + level.random.nextInt(900);
        if (level.getNearestPlayer(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 12, false) != null) {
            be.triggerAnim("main", "special");
        }
    }
}
