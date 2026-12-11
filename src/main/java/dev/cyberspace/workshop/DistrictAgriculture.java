package dev.cyberspace.workshop;

import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Fixed, shared plots with a persistent active-time clock and atomic physical inputs. */
final class DistrictAgriculture {
    static final int PLOTS=5, WATER_PER_DAY=32, FLOUR_CAP=12, SUPPLY_CAP=6;
    enum Crop {
        GRAIN(6000,3,false,false), FORTIFIED(9600,5,true,false),
        BEET(4800,3,false,true), BEET_FORTIFIED(7200,5,true,true);
        final int ticks,yield;final boolean secure,beet;
        Crop(int ticks,int yield,boolean secure,boolean beet){this.ticks=ticks;this.yield=yield;this.secure=secure;this.beet=beet;}
        Item item(){return beet?Items.BEETROOT:Items.WHEAT;}
        Item seed(){return beet?Items.BEETROOT_SEEDS:Items.WHEAT_SEEDS;}
    }
    record Plot(UUID owner,Crop crop,long started,long ready,int yield,boolean raided,int grade){
        Plot{if(owner==null||crop==null||started<0||ready<=started||ready-started>crop.ticks||yield<1||yield>10||grade<0||grade>3)throw new IllegalArgumentException("Invalid plot");}
    }
    static int visualAge(Plot p,long now){if(p==null)return 0;return (int)Math.max(0,Math.min(7,(now-p.started())*8/(p.ready()-p.started())));}
    enum Result { OK, LOCKED, BUSY, EARLY, NO_INPUT, NO_FUNDS, FULL, EMPTY, INVALID }
    private final Plot[] plots=new Plot[PLOTS];
    private boolean enabled;
    private final Map<UUID,Integer> practices=new HashMap<>();
    int practices(UUID id){return Integer.bitCount(practices.getOrDefault(id,0));}
    boolean trained(UUID id){return practices.getOrDefault(id,0)==3;}
    private long waterDay=-1;
    private int waterUsed,flour,supplies,utilityFunds,drinkingStock;
    int drinkingStock(){return drinkingStock;}
    boolean takeDrink(){if(drinkingStock==0)return false;drinkingStock--;return true;}
    int drinkRoom(){return 12-drinkingStock;}
    void importDrinks(int n){if(n<0||n>drinkRoom())throw new IllegalArgumentException("Water import");drinkingStock+=n;}
    static final int FILTER_PRICE=FilterMedia.NORMAL_FEE;
    private int filterCharges,filterDemand;
    int filterCharges(){return filterCharges;}
    /** One finite calibration from an assembled replacement, not a renewable source of media. */
    boolean installDistrictCalibration(){if(!enabled||filterCharges!=0)return false;filterCharges=4;filterDemand=0;return true;}
    int filterDemand(){return filterDemand;}
    int filterFee(){return FilterMedia.fee(filterCharges);}
    String filterStatus(){return "U02 · Tratamiento "+filterFee()+" cr · medio filtrante "+filterCharges+" usos · demanda "+filterDemand+"/"+FilterMedia.DEMAND+" · caja "+utilityFunds+" cr · compra T3 limpio 40/48/56 cr.";}
    Result supplyFilter(WorkshopLedger l,UUID owner,Container inv,int slots,int selected){
        if(!enabled||!l.mapBound()||owner==null||!valid(inv,slots)||selected<0||selected>=DistrictInventory.usable(inv,slots))return Result.INVALID;
        var sample=inv.getItem(selected);if(!sample.is(WorkshopContent.SUBSTRATE.get())||ResourceQuality.tier(sample)!=3||ResourceQuality.grade(sample)==0)return Result.NO_INPUT;
        if(filterCharges>0||filterDemand<FilterMedia.DEMAND)return Result.BUSY;
        int grade=ResourceQuality.grade(sample),pay=FilterMedia.price(grade);
        if(!FilterMedia.mayBuy(filterCharges,filterDemand,utilityFunds,grade)||l.credits(owner)>Integer.MAX_VALUE-pay)return Result.NO_FUNDS;
        boolean original=ResourceQuality.harvested(sample);var rest=sample.copy();rest.shrink(1);inv.setItem(selected,rest.isEmpty()?ItemStack.EMPTY:rest);inv.setChanged();
        utilityFunds-=pay;filterCharges=FilterMedia.charges(grade);filterDemand=0;l.payFilterSupplier(owner,pay,original);l.setDirty();return Result.OK;
    }
    int utilityFunds(){return utilityFunds;}
    boolean enabled(){return enabled;}
    void enable(){if(!enabled){enabled=true;supplies=4;drinkingStock=6;}}
    Plot plot(int index){return index>=0&&index<PLOTS?plots[index]:null;}
    static boolean secured(int index){return index==2||index==3;}
    int waterLeft(long day){return WATER_PER_DAY-(waterDay==day?waterUsed:0);}
    int flour(){return flour;}int supplies(){return supplies;}
    boolean addFlour(){if(flour>=FLOUR_CAP)return false;flour++;return true;}
    boolean useFlour(int n){if(n<0||flour<n)return false;flour-=n;return true;}
    boolean takeSupply(){if(supplies<=0)return false;supplies--;return true;}
    int supplyRoom(){return SUPPLY_CAP-supplies;}
    void restock(int n){if(n<0||n>supplyRoom())throw new IllegalArgumentException("Invalid imports");supplies+=n;}
    private static boolean valid(Container inv,int slots){return inv!=null&&slots>0&&slots<=inv.getContainerSize();}
    private static ItemStack stack(Item item){return new ItemStack(item);}
    Result draw(WorkshopLedger l,Container inv,int slots){
        if(!enabled||!valid(inv,slots))return Result.INVALID;
        long day=l.activeTicks()/WorkshopLedger.DAY;
        if(waterLeft(day)==0)return Result.EMPTY;
        if(InventoryOps.count(inv,slots,Items.GLASS_BOTTLE)==0)return Result.NO_INPUT;
        if(!InventoryOps.exchange(inv,slots,new ItemStack[]{stack(Items.GLASS_BOTTLE)},new ItemStack[]{stack(WorkshopContent.RAW_WATER.get())}))return Result.FULL;
        if(waterDay!=day){waterDay=day;waterUsed=0;}waterUsed++;l.setDirty();return Result.OK;
    }
    Result filter(WorkshopLedger l,UUID owner,Container inv,int slots){
        if(!enabled||owner==null||!valid(inv,slots))return Result.INVALID;
        if(InventoryOps.count(inv,slots,WorkshopContent.RAW_WATER.get())<1)return Result.NO_INPUT;
        int fee=filterFee();if(l.credits(owner)<fee||utilityFunds>Integer.MAX_VALUE-fee)return Result.NO_FUNDS;
        if(!InventoryOps.exchange(inv,slots,new ItemStack[]{stack(WorkshopContent.RAW_WATER.get())},new ItemStack[]{stack(WorkshopContent.FILTERED_WATER.get())}))return Result.FULL;
        l.payWaterTreatment(owner,fee);utilityFunds+=fee;filterDemand=FilterMedia.nextDemand(filterCharges,filterDemand);if(filterCharges>0)filterCharges--;
        if(l.specialist(owner,WorkshopLedger.Profession.CHEMIST))practices.merge(owner,1,(a,b)->a|b);
        l.setDirty();return Result.OK;
    }
    record SerumPlan(Result result,ItemStack[] inventory,int count){
        static SerumPlan denied(Result reason){return new SerumPlan(reason,null,0);}
    }
    /** The real recipe and its market preview use the same exact copy-only plan. */
    SerumPlan serumPlan(WorkshopLedger l,UUID owner,Container inv,int slots,int selected){
        if(!enabled||!valid(inv,slots)||selected< -1||selected>=DistrictInventory.usable(inv,slots))return SerumPlan.denied(Result.INVALID);
        if(owner==null||!l.specialist(owner,WorkshopLedger.Profession.CHEMIST))return SerumPlan.denied(Result.LOCKED);
        if(selected==-1){
            if(!l.alchemistTrained(owner)&&practices.getOrDefault(owner,0)!=1)return SerumPlan.denied(Result.LOCKED);
            var water=WorkshopContent.FILTERED_WATER.get();var nutrient=WorkshopContent.RAT_DUNG.get();
            if(InventoryOps.count(inv,slots,water)<1||InventoryOps.count(inv,slots,nutrient)<1||MetroCrime.selectedStolen(inv,slots,water,1)||MetroCrime.selectedStolen(inv,slots,nutrient,1)||ResourceQuality.firstGrade(inv,slots,nutrient)==ResourceQuality.CONTAMINATED)return SerumPlan.denied(Result.NO_INPUT);
            var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{stack(water),stack(nutrient)},new ItemStack[]{stack(WorkshopContent.GROWTH_SERUM.get())});
            return plan==null?SerumPlan.denied(Result.FULL):new SerumPlan(Result.OK,plan,1);
        }
        var sample=inv.getItem(selected);int tier=sample.is(WorkshopContent.BAT_GUANO.get())?2:sample.is(WorkshopContent.SUBSTRATE.get())?3:0;
        int grade=ResourceQuality.grade(sample);
        if(tier==0||ResourceQuality.tier(sample)!=tier||SerumBatch.doses(tier,grade)==0||MetroCrime.stolen(sample))return SerumPlan.denied(Result.NO_INPUT);
        if(!SerumBatch.qualified(tier,grade,DistrictTalents.level(l,owner),l.profession(owner,WorkshopLedger.Profession.CHEMIST).level(),l.alchemistTrained(owner)))return SerumPlan.denied(Result.LOCKED);
        int water=SerumBatch.water(tier),bottles=SerumBatch.bottles(tier,grade),count=SerumBatch.doses(tier,grade);
        var waterItem=WorkshopContent.FILTERED_WATER.get();
        if(InventoryOps.count(inv,slots,waterItem)<water||InventoryOps.count(inv,slots,Items.GLASS_BOTTLE)<bottles||MetroCrime.selectedStolen(inv,slots,waterItem,water)||MetroCrime.selectedStolen(inv,slots,Items.GLASS_BOTTLE,bottles))return SerumPlan.denied(Result.NO_INPUT);
        var copy=IndustrialInventory.copy(inv,slots);removeOne(copy,selected);
        var output=ResourceQuality.harvested(WorkshopContent.GROWTH_SERUM.get(),count,ResourceQuality.STANDARD,tier);
        var plan=InventoryOps.planExchange(copy,copy.getContainerSize(),new ItemStack[]{new ItemStack(waterItem,water),new ItemStack(Items.GLASS_BOTTLE,bottles)},new ItemStack[]{output});
        return plan==null?SerumPlan.denied(Result.FULL):new SerumPlan(Result.OK,plan,count);
    }
    boolean canFulfillSerumOrder(WorkshopLedger l,UUID owner,Container inv,int slots,int family,int count){
        if(!l.alchemistTrained(owner)||family<8||family>10||!valid(inv,slots)||count<1)return false;
        if(family==8){var q=serumPlan(l,owner,inv,slots,-1);return q.result()==Result.OK&&q.count()>=count;}
        for(int i=0;i<DistrictInventory.usable(inv,slots);i++){
            var sample=inv.getItem(i);
            if(family==9&&!sample.is(WorkshopContent.BAT_GUANO.get())||family==10&&!sample.is(WorkshopContent.SUBSTRATE.get()))continue;
            var q=serumPlan(l,owner,inv,slots,i);if(q.result()==Result.OK&&q.count()>=count)return true;
        }
        return false;
    }
    Result serum(WorkshopLedger l,UUID owner,Container inv,int slots){
        var q=serumPlan(l,owner,inv,slots,-1);if(q.result()!=Result.OK)return q.result();
        InventoryOps.apply(inv,q.inventory());
        if(!l.alchemistTrained(owner))practices.put(owner,3);
        l.awardProfession(owner,WorkshopLedger.Profession.CHEMIST,4);l.story.contribute(l,owner,DistrictStory.Work.CHEMISTRY);l.setDirty();return Result.OK;
    }
    static int firstSlot(Container inv,int slots,Item item){
        if(item==null)return -1;for(int i=0;i<DistrictInventory.usable(inv,slots);i++)if(inv.getItem(i).is(item))return i;return -1;
    }
    private static void removeOne(Container inv,int slot){var s=inv.getItem(slot).copy();s.shrink(1);inv.setItem(slot,s.isEmpty()?ItemStack.EMPTY:s);}
    Result serumBatch(WorkshopLedger l,UUID owner,Container inv,int slots,int selected){
        if(selected<0)return Result.INVALID;
        var q=serumPlan(l,owner,inv,slots,selected);if(q.result()!=Result.OK)return q.result();
        int tier=inv.getItem(selected).is(WorkshopContent.BAT_GUANO.get())?2:3;
        InventoryOps.apply(inv,q.inventory());l.awardProfession(owner,WorkshopLedger.Profession.CHEMIST,tier==2?12:24,tier);l.setDirty();return Result.OK;
    }
    static int growthTicks(WorkshopLedger l,UUID owner,Crop crop){
        int base=crop.ticks;
        if(!l.alchemistTrained(owner))return base;
        int rank=l.profession(owner,WorkshopLedger.Profession.CHEMIST).level();
        base=(int)Math.ceil(base*(1-.05*(rank-1)));
        return Math.max(crop.ticks/2,l.professionalTalents.chemistTicks(owner,base));
    }
    Result plant(WorkshopLedger l,UUID owner,int index,Container inv,int slots){return plant(l,owner,index,inv,slots,false);}
    Result plant(WorkshopLedger l,UUID owner,int index,Container inv,int slots,boolean beet){return plant(l,owner,index,inv,slots,beet,null);}
    Result plant(WorkshopLedger l,UUID owner,int index,Container inv,int slots,boolean beet,Item fertilizer){
        if(!valid(inv,slots))return Result.INVALID;int selected=firstSlot(inv,slots,fertilizer);if(fertilizer!=null&&selected<0)return Result.NO_INPUT;
        return plantSelected(l,owner,index,inv,slots,beet,selected);
    }
    Result plantSelected(WorkshopLedger l,UUID owner,int index,Container inv,int slots,boolean beet,int nutrientSlot){
        if(!enabled||owner==null||index<0||index>=PLOTS||!valid(inv,slots))return Result.INVALID;
        if(index==CivicGarden.PLOT)return Result.LOCKED;
        if(plots[index]!=null)return Result.BUSY;
        boolean secure=secured(index);
        int rank=l.profession(owner,WorkshopLedger.Profession.CHEMIST).level();
        if(secure&&(!l.alchemistTrained(owner)||rank<2))return Result.LOCKED;
        var crop=beet?(secure?Crop.BEET_FORTIFIED:Crop.BEET):(secure?Crop.FORTIFIED:Crop.GRAIN);
        var seed=stack(crop.seed());boolean clean=secure||InventoryOps.count(inv,slots,WorkshopContent.FILTERED_WATER.get())>0;var water=stack(clean?WorkshopContent.FILTERED_WATER.get():WorkshopContent.RAW_WATER.get());
        if(InventoryOps.count(inv,slots,seed.getItem())<1||InventoryOps.count(inv,slots,water.getItem())<1||secure&&InventoryOps.count(inv,slots,WorkshopContent.GROWTH_SERUM.get())<1)return Result.NO_INPUT;
        if(nutrientSlot < -1||nutrientSlot>=DistrictInventory.usable(inv,slots))return Result.INVALID;
        var nutrient=nutrientSlot<0?ItemStack.EMPTY:inv.getItem(nutrientSlot);
        boolean raw=nutrient.is(WorkshopContent.RAT_DUNG.get())||nutrient.is(WorkshopContent.BAT_GUANO.get())||nutrient.is(WorkshopContent.SUBSTRATE.get());
        boolean heldSerum=nutrient.is(WorkshopContent.GROWTH_SERUM.get());
        if(nutrientSlot>=0&&!raw&&!heldSerum)return Result.INVALID;
        int serumSlot=heldSerum?nutrientSlot:secure?firstSlot(inv,slots,WorkshopContent.GROWTH_SERUM.get()):-1;
        var serum=serumSlot<0?ItemStack.EMPTY:inv.getItem(serumSlot);
        int serumTier=serumSlot<0?0:SerumBatch.potency(ResourceQuality.tier(serum),ResourceQuality.grade(serum));
        int rawTier=raw?FertilizerBalance.effectiveTier(ResourceQuality.tier(nutrient),ResourceQuality.grade(nutrient)):0;
        if((raw||heldSerum)&&!clean||secure&&serumSlot<0)return Result.NO_INPUT;
        if(raw&&serumTier>=rawTier)return Result.NO_INPUT; // Never spend a redundant second nutrient.
        int nutrientTier=Math.max(rawTier,serumTier);
        if(nutrientTier>0&&!ResourceAccess.recover(DistrictTalents.level(l,owner),nutrientTier))return Result.LOCKED;
        boolean enriched=nutrientTier>=2;
        var copy=IndustrialInventory.copy(inv,slots);
        if(raw)removeOne(copy,nutrientSlot);
        if(serumSlot>=0)removeOne(copy,serumSlot);
        if(!InventoryOps.exchange(copy,copy.getContainerSize(),new ItemStack[]{seed,water},new ItemStack[]{new ItemStack(Items.GLASS_BOTTLE,serumSlot>=0?2:1)}))return Result.FULL;
        InventoryOps.apply(inv,IndustrialInventory.snapshot(copy));
        int yield=crop.yield+(l.alchemistTrained(owner)&&rank>=3?1:0)+(secure&&l.professionalTalents.has(owner,ProfessionalTalents.Node.CHEMIST_BATCH)?1:0)+FertilizerBalance.extraYield(nutrientTier);yield=Math.min(10,yield);
        int grade=ResourceQuality.roll(clean,secure,enriched,l.alchemistTrained(owner)?rank:1,Math.max(0,java.util.concurrent.ThreadLocalRandom.current().nextInt(100)-FertilizerBalance.qualityBoost(nutrientTier)));
        plots[index]=new Plot(owner,crop,l.activeTicks(),l.activeTicks()+FertilizerBalance.growth(growthTicks(l,owner,crop),crop.ticks,nutrientTier),yield,false,grade);l.setDirty();return Result.OK;
    }
    Result recoverDung(WorkshopLedger l,Container inv,int slots){if(!enabled||!valid(inv,slots))return Result.INVALID;if(l.sewerEcology.dung()==0)return Result.EMPTY;var plan=InventoryOps.planAdd(inv,slots,ResourceQuality.harvested(WorkshopContent.RAT_DUNG.get(),1,ResourceQuality.STANDARD,1),1);if(plan==null)return Result.FULL;if(!l.sewerEcology.takeDung())return Result.EMPTY;InventoryOps.apply(inv,plan);l.setDirty();return Result.OK;}
    Result recoverGuano(WorkshopLedger l,net.minecraft.core.BlockPos pos,Container inv,int slots,int grade){if(!enabled||!valid(inv,slots))return Result.INVALID;if(l.batColony.guano(pos)==0)return Result.EMPTY;var plan=InventoryOps.planAdd(inv,slots,ResourceQuality.harvested(WorkshopContent.BAT_GUANO.get(),1,grade,2),1);if(plan==null)return Result.FULL;if(!l.batColony.take(pos))return Result.EMPTY;InventoryOps.apply(inv,plan);l.setDirty();return Result.OK;}
    boolean plantCivic(WorkshopLedger l,UUID id){return plantCivic(l,id,false);}
    boolean plantCivic(WorkshopLedger l,UUID id,boolean enriched){
        if(!enabled||id==null||plots[CivicGarden.PLOT]!=null||supplies==0||drinkingStock<=1)return false;
        supplies--;drinkingStock--;plots[CivicGarden.PLOT]=new Plot(id,Crop.BEET,l.activeTicks(),l.activeTicks()+CivicProcurement.growth(Crop.BEET.ticks,enriched),CivicProcurement.yield(enriched),false,ResourceQuality.STANDARD);l.setDirty();return true;
    }
    int harvestCivic(WorkshopLedger l,UUID id){
        var p=plots[CivicGarden.PLOT];if(p==null||!p.owner().equals(id)||p.crop()!=Crop.BEET||p.ready()>l.activeTicks()||p.grade()!=ResourceQuality.STANDARD||(p.yield()!=2&&p.yield()!=4))return 0;
        plots[CivicGarden.PLOT]=null;l.setDirty();return p.yield();
    }
    Result harvest(WorkshopLedger l,UUID owner,int index,Container inv,int slots){
        if(!enabled||owner==null||index<0||index>=PLOTS||!valid(inv,slots))return Result.INVALID;
        var p=plots[index];if(p==null)return Result.EMPTY;
        // Legacy player-owned civic plots may be harvested by their own planter only.
        if(index==CivicGarden.PLOT&&!p.owner().equals(owner))return Result.LOCKED;
        if(p.ready()>l.activeTicks())return Result.EARLY;
        if(secured(index)&&(!l.alchemistTrained(owner)||l.profession(owner,WorkshopLedger.Profession.CHEMIST).level()<2||!p.owner().equals(owner)&&l.activeTicks()<p.ready()+WorkshopLedger.DAY))return Result.LOCKED;
        if(!InventoryOps.exchange(inv,slots,new ItemStack[]{},new ItemStack[]{ResourceQuality.stack(p.grade()==0?(p.crop().beet?WorkshopContent.TAINTED_BEET.get():WorkshopContent.TAINTED_WHEAT.get()):p.crop().item(),p.yield(),p.grade()),new ItemStack(p.crop().seed())}))return Result.FULL;
        plots[index]=null;
        if(owner.equals(p.owner())){l.awardProfession(owner,WorkshopLedger.Profession.COOK,p.crop().secure?16:8,p.crop().secure?2:1);l.story.contribute(l,owner,DistrictStory.Work.COOK);l.practiceXP(owner,p.crop().secure?4:2,p.crop().secure?2:1);if(p.crop().secure&&l.alchemistTrained(owner))l.awardProfession(owner,WorkshopLedger.Profession.CHEMIST,8,2);}
        l.setDirty();return Result.OK;
    }
    boolean raid(WorkshopLedger l,int index){
        if(!enabled||index<0||index>=2)return false;
        var p=plots[index];if(p==null||p.ready()>l.activeTicks()||p.raided()||p.yield()<=1)return false;
        plots[index]=new Plot(p.owner(),p.crop(),p.started(),p.ready(),p.yield()-1,true,p.grade());l.setDirty();return true;
    }
    Result mill(WorkshopLedger l,Container inv,int slots,boolean fortified){
        if(!enabled||!valid(inv,slots))return Result.INVALID;
        // Keep old saved inventory convertible, but all new harvests are vanilla wheat.
        var input=fortified?WorkshopContent.FORTIFIED_GRAIN.get():InventoryOps.count(inv,slots,Items.WHEAT)>=2?Items.WHEAT:WorkshopContent.MUTANT_GRAIN.get();int qty=fortified?1:2;
        if(InventoryOps.count(inv,slots,input)<qty)return Result.NO_INPUT;
        if(!InventoryOps.exchange(inv,slots,new ItemStack[]{new ItemStack(input,qty)},new ItemStack[]{ResourceQuality.stack(WorkshopContent.FLOUR.get(),fortified?2:1,ResourceQuality.millGrade(inv,slots,input,qty))}))return Result.FULL;
        l.setDirty();return Result.OK;
    }
    CompoundTag save(){
        var tag=new CompoundTag();tag.putBoolean("Enabled",enabled);tag.putLong("WaterDay",waterDay);tag.putInt("WaterUsed",waterUsed);tag.putInt("Flour",flour);tag.putInt("Supplies",supplies);tag.putInt("UtilityFunds",utilityFunds);tag.putInt("FilterCharges",filterCharges);tag.putInt("FilterDemand",filterDemand);tag.putInt("DrinkingStock",drinkingStock);var ptag=new CompoundTag();practices.forEach((id,bits)->ptag.putInt(id.toString(),bits));tag.put("Practices",ptag);
        for(int i=0;i<PLOTS;i++){var p=plots[i];if(p==null)continue;var row=new CompoundTag();row.putUUID("Owner",p.owner());row.putString("Crop",p.crop().name());row.putLong("Started",p.started());row.putLong("Ready",p.ready());row.putInt("Yield",p.yield());row.putBoolean("Raided",p.raided());row.putInt("Grade",p.grade());tag.put("Plot"+i,row);}
        return tag;
    }
    void load(CompoundTag tag,long now){
        enabled=tag.getBoolean("Enabled");waterDay=tag.contains("WaterDay")?tag.getLong("WaterDay"):-1;waterUsed=tag.getInt("WaterUsed");flour=tag.getInt("Flour");supplies=tag.getInt("Supplies");utilityFunds=tag.getInt("UtilityFunds");filterCharges=tag.getInt("FilterCharges");filterDemand=tag.getInt("FilterDemand");drinkingStock=tag.contains("DrinkingStock")?tag.getInt("DrinkingStock"):enabled?6:0;practices.clear();var ptag=tag.getCompound("Practices");for(String key:ptag.getAllKeys())try{int bits=ptag.getInt(key);if(bits==1||bits==3)practices.put(UUID.fromString(key),bits);}catch(IllegalArgumentException ignored){}
        if(waterDay< -1||waterDay>now/WorkshopLedger.DAY||waterUsed<0||waterUsed>WATER_PER_DAY||flour<0||flour>FLOUR_CAP||supplies<0||supplies>SUPPLY_CAP||utilityFunds<0||filterCharges<0||filterCharges>FilterMedia.MAX_CHARGES||filterDemand<0||filterDemand>FilterMedia.DEMAND||filterCharges>0&&filterDemand!=0||drinkingStock<0||drinkingStock>12)throw new IllegalStateException("Invalid agriculture stock");
        for(int i=0;i<PLOTS;i++){plots[i]=null;if(!tag.contains("Plot"+i))continue;var row=tag.getCompound("Plot"+i);var crop=Crop.valueOf(row.getString("Crop"));long ready=row.getLong("Ready");long started=row.contains("Started")?row.getLong("Started"):Math.max(0,ready-crop.ticks);var p=new Plot(row.getUUID("Owner"),crop,started,ready,row.getInt("Yield"),row.getBoolean("Raided"),row.contains("Grade")?row.getInt("Grade"):ResourceQuality.STANDARD);if(!enabled||p.started()>now||p.ready()>now+9600||secured(i)!=p.crop().secure||secured(i)&&p.raided())throw new IllegalStateException("Invalid cultivation plot");plots[i]=p;}
    }
}
