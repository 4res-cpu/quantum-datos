package net.quantum.core.red;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.TextCodecs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneDataPayload(
   boolean open, PhoneDataPayload.Layout layout, PhoneDataPayload.Theme theme, List<PhoneDataPayload.App> apps, List<PhoneDataPayload.Wallpaper> wallpapers
) implements CustomPayload {
   public static final int PROTOCOL = 9;
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "data_v9");
   public static final Id<PhoneDataPayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneDataPayload> CODEC = PacketCodec.ofStatic(PhoneDataPayload::write, PhoneDataPayload::read);
   private static final int MAX_APPS = 128;
   private static final int MAX_TOOLTIP_LINES = 16;
   private static final int MAX_ID_LENGTH = 64;
   private static final int MAX_ICON_LENGTH = 256;
   private static final PhoneDataPayload.IconType[] ICON_TYPES = PhoneDataPayload.IconType.values();
   private static final PhoneDataPayload.LabelMode[] LABEL_MODES = PhoneDataPayload.LabelMode.values();

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   private static void write(RegistryByteBuf buf, PhoneDataPayload payload) {
      buf.writeVarInt(9);
      buf.writeBoolean(payload.open);
      PhoneDataPayload.Layout layout = payload.layout;
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, layout.title);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, layout.dockTitle);
      buf.writeVarInt(layout.columns);
      buf.writeVarInt(layout.rows);
      buf.writeFloat(layout.scale);
      buf.writeVarInt(layout.marginX);
      buf.writeVarInt(layout.marginY);
      buf.writeBoolean(layout.hideScoreboard);
      buf.writeBoolean(layout.hideQuestHud);
      buf.writeBoolean(layout.showClock);
      buf.writeBoolean(layout.clock24h);
      buf.writeBoolean(layout.showBalance);
      buf.writeVarInt(layout.labels.ordinal());
      writeTheme(buf, payload.theme);
      buf.writeVarInt(payload.apps.size());

      for (PhoneDataPayload.App app : payload.apps) {
         writeApp(buf, app);
      }

      List<PhoneDataPayload.Wallpaper> wallpapers = payload.wallpapers == null ? List.of() : payload.wallpapers;
      buf.writeVarInt(Math.min(wallpapers.size(), 64));

      for (int i = 0; i < Math.min(wallpapers.size(), 64); i++) {
         PhoneDataPayload.Wallpaper wallpaper = wallpapers.get(i);
         buf.writeString(wallpaper.id, 256);
         TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, wallpaper.name);
         buf.writeBoolean(wallpaper.unlocked);
      }
   }

   private static PhoneDataPayload read(RegistryByteBuf buf) {
      checkProtocol(buf.readVarInt());
      boolean open = buf.readBoolean();
      PhoneDataPayload.Layout layout = new PhoneDataPayload.Layout(
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         clamp(buf.readVarInt(), 1, 8),
         clamp(buf.readVarInt(), 1, 8),
         Math.max(0.0F, Math.min(4.0F, buf.readFloat())),
         clamp(buf.readVarInt(), 0, 512),
         clamp(buf.readVarInt(), 0, 512),
         buf.readBoolean(),
         buf.readBoolean(),
         buf.readBoolean(),
         buf.readBoolean(),
         buf.readBoolean(),
         labelMode(buf.readVarInt())
      );
      PhoneDataPayload.Theme theme = readTheme(buf);
      int count = readCount(buf, 128, "apps");
      List<PhoneDataPayload.App> apps = new ArrayList<>(count);

      for (int i = 0; i < count; i++) {
         apps.add(readApp(buf));
      }

      int wallpaperCount = readCount(buf, 64, "wallpapers");
      List<PhoneDataPayload.Wallpaper> wallpapers = new ArrayList<>(wallpaperCount);

      for (int i = 0; i < wallpaperCount; i++) {
         wallpapers.add(new PhoneDataPayload.Wallpaper(buf.readString(256), (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf), buf.readBoolean()));
      }

      return new PhoneDataPayload(open, layout, theme, apps, wallpapers);
   }

   static void checkProtocol(int protocol) {
      if (protocol != 9) {
         throw new IllegalStateException(
            "Unsupported QuantumPhone protocol " + protocol + " (expected 9); update QuantumClient and QuantumPhone-server together."
         );
      }
   }

   static void writeTheme(RegistryByteBuf buf, PhoneDataPayload.Theme theme) {
      buf.writeInt(theme.frame);
      buf.writeInt(theme.frameLight);
      buf.writeInt(theme.frameDark);
      buf.writeInt(theme.screenTop);
      buf.writeInt(theme.screenBottom);
      buf.writeInt(theme.accent);
      buf.writeInt(theme.label);
      buf.writeInt(theme.stars);
      buf.writeInt(theme.locked);
   }

   static PhoneDataPayload.Theme readTheme(RegistryByteBuf buf) {
      return new PhoneDataPayload.Theme(
         buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()
      );
   }

   static void writeApp(RegistryByteBuf buf, PhoneDataPayload.App app) {
      buf.writeString(app.id, 64);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, app.label);
      buf.writeVarInt(app.tooltip.size());

      for (Text line : app.tooltip) {
         TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, line);
      }

      buf.writeVarInt(app.iconType.ordinal());
      buf.writeString(app.icon, 256);
      buf.writeString(app.font == null ? "" : app.font, 256);
      buf.writeVarInt(Math.max(0, app.customModelData));
      buf.writeInt(app.color);
      buf.writeBoolean(app.dock);
      buf.writeBoolean(app.locked);
      buf.writeBoolean(app.closePhone);
      buf.writeBoolean(app.fresh);
      buf.writeBoolean(app.embed);
      PhoneDataPayload.Menu menu = app.menu == null ? PhoneDataPayload.Menu.NONE : app.menu;
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, menu.title);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, menu.subtitle);
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, menu.subtitleRight);
      buf.writeBoolean(menu.recolourArt);
      buf.writeBoolean(app.nativeView);
      buf.writeBoolean(app.quick);
   }

   static PhoneDataPayload.App readApp(RegistryByteBuf buf) {
      String id = buf.readString(64);
      Text label = (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf);
      int lines = readCount(buf, 16, "tooltip lines");
      List<Text> tooltip = new ArrayList<>(lines);

      for (int j = 0; j < lines; j++) {
         tooltip.add((Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf));
      }

      int typeOrdinal = buf.readVarInt();
      PhoneDataPayload.IconType iconType = typeOrdinal >= 0 && typeOrdinal < ICON_TYPES.length ? ICON_TYPES[typeOrdinal] : PhoneDataPayload.IconType.BUILTIN;
      return new PhoneDataPayload.App(
         id,
         label,
         tooltip,
         iconType,
         buf.readString(256),
         buf.readString(256),
         buf.readVarInt(),
         buf.readInt(),
         buf.readBoolean(),
         buf.readBoolean(),
         buf.readBoolean(),
         buf.readBoolean(),
         buf.readBoolean(),
         readMenu(buf),
         buf.readBoolean(),
         buf.readBoolean()
      );
   }

   private static PhoneDataPayload.Menu readMenu(RegistryByteBuf buf) {
      return new PhoneDataPayload.Menu(
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf),
         buf.readBoolean()
      );
   }

   static int readCount(RegistryByteBuf buf, int max, String what) {
      int count = buf.readVarInt();
      if (count >= 0 && count <= max) {
         return count;
      } else {
         throw new IllegalStateException("Corrupt QuantumPhone packet: " + count + " " + what);
      }
   }

   private static PhoneDataPayload.LabelMode labelMode(int ordinal) {
      return ordinal >= 0 && ordinal < LABEL_MODES.length ? LABEL_MODES[ordinal] : PhoneDataPayload.LabelMode.ALWAYS;
   }

   private static int clamp(int value, int min, int max) {
      return Math.max(min, Math.min(max, value));
   }

   public record App(
      String id,
      Text label,
      List<Text> tooltip,
      PhoneDataPayload.IconType iconType,
      String icon,
      String font,
      int customModelData,
      int color,
      boolean dock,
      boolean locked,
      boolean closePhone,
      boolean fresh,
      boolean embed,
      PhoneDataPayload.Menu menu,
      boolean nativeView,
      boolean quick
   ) {
      public PhoneDataPayload.App withFresh(boolean value) {
         return new PhoneDataPayload.App(
            this.id,
            this.label,
            this.tooltip,
            this.iconType,
            this.icon,
            this.font,
            this.customModelData,
            this.color,
            this.dock,
            this.locked,
            this.closePhone,
            value,
            this.embed,
            this.menu,
            this.nativeView,
            this.quick
         );
      }
   }

   public static enum IconType {
      BUILTIN,
      TEXTURE,
      ITEM,
      GLYPH;
   }

   public static enum LabelMode {
      ALWAYS,
      HOVER,
      NEVER;
   }

   public record Layout(
      Text title,
      Text dockTitle,
      int columns,
      int rows,
      float scale,
      int marginX,
      int marginY,
      boolean hideScoreboard,
      boolean hideQuestHud,
      boolean showClock,
      boolean clock24h,
      boolean showBalance,
      PhoneDataPayload.LabelMode labels
   ) {
   }

   public record Menu(Text title, Text subtitle, Text subtitleRight, boolean recolourArt) {
      public static final PhoneDataPayload.Menu NONE = new PhoneDataPayload.Menu(
         Text.empty(), Text.empty(), Text.empty(), true
      );
   }

   public record Theme(int frame, int frameLight, int frameDark, int screenTop, int screenBottom, int accent, int label, int stars, int locked) {
   }

   public record Wallpaper(String id, Text name, boolean unlocked) {
   }
}
