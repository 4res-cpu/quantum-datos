package net.quantum.core.red;

import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneActionPayload(PhoneActionPayload.Action action, String appId) implements CustomPayload {
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "action");
   public static final Id<PhoneActionPayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneActionPayload> CODEC = PacketCodec.ofStatic(PhoneActionPayload::write, PhoneActionPayload::read);
   private static final int MAX_ID_LENGTH = 64;
   private static final PhoneActionPayload.Action[] ACTIONS = PhoneActionPayload.Action.values();

   public static PhoneActionPayload open() {
      return new PhoneActionPayload(PhoneActionPayload.Action.OPEN, "");
   }

   public static PhoneActionPayload click(String appId) {
      return new PhoneActionPayload(PhoneActionPayload.Action.CLICK, appId);
   }

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   private static void write(RegistryByteBuf buf, PhoneActionPayload payload) {
      buf.writeVarInt(payload.action.ordinal());
      buf.writeString(payload.appId == null ? "" : payload.appId, 64);
   }

   private static PhoneActionPayload read(RegistryByteBuf buf) {
      int ordinal = buf.readVarInt();
      if (ordinal >= 0 && ordinal < ACTIONS.length) {
         return new PhoneActionPayload(ACTIONS[ordinal], buf.readString(64));
      } else {
         throw new IllegalStateException("Corrupt QuantumPhone action: " + ordinal);
      }
   }

   public static enum Action {
      OPEN,
      CLICK;
   }
}
