package dev.cyberspace.workshop;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
/** A resident's tiny fallback crop is physically planted, shared, harvested and carried to the kitchen. */
final class CivicGarden {
    static final int PLOT=4, CAP=4;
    private long lastPlant=-1;
    private int cargo,stock;
    // Dry nutrient bought from Nela, carried by Ada and consumed only at planting.
    private boolean nutrient;
    boolean nutrient(){return nutrient;}
    boolean needsNutrient(WorkshopLedger l){return l.agriculture.enabled()&&!nutrient&&l.agriculture.plot(PLOT)==null&&cargo==0&&stock==0&&lastPlant!=l.activeTicks()/WorkshopLedger.DAY&&l.agriculture.supplies()>0&&l.agriculture.drinkingStock()>1&&CivicProcurement.critical(l.rations(),l.protein());}
    boolean wantsFertilizer(WorkshopLedger l){return l.workHours()&&needsNutrient(l)&&l.civicFertilizerKey()>=0;}
    void receiveNutrient(){if(nutrient)throw new IllegalStateException("Duplicate garden nutrient");nutrient=true;}
    int cargo(){return cargo;} int stock(){return stock;}
    boolean wantsPlant(WorkshopLedger l){
        return l.agriculture.enabled()&&l.workHours()&&l.rations()<=8&&lastPlant!=l.activeTicks()/WorkshopLedger.DAY&&cargo==0&&stock<=CAP-2&&l.agriculture.plot(PLOT)==null&&l.agriculture.supplies()>0&&l.agriculture.drinkingStock()>1;
    }
    boolean plant(WorkshopLedger l,UUID owner){
        boolean enriched=nutrient&&stock==0;
        if(!wantsPlant(l)||!l.agriculture.plantCivic(l,owner,enriched))return false;
        if(enriched)nutrient=false;
        lastPlant=l.activeTicks()/WorkshopLedger.DAY;l.setDirty();return true;
    }
    boolean wantsHarvest(WorkshopLedger l,UUID id){
        var p=l.agriculture.plot(PLOT);return l.workHours()&&cargo==0&&p!=null&&p.owner().equals(id)&&p.ready()<=l.activeTicks();
    }
    boolean harvest(WorkshopLedger l,UUID id){
        if(!wantsHarvest(l,id))return false;
        cargo=l.agriculture.harvestCivic(l,id);if(cargo<=0)return false;l.setDirty();return true;
    }
    boolean deliver(WorkshopLedger l){
        if(cargo==0||stock+cargo>CAP||!l.workHours())return false;
        stock+=cargo;cargo=0;l.setDirty();return true;
    }
    boolean serve(){if(stock<=0)return false;stock--;return true;}
    CompoundTag save(){var t=new CompoundTag();t.putLong("LastPlant",lastPlant);t.putInt("Cargo",cargo);t.putInt("Stock",stock);t.putBoolean("Nutrient",nutrient);return t;}
    void load(CompoundTag t,long now){lastPlant=t.contains("LastPlant")?t.getLong("LastPlant"):-1;cargo=t.getInt("Cargo");stock=t.getInt("Stock");nutrient=t.getBoolean("Nutrient");if(lastPlant< -1||lastPlant>now/WorkshopLedger.DAY||cargo<0||cargo>CAP||stock<0||stock+cargo>CAP)throw new IllegalStateException("Invalid civic garden");}
}
