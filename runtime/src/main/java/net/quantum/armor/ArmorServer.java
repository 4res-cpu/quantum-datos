package net.quantum.armor;

import java.util.HashMap;
import java.util.HashSet;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/** Only tagged Quantum Armor chestplates are affected. No new item or network packet. */
public final class ArmorServer implements ModInitializer {
    private record Wearer(ItemStack stack, GestureToggle gesture) {}
    private final HashMap<UUID,Wearer> states=new HashMap<>();
    private long ticks;
    @Override public void onInitialize(){ServerTickEvents.END_SERVER_TICK.register(this::tick);}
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
            if(state.gesture().tick(player.isSneaking(),ticks)){
                long time=player.getWorld().getTime();
                boolean active=armor.getBoolean("a");
                double from=armor.contains("from")?armor.getDouble("from"):(active?1:0);
                long started=armor.contains("t")?armor.getLong("t"):time;
                double progress=GestureToggle.progress(from,active,time-started,duration);
                armor.putBoolean("a",!active);
                armor.putDouble("from",progress);
                armor.putLong("t",time);
                nbt.put("qa",armor);
                chest.set(DataComponentTypes.CUSTOM_DATA,NbtComponent.of(nbt));
            }
        }
        states.keySet().retainAll(seen);
    }
}
