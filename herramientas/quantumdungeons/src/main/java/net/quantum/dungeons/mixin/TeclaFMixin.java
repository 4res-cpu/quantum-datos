package net.quantum.dungeons.mixin;

import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.instance.Instancia;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sin el mod cliente: dentro de una mazmorra, la tecla de cambiar de mano (F) lanza la habilidad
 * y agachado + F la definitiva. Fuera de la mazmorra no cambia nada.
 */
@Mixin(ServerPlayNetworkHandler.class)
public abstract class TeclaFMixin {
    @Shadow public ServerPlayerEntity player;

    @Inject(method = "onPlayerAction", at = @At("HEAD"), cancellable = true)
    private void qd$teclaF(PlayerActionC2SPacket packet, CallbackInfo ci) {
        try {
            if (packet.getAction() != PlayerActionC2SPacket.Action.SWAP_ITEM_WITH_OFFHAND) return;
            if (QuantumDungeons.server == null || !QuantumDungeons.server.isOnThread()) return; // vanilla lo reprograma en el hilo principal
            Instancia in = QuantumDungeons.instancias.de(player.getUuid());
            if (in == null || in.estado != Instancia.Estado.JUGANDO) return;
            ci.cancel();
            in.accion(player, player.isSneaking() ? "definitiva" : "habilidad");
            player.playerScreenHandler.syncState();
        } catch (Throwable ignored) {}
    }
}
