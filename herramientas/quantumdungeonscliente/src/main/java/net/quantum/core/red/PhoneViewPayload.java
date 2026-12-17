package net.quantum.core.red;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.text.TextCodecs;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload.Id;

public record PhoneViewPayload(String appId, int token, PhoneViewPayload.View view) implements CustomPayload {
   public static final Identifier CHANNEL = Identifier.of("quantumphone", "view_v9");
   public static final Id<PhoneViewPayload> ID = new Id(CHANNEL);
   public static final PacketCodec<RegistryByteBuf, PhoneViewPayload> CODEC = PacketCodec.ofStatic(PhoneViewPayload::write, PhoneViewPayload::read);
   public static final int MAX_ELEMENTS = 400;
   public static final int MAX_CHILDREN = 160;
   public static final int MAX_LINES = 24;
   public static final int MAX_ACTION_LENGTH = 256;
   private static final int MAX_STRING = 512;
   private static final int MAX_DEPTH = 3;
   private static final PhoneViewPayload.Mode[] MODES = PhoneViewPayload.Mode.values();
   private static final PhoneViewPayload.IconKind[] ICON_KINDS = PhoneViewPayload.IconKind.values();
   private static final PhoneViewPayload.Type[] TYPES = PhoneViewPayload.Type.values();
   public static final int DISABLED = 1;
   public static final int HIGHLIGHT = 2;
   public static final int SELECTED = 4;
   public static final int CENTER = 8;
   public static final int SMALL = 16;
   public static final int NUMERIC = 32;
   public static final int CONFIRM = 64;
   public static final int BIG_ICON = 128;
   public static final int BARE_ICON = 256;
   public static final int LONG_INPUT = 512;
   public static final int MINE = 1024;
   public static final int CHAT_INPUT = 2048;
   public static final int INSERT = 4096;
   public static final int STICK_BOTTOM = 8192;
   public static final int HEADER_ICON = 16384;

   public Id<? extends CustomPayload> getId() {
      return ID;
   }

   private static void write(RegistryByteBuf buf, PhoneViewPayload payload) {
      buf.writeVarInt(9);
      writeClipped(buf, payload.appId, 64);
      buf.writeVarInt(payload.token);
      PhoneViewPayload.View view = payload.view;
      writeClipped(buf, view.key, 512);
      buf.writeVarInt(view.mode.ordinal());
      buf.writeVarInt(view.depth);
      writeText(buf, view.title);
      writeText(buf, view.subtitle);
      writeText(buf, view.subtitleRight);
      buf.writeInt(view.accent);
      writeClipped(buf, view.banner, 512);
      buf.writeVarInt(view.bannerHeight);
      List<PhoneViewPayload.Tab> tabs = view.tabs.size() > 12 ? view.tabs.subList(0, 12) : view.tabs;
      buf.writeVarInt(tabs.size());

      for (PhoneViewPayload.Tab tab : tabs) {
         writeClipped(buf, tab.action, 256);
         writeText(buf, tab.label);
         writeIcon(buf, tab.icon);
         buf.writeBoolean(tab.selected);
         buf.writeBoolean(tab.badge);
      }

      writeElements(buf, view.body, 0, 400);
      writeElements(buf, view.footer, 0, 8);
      writeText(buf, view.toast);
      buf.writeInt(view.toastColor);
      buf.writeBoolean(view.refreshing);
   }

   private static PhoneViewPayload read(RegistryByteBuf buf) {
      PhoneDataPayload.checkProtocol(buf.readVarInt());
      String appId = buf.readString(64);
      int token = buf.readVarInt();
      String key = buf.readString(512);
      int modeOrdinal = buf.readVarInt();
      PhoneViewPayload.Mode mode = modeOrdinal >= 0 && modeOrdinal < MODES.length ? MODES[modeOrdinal] : PhoneViewPayload.Mode.SHOW;
      int depth = buf.readVarInt();
      Text title = readText(buf);
      Text subtitle = readText(buf);
      Text subtitleRight = readText(buf);
      int accent = buf.readInt();
      String banner = buf.readString(512);
      int bannerHeight = Math.max(0, Math.min(256, buf.readVarInt()));
      int tabCount = PhoneDataPayload.readCount(buf, 12, "tabs");
      List<PhoneViewPayload.Tab> tabs = new ArrayList<>(tabCount);

      for (int i = 0; i < tabCount; i++) {
         tabs.add(new PhoneViewPayload.Tab(buf.readString(256), readText(buf), readIcon(buf), buf.readBoolean(), buf.readBoolean()));
      }

      List<PhoneViewPayload.Element> body = readElements(buf, 0, 400);
      List<PhoneViewPayload.Element> footer = readElements(buf, 0, 8);
      Text toast = readText(buf);
      int toastColor = buf.readInt();
      boolean refreshing = buf.readBoolean();
      return new PhoneViewPayload(
         appId,
         token,
         new PhoneViewPayload.View(
            key, mode, depth, title, subtitle, subtitleRight, accent, banner, bannerHeight, tabs, body, footer, toast, toastColor, refreshing
         )
      );
   }

