package dev.calleviva.workshop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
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
    // Separate budgets: materials merchant N03 and food merchant N02 (GDD 08).
    private int merchantBudget=400,merchantScrap=6,merchantElectronics=3,merchantKits=2;
    private int foodBudget=100,rations=20;
    enum Trade { SOLD, BOUGHT, NO_STOCK, NO_FUNDS, FULL, INVALID }
    int merchantBudget(){return merchantBudget;}
    int merchantScrap(){return merchantScrap;}
    int merchantElectronics(){return merchantElectronics;}
    int merchantKits(){return merchantKits;}
    int foodBudget(){return foodBudget;}
    int rations(){return rations;}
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
    /** Sell one selected material at the GDD buy price. Separate finite inventory and funds. */
    Trade sell(UUID player,Container inv,int slots,Item item){
        int price;
        if(item==WorkshopContent.SCRAP.get()){price=6;if(merchantScrap>=30)return Trade.FULL;}
        else if(item==WorkshopContent.ELECTRONICS.get()){price=18;if(merchantElectronics>=15)return Trade.FULL;}
        else if(item==WorkshopContent.REPAIR_KIT.get()){price=32;if(merchantKits>=10)return Trade.FULL;}
        else return Trade.INVALID;
        if(merchantBudget<price)return Trade.NO_FUNDS;
        if(InventoryOps.count(inv,slots,item)<1)return Trade.NO_STOCK;
        int balance=Math.addExact(credits(player),price);
        InventoryOps.take(inv,slots,item,1);inv.setChanged();
        if(item==WorkshopContent.SCRAP.get())merchantScrap++;
        else if(item==WorkshopContent.ELECTRONICS.get())merchantElectronics++;
        else merchantKits++;
        merchantBudget-=price;balances.put(player,balance);setDirty();return Trade.SOLD;
    }
    /** Buy one basic ration for 5 credits. Never debit unless full delivery is possible. */
    Trade buyRation(UUID player,Container inv,int slots){
        if(rations<=0)return Trade.NO_STOCK;
        if(credits(player)<5)return Trade.NO_FUNDS;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.RATION.get(),1);
        if(plan==null)return Trade.FULL;
        int nextFoodBudget=Math.addExact(foodBudget,5);
        InventoryOps.apply(inv,plan);
        balances.put(player,credits(player)-5);foodBudget=nextFoodBudget;rations--;setDirty();return Trade.BOUGHT;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        tag.putInt("Scrap",scrap);tag.putInt("Electronics",electronics);tag.putInt("Budget",budget);
        tag.putInt("MerchantBudget",merchantBudget);tag.putInt("MerchantScrap",merchantScrap);
        tag.putInt("MerchantElectronics",merchantElectronics);tag.putInt("MerchantKits",merchantKits);
        tag.putInt("FoodBudget",foodBudget);tag.putInt("Rations",rations);
        if(owner!=null)tag.putUUID("Owner",owner);
        CompoundTag credits=new CompoundTag();
        balances.forEach((id,n)->credits.putInt(id.toString(),n));
        tag.put("Balances",credits);return tag;
    }
    static WorkshopLedger load(CompoundTag tag,HolderLookup.Provider registries){
        WorkshopLedger ledger=new WorkshopLedger();
        ledger.scrap=tag.getInt("Scrap");ledger.electronics=tag.getInt("Electronics");ledger.budget=tag.getInt("Budget");
        // Prior experimental saves retain initial merchant inventory on upgrade.
        if(tag.contains("MerchantBudget")){
            ledger.merchantBudget=tag.getInt("MerchantBudget");ledger.merchantScrap=tag.getInt("MerchantScrap");
            ledger.merchantElectronics=tag.getInt("MerchantElectronics");ledger.merchantKits=tag.getInt("MerchantKits");
            ledger.foodBudget=tag.getInt("FoodBudget");ledger.rations=tag.getInt("Rations");
        }
        if(tag.hasUUID("Owner"))ledger.owner=tag.getUUID("Owner");
        CompoundTag credits=tag.getCompound("Balances");
        for(String id:credits.getAllKeys())ledger.balances.put(UUID.fromString(id),credits.getInt(id));
        return ledger;
    }
}
