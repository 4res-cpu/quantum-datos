package net.quantum.armor;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.command.CommandSource;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Only tagged Quantum Armor chestplates are affected. No new item or network packet.
 * 0.1.2: /quantumarmor admin command, toggle cooldown and accidental-trigger guards. */
public final class ArmorServer implements ModInitializer {
    static final Logger LOG=LoggerFactory.getLogger("QuantumArmor");
    private record Wearer(ItemStack stack, GestureToggle gesture) {}
    record Set_(String id,String name,int clipTicks) {}
    static final Map<String,Set_> CATALOG=new LinkedHashMap<>();
    static final List<String> PIECES=List.of("helmet","chestplate","leggings","boots");
    private final HashMap<UUID,Wearer> states=new HashMap<>();
    private long ticks;

    @Override public void onInitialize(){
        loadCatalog();
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher,registries,env)->dispatcher.register(
            CommandManager.literal("quantumarmor").requires(s->s.hasPermissionLevel(2))
                .then(CommandManager.literal("list").executes(ArmorServer::list))
                .then(CommandManager.literal("give")
                    .then(CommandManager.argument("targets",EntityArgumentType.players())
                        .then(CommandManager.argument("set",StringArgumentType.word())
                            .suggests((c,b)->CommandSource.suggestMatching(CATALOG.keySet(),b))
                            .executes(c->give(c,null))
                            .then(CommandManager.argument("piece",StringArgumentType.word())
                                .suggests((c,b)->CommandSource.suggestMatching(PIECES,b))
                                .executes(c->give(c,StringArgumentType.getString(c,"piece")))))))));
    }

    static void loadCatalog(){
        try(var in=ArmorServer.class.getResourceAsStream("/quantum_armor/catalog.json")){
            if(in==null){LOG.warn("Quantum Armor catalog missing");return;}
            JsonObject root=JsonParser.parseReader(new InputStreamReader(in,StandardCharsets.UTF_8)).getAsJsonObject();
            for(var e:root.entrySet()){
                String id=e.getKey();if(!id.matches("[a-z0-9_]{1,64}"))continue;
                JsonObject o=e.getValue().getAsJsonObject();
                int clip=o.has("clip_ticks")?o.get("clip_ticks").getAsInt():0;
                CATALOG.put(id,new Set_(id,o.get("name").getAsString(),clip<1||clip>1200?0:clip));
            }
            LOG.info("Quantum Armor catalog: {}",CATALOG.keySet());
        }catch(Exception ex){LOG.warn("Quantum Armor catalog unreadable",ex);}
    }

    static Item base(String piece){
        return switch(piece){case "helmet"->Items.NETHERITE_HELMET;case "chestplate"->Items.NETHERITE_CHESTPLATE;case "leggings"->Items.NETHERITE_LEGGINGS;default->Items.NETHERITE_BOOTS;};
    }
    static String label(String piece){
        return switch(piece){case "helmet"->"Casco";case "chestplate"->"Peto";case "leggings"->"Grebas";default->"Botas";};
    }
    public static ItemStack create(Set_ set,String piece){
        ItemStack stack=new ItemStack(base(piece));
        NbtCompound qa=new NbtCompound();qa.putString("m",set.id());qa.putString("r",piece);
        if(piece.equals("chestplate")&&set.clipTicks()>0)qa.putInt("d",set.clipTicks());
        NbtCompound root=new NbtCompound();root.put("qa",qa);
        stack.set(DataComponentTypes.CUSTOM_DATA,NbtComponent.of(root));
        stack.set(DataComponentTypes.ITEM_NAME,Text.literal(label(piece)+" de "+set.name()).formatted(Formatting.AQUA));
        List<Text> lore=new ArrayList<>();
        lore.add(Text.literal("Armadura Quantum · "+set.name()).formatted(Formatting.GRAY));
        if(piece.equals("chestplate")&&set.clipTicks()>0)lore.add(Text.literal("Agáchate dos veces seguidas para activarla").formatted(Formatting.DARK_AQUA));
        stack.set(DataComponentTypes.LORE,new LoreComponent(lore));
        return stack;
    }
    static int list(CommandContext<ServerCommandSource> c){
        c.getSource().sendFeedback(()->Text.literal("Armaduras Quantum: "+(CATALOG.isEmpty()?"(ninguna)":String.join(", ",CATALOG.keySet()))),false);
        return CATALOG.size();
    }
    static int give(CommandContext<ServerCommandSource> c,String piece) throws CommandSyntaxException {
        String id=StringArgumentType.getString(c,"set");Set_ set=CATALOG.get(id);
        if(set==null){c.getSource().sendError(Text.literal("Armadura desconocida: "+id+" (usa /quantumarmor list)"));return 0;}
        if(piece!=null&&!PIECES.contains(piece)){c.getSource().sendError(Text.literal("Pieza inválida: "+piece+" (helmet, chestplate, leggings, boots)"));return 0;}
        List<String> pieces=piece==null?PIECES:List.of(piece);int n=0;
        for(ServerPlayerEntity p:EntityArgumentType.getPlayers(c,"targets")){
            for(String pc:pieces){ItemStack s=create(set,pc);if(!p.getInventory().insertStack(s))p.dropItem(s,false);n++;}
        }
        int total=n;
        c.getSource().sendFeedback(()->Text.literal("Entregadas "+total+" pieza(s) de "+set.name()),true);
        return total;
    }

    void tick(MinecraftServer server){
        ticks++;var seen=new HashSet<UUID>();
        for(ServerPlayerEntity player:server.getPlayerManager().getPlayerList()){
            UUID id=player.getUuid();
            ItemStack chest=player.getEquippedStack(EquipmentSlot.CHEST);
            NbtComponent data=chest.get(DataComponentTypes.CUSTOM_DATA);
            if(data==null||!data.contains("qa"))continue;
            NbtCompound nbt=data.copyNbt(),armor=nbt.getCompound("qa");
            if(!armor.getString("r").equals("chestplate")||!armor.getString("m").matches("[a-z0-9_]{1,64}"))continue;
            int duration=armor.getInt("d");
            if(duration<1||duration>1200)continue; // only explicitly animated sets
            seen.add(id);
            Wearer state=states.get(id);
            if(state==null||state.stack()!=chest){
                state=new Wearer(chest,new GestureToggle());states.put(id,state);
                state.gesture().tick(player.isSneaking(),ticks);continue;
            }
            boolean fired=state.gesture().tick(player.isSneaking(),ticks);
            // Crouching to get off a mount, while gliding, sleeping or spectating is not the gesture.
            if(!fired||player.hasVehicle()||player.isFallFlying()||player.isSleeping()||player.isSpectator())continue;
            long time=player.getWorld().getTime();
            if(!GestureToggle.canToggle(armor.contains("t"),time-armor.getLong("t"),duration))continue;
            boolean active=armor.getBoolean("a");
            double from=armor.contains("from")?armor.getDouble("from"):(active?1:0);
            long started=armor.contains("t")?armor.getLong("t"):time;
            double progress=GestureToggle.progress(from,active,time-started,duration);
            armor.putBoolean("a",!active);
            armor.putDouble("from",progress);
            armor.putLong("t",time);
            nbt.put("qa",armor);
            // Changing the worn stack's components makes vanilla resend the equipment to every tracking client.
            chest.set(DataComponentTypes.CUSTOM_DATA,NbtComponent.of(nbt));
        }
        states.keySet().retainAll(seen);
    }
}