   private static void writeElements(RegistryByteBuf buf, List<PhoneViewPayload.Element> all, int depth, int max) {
      List<PhoneViewPayload.Element> elements = all.size() > max ? all.subList(0, max) : all;
      buf.writeVarInt(elements.size());

      for (PhoneViewPayload.Element element : elements) {
         buf.writeVarInt(element.type.ordinal());
         buf.writeVarInt(element.flags);
         writeIcon(buf, element.icon);
         writeText(buf, element.title);
         writeLines(buf, element.lines);
         writeText(buf, element.right);
         buf.writeInt(element.rightColor);
         writeText(buf, element.badge);
         buf.writeInt(element.badgeColor);
         buf.writeFloat(element.progress);
         buf.writeInt(element.color);
         writeClipped(buf, element.action, 256);
         writeLines(buf, element.tooltip);
         buf.writeVarInt(element.columns);
         buf.writeVarInt(element.height);
         writeClipped(buf, element.value, 512);
         if (depth < 3) {
            writeElements(buf, element.children, depth + 1, 160);
         } else {
            buf.writeVarInt(0);
         }
      }
   }

   private static List<PhoneViewPayload.Element> readElements(RegistryByteBuf buf, int depth, int max) {
      int count = PhoneDataPayload.readCount(buf, depth == 0 ? max : 160, "view elements");
      List<PhoneViewPayload.Element> elements = new ArrayList<>(count);

      for (int i = 0; i < count; i++) {
         int typeOrdinal = buf.readVarInt();
         PhoneViewPayload.Type type = typeOrdinal >= 0 && typeOrdinal < TYPES.length ? TYPES[typeOrdinal] : PhoneViewPayload.Type.SPACER;
         int flags = buf.readVarInt();
         PhoneViewPayload.Icon icon = readIcon(buf);
         Text title = readText(buf);
         List<Text> lines = readLines(buf);
         Text right = readText(buf);
         int rightColor = buf.readInt();
         Text badge = readText(buf);
         int badgeColor = buf.readInt();
         float progress = buf.readFloat();
         int color = buf.readInt();
         String action = buf.readString(256);
         List<Text> tooltip = readLines(buf);
         int columns = Math.max(1, Math.min(8, buf.readVarInt()));
         int height = Math.max(0, Math.min(512, buf.readVarInt()));
         String value = buf.readString(512);
         List<PhoneViewPayload.Element> children = depth < 3 ? readElements(buf, depth + 1, 160) : List.of();
         if (depth >= 3) {
            PhoneDataPayload.readCount(buf, 0, "nested elements");
         }

         elements.add(
            new PhoneViewPayload.Element(
               type, flags, icon, title, lines, right, rightColor, badge, badgeColor, progress, color, action, tooltip, columns, height, value, children
            )
         );
      }

      return elements;
   }

   private static void writeIcon(RegistryByteBuf buf, PhoneViewPayload.Icon icon) {
      PhoneViewPayload.Icon safe = icon == null ? PhoneViewPayload.Icon.NONE : icon;
      buf.writeVarInt(safe.kind.ordinal());
      writeClipped(buf, safe.value == null ? "" : safe.value, 512);
      ItemStack.OPTIONAL_PACKET_CODEC.encode(buf, safe.kind == PhoneViewPayload.IconKind.ITEM ? safe.stack : ItemStack.EMPTY);
   }

   private static PhoneViewPayload.Icon readIcon(RegistryByteBuf buf) {
      int ordinal = buf.readVarInt();
      PhoneViewPayload.IconKind kind = ordinal >= 0 && ordinal < ICON_KINDS.length ? ICON_KINDS[ordinal] : PhoneViewPayload.IconKind.NONE;
      String value = buf.readString(512);
      ItemStack stack = (ItemStack)ItemStack.OPTIONAL_PACKET_CODEC.decode(buf);
      return new PhoneViewPayload.Icon(kind, value, stack);
   }

