package net.quantum.core.red;

import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneViewActionPayload(String appId, int token, String action, String arg) implements CustomPayload {
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "view_action_v9");
   public static final Id<PhoneViewActionPayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneViewActionPayload> CODEC = PacketCodec.ofStatic(
      PhoneViewActionPayload::write, PhoneViewActionPayload::read
   );
   public static final String BACK = "@back";
   public static final String CLOSE = "@close";
   public static final String REFRESH = "@refresh";
   public static final int MAX_ARG_LENGTH = 64;

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   private static void write(RegistryByteBuf buf, PhoneViewActionPayload payload) {
      buf.writeString(payload.appId, 64);
      buf.writeVarInt(payload.token);
      buf.writeString(payload.action, 256);
      String arg = payload.arg == null ? "" : payload.arg;
      buf.writeString(arg.length() > 64 ? arg.substring(0, 64) : arg, 64);
   }

   private static PhoneViewActionPayload read(RegistryByteBuf buf) {
      return new PhoneViewActionPayload(buf.readString(64), buf.readVarInt(), buf.readString(256), buf.readString(64));
   }
}
