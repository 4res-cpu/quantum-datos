package net.quantum.core.red;

import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneViewLongActionPayload(String appId, int token, String action, String arg) implements CustomPayload {
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "view_action_long_v9");
   public static final Id<PhoneViewLongActionPayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneViewLongActionPayload> CODEC = PacketCodec.ofStatic(
      PhoneViewLongActionPayload::write, PhoneViewLongActionPayload::read
   );
   public static final int MAX_ARG_LENGTH = 512;

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   public PhoneViewActionPayload toShort() {
      return new PhoneViewActionPayload(this.appId, this.token, this.action, this.arg);
   }

   private static void write(RegistryByteBuf buf, PhoneViewLongActionPayload payload) {
      buf.writeString(payload.appId, 64);
      buf.writeVarInt(payload.token);
      buf.writeString(payload.action, 256);
      String arg = payload.arg == null ? "" : payload.arg;
      buf.writeString(arg.length() > 512 ? arg.substring(0, 512) : arg, 512);
   }

   private static PhoneViewLongActionPayload read(RegistryByteBuf buf) {
      return new PhoneViewLongActionPayload(buf.readString(64), buf.readVarInt(), buf.readString(256), buf.readString(512));
   }
}
