package net.quantum.core.red;

import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneStatePayload(boolean open) implements CustomPayload {
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "state_v9");
   public static final Id<PhoneStatePayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneStatePayload> CODEC = PacketCodec.ofStatic(PhoneStatePayload::write, PhoneStatePayload::read);

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   private static void write(RegistryByteBuf buf, PhoneStatePayload payload) {
      buf.writeBoolean(payload.open);
   }

   private static PhoneStatePayload read(RegistryByteBuf buf) {
      return new PhoneStatePayload(buf.readBoolean());
   }
}
