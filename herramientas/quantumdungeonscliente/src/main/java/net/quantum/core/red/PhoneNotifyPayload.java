package net.quantum.core.red;

import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.TextCodecs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneNotifyPayload(
   Text title, Text message, Text hint, PhoneDataPayload.Theme theme, PhoneDataPayload.App app, int duration, boolean sound
) implements CustomPayload {
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "notify_v9");
   public static final Id<PhoneNotifyPayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneNotifyPayload> CODEC = PacketCodec.ofStatic(PhoneNotifyPayload::write, PhoneNotifyPayload::read);

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   private static void write(RegistryByteBuf buf, PhoneNotifyPayload payload) {
      buf.writeVarInt(9);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, payload.title);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, payload.message);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, payload.hint);
      PhoneDataPayload.writeTheme(buf, payload.theme);
      PhoneDataPayload.writeApp(buf, payload.app);
      buf.writeVarInt(payload.duration);
      buf.writeBoolean(payload.sound);
   }

   private static PhoneNotifyPayload read(RegistryByteBuf buf) {
      PhoneDataPayload.checkProtocol(buf.readVarInt());
      return new PhoneNotifyPayload(
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         PhoneDataPayload.readTheme(buf),
         PhoneDataPayload.readApp(buf),
         Math.max(20, Math.min(1200, buf.readVarInt())),
         buf.readBoolean()
      );
   }
}
