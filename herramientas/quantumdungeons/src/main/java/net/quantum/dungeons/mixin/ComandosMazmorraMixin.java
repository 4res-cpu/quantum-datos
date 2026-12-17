package net.quantum.dungeons.mixin;

import com.mojang.brigadier.ParseResults;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.quantum.dungeons.QuantumDungeons;
import net.quantum.dungeons.core.Txt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/** Dentro de una mazmorra solo se permiten comandos que no sacan ni teletransportan al jugador. */
@Mixin(CommandManager.class)
public class ComandosMazmorraMixin {
    private static final Set<String> PERMITIDOS = Set.of("dungeons", "dungeon", "mazmorra", "mazmorras", "msg", "tell", "w", "r", "reply", "me",
        "list", "help", "ping", "clan", "c", "g", "chat", "ignore", "report", "reportar", "discord", "rules", "reglas");

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private void qd$bloquear(ParseResults<ServerCommandSource> parse, String comando, CallbackInfo ci) {
        try {
            ServerPlayerEntity p = parse.getContext().getSource().getPlayer();
            if (p == null || QuantumDungeons.instancias.de(p.getUuid()) == null) return;
            if (p.hasPermissionLevel(3)) return; // staff (admin/mod) puede usar todo
            String c = comando.startsWith("/") ? comando.substring(1) : comando;
            String raiz = c.split(" ", 2)[0].toLowerCase();
            if (raiz.contains(":")) raiz = raiz.substring(raiz.indexOf(':') + 1);
            if (PERMITIDOS.contains(raiz)) return;
            Txt.msg(p, "&c" + Txt.CRUZ + " No puedes usar &f/" + raiz + " &cdentro de una mazmorra. &7Para salir usa &f/dungeons leave&7.");
            ci.cancel();
        } catch (Throwable ignored) {}
    }
}