   private static void writeLines(RegistryByteBuf buf, List<Text> lines) {
      int count = Math.min(lines.size(), 24);
      buf.writeVarInt(count);

      for (int i = 0; i < count; i++) {
         writeText(buf, lines.get(i));
      }
   }

   private static List<Text> readLines(RegistryByteBuf buf) {
      int count = PhoneDataPayload.readCount(buf, 24, "lines");
      List<Text> lines = new ArrayList<>(count);

      for (int i = 0; i < count; i++) {
         lines.add(readText(buf));
      }

      return lines;
   }

   private static void writeClipped(RegistryByteBuf buf, String value, int max) {
      String safe = value == null ? "" : value;
      buf.writeString(safe.length() > max ? safe.substring(0, max) : safe, max);
   }

   private static void writeText(RegistryByteBuf buf, Text text) {
      TextCodecs.REGISTRY_PACKET_CODEC.encode(buf, text == null ? Text.empty() : text);
   }

   private static Text readText(RegistryByteBuf buf) {
      return (Text)TextCodecs.REGISTRY_PACKET_CODEC.decode(buf);
   }

   public record Element(
      PhoneViewPayload.Type type,
      int flags,
      PhoneViewPayload.Icon icon,
      Text title,
      List<Text> lines,
      Text right,
      int rightColor,
      Text badge,
      int badgeColor,
      float progress,
      int color,
      String action,
      List<Text> tooltip,
      int columns,
      int height,
      String value,
      List<PhoneViewPayload.Element> children
   ) {
      public boolean has(int flag) {
         return (this.flags & flag) != 0;
      }
   }

   public record Icon(PhoneViewPayload.IconKind kind, String value, ItemStack stack) {
      public static final PhoneViewPayload.Icon NONE = new PhoneViewPayload.Icon(PhoneViewPayload.IconKind.NONE, "", ItemStack.EMPTY);

      public static PhoneViewPayload.Icon builtin(String name) {
         return new PhoneViewPayload.Icon(PhoneViewPayload.IconKind.BUILTIN, name, ItemStack.EMPTY);
      }

      public static PhoneViewPayload.Icon texture(String id) {
         return new PhoneViewPayload.Icon(PhoneViewPayload.IconKind.TEXTURE, id, ItemStack.EMPTY);
      }

      public static PhoneViewPayload.Icon item(ItemStack stack) {
         if (stack == null || stack.isEmpty()) return NONE;
         // la Pad no muestra objetos de Minecraft normal: solo modelos propios (Cobblemon, mods o con modelo personalizado)
         if (net.minecraft.registry.Registries.ITEM.getId(stack.getItem()).getNamespace().equals("minecraft")
               && !stack.contains(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA)) return NONE;
         return new PhoneViewPayload.Icon(PhoneViewPayload.IconKind.ITEM, "", stack);
      }

      public static PhoneViewPayload.Icon head(String name) {
         return new PhoneViewPayload.Icon(PhoneViewPayload.IconKind.HEAD, name, ItemStack.EMPTY);
      }

      public boolean isNone() {
         return this.kind == PhoneViewPayload.IconKind.NONE;
      }
   }

   public static enum IconKind {
      NONE,
      BUILTIN,
      TEXTURE,
      ITEM,
      HEAD;
   }

   public static enum Mode {
      SHOW,
      CLOSE_PHONE,
      HOME,
      EXPECT_MENU;
   }

   public record Tab(String action, Text label, PhoneViewPayload.Icon icon, boolean selected, boolean badge) {
   }

   public static enum Type {
      SECTION,
      CARD,
      GRID,
      TILE,
      TEXT,
      PROGRESS,
      BUTTONS,
      BUTTON,
      STATS,
      STAT,
      IMAGE,
      INPUT,
      EMPTY,
      SPACER,
      MAP,
      PLAYER,
      BUBBLE;
   }

   public record View(
      String key,
      PhoneViewPayload.Mode mode,
      int depth,
      Text title,
      Text subtitle,
      Text subtitleRight,
      int accent,
      String banner,
      int bannerHeight,
      List<PhoneViewPayload.Tab> tabs,
      List<PhoneViewPayload.Element> body,
      List<PhoneViewPayload.Element> footer,
      Text toast,
      int toastColor,
      boolean refreshing
   ) {
      public static PhoneViewPayload.View of(PhoneViewPayload.Mode mode) {
         return new PhoneViewPayload.View(
            "",
            mode,
            0,
            Text.empty(),
            Text.empty(),
            Text.empty(),
            -11174,
            "",
            0,
            List.of(),
            List.of(),
            List.of(),
            Text.empty(),
            0,
            false
         );
      }
   }
}
