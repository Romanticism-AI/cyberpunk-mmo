package dev.calleviva.workshop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.saveddata.SavedData;

/** One experimental workshop per dimension. No external currency dependency.
 *  Owner, stock, budget and virtual balances survive normal world saves.
 *  Inventory and SavedData are NOT a crash-atomic transaction; production reconciliation is future work.
 */
final class WorkshopLedger extends SavedData {
    static final int PAYMENT=70;
    private static final Factory<WorkshopLedger> FACTORY=new Factory<>(WorkshopLedger::new,WorkshopLedger::load,null);
    private final Map<UUID,Integer> balances=new HashMap<>();
    private UUID owner;
    private int scrap=4,electronics=2,budget=600;
    enum Result { ACCEPTED, DELIVERED, CANCELLED, BUSY, NO_DEMAND, INSUFFICIENT, NO_CONTRACT }
    static WorkshopLedger get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"calleviva_workshop_experiment");}
    int credits(UUID id){return balances.getOrDefault(id,0);}
    int scrap(){return scrap;} int electronics(){return electronics;} int budget(){return budget;}
    UUID owner(){return owner;}
    boolean available(){return owner==null&&budget>=PAYMENT&&(scrap<6||electronics<3)&&scrap+3<=12&&electronics+1<=6;}
    Result accept(UUID player){
        if(owner!=null)return Result.BUSY;
        if(!available())return Result.NO_DEMAND;
        owner=player;setDirty();return Result.ACCEPTED;
    }
    Result cancel(UUID player){
        if(!player.equals(owner))return Result.NO_CONTRACT;
        owner=null;setDirty();return Result.CANCELLED;
    }
    Result deliver(UUID player,Container inv,int slots){
        if(!player.equals(owner))return Result.NO_CONTRACT;
        if(budget<PAYMENT||scrap+3>12||electronics+1>6)return Result.NO_DEMAND;
        int balance=Math.addExact(credits(player),PAYMENT);
        if(!InventoryOps.takeDelivery(inv,slots))return Result.INSUFFICIENT;
        // Single server-thread operation. Repeated clicks cannot settle the same contract.
        scrap+=3;electronics++;budget-=PAYMENT;balances.put(player,balance);owner=null;setDirty();
        return Result.DELIVERED;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        tag.putInt("Scrap",scrap);tag.putInt("Electronics",electronics);tag.putInt("Budget",budget);
        if(owner!=null)tag.putUUID("Owner",owner);
        CompoundTag credits=new CompoundTag();
        balances.forEach((id,n)->credits.putInt(id.toString(),n));
        tag.put("Balances",credits);return tag;
    }
    static WorkshopLedger load(CompoundTag tag,HolderLookup.Provider registries){
        WorkshopLedger ledger=new WorkshopLedger();
        ledger.scrap=tag.getInt("Scrap");ledger.electronics=tag.getInt("Electronics");ledger.budget=tag.getInt("Budget");
        if(tag.hasUUID("Owner"))ledger.owner=tag.getUUID("Owner");
        CompoundTag credits=tag.getCompound("Balances");
        for(String id:credits.getAllKeys())ledger.balances.put(UUID.fromString(id),credits.getInt(id));
        return ledger;
    }
}
