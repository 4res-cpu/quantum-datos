package net.quantum.dungeons.cliente;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.Identifier;
import org.joml.Vector3f;

/** Render exclusivamente local; no genera entidades, no cambia bloques, no puede causar daño. */
final class CombatFxCliente {
    private CombatFxCliente() {}
    record Efecto(String datos) implements CustomPayload {
        static final Id<Efecto> ID = new Id<>(Identifier.of("quantumdungeons", "combat_fx_v1"));
        static final PacketCodec<RegistryByteBuf,Efecto> CODEC = PacketCodecs.STRING.xmap(Efecto::new,Efecto::datos).cast();
        @Override public Id<? extends CustomPayload> getId() { return ID; }
    }
    private static final ParticleEffect[] COLORS = {
        new DustParticleEffect(new Vector3f(.45f,.75f,1f),1.15f),
        new DustParticleEffect(new Vector3f(1f,.67f,.12f),1.15f),
        ParticleTypes.FLAME,
        new DustParticleEffect(new Vector3f(.27f,1f,.37f),1.1f),
        ParticleTypes.END_ROD,
        ParticleTypes.SMOKE,
        new DustParticleEffect(new Vector3f(.72f,.25f,1f),1.35f)
    };
    static void register() {
        PayloadTypeRegistry.playS2C().register(Efecto.ID,Efecto.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(Efecto.ID,(p,ctx)->{
            MinecraftClient client=ctx.client();
            var world=client.world;
            client.execute(()->{ if(client.world==world) render(client,p.datos()); });
        });
    }
    static void render(MinecraftClient c,String data) {
        if(c.world==null || c.player==null || data==null || data.length()>8192) return;
        // Renderizar una trama; no mantener tareas ni referencias a las entidades después de salir.
        for(var point:CombatFxWire.decode(data,c.world.getRegistryKey().getValue().toString(),
                c.player.getX(),c.player.getY(),c.player.getZ())) {
            try { c.world.addParticle(COLORS[point.type()],point.x(),point.y(),point.z(),0,0,0); }
            catch(RuntimeException ignored) { /* sin impacto en el HUD ni el juego */ }
        }
    }
}
