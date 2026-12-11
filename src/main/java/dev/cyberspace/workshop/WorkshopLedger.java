package dev.cyberspace.workshop;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

/** One experimental workshop per dimension. No external currency dependency.
 *  Owner, stock, budget and virtual balances survive normal world saves.
 *  Inventory and SavedData are NOT a crash-atomic transaction; production reconciliation is future work.
 */
final class WorkshopLedger extends SavedData {
    static final int PAYMENT=70;
    private static final Factory<WorkshopLedger> FACTORY=new Factory<>(WorkshopLedger::new,WorkshopLedger::load,null);
    private final Map<UUID,Integer> balances=new HashMap<>();
    final HydrationLedger hydration=new HydrationLedger();
    final MilitechSecurity security=new MilitechSecurity();
    final CommunitySupply community=new CommunitySupply();
    final WelcomeContract welcome=new WelcomeContract();
    final DistrictStory story=new DistrictStory();
    final MarketProcurement procurement=new MarketProcurement();
    final UrbanEvents urbanEvents=new UrbanEvents();
    final MetroCrime metroCrime=new MetroCrime();
    final MetroCustody metroCustody=new MetroCustody();
    final MetroLicenses metroLicenses=new MetroLicenses();
    final MetroUtility metroUtility=new MetroUtility();
    final MetroCollective metroCollective=new MetroCollective();
    final MetroRecovery metroRecovery=new MetroRecovery();
    final MetroResidues metroResidues=new MetroResidues();
    final MetroFoundry metroFoundry=new MetroFoundry();
    final MetroExport metroExport=new MetroExport();
    final MetroTrauma metroTrauma=new MetroTrauma();
    final MetroNeighborhoodWater metroNeighborhoodWater=new MetroNeighborhoodWater();
    final MetroSocialRun metroSocialRun=new MetroSocialRun();
    final MetroPulseGame metroPulseGame=new MetroPulseGame();
    final MetroMeals metroMeals=new MetroMeals();
    final MetroKitFreight metroKitFreight=new MetroKitFreight();
    final MetroMicrozones metroMicrozones=new MetroMicrozones();
    final MetroSorting metroSorting=new MetroSorting();
    final MetroSubstation metroSubstation=new MetroSubstation();
    final MetroTriage metroTriage=new MetroTriage();
    // Live presence only; never persisted as a consent or payment entitlement.
    final MetroTriageWaiting triageWaiting=new MetroTriageWaiting();
    final MetroCustoms metroCustoms=new MetroCustoms();
    final MetroWalkway metroWalkway=new MetroWalkway();
    final MetroNightExchange metroNightExchange=new MetroNightExchange();
    final MetroPlayerMarket metroPlayerMarket=new MetroPlayerMarket();
    final MetroPlayerOrders metroPlayerOrders=new MetroPlayerOrders();
    final MetroIncidents metroIncidents=new MetroIncidents();
    final UUID[] metroEmployees=new UUID[MetroLife.EMPLOYEES.size()];
    final CivicGarden civicGarden=new CivicGarden();
    private final Map<UUID,Integer> trust=new HashMap<>();
    // Counts settled contracts, not XP, credits, kills, accepted or cancelled orders.
    private final Map<UUID,Integer> completedDistrictJobs=new HashMap<>();
    private final LinkReceipts linkReceipts=new LinkReceipts();
    private final CivilOutcomes civilOutcomes=new CivilOutcomes();
    CivilOutcomes.Outcome civilOutcome(UUID player){return civilOutcomes.get(player);}
    private void civilOutcome(UUID player,CivilOutcomes.Kind kind,CivilOutcomes.Reason reason,int paid){
        if(mapBound)civilOutcomes.put(player,kind,reason,activeTicks,paid);
    }
    final CombatRecords combat=new CombatRecords();
    final FactionAffinity affinity=new FactionAffinity();
    final DangerZones danger=new DangerZones();
    void factionAward(UUID id,FactionAffinity.Faction f,int points){if(mapBound&&affinity.award(id,f,points,activeTicks/DAY))setDirty();}
    void factionPenalty(UUID id,FactionAffinity.Faction f,int points){if(mapBound&&affinity.penalize(id,f,points))setDirty();}
    boolean canJoinFaction(UUID id,FactionAffinity.Faction f){
        return mapBound&&DistrictTalents.level(this,id)>=8&&combat.contract(id,activeTicks)==null
            &&affinity.canJoin(id,f,activeTicks/DAY)&&(f!=FactionAffinity.Faction.MILITECH||!security.flagged(id,activeTicks));
    }
    boolean joinFaction(UUID id,FactionAffinity.Faction f){if(!canJoinFaction(id,f)||!affinity.join(id,f,activeTicks/DAY))return false;setDirty();return true;}
    boolean leaveFaction(UUID id){if(combat.contract(id,activeTicks)!=null||!affinity.leave(id,activeTicks/DAY))return false;setDirty();return true;}
    java.util.List<LinkReceipts.Receipt> linkReceipts(UUID player){return linkReceipts.forPlayer(player);}
    private void receipt(UUID player,LinkReceipts.Kind kind,int amount){receipt(player,kind,amount,"");}
    private void receipt(UUID player,LinkReceipts.Kind kind,int amount,String detail){
        if(mapBound&&amount>0)linkReceipts.add(player,kind,amount,activeTicks,detail);
    }
    int completedDistrictJobs(UUID id){return completedDistrictJobs.getOrDefault(id,0);}
    private final Map<UUID,Integer> maraCompletions=new HashMap<>();
    int maraJobs(UUID id){return maraCompletions.getOrDefault(id,0);}
    void recordMaraJob(UUID id){if(mapBound){maraCompletions.put(id,Math.min(10000,maraJobs(id)+1));setDirty();}}
    private final Map<UUID,Integer> characterXp=new HashMap<>(),housingDebt=new HashMap<>();
    private final Map<UUID,DistrictBalance.Daily> dailyProgress=new HashMap<>();
    int characterXp(UUID id){return characterXp.getOrDefault(id,0);}
    DistrictBalance.Daily daily(UUID id){return dailyProgress.getOrDefault(id,DistrictBalance.Daily.EMPTY).at(DistrictBalance.day());}
    private void awardCharacter(UUID id,int amount,int tier,boolean practice){
        if(!mapBound||id==null||amount<=0)return;
        int level=DistrictTalents.level(this,id),xp=DistrictBalance.adjusted(amount,DistrictBalance.tier(level),tier);
        var day=daily(id);
        if(practice)xp=Math.min(xp,Math.max(0,DistrictBalance.practiceCap(level)-day.practice()));
        if(xp<=0)return;
        characterXp.put(id,Math.min(DistrictBalance.threshold(DistrictBalance.MAX_LEVEL),characterXp(id)+xp));
        if(practice)dailyProgress.put(id,day.practice(xp));
        updateLease(id);setDirty();
    }
    void practiceXP(UUID id,int amount,int tier){awardCharacter(id,amount,tier,true);}
    boolean canAcceptJob(UUID id,boolean urgent){
        if(!mapBound||id==null||!daily(id).can(urgent))return false;
        boolean incident=cleanup(CleanupJob.Kind.INCIDENT)!=null&&id.equals(cleanup(CleanupJob.Kind.INCIDENT).owner());
        var food=community.order();
        if(urgent)return !incident&&(food==null||!food.emergency()||!id.equals(food.owner()))&&combat.contract(id,activeTicks)==null&&!(id.equals(owner)&&supplyPriority);
        return !metroExport.carrying(id)&&!metroTrauma.carrying(id)&&!metroNeighborhoodWater.carrying(id)&&ordinaryReservationFree(id);
    }
    boolean ordinaryReservationFree(UUID id){
        if(id==null)return false;
        var food=community.order();
        return !(id.equals(owner)&&!supplyPriority)&&activeDelivery(id)==null&&!metroCollective.carrying(id)&&!metroRecovery.carrying(id)&&!metroFoundry.hasJob(id)&&!metroMeals.carrying(id)&&!metroKitFreight.carrying(id)&&!metroMicrozones.carrying(id)&&!metroSubstation.carrying(id)&&!metroTriage.carrying(id)&&!metroNightExchange.carrying(id)
            &&(mechanicJob==null||!id.equals(mechanicJob.owner()))&&(chemicalJob==null||!id.equals(chemicalJob.owner()))
            &&(huntOrder==null||!id.equals(huntOrder.owner()))&&(kitchenJob==null||!id.equals(kitchenJob.owner()))
            &&(food==null||food.emergency()||!id.equals(food.owner()))
            &&(cleanup(CleanupJob.Kind.MARKET)==null||!id.equals(cleanup(CleanupJob.Kind.MARKET).owner()));
    }
    String jobBlockReason(UUID id,boolean urgent){
        if(!mapBound||id==null)return "Servicio no disponible.";
        if(!daily(id).can(urgent))return urgent?"Cupo extraordinario diario agotado.":"Cupo ordinario diario agotado.";
        return canAcceptJob(id,urgent)?"":urgent?"Ya tienes un encargo extraordinario activo.":"Ya tienes un encargo ordinario activo.";
    }
    void settleJob(UUID id,boolean urgent,int xp,int tier){settleJob(id,urgent,xp,tier,null);}
    private void settleJob(UUID id,boolean urgent,int xp,int tier,WelcomeContract.Path path){
        if(!mapBound)return;
        var day=daily(id);
        // Pre-v2 saves may contain several already accepted jobs. Honor their reserved pay without extra XP or reputation.
        if(!day.can(urgent)){setDirty();return;}
        dailyProgress.put(id,day.settle(urgent));if(xp>0){recordDistrictJob(id);awardCharacter(id,xp,tier,false);if(urgent)recordMaraJob(id);else if(alphaInstalled&&path!=null)welcome.complete(id,path);}setDirty();
    }
    /** One shared settlement for an actual rival withdrawal; replay cannot grant global XP. */
    boolean settleIntervention(UUID id,dev.cyberspace.core.Rules.Role defeated,String target,dev.cyberspace.core.CombatRules.Family family){
        if(!mapBound||!combat.win(id,defeated,target,family,activeTicks))return false;
        var lost=defeated==dev.cyberspace.core.Rules.Role.A?FactionAffinity.Faction.CHATARREROS:FactionAffinity.Faction.QUIMIOBARONES;
        var supported=defeated==dev.cyberspace.core.Rules.Role.A?FactionAffinity.Faction.QUIMIOBARONES:FactionAffinity.Faction.CHATARREROS;
        settleJob(id,true,160,2);factionAward(id,supported,8);factionPenalty(id,lost,8);setDirty();return true;
    }
    private static int quantityXp(int quantity,int single,int multiple){return quantity>1?multiple:single;}
    private void recordDistrictJob(UUID id){
        if(mapBound)completedDistrictJobs.put(id,Math.min(10000,completedDistrictJobs(id)+1));
    }
    enum Profession { RECOVERY, LOGISTICS, MECHANIC, RIPPERDOC, COOK, CHEMIST, TRADER }
    enum MechanicResult { OK, CLOSED, NO_DEMAND, LOCKED, BUSY, NOT_OWNER, STALE, NO_MATERIALS }
    private MechanicJob mechanicJob;
    private long mechanicCompletedDay=-1;
    MechanicJob mechanicJob(){return mechanicJob;}
    private int mechanicReservedScrap(){return mechanicJob==null?0:mechanicJob.scrap();}
    private int mechanicReservedElectronics(){return mechanicJob==null?0:mechanicJob.electronics();}
    private int mechanicReservedKits(){return mechanicJob==null?0:mechanicJob.quantity();}
    int mechanicOffer(UUID player){
        if(!trialJob(player,Profession.MECHANIC)||!canAcceptJob(player,false)||!workHours()||mechanicJob!=null||mechanicCompletedDay==activeTicks/DAY)return 0;
        int cap=profession(player,Profession.MECHANIC).level()>=3?2:1;
        return Math.max(0,Math.min(cap,Math.min(3-workshopKits-carrierKits,Math.min(scrap/2,Math.min(electronics,(budget-reservedDeliveryBudget()-supplyPay()*reservedContract())/MechanicJob.PAY)))));
    }
    MechanicResult acceptMechanic(UUID player,int quantity){
        if(!mapBound||!workHours())return MechanicResult.CLOSED;
        if(mechanicJob!=null)return MechanicResult.BUSY;
        if(quantity==2&&profession(player,Profession.MECHANIC).level()<3)return MechanicResult.LOCKED;
        if(!canAcceptJob(player,false)||quantity<1||quantity>mechanicOffer(player))return MechanicResult.NO_DEMAND;
        mechanicJob=new MechanicJob(UUID.randomUUID(),player,quantity,Math.addExact(activeTicks,DAY));
        budget-=mechanicJob.pay();setDirty();return MechanicResult.OK;
    }
    MechanicResult completeMechanic(UUID id,UUID player){
        var job=mechanicJob;
        if(job==null||!job.id().equals(id))return MechanicResult.STALE;
        if(!job.owner().equals(player))return MechanicResult.NOT_OWNER;
        if(!mapBound||!workHours()||activeTicks>=job.deadline())return MechanicResult.CLOSED;
        if(scrap<job.scrap()||electronics<job.electronics()||workshopKits+carrierKits+job.quantity()>6)return MechanicResult.NO_MATERIALS;
        int balance=Math.addExact(credits(player),job.pay());
        scrap-=job.scrap();electronics-=job.electronics();workshopKits+=job.quantity();workshopWaste(job.quantity());
        balances.put(player,balance);mechanicJob=null;mechanicCompletedDay=activeTicks/DAY;
        awardProfession(player,Profession.MECHANIC,job.quantity()*(MechanicJob.XP+professionalTalents.mechanicXp(player)),job.quantity()>1?2:1);settleJob(player,false,quantityXp(job.quantity(),65,125),job.quantity()>1?2:1,WelcomeContract.Path.TECHNICAL);receipt(player,LinkReceipts.Kind.MECHANIC,job.pay());story.contribute(this,player,DistrictStory.Work.FABRICATE);setDirty();return MechanicResult.OK;
    }
    MechanicResult cancelMechanic(UUID player){return cancelMechanic(player,CivilOutcomes.Reason.CANCELLED);}
    private MechanicResult cancelMechanic(UUID player,CivilOutcomes.Reason reason){
        if(mechanicJob==null||!mechanicJob.owner().equals(player))return MechanicResult.NOT_OWNER;
        budget=Math.addExact(budget,mechanicJob.pay());mechanicJob=null;civilOutcome(player,CivilOutcomes.Kind.MECHANIC,reason,0);setDirty();return MechanicResult.OK;
    }
    private void expireMechanic(){if(mechanicJob!=null&&activeTicks>=mechanicJob.deadline())cancelMechanic(mechanicJob.owner(),CivilOutcomes.Reason.EXPIRED);}
    private void saveMechanic(CompoundTag tag){
        tag.putLong("MechanicCompletedDay",mechanicCompletedDay);
        if(mechanicJob!=null){var row=new CompoundTag();row.putUUID("Id",mechanicJob.id());row.putUUID("Owner",mechanicJob.owner());row.putInt("Quantity",mechanicJob.quantity());row.putLong("Deadline",mechanicJob.deadline());tag.put("MechanicJob",row);}
    }
    private void loadMechanic(CompoundTag tag){
        mechanicCompletedDay=tag.contains("MechanicCompletedDay")?tag.getLong("MechanicCompletedDay"):-1;
        if(tag.contains("MechanicJob")){var row=tag.getCompound("MechanicJob");mechanicJob=new MechanicJob(row.getUUID("Id"),row.getUUID("Owner"),row.getInt("Quantity"),row.getLong("Deadline"));expireMechanic();}
        if(mechanicJob!=null&&(scrap<mechanicReservedScrap()||electronics<mechanicReservedElectronics()||workshopKits+carrierKits+mechanicReservedKits()>6))throw new IllegalStateException("Invalid mechanic reservation");
    }
    enum CleanupResult { OK, CLOSED, NO_JOB, LOCKED, BUSY, NO_FUNDS, NOT_OWNER, INCOMPLETE, FULL }
    private final java.util.EnumMap<CleanupJob.Kind,CleanupJob> cleanupJobs=new java.util.EnumMap<>(CleanupJob.Kind.class);
    private long lastMarketWasteDay=-1,lastCleanupIncident=-1;
    CleanupJob cleanup(CleanupJob.Kind kind){return cleanupJobs.get(kind);}
    boolean publishCleanup(CleanupJob.Kind kind,long source){
        if(!mapBound||source<0)return false;
        long previous=kind==CleanupJob.Kind.MARKET?lastMarketWasteDay:lastCleanupIncident;
        if(source<=previous)return false;
        if(kind==CleanupJob.Kind.MARKET)lastMarketWasteDay=source;else lastCleanupIncident=source;
        setDirty();
        // At most one outstanding job per issuer; busy sites do not mint a second lot.
        if(cleanupJobs.containsKey(kind))return false;
        cleanupJobs.put(kind,CleanupJob.offer(kind,source));return true;
    }
    /** Quote and settlement share all constraints, including the issuer's actual funds. */
    CleanupResult cleanupOffer(CleanupJob.Kind kind,UUID player){
        if(!mapBound||!workHours())return CleanupResult.CLOSED;
        var job=cleanup(kind);if(job==null||job.remaining()==0)return CleanupResult.NO_JOB;
        if(!canAcceptJob(player,kind==CleanupJob.Kind.INCIDENT)||profession(player,Profession.RECOVERY).level()<kind.rank)return CleanupResult.LOCKED;
        if(job.owner()!=null||cleanupJobs.values().stream().anyMatch(j->player.equals(j.owner())))return CleanupResult.BUSY;
        int cost=job.remaining()*kind.price;
        int funds=kind==CleanupJob.Kind.MARKET?merchantBudget:budget-reservedDeliveryBudget()-supplyPay()*reservedContract();
        return funds<cost?CleanupResult.NO_FUNDS:CleanupResult.OK;
    }
    CleanupResult acceptCleanup(CleanupJob.Kind kind,UUID player){
        var quote=cleanupOffer(kind,player);if(quote!=CleanupResult.OK)return quote;
        var job=cleanup(kind);int cost=job.remaining()*kind.price;
        if(kind==CleanupJob.Kind.MARKET)merchantBudget-=cost;else budget-=cost;
        cleanupJobs.put(kind,job.accept(player,activeTicks));setDirty();return CleanupResult.OK;
    }
    CleanupResult collectWaste(CleanupJob.Kind kind,UUID player,Container inv,int slots){
        var job=cleanup(kind);if(!mapBound||job==null||job.remaining()==0)return CleanupResult.NO_JOB;
        if(player==null||!player.equals(job.owner()))return CleanupResult.NOT_OWNER;
        if(inv==null||slots<1||slots>inv.getContainerSize())return CleanupResult.FULL;
        if(activeTicks>=job.deadline())return CleanupResult.CLOSED;
        // Fixed finite salvage distribution; some rubbish contains no usable components.
        Item salvage=job.remaining()==2?WorkshopContent.SCRAP.get():kind==CleanupJob.Kind.INCIDENT&&job.remaining()==4?WorkshopContent.ELECTRONICS.get():null;
        var plan=salvage==null?null:InventoryOps.planAdd(inv,slots,salvage,1);
        if(salvage!=null&&plan==null)return CleanupResult.FULL;
        if(plan!=null)InventoryOps.apply(inv,plan);
        cleanupJobs.put(kind,job.collect());awardProfession(player,Profession.RECOVERY,kind==CleanupJob.Kind.INCIDENT?5:2,kind==CleanupJob.Kind.INCIDENT?2:1);setDirty();return CleanupResult.OK;
    }
    CleanupResult settleCleanup(CleanupJob.Kind kind,UUID player,boolean cancel){return settleCleanup(kind,player,cancel,CivilOutcomes.Reason.CANCELLED);}
    private CleanupResult settleCleanup(CleanupJob.Kind kind,UUID player,boolean cancel,CivilOutcomes.Reason reason){
        var job=cleanup(kind);if(job==null)return CleanupResult.NO_JOB;
        if(!player.equals(job.owner()))return CleanupResult.NOT_OWNER;
        if(!cancel&&job.remaining()!=0)return CleanupResult.INCOMPLETE;
        int wage=job.wage(),refund=job.escrow()-wage;
        int balance=Math.addExact(credits(player),wage);
        if(kind==CleanupJob.Kind.MARKET)merchantBudget=Math.addExact(merchantBudget,refund);else budget=Math.addExact(budget,refund);
        balances.put(player,balance);
        if(job.remaining()==0){cleanupJobs.remove(kind);if(!cancel){awardProfession(player,Profession.RECOVERY,kind.bonus,kind==CleanupJob.Kind.INCIDENT?2:1);settleJob(player,kind==CleanupJob.Kind.INCIDENT,kind==CleanupJob.Kind.INCIDENT?150:55,kind==CleanupJob.Kind.INCIDENT?2:1,WelcomeContract.Path.RECOVERY);factionAward(player,FactionAffinity.Faction.MILITECH,kind==CleanupJob.Kind.INCIDENT?6:3);receipt(player,kind==CleanupJob.Kind.MARKET?LinkReceipts.Kind.MARKET:LinkReceipts.Kind.INCIDENT,wage);story.contribute(this,player,DistrictStory.Work.RECOVER);}}
        else cleanupJobs.put(kind,job.release());
        if(cancel){
            if(wage>0)settleJob(player,kind==CleanupJob.Kind.INCIDENT,0,1);
            if(wage>0)receipt(player,kind==CleanupJob.Kind.MARKET?LinkReceipts.Kind.MARKET_PARTIAL:LinkReceipts.Kind.INCIDENT_PARTIAL,wage,"Residuos retirados: "+(job.assigned()-job.remaining()));
            civilOutcome(player,kind==CleanupJob.Kind.MARKET?CivilOutcomes.Kind.MARKET:CivilOutcomes.Kind.INCIDENT,reason,wage);
        }
        setDirty();return CleanupResult.OK;
    }
    private void expireCleanup(){
        for(var kind:CleanupJob.Kind.values()){
            var job=cleanup(kind);
            if(job==null||job.owner()==null||activeTicks<job.deadline())continue;
            // Fully executed work cannot hold a public service hostage indefinitely.
            // Pay the same completed-work reward at the deadline; unfinished work
            // receives only its accrued wages and releases the remaining waste.
            settleCleanup(kind,job.owner(),job.remaining()>0,CivilOutcomes.Reason.EXPIRED);
        }
    }
    private void saveCleanup(CompoundTag tag){
        tag.putLong("LastMarketWasteDay",lastMarketWasteDay);tag.putLong("LastCleanupIncident",lastCleanupIncident);
        var jobs=new CompoundTag();for(var j:cleanupJobs.values()){
            var row=new CompoundTag();row.putLong("Source",j.source());row.putInt("Remaining",j.remaining());row.putInt("Assigned",j.assigned());row.putLong("Deadline",j.deadline());
            if(j.owner()!=null)row.putUUID("Owner",j.owner());jobs.put(j.kind().name(),row);
        }tag.put("CleanupJobs",jobs);
    }
    private void loadCleanup(CompoundTag tag){
        lastMarketWasteDay=tag.contains("LastMarketWasteDay")?tag.getLong("LastMarketWasteDay"):-1;
        lastCleanupIncident=tag.contains("LastCleanupIncident")?tag.getLong("LastCleanupIncident"):-1;
        var jobs=tag.getCompound("CleanupJobs");
        for(var kind:CleanupJob.Kind.values())if(jobs.contains(kind.name())){var row=jobs.getCompound(kind.name());cleanupJobs.put(kind,new CleanupJob(kind,row.getLong("Source"),row.getInt("Remaining"),row.hasUUID("Owner")?row.getUUID("Owner"):null,row.getInt("Assigned"),row.getLong("Deadline")));}
    }
    enum UniformResult { OK, NOT_BOUND, LOCKED, CLAIMED, FULL }
    private final Map<UUID,Integer> uniformClaims=new HashMap<>();
    boolean uniformClaimed(UUID id,Profession skill){return (uniformClaims.getOrDefault(id,0)&(1<<skill.ordinal()))!=0;}
    UniformResult claimUniform(UUID id,Profession skill,Container inv,int slots){
        if(!mapBound)return UniformResult.NOT_BOUND;
        if(skill==Profession.RIPPERDOC||skill==Profession.COOK||skill==Profession.CHEMIST||profession(id,skill).level()<2)return UniformResult.LOCKED;
        if(uniformClaimed(id,skill))return UniformResult.CLAIMED;
        Item item=switch(skill){case RECOVERY->dev.cyberspace.gear.DistrictGear.RECLAIMER.get();case LOGISTICS->dev.cyberspace.gear.DistrictGear.COURIER_COAT.get();case MECHANIC->dev.cyberspace.gear.DistrictGear.MECHANIC.get();case TRADER->dev.cyberspace.gear.DistrictGear.VENDOR.get();case RIPPERDOC,COOK,CHEMIST->throw new IllegalStateException("Professional uniform not enabled");};
        var plan=InventoryOps.planAdd(inv,slots,item,1);
        if(plan==null)return UniformResult.FULL;
        InventoryOps.apply(inv,plan);uniformClaims.merge(id,1<<skill.ordinal(),(a,b)->a|b);setDirty();return UniformResult.OK;
    }
    boolean professionalImplantAllowed(UUID id,String part){
        var faction=switch(part){case "os_scrap"->FactionAffinity.Faction.CHATARREROS;case "os_mil"->FactionAffinity.Faction.MILITECH;case "circulatory_chem"->FactionAffinity.Faction.QUIMIOBARONES;default->null;};
        if(faction!=null&&(affinity.member(id)!=faction||affinity.score(id,faction)<FactionAffinity.JOIN||affinity.rivalContract(id,faction,combat.contract(id,activeTicks))))return false;
        var required=ProfessionCatalog.requiredForImplant(part);
        return required==null||profession(id,Profession.valueOf(required.name())).level()>=4;
    }
    final ProfessionalTalents professionalTalents=new ProfessionalTalents();
    int deliveryLimit(UUID player){if(!specialist(player,Profession.LOGISTICS))return 2;return Math.min(8,ProfessionCatalog.cargoLimit(profession(player,Profession.LOGISTICS).level())+professionalTalents.cargoBonus(player));}
    private final Map<UUID,ProfessionalProgress> recoveryProgress=new HashMap<>(),logisticsProgress=new HashMap<>();
    private final Map<UUID,ProfessionalProgress> mechanicProgress=new HashMap<>(),ripperdocProgress=new HashMap<>(),cookProgress=new HashMap<>(),chemistProgress=new HashMap<>(),traderProgress=new HashMap<>();
    private Map<UUID,ProfessionalProgress> progressMap(Profession skill){return switch(skill){case RECOVERY->recoveryProgress;case LOGISTICS->logisticsProgress;case MECHANIC->mechanicProgress;case RIPPERDOC->ripperdocProgress;case COOK->cookProgress;case CHEMIST->chemistProgress;case TRADER->traderProgress;};}
    /** The actual alpha has one irrevocable profession. Lab-only worlds retain independent test careers. */
    boolean specialist(UUID id,Profession skill){return !alphaInstalled||id!=null&&skill!=null&&welcome.focus(id)==skill;}
    boolean trialJob(UUID id,Profession skill){return specialist(id,skill)||alphaInstalled&&welcome.stage(id)!=WelcomeContract.Stage.CLAIMED;}
    ProfessionalProgress profession(UUID id,Profession skill){return specialist(id,skill)?progressMap(skill).getOrDefault(id,ProfessionalProgress.EMPTY):ProfessionalProgress.EMPTY;}
    void awardProfession(UUID id,Profession skill,int amount){awardProfession(id,skill,amount,1);}
    void awardProfession(UUID id,Profession skill,int amount,int tier){
        if(!mapBound||!specialist(id,skill)||skill==Profession.CHEMIST&&!alchemistTrained(id))return;
        var old=profession(id,skill);int base=urbanEnabled?urbanProfessionalXp(skill,amount):amount;
        var next=old.earn(DistrictBalance.adjusted(base,DistrictBalance.professionTier(old.level()),tier),DistrictBalance.day());
        if(!next.equals(old)){progressMap(skill).put(id,next);setDirty();}
    }
    static int urbanProfessionalXp(Profession skill,int base){
        int factor=switch(skill){case RECOVERY->2;case LOGISTICS->5;case MECHANIC,RIPPERDOC,CHEMIST->4;case COOK,TRADER->3;};
        return (int)Math.min(120L,Math.max(0L,(long)base*factor));
    }
    private static CompoundTag saveProgress(Map<UUID,ProfessionalProgress> source){
        var tag=new CompoundTag();source.forEach((id,p)->{var row=new CompoundTag();row.putInt("XP",p.xp());row.putInt("Today",p.earnedToday());row.putLong("Day",p.day());tag.put(id.toString(),row);});return tag;
    }
    private boolean legacyProgress;
    private void loadProgress(CompoundTag tag,Profession skill){
        for(String key:tag.getAllKeys()){var id=UUID.fromString(key);if(!specialist(id,skill))continue;var row=tag.getCompound(key);int raw=Math.clamp(row.getInt("XP"),0,ProfessionalProgress.MAX_XP);var p=legacyProgress?new ProfessionalProgress(ProfessionalProgress.migrate(raw),0,DistrictBalance.day()):new ProfessionalProgress(raw,Math.clamp(row.getInt("Today"),0,ProfessionalProgress.DAILY_LIMIT),Math.max(0,row.getLong("Day")));progressMap(skill).put(id,p);}
    }
    // Starter subsidy and finite physical housing. Rent renewal and eviction share the ledger.
    static final int RENT=DistrictBalance.ENTRY, RENEWAL=DistrictBalance.RENT;
    static final long REAL_DAY=86_400_000L, RENT_PERIOD=15*REAL_DAY, GRACE=3*REAL_DAY;
    private static long wallNow(){return System.currentTimeMillis();}
    private boolean housingExpansion;
    final UUID[] residentialNpc=new UUID[HousingExpansion.RESIDENTS];
    final long[] residentSeen=new long[HousingExpansion.RESIDENTS];
    boolean housingExpansion(){return housingExpansion;}
    void enableHousingExpansion(){if(mapBound){housingExpansion=true;setDirty();}}
    private boolean inventoryLimited;
    private boolean alphaInstalled,alphaOpened,alphaProvisioning,urbanEnabled,metroEnabled,metroProvisioning;
    boolean metroEnabled(){return metroEnabled;}
    boolean metroProvisioning(){return metroProvisioning;}
    boolean beginMetro(){if(!urbanEnabled||alphaOpened||metroEnabled||activeTicks!=0)return false;metroProvisioning=true;setDirty();return true;}
    void enableMetro(){if(!urbanEnabled||alphaOpened||!metroProvisioning)throw new IllegalStateException("Metro requires closed urban alpha");metroEnabled=true;metroProvisioning=false;setDirty();}
    boolean urbanEnabled(){return urbanEnabled;}
    void enableUrban(){if(!alphaInstalled)throw new IllegalStateException("Urban district requires alpha");urbanEnabled=true;setDirty();}
    private final Set<UUID> alphaArrivals=new HashSet<>();
    boolean alphaInstalled(){return alphaInstalled;}
    boolean alphaOpened(){return alphaOpened;}
    boolean alphaProvisioning(){return alphaProvisioning;}
    void beginAlphaProvisioning(){if(!alphaInstalled&&!alphaProvisioning){alphaProvisioning=true;setDirty();}}
    boolean activateAlpha(){
        if(!mapBound||!sewerEnabled||!bioFood||!agriculture.enabled()||!housingExpansion||!danger.installed()||!inventoryLimited||alphaInstalled)return false;
        alphaInstalled=true;alphaProvisioning=false;setDirty();return true;
    }
    /** Only actual survival arrivals call this, never loading or opening an administrative menu. */
    boolean alphaArrival(UUID id){
        if(!alphaInstalled||metroProvisioning||id==null||!alphaArrivals.add(id))return false;
        // Start just before the first commercial shift, without simulating five idle minutes.
        if(!alphaOpened&&activeTicks==0)activeTicks=PHASE-1;
        alphaOpened=true;setDirty();return true;
    }
    boolean inventoryLimited(){return inventoryLimited;}
    void enableInventory(){if(mapBound&&!inventoryLimited){inventoryLimited=true;setDirty();}}
    static final int BACKPACK_PRICE=DistrictBalance.BACKPACK;
    private final Map<UUID,ItemStack> backEquipment=new HashMap<>();
    ItemStack back(UUID id){return backEquipment.getOrDefault(id,ItemStack.EMPTY);}
    boolean equipBack(UUID id,ItemStack item){if(!mapBound||!inventoryLimited||!back(id).isEmpty()||!BackpackStorage.valid(item)||alphaInstalled&&welcome.stage(id)!=WelcomeContract.Stage.CLAIMED)return false;backEquipment.put(id,item.copy());setDirty();return true;}
    boolean unequipBack(UUID id,Container inv,int slots){var item=back(id);if(item.isEmpty())return false;var plan=InventoryOps.planAdd(inv,slots,item,1);if(plan==null)return false;InventoryOps.apply(inv,plan);backEquipment.remove(id);setDirty();return true;}
    boolean welcomeEnabled(UUID id){return id!=null&&alphaInstalled&&alphaOpened&&alphaArrivals.contains(id)&&inventoryLimited;}
    boolean acceptWelcome(UUID id){
        if(!welcomeEnabled(id)||!workHours()||!welcome.start(id))return false;
        setDirty();return true;
    }
    boolean chooseCareerFocus(UUID id,Profession skill){
        if(!welcomeEnabled(id)||!workHours()||!welcome.chooseFocus(id,skill))return false;
        setDirty();return true;
    }
    Trade welcomeContributionCheck(UUID id,Container inv,int slots){
        if(!welcomeEnabled(id)||!workHours()||welcome.stage(id)!=WelcomeContract.Stage.ACTIVE||!canAcceptJob(id,false))return Trade.INVALID;
        var contribution=WelcomeContract.contribution(inv,slots);if(contribution==null)return Trade.NO_STOCK;
        var item=WorkshopContent.SCRAP.get();
        return materialLots.canReceive(contribution.lots(),MaterialLots.base(item),tradeRoom(item))?Trade.SOLD:Trade.FULL;
    }
    boolean deliverWelcomeContribution(UUID id,Container inv,int slots){
        if(welcomeContributionCheck(id,inv,slots)!=Trade.SOLD)return false;
        var plan=WelcomeContract.contribution(inv,slots);if(plan==null)return false;
        InventoryOps.apply(inv,plan.inventory());
        merchantScrap+=plan.lots()[MaterialLots.base(WorkshopContent.SCRAP.get())];materialLots.receive(plan.lots());
        // One real non-cash assignment; the backpack is its compensation. Never extra ordinary slots.
        settleJob(id,false,55,1,WelcomeContract.Path.RECOVERY);setDirty();return true;
    }
    Trade welcomeRewardCheck(UUID id,Container inv,int slots){
        if(!welcomeEnabled(id)||!workHours()||welcome.stage(id)!=WelcomeContract.Stage.READY||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(!back(id).isEmpty()||InventoryOps.count(inv,slots,WorkshopContent.BACKPACK.get())>0)return Trade.INVALID;
        return InventoryOps.planAdd(inv,slots,WorkshopContent.BACKPACK.get(),1)==null?Trade.FULL:Trade.BOUGHT;
    }
    boolean claimWelcome(UUID id,Container inv,int slots){
        if(welcomeRewardCheck(id,inv,slots)!=Trade.BOUGHT)return false;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.BACKPACK.get(),1);if(plan==null)return false;
        if(!welcome.claim(id))throw new IllegalStateException("Introductory claim changed");
        InventoryOps.apply(inv,plan);setDirty();return true;
    }
    Trade backpackCheck(UUID id,Container inv,int slots){
        if(id==null||inv==null||slots<1||slots>inv.getContainerSize()||!mapBound||!inventoryLimited||!workHours()||!back(id).isEmpty()||InventoryOps.count(inv,slots,WorkshopContent.BACKPACK.get())>0||alphaInstalled&&welcome.stage(id)!=WelcomeContract.Stage.CLAIMED)return Trade.INVALID;
        if(tradeStock(WorkshopContent.SCRAP.get())<2)return Trade.NO_STOCK;
        if(credits(id)<BACKPACK_PRICE||merchantBudget>Integer.MAX_VALUE-BACKPACK_PRICE)return Trade.NO_FUNDS;
        return InventoryOps.planAdd(inv,slots,WorkshopContent.BACKPACK.get(),1)==null?Trade.FULL:Trade.BOUGHT;
    }
    boolean buyBackpack(UUID id,Container inv,int slots){
        if(backpackCheck(id,inv,slots)!=Trade.BOUGHT)return false;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.BACKPACK.get(),1);if(plan==null)return false;
        InventoryOps.apply(inv,plan);balances.put(id,credits(id)-BACKPACK_PRICE);merchantBudget+=BACKPACK_PRICE;merchantScrap-=2;
        receipt(id,LinkReceipts.Kind.BACKPACK_BUY,BACKPACK_PRICE,"Mochila de 9 espacios · recepción");setDirty();return true;
    }
    String progression(UUID id){
        int level=DistrictTalents.level(this,id),jobs=completedDistrictJobs(id);
        if(welcomeEnabled(id)&&welcome.stage(id)!=WelcomeContract.Stage.CLAIMED)return "Una mano en el distrito · "+switch(welcome.stage(id)){case NEW->"Habla con Mara para aceptar tu primer encargo de confianza.";case ACTIVE->"Completa un trabajo ordinario real (logística, recuperación, alimentación o taller).";case READY->"Regresa con Mara y reclama tu mochila de nueve espacios.";case CLAIMED->"";};
        if(jobs==0)return "Primer encargo: habla con Mara, Nela o Ivo. Completa un trabajo real para ganar créditos y experiencia.";
        if(welcomeEnabled(id)&&welcome.focus(id)==null)return "Elige con Mara una única especialización definitiva. Los recados civiles y la supervivencia siguen disponibles.";
        if(welcome.focus(id)!=null)return CareerFocus.summary(this,id,welcome.focus(id));
        if(level<=5)return "Establécete: prepara comida, agua y equipo. Ahorra 420 cr para la renta al llegar a nivel 6; equipa tu mochila y prepara herramientas de tu oficio.";
        if(alphaInstalled&&!story.frontierOpen())return "Frontera cerrada por el hito del mundo. "+story.progress()+". Consulta District Link; conserva tus actividades civiles.";
        if(!DangerZones.entryAllowed(this,id,DangerZones.Zone.YARD)&&!DangerZones.entryAllowed(this,id,DangerZones.Zone.DEEP))return "Frontera: N"+level+"/15 · Mara "+maraJobs(id)+"/12 encargos o aliado de la banda local. Mara solo liquida emergencias; Taro y otros profesionales gestionan pedidos ordinarios.";
        if(!danger.installed())return "Frontera aún no vinculada. Continúa encargos de comercio, logística, cocina, caza e intervenciones.";
        if(affinity.member(id)==null)return "Explora S03 y Q03 según permisos. Elige colaborar o afiliarte: 60 afinidad y nivel 8. Los depósitos T3 requieren personaje N15, Recolector R3 y herramienta T3.";
        return "Trayectoria "+affinity.member(id).label+": obtén equipo de organización, prepara incursiones y atiende necesidades del distrito. La sucesión está pendiente.";
    }
    int debt(UUID id){return housingDebt.getOrDefault(id,0);}
    int entryPrice(UUID id){return DistrictBalance.reentry(debt(id));}
    private final Map<UUID,Long> rentDue=new HashMap<>();
    private final Set<UUID> starterHousingUsed=new HashSet<>();
    private final Map<UUID,ResidentialStash> stashes=new HashMap<>();
    ResidentialStash stash(UUID id){return stashes.computeIfAbsent(id,k->new ResidentialStash(this,k));}
    long rentDue(UUID id){return rentDue.getOrDefault(id,0L);}
    boolean starterEligible(UUID id){return mapBound&&home(id)==0&&!starterHousingUsed.contains(id)&&DistrictTalents.level(this,id)<=5;}
    boolean starterHome(UUID id,int unit){if(!starterEligible(id)||!HousingService.available(this,unit)||occupant(unit)!=null)return false;occupants.put(unit,id);starterHousingUsed.add(id);setDirty();return true;}
    void updateLease(UUID id){updateLease(id,wallNow());}
    void updateLease(UUID id,long now){if(home(id)!=0&&DistrictTalents.level(this,id)>5&&rentDue(id)==0){rentDue.put(id,now);setDirty();}}
    boolean overdue(UUID id){return overdue(id,wallNow());}
    boolean overdue(UUID id,long now){return rentDue(id)>0&&now>=rentDue(id)+GRACE;}
    boolean canRenew(UUID id){return canRenew(id,wallNow());}
    boolean canRenew(UUID id,long now){return home(id)!=0&&rentDue(id)>0&&!overdue(id,now)&&rentDue(id)-now<=GRACE&&credits(id)>=RENEWAL&&housingFunds<=Integer.MAX_VALUE-RENEWAL;}
    boolean renew(UUID id){return renew(id,wallNow());}
    boolean renew(UUID id,long now){if(!canRenew(id,now))return false;balances.put(id,credits(id)-RENEWAL);housingFunds+=RENEWAL;rentDue.put(id,Math.max(now,rentDue(id))+RENT_PERIOD);receipt(id,LinkReceipts.Kind.HOUSING_RENT,RENEWAL,"Renovación "+HousingService.label(home(id)));setDirty();return true;}
    boolean evict(UUID id,int unit){return evict(id,unit,wallNow());}
    boolean evict(UUID id,int unit,long now){if(!id.equals(occupant(unit))||!overdue(id,now))return false;occupants.remove(unit);rentDue.remove(id);housingDebt.put(id,RENEWAL);starterHousingUsed.add(id);setDirty();return true;}
    private final Map<Integer,UUID> occupants=new HashMap<>();
    private int housingFunds;
    enum Housing { RENTED, NOT_BOUND, CLOSED, INVALID, OCCUPIED, ALREADY_HOUSED, NO_FUNDS }
    UUID occupant(int unit){return occupants.get(unit);}
    int home(UUID id){return occupants.entrySet().stream().filter(e->e.getValue().equals(id)).mapToInt(Map.Entry::getKey).findFirst().orElse(0);}
    int housingFunds(){return housingFunds;}
    Housing rentCheck(UUID id,int unit,boolean allowSubsidy){
        if(!mapBound)return Housing.NOT_BOUND;
        if(!workHours())return Housing.CLOSED;
        if(id==null||!HousingService.available(this,unit))return Housing.INVALID;
        if(home(id)!=0)return Housing.ALREADY_HOUSED;
        if(occupants.containsKey(unit))return Housing.OCCUPIED;
        if(allowSubsidy&&starterEligible(id))return Housing.RENTED;
        int fee=entryPrice(id);return credits(id)<fee||housingFunds>Integer.MAX_VALUE-fee?Housing.NO_FUNDS:Housing.RENTED;
    }
    Housing rent(UUID id,int unit){
        var check=rentCheck(id,unit,false);if(check!=Housing.RENTED)return check;
        int fee=entryPrice(id),next=housingFunds+fee;
        balances.put(id,credits(id)-fee);housingDebt.remove(id);occupants.put(unit,id);starterHousingUsed.add(id);rentDue.put(id,wallNow()+RENT_PERIOD);housingFunds=next;receipt(id,LinkReceipts.Kind.HOUSING_RENT,fee,"Unidad "+HousingService.label(unit));setDirty();
        return Housing.RENTED;
    }
    // Clinical stock, credits and installed state share a single SavedData snapshot.
    private final Map<UUID,dev.cyberspace.cyberware.Cyberware.Profile> implants=new HashMap<>();
    private final Map<String,Integer> clinicStock=new HashMap<>();
    private int clinicFunds;
    private final Map<UUID,Integer> clinicalPractice=new HashMap<>();
    int clinicalPractice(UUID id){return Integer.bitCount(clinicalPractice.getOrDefault(id,0));}
    private static int clinicalPracticeBit(String part){return switch(part){case "arm_r1"->1;case "eye_scrap"->2;default->0;};}
    boolean clinicalQualified(UUID id,String part){
        // Two distinct donations grant basic accreditation. Basic treatment must be possible at R1
        // or the only repeatable source of clinical XP is locked behind its own rank requirement.
        if(!specialist(id,Profession.RIPPERDOC)||clinicalPractice(id)!=2)return false;
        return java.util.Set.of("arm_r1","eye_scrap","leg_r1","hands_civil").contains(part)||
            CLINIC_PARTS.contains(part)&&profession(id,Profession.RIPPERDOC).level()>=4&&professionalTalents.has(id,ProfessionalTalents.Node.CLINIC_PRECISION);
    }
    Clinic clinicalPracticeCheck(UUID id,String part,Container inv,int slots){
        if(!mapBound||!workHours()||clinicStation==null)return Clinic.CLOSED;
        if(!specialist(id,Profession.RIPPERDOC))return Clinic.PROFESSION_LOCKED;
        int bit=clinicalPracticeBit(part);if(bit==0||slots<1||slots>inv.getContainerSize())return Clinic.UNKNOWN;
        if((clinicalPractice.getOrDefault(id,0)&bit)!=0)return Clinic.OCCUPIED;
        // Full shelves permit a supervised assembly/disassembly exercise, never extra stock.
        if(MetroCrime.selectedStolen(inv,slots,WorkshopContent.SCRAP.get(),2)||MetroCrime.selectedStolen(inv,slots,WorkshopContent.ELECTRONICS.get(),1)||InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())<2||InventoryOps.count(inv,slots,WorkshopContent.ELECTRONICS.get())<1)return Clinic.NO_MATERIALS;
        return Clinic.OK;
    }
    Clinic completeClinicalPractice(UUID id,String part,Container inv,int slots){
        var result=clinicalPracticeCheck(id,part,inv,slots);if(result!=Clinic.OK)return result;
        if(clinicStock(part)<2){InventoryOps.take(inv,slots,WorkshopContent.SCRAP.get(),2);InventoryOps.take(inv,slots,WorkshopContent.ELECTRONICS.get(),1);inv.setChanged();clinicStock.put(part,clinicStock(part)+1);story.contribute(this,id,DistrictStory.Work.CLINIC);}
        clinicalPractice.merge(id,clinicalPracticeBit(part),(a,b)->a|b);
        if(clinicalPractice(id)==2)story.contribute(this,id,DistrictStory.Work.CLINIC);
        awardProfession(id,Profession.RIPPERDOC,15);practiceXP(id,30,1);setDirty();return Clinic.OK;
    }
    static final int CLINIC_PRODUCTION_PAY=48,CLINIC_RESERVE=20;
    static final java.util.List<String> CLINIC_BASIC_PRODUCTION=java.util.List.of("arm_r1","leg_r1","eye_scrap","hands_civil");
    private static boolean takeClinicalStandard(net.minecraft.world.SimpleContainer inv,Item item,int left,int tier){
        for(int i=0;i<inv.getContainerSize()&&left>0;i++){
            var s=inv.getItem(i);if(!s.is(item)||MetroCrime.stolen(s)||ResourceQuality.tier(s)!=tier||ResourceQuality.grade(s)!=ResourceQuality.STANDARD)continue;
            int n=Math.min(left,s.getCount());left-=n;var rem=s.copy();rem.shrink(n);inv.setItem(i,rem.isEmpty()?ItemStack.EMPTY:rem);
        }
        return left==0;
    }
    private static ItemStack[] clinicalInputs(Container inv,int slots,ClinicRecipe recipe){
        var copy=IndustrialInventory.copy(inv,slots);
        return copy!=null&&takeClinicalStandard(copy,WorkshopContent.SCRAP.get(),1,recipe.firstCH())&&takeClinicalStandard(copy,WorkshopContent.SCRAP.get(),1,recipe.secondCH())&&takeClinicalStandard(copy,WorkshopContent.ELECTRONICS.get(),1,recipe.electronics())?IndustrialInventory.snapshot(copy):null;
    }
    Clinic clinicalProductionCheck(UUID id,String part,Container inv,int slots){
        if(!metroEnabled||!workHours()||clinicStation==null||!DistrictStory.eligible(this,id))return Clinic.CLOSED;
        var recipe=ClinicRecipe.find(part);if(recipe==null)return Clinic.UNKNOWN;
        if(!recipe.authorized(this,id)||!canAcceptJob(id,false))return Clinic.PROFESSION_LOCKED;
        if(clinicStock(part)>=2)return Clinic.FULL;
        if(clinicFunds<CLINIC_RESERVE+recipe.pay()||!canPayWorks(id,recipe.pay()))return Clinic.NO_FUNDS;
        return clinicalInputs(inv,slots,recipe)==null?Clinic.NO_MATERIALS:Clinic.OK;
    }
    Clinic completeClinicalProduction(UUID id,String part,Container inv,int slots){
        var result=clinicalProductionCheck(id,part,inv,slots);if(result!=Clinic.OK)return result;
        var recipe=ClinicRecipe.find(part);var plan=clinicalInputs(inv,slots,recipe);if(plan==null)return Clinic.NO_MATERIALS;
        InventoryOps.apply(inv,plan);clinicStock.put(part,clinicStock(part)+1);clinicFunds-=recipe.pay();
        balances.put(id,credits(id)+recipe.pay());awardProfession(id,Profession.RIPPERDOC,recipe.advanced()?18:12,recipe.electronics());settleJob(id,false,recipe.advanced()?80:55,recipe.electronics());
        receipt(id,LinkReceipts.Kind.CLINIC_PRODUCTION,recipe.pay(),dev.cyberspace.cyberware.Cyberware.find(part).orElseThrow().label());setDirty();return Clinic.OK;
    }
    private net.minecraft.core.BlockPos clinicStation;
    static final java.util.Set<String> CLINIC_PARTS=java.util.Set.of("arm_r1","eye_scrap","leg_r1","hands_civil","arm_r2","leg_r2","hands_scrap","os_deck","skeleton_mil","os_scrap","os_mil","circulatory_chem");
    enum Clinic { OK, CLOSED, UNKNOWN, NO_STOCK, NO_FUNDS, CAPACITY, OCCUPIED, MISSING, STALE, COOLDOWN, NO_MATERIALS, FULL, PROFESSION_LOCKED, SELF_SERVICE, NO_CONSENT }
    dev.cyberspace.cyberware.Cyberware.Profile implantProfile(UUID id,dev.cyberspace.cyberware.Cyberware.Profile legacy){
        var p=implants.get(id);if(p!=null)return p;
        implants.put(id,legacy);setDirty();return legacy;
    }
    void implantPut(UUID id,dev.cyberspace.cyberware.Cyberware.Profile p){implants.put(id,p);setDirty();}
    int clinicStock(String id){return clinicStock.getOrDefault(id,0);}
    int clinicFunds(){return clinicFunds;}
    net.minecraft.core.BlockPos clinicStation(){return clinicStation;}
    boolean setClinicStation(net.minecraft.core.BlockPos pos){
        if(!mapBound||clinicStation!=null)return false;
        clinicStation=pos.immutable();setDirty();return true;
    }
    Clinic fabricateImplant(String id){
        if(!mapBound||!workHours()||clinicStation==null)return Clinic.CLOSED;
        if(!CLINIC_PARTS.contains(id))return Clinic.UNKNOWN;
        if(clinicStock(id)>=2)return Clinic.FULL;
        if(scrap-mechanicReservedScrap()<2||electronics-mechanicReservedElectronics()<1)return Clinic.NO_MATERIALS;
        scrap-=2;electronics--;clinicStock.put(id,clinicStock(id)+1);setDirty();return Clinic.OK;
    }
    // Adapted from clinical workstream 5d1323f; consent is session-only and exact to the operator, part and revision.
    record ClinicalConsent(UUID operator,String part,long revision,long expires,String token) {}
    private final Map<UUID,ClinicalConsent> clinicalConsents=new HashMap<>();
    Clinic consent(UUID patient,UUID operator,String part,long revision,long now){
        if(patient.equals(operator))return Clinic.SELF_SERVICE;
        if(!mapBound||!workHours()||clinicStation==null)return Clinic.CLOSED;
        if(!CLINIC_PARTS.contains(part))return Clinic.UNKNOWN;
        if(implants.getOrDefault(patient,dev.cyberspace.cyberware.Cyberware.Profile.empty()).revision()!=revision)return Clinic.STALE;
        if(now<0||now>Long.MAX_VALUE-600)return Clinic.STALE;
        clinicalConsents.entrySet().removeIf(e->now>=e.getValue().expires());
        clinicalConsents.put(patient,new ClinicalConsent(operator,part,revision,now+600,UUID.randomUUID().toString()));return Clinic.OK;
    }
    void revokeConsent(UUID patient){clinicalConsents.remove(patient);}
    void revokeParticipant(UUID player){clinicalConsents.remove(player);clinicalConsents.entrySet().removeIf(e->e.getValue().operator().equals(player));}
    ClinicalConsent clinicalConsent(UUID patient,long now){
        var c=clinicalConsents.get(patient);
        if(c!=null&&(now>=c.expires()||now<c.expires()-600)){clinicalConsents.remove(patient);return null;}
        return c;
    }
    Clinic treat(UUID operator,UUID patient,String part,long now,String token){
        var c=clinicalConsent(patient,now);
        if(c==null||!c.token().equals(token))return Clinic.NO_CONSENT;
        return treat(operator,patient,part,now);
    }
    Clinic treat(UUID operator,UUID patient,String part,long now){
        if(operator.equals(patient))return Clinic.SELF_SERVICE;
        var consent=clinicalConsents.get(patient);
        if(consent==null)return Clinic.NO_CONSENT;
        if(now>=consent.expires()||now<consent.expires()-600){clinicalConsents.remove(patient);return Clinic.NO_CONSENT;}
        if(!consent.operator().equals(operator)||!consent.part().equals(part))return Clinic.NO_CONSENT;
        var result=operate(patient,part,null,consent.revision(),now,operator);
        if(result==Clinic.OK){awardProfession(operator,Profession.RIPPERDOC,12+professionalTalents.clinicXp(operator),2);practiceXP(operator,5,2);clinicalConsents.remove(patient);story.contribute(this,operator,DistrictStory.Work.CLINIC);}
        else if(result==Clinic.STALE)clinicalConsents.remove(patient);
        return result;
    }
    Clinic operate(UUID id,String partId,dev.cyberspace.cyberware.Cyberware.Slot remove,long revision,long now){
        return operate(id,partId,remove,revision,now,null);
    }
    private Clinic operate(UUID id,String partId,dev.cyberspace.cyberware.Cyberware.Slot remove,long revision,long now,UUID operator){
        if(!mapBound||!workHours()||clinicStation==null)return Clinic.CLOSED;
        var old=implants.getOrDefault(id,dev.cyberspace.cyberware.Cyberware.Profile.empty());
        if(old.revision()!=revision)return Clinic.STALE;
        if(now<old.readyAt())return Clinic.COOLDOWN;
        var next=old;int cost;
        if(remove!=null){
            var change=old.remove(remove);if(change.result()!=dev.cyberspace.cyberware.Cyberware.Result.OK)return Clinic.MISSING;
            next=change.profile();cost=dev.cyberspace.cyberware.Cyberware.REMOVAL_FEE;
        }else{
            if(!CLINIC_PARTS.contains(partId))return Clinic.UNKNOWN;
            if(!professionalImplantAllowed(id,partId))return Clinic.PROFESSION_LOCKED;
            var part=dev.cyberspace.cyberware.Cyberware.find(partId).orElseThrow();
            if(partId.equals(old.installed().get(part.slot())))return Clinic.OCCUPIED;
            if(old.installed().containsKey(part.slot()))next=old.remove(part.slot()).profile();
            var change=next.install(partId);if(change.result()!=dev.cyberspace.cyberware.Cyberware.Result.OK)return Clinic.CAPACITY;
            next=change.profile();cost=dev.cyberspace.cyberware.Cyberware.surgeryPrice(part,old.installed().containsKey(part.slot()));
            if(clinicStock(partId)<=0)return Clinic.NO_STOCK;
        }
        if(credits(id)<cost)return Clinic.NO_FUNDS;
        int fee=operator==null?0:professionalTalents.clinicFee(operator,cost);
        if(clinicFunds>Integer.MAX_VALUE-(cost-fee)||operator!=null&&credits(operator)>Integer.MAX_VALUE-fee)return Clinic.FULL;
        int funds=clinicFunds+cost-fee,operatorBalance=operator==null?0:credits(operator)+fee;
        balances.put(id,credits(id)-cost);
        if(operator!=null)balances.put(operator,operatorBalance);
        clinicFunds=funds;implants.put(id,next);
        if(remove==null)clinicStock.put(partId,clinicStock(partId)-1);
        receipt(id,remove==null?LinkReceipts.Kind.CLINIC_INSTALL:LinkReceipts.Kind.CLINIC_REMOVE,cost,
            remove==null?dev.cyberspace.cyberware.Cyberware.find(partId).orElseThrow().label():remove.name());
        if(operator!=null)receipt(operator,LinkReceipts.Kind.CLINIC_SERVICE,fee,dev.cyberspace.cyberware.Cyberware.find(partId).orElseThrow().label());
        // Any successful profile mutation invalidates the previous authorization.
        clinicalConsents.remove(id);
        setDirty();return Clinic.OK;
    }
    static final int DAY=24000, PHASE=6000, CONTRACT_LIMIT=12000;
    private long activeTicks;
    private int contractTicks,workshopKits,workshopFunds;
    // Exclusive logical inventories: material is held by exactly one location or in-transit lot.
    private int collectorCargo,depotElectronics,carrierElectronics,carrierKits;
    private int collectedPhase,producedPhase,deliveredPhase,loadedPhase;
    private boolean mapBound,sewerEnabled;
    boolean sewerEnabled(){return sewerEnabled;}
    private int sewerScrap,sewerElectronics,sewerElectronicResidue;
    final SewerEcology sewerEcology=new SewerEcology();
    final BatColony batColony=new BatColony();
    final WildPatches wild=new WildPatches();
    final DistrictAgriculture agriculture=new DistrictAgriculture();
    void enableAgriculture(){if(sewerEnabled&&bioFood){agriculture.enable();setDirty();}}
    void enableSewer(){if(mapBound&&!sewerEnabled){sewerEnabled=true;sewerScrap=2;sewerElectronics=1;sewerEcology.waste(2);setDirty();}}
    int sewerWaste(boolean electronic){return electronic?sewerElectronics:sewerScrap;}
    private void workshopWaste(int kits){
        if(!sewerEnabled)return;
        // Offcuts from the two scrap units and damaged electronics already consumed per kit.
        for(int i=0;i<kits;i++)if(!danger.divert(false))sewerScrap=Math.min(12,sewerScrap+1);
        int residue=sewerElectronicResidue+kits;
        for(int i=0;i<residue/4;i++)if(!danger.divert(true))sewerElectronics=Math.min(6,sewerElectronics+1);
        sewerElectronicResidue=residue%4;
    }
    boolean takeSewerWaste(boolean electronic,int quantity){
        if(!sewerEnabled||(quantity<1||quantity>3)||sewerWaste(electronic)<quantity)return false;
        if(electronic)sewerElectronics-=quantity;else sewerScrap-=quantity;
        setDirty();return true;
    }
    // In the mapped district, a fixer publishes and reserves a real offer before acceptance.
    private long offerUntil,criticalSupplySince=-1;
    private UUID supplyOfferId;
    private boolean supplyPriority;
    private int supplyQuotedPay=PAYMENT;
    boolean prioritySupplyReady(){return criticalSupply()&&criticalSupplySince>=0&&activeTicks-criticalSupplySince>=PHASE;}
    int supplyPay(){return mapBound&&(owner!=null||published())?supplyQuotedPay:mapBound?(prioritySupplyReady()?138:103):PAYMENT;}
    boolean supplyPriority(){return supplyPriority;}
    private boolean criticalSupply(){return scrap<=2||electronics==0;}
    boolean published(){return mapBound&&owner==null&&offerUntil>activeTicks;}
    long supplyOfferDeadline(){return offerUntil;}
    String supplyOfferKey(){return supplyOfferId!=null?supplyOfferId.toString():"legacy:"+offerUntil;}
    boolean publishOffer(){
        if(!mapBound||!workHours()||published()||!available())return false;
        supplyPriority=prioritySupplyReady();supplyQuotedPay=supplyPriority?138:103;offerUntil=activeTicks+PHASE;supplyOfferId=UUID.randomUUID();setDirty();return true;
    }
    void closeOffer(){if(offerUntil!=0||supplyOfferId!=null){offerUntil=0;supplyOfferId=null;setDirty();}}
    private int reservedContract(){return owner!=null||published()?1:0;}
    private int collectorScrap,depotScrap,carrierScrap,scrapNodesPhase,scrapLoadedPhase;
    boolean mapBound(){return mapBound;}
    void bindMap(){mapBound=true;setDirty();}
    int collectorScrap(){return collectorScrap;} int depotScrap(){return depotScrap;} int carrierScrap(){return carrierScrap;}
    boolean canCollectScrap(){return workHours()&&collectorScrap==0&&depotScrap<=6&&scrapNodesPhase<2;}
    void recordScrap(){if(!canCollectScrap())throw new IllegalStateException("Invalid scrap collection");collectorScrap=2;scrapNodesPhase++;setDirty();}
    boolean depositScrap(){if(collectorScrap==0||depotScrap+collectorScrap>8)return false;depotScrap+=collectorScrap;collectorScrap=0;setDirty();return true;}
    boolean hasSupplyCargo(){return carrierElectronics>0||carrierScrap>0;}
    private int reservedScrap(){return 3*reservedContract()+reservedCoreDeliveryUnits();}
    boolean canLoadScrap(){return community.cargo()==0&&phase()==1&&carrierScrap==0&&carrierKits==0&&scrapLoadedPhase<4&&depotScrap>0&&scrap+reservedScrap()<12;}
    boolean loadScrap(){
        if(!canLoadScrap())return false;
        int n=Math.min(4-scrapLoadedPhase,Math.min(depotScrap,12-scrap-reservedScrap()));
        depotScrap-=n;carrierScrap=n;scrapLoadedPhase+=n;setDirty();return true;
    }
    boolean deliverScrap(){
        if(carrierScrap==0||scrap+carrierScrap+reservedScrap()>12)return false;
        scrap+=carrierScrap;carrierScrap=0;setDirty();return true;
    }
    int phase(){return (int)((activeTicks%DAY)/PHASE);}
    boolean workHours(){return phase()==1||phase()==2;}
    int collectorCargo(){return collectorCargo;} int depotElectronics(){return depotElectronics;}
    int carrierElectronics(){return carrierElectronics;} int carrierKits(){return carrierKits;}
    int producedPhase(){return producedPhase;}
    boolean canCollect(){return workHours()&&collectedPhase<2&&collectorCargo==0&&depotElectronics<4;}
    boolean canProduce(){return workHours()&&producedPhase<2&&workshopKits+carrierKits+mechanicReservedKits()<6&&scrap-mechanicReservedScrap()>=2&&electronics-mechanicReservedElectronics()>=1;}
    // Called only after the physical recovery node has granted one electronics unit.
    void recordCollection(){if(!canCollect())throw new IllegalStateException("Invalid collector transfer");collectorCargo++;collectedPhase++;setDirty();}
    boolean depositCollection(){if(collectorCargo==0||depotElectronics+collectorCargo>4)return false;depotElectronics+=collectorCargo;collectorCargo=0;setDirty();return true;}
    boolean canLoadElectronics(){return community.cargo()==0&&phase()==1&&carrierElectronics==0&&carrierKits==0&&loadedPhase<2&&depotElectronics>0&&electronics+reservedElectronics()<6;}
    private int reservedElectronics(){return reservedContract();}
    /** One trip may carry both input types. Each location retains exclusive ownership. */
    boolean loadSupplies(){
        if(hasSupplyCargo()||carrierKits!=0)return false;
        boolean el=loadElectronics();
        boolean ch=loadScrap();
        return el||ch;
    }
    boolean deliverSupplies(){
        if(!hasSupplyCargo()||scrap+carrierScrap+reservedScrap()>12||electronics+carrierElectronics+reservedElectronics()>6)return false;
        scrap+=carrierScrap;electronics+=carrierElectronics;
        carrierScrap=0;carrierElectronics=0;setDirty();return true;
    }
    boolean loadElectronics(){
        if(!canLoadElectronics())return false;
        int n=Math.min(2-loadedPhase,Math.min(depotElectronics,6-electronics-reservedElectronics()));
        depotElectronics-=n;carrierElectronics=n;loadedPhase+=n;setDirty();return true;
    }
    boolean deliverElectronics(){
        if(carrierElectronics==0||electronics+carrierElectronics+reservedElectronics()>6)return false;
        electronics+=carrierElectronics;carrierElectronics=0;setDirty();return true;
    }
    boolean canLoadKits(){return community.cargo()==0&&phase()==2&&!hasSupplyCargo()&&carrierKits==0&&workshopKits>0&&deliveredPhase<2&&merchantKits<10&&merchantBudget>=32;}
    boolean loadKits(){
        if(!canLoadKits())return false;
        int n=Math.min(2-deliveredPhase,Math.min(workshopKits,Math.min(10-merchantKits,merchantBudget/32)));
        workshopKits-=n;carrierKits=n;setDirty();return true;
    }
    boolean deliverKits(){
        if(carrierKits==0||merchantKits+carrierKits>10||merchantBudget<32*carrierKits)return false;
        int n=carrierKits;carrierKits=0;merchantKits+=n;merchantBudget-=32*n;workshopFunds+=32*n;deliveredPhase+=n;setDirty();return true;
    }
    // Return an undeliverable kit lot to its source; no new goods or credits.
    boolean returnKits(){if(carrierKits==0||workshopKits+carrierKits+mechanicReservedKits()>6)return false;workshopKits+=carrierKits;carrierKits=0;setDirty();return true;}
    // Experimental delivery reservations: stock is held at origin, not copied into inventory.
    // Active lots alone participate in stock/owner scans. Terminal identities remain replay-protected.
    private final Map<UUID,DeliveryLot> deliveryReservations=new HashMap<>();
    private final java.util.LinkedHashMap<UUID,DeliveryLot> recentDeliveries=new java.util.LinkedHashMap<>();
    private final java.util.Set<UUID> retiredDeliveryIds=new java.util.HashSet<>();
    private final Map<UUID,DeliveryOutcome> deliveryOutcomes=new HashMap<>();
    static final int DELIVERY_DEADLINE=DAY, CUSTODY_DEADLINE=2*DAY, DELIVERY_ARCHIVE_LIMIT=128;
    enum DeliveryResolution { RESERVATION_EXPIRED, CUSTODY_EXPIRED, CANCELLED, RETURNED }
    record DeliveryOutcome(UUID lot,int quantity,DeliveryResolution reason,long tick){}
    DeliveryOutcome deliveryOutcome(UUID owner){return deliveryOutcomes.get(owner);}
    private void archiveDelivery(DeliveryLot lot){
        deliveryReservations.remove(lot.id());deliveryWages.remove(lot.id());freightInspected.remove(lot.id());
        recentDeliveries.put(lot.id(),lot);
        while(recentDeliveries.size()>DELIVERY_ARCHIVE_LIMIT){
            var oldest=recentDeliveries.pollFirstEntry();
            retiredDeliveryIds.add(oldest.getKey());
        }
    }
    private void deliveryOutcome(DeliveryLot lot,DeliveryResolution reason){
        deliveryOutcomes.put(lot.acceptant(),new DeliveryOutcome(lot.id(),lot.quantity(),reason,activeTicks));
    }
    private final Map<UUID,Long> deliveryDeadlines=new HashMap<>();
    int reservedDeliveryUnits(){return reservedMerchantScrap()+transitMerchantScrap();}
    int reservedFoundryDeliveryUnits(){return deliveryReservations.values().stream().filter(x->MetroFreight.route(x)!=null).mapToInt(DeliveryLot::quantity).sum();}
    int reservedCoreDeliveryUnits(){return reservedDeliveryUnits()-reservedFoundryDeliveryUnits();}
    private final Map<UUID,Integer> deliveryWages=new HashMap<>();
    private final java.util.Set<UUID> freightInspected=new HashSet<>();
    int deliveryWage(int quantity){return 20+5*quantity;}
    int deliveryWage(DeliveryLot lot){return deliveryWages.getOrDefault(lot.id(),2*lot.quantity());}
    private int deliveryCost(DeliveryLot lot){return 6*lot.quantity()+deliveryWage(lot);}
    int reservedDeliveryBudget(){return deliveryReservations.values().stream().mapToInt(this::deliveryCost).sum();}
    int deliveryOffer(){return deliveryOffer(4);}
    int deliveryOffer(UUID id){return canAcceptJob(id,false)?deliveryOffer(deliveryLimit(id)):0;}
    int metroDeliveryOffer(UUID id,MetroFreight.Route route){
        if(route==null||!metroEnabled||!welcomeEnabled(id)||!workHours()||!canAcceptJob(id,false)||DistrictTalents.level(this,id)<route.level)return 0;
        int n=Math.max(0,Math.min(Math.min(route.max,deliveryLimit(id)),Math.min(MetroFoundry.CH_TARGET-metroFoundry.scrap()-reservedFoundryDeliveryUnits(),merchantScrap-reservedMerchantScrap())));
        while(n>0&&6*n+route.wage(n)>budget-reservedDeliveryBudget()-supplyPay()*reservedContract())n--;
        return n;
    }
    private int deliveryOffer(int limit){if(!mapBound||!workHours())return 0;int n=Math.max(0,Math.min(limit,Math.min(8-scrap-carrierScrap-reservedScrap(),merchantScrap-reservedMerchantScrap())));while(n>0&&6*n+deliveryWage(n)>budget-reservedDeliveryBudget()-supplyPay()*reservedContract())n--;return n;}
    long deliveryRemaining(UUID id){return Math.max(0,deliveryDeadlines.getOrDefault(id,activeTicks)-activeTicks);}
    private void expireDeliveries(){
        if(deliveryDeadlines.isEmpty())return;
        var iter=deliveryDeadlines.entrySet().iterator();
        while(iter.hasNext()){
            var entry=iter.next();
            if(entry.getValue()>activeTicks)continue;
            var lot=deliveryReservations.get(entry.getKey());
            if(lot!=null&&lot.state()==DeliveryLot.State.RESERVED){
                archiveDelivery(lot.cancel(lot.acceptant()));deliveryOutcome(lot,DeliveryResolution.RESERVATION_EXPIRED);
            }else if(lot!=null&&lot.state()==DeliveryLot.State.PICKED_UP){
                // The pilot cargo is ledger custody, not a physical stack. Return the already-reserved quantity.
                if(merchantScrap+lot.quantity()>30)throw new IllegalStateException("Custody return capacity invariant");
                merchantScrap+=lot.quantity();
                archiveDelivery(lot.returnAndCancel(lot.acceptant(),lot.origin(),lot.quantity()));deliveryOutcome(lot,DeliveryResolution.CUSTODY_EXPIRED);
            }
            iter.remove();setDirty();
        }
    }
    int reservedMerchantScrap(){return deliveryReservations.values().stream().filter(x->x.state()==DeliveryLot.State.RESERVED).mapToInt(DeliveryLot::quantity).sum();}
    DeliveryLot deliveryReservation(UUID id){var lot=deliveryReservations.get(id);return lot!=null?lot:recentDeliveries.get(id);}
    DeliveryLot activeDelivery(UUID player){
        return deliveryReservations.values().stream().filter(x->player.equals(x.acceptant())&&(x.state()==DeliveryLot.State.RESERVED||x.state()==DeliveryLot.State.PICKED_UP)).findFirst().orElse(null);
    }
    boolean reserveDelivery(UUID id,UUID player,int quantity){return reserveDelivery(id,player,quantity,null);}
    boolean reserveDelivery(UUID id,UUID player,int quantity,MetroFreight.Route route){
        if(route!=null&&quantity>metroDeliveryOffer(player,route))return false;
        int wage=route==null?deliveryWage(quantity):route.wage(quantity);
        if(!mapBound||!workHours()||!canAcceptJob(player,false)||id==null||player==null||quantity<=0||quantity>12||alphaInstalled&&quantity>deliveryLimit(player)||quantity>merchantScrap-reservedMerchantScrap()||deliveryReservations.containsKey(id)||recentDeliveries.containsKey(id)||retiredDeliveryIds.contains(id)||activeDelivery(player)!=null||quantity>(route==null?12-scrap-carrierScrap-reservedScrap():MetroFoundry.CH_CAP-metroFoundry.scrap()-reservedFoundryDeliveryUnits())||6*quantity+wage>budget-reservedDeliveryBudget()-supplyPay()*reservedContract())return false;
        deliveryReservations.put(id,DeliveryLot.offer(id,route==null?"merchant":route.origin,route==null?"workshop":route.destination,quantity).reserve(player));deliveryWages.put(id,wage);deliveryDeadlines.put(id,Math.addExact(activeTicks,DELIVERY_DEADLINE));deliveryOutcomes.remove(player);setDirty();return true;
    }
    boolean cancelDeliveryReservation(UUID id,UUID player){
        DeliveryLot lot=deliveryReservations.get(id);
        if(lot==null||lot.state()!=DeliveryLot.State.RESERVED||!lot.acceptant().equals(player))return false;
        archiveDelivery(lot.cancel(player));deliveryDeadlines.remove(id);deliveryOutcome(lot,DeliveryResolution.CANCELLED);setDirty();return true;
    }
    boolean freightInspected(DeliveryLot lot){return lot!=null&&freightInspected.contains(lot.id());}
    boolean inspectFreight(UUID id,UUID player,MetroFreight.Route route){
        var lot=deliveryReservations.get(id);
        if(route==null||lot==null||!lot.acceptant().equals(player)||lot.state()!=DeliveryLot.State.PICKED_UP||MetroFreight.route(lot)!=route||deliveryRemaining(id)==0||!freightInspected.add(id))return false;
        setDirty();return true;
    }
    // Picked-up goods are logical cargo, never a second physical inventory stack.
    int transitMerchantScrap(){return deliveryReservations.values().stream().filter(x->x.state()==DeliveryLot.State.PICKED_UP).mapToInt(DeliveryLot::quantity).sum();}
    boolean pickUpDelivery(UUID id,UUID player,String station){
        DeliveryLot lot=deliveryReservations.get(id);
        if(lot==null||lot.state()!=DeliveryLot.State.RESERVED||!lot.acceptant().equals(player)||!lot.origin().equals(station)||!workHours()||merchantScrap<lot.quantity()||deliveryRemaining(id)==0)return false;
        DeliveryLot next=lot.pickUp(player,station);
        merchantScrap-=lot.quantity();deliveryReservations.put(id,next);deliveryDeadlines.put(id,Math.addExact(activeTicks,CUSTODY_DEADLINE));setDirty();return true;
    }
    boolean returnDelivery(UUID id,UUID player,String station,int quantity){
        DeliveryLot lot=deliveryReservations.get(id);
        if(lot==null||lot.state()!=DeliveryLot.State.PICKED_UP||!lot.acceptant().equals(player)||!lot.origin().equals(station)||quantity!=lot.quantity())return false;
        DeliveryLot next=lot.returnAndCancel(player,station,quantity);
        merchantScrap+=quantity;archiveDelivery(next);deliveryDeadlines.remove(id);deliveryOutcome(lot,DeliveryResolution.RETURNED);setDirty();return true;
    }
    private UUID owner,supplyContractId;
    private long supplyDeadline;
    UUID supplyContractId(){return supplyContractId;}
    long supplyRemaining(){return owner==null?0:mapBound?Math.min(CONTRACT_LIMIT-contractTicks,Math.max(0,supplyDeadline-activeTicks)):CONTRACT_LIMIT-contractTicks;}
    private void releaseSupply(){owner=null;supplyContractId=null;supplyDeadline=0;contractTicks=0;supplyPriority=false;}
    private void expireSupply(){
        if(owner==null)return;
        if(contractTicks>=CONTRACT_LIMIT||mapBound&&activeTicks>=supplyDeadline){
            var previous=owner;var issuer=mapBound&&!supplyPriority?CivilOutcomes.Kind.SUPPLY_WORKSHOP:CivilOutcomes.Kind.SUPPLY;
            releaseSupply();civilOutcome(previous,issuer,CivilOutcomes.Reason.EXPIRED,0);setDirty();
        }
    }
    // Settlement uses the existing workshop procurement budget; no new currency or stock.
    boolean completeDelivery(UUID id,UUID player,String station){
        DeliveryLot lot=deliveryReservations.get(id);
        if(lot==null||lot.state()!=DeliveryLot.State.PICKED_UP||!lot.acceptant().equals(player)||!lot.destination().equals(station)||!workHours()||deliveryRemaining(id)==0||MetroFreight.route(lot)!=null&&!freightInspected(lot))return false;
        int quantity=lot.quantity();
        boolean regional=MetroFreight.route(lot)!=null;
        if(quantity>(regional?MetroFoundry.CH_CAP-metroFoundry.scrap()-(reservedFoundryDeliveryUnits()-quantity):12-scrap-carrierScrap-(reservedScrap()-quantity))||budget<reservedDeliveryBudget()+supplyPay()*reservedContract())return false;
        int wage=deliveryWage(lot);if(merchantBudget>Integer.MAX_VALUE-6*quantity||credits(player)>Integer.MAX_VALUE-wage)return false;
        int merchantNext=merchantBudget+6*quantity;int playerNext=credits(player)+wage;
        DeliveryLot next=lot.deliver(player,station);
        if(regional)metroFoundry.receive(quantity,0);else scrap+=quantity;budget-=deliveryCost(lot);merchantBudget=merchantNext;
        balances.put(player,playerNext);archiveDelivery(next);deliveryDeadlines.remove(id);deliveryOutcomes.remove(player);awardProfession(player,Profession.LOGISTICS,4*quantity+professionalTalents.deliveryXp(player),quantity>=4?2:1);settleJob(player,false,quantity>=4?110:60,quantity>=4?2:1,WelcomeContract.Path.LOGISTICS);receipt(player,LinkReceipts.Kind.DELIVERY,wage);story.contribute(this,player,DistrictStory.Work.DELIVER);setDirty();return true;
    }
    private int scrap=4,electronics=2,budget=600;
    // Separate budgets: materials merchant N03 and food merchant N02 (GDD 08).
    private int merchantBudget=400,merchantScrap=6,merchantElectronics=3,merchantKits=2;
    // Independent Chatarreros commercial inventory. No funds or combat standing minted by trade.
    private int salvageFunds=60,salvageRaw,salvageElectronics,salvageProcessed;
    private final Map<UUID,Integer> salvageStanding=new HashMap<>();
    static final int SALVAGE_RAW_CAP=12,SALVAGE_OUTPUT_CAP=4,SALVAGE_BUY_RAW=7,SALVAGE_SELL_EL=24;
    boolean receiveYardCargo(boolean electronic,int count){
        if(!danger.installed()||count<=0)return false;
        if(electronic){if(salvageElectronics+metroNightExchange.electronics()+count>SALVAGE_OUTPUT_CAP)return false;salvageElectronics+=count;}
        else{if(salvageRaw+metroNightExchange.scrap()+count>SALVAGE_RAW_CAP)return false;salvageRaw+=count;}
        setDirty();return true;
    }
    int salvageFunds(){return salvageFunds;}
    int salvageRaw(){return salvageRaw;}
    int salvageElectronics(){return salvageElectronics;}
    int salvageStanding(UUID id){return salvageStanding.getOrDefault(id,0);}
    boolean salvageHours(){return mapBound&&phase()==2;}
    boolean salvageEligible(UUID id){
        var contract=combat.contract(id,activeTicks);
        return affinity.score(id,FactionAffinity.Faction.CHATARREROS)>-12&&combat.reputation(id,dev.cyberspace.core.Rules.Role.A)>=-5&&(contract==null||contract.sponsor()!=dev.cyberspace.core.Rules.Role.B);
    }
    boolean processSalvage(){
        if(!salvageHours()||salvageRaw<3||salvageElectronics+metroNightExchange.electronics()>=SALVAGE_OUTPUT_CAP||salvageProcessed>=2)return false;
        salvageRaw-=3;salvageElectronics++;salvageProcessed++;if(sewerEnabled)sewerScrap=Math.min(12,sewerScrap+1);setDirty();return true;
    }
    Trade salvageCheck(UUID id,Container inv,int slots,boolean purchase,int quantity){
        if(!salvageHours()||!salvageEligible(id)||slots<1||slots>inv.getContainerSize()||(purchase?(quantity!=1&&quantity!=2):(quantity!=1&&quantity!=3)))return Trade.INVALID;
        if(purchase){
            if(quantity>1&&salvageStanding(id)<6)return Trade.INVALID;
            if(salvageElectronics<quantity)return Trade.NO_STOCK;
            int cost=quantity*SALVAGE_SELL_EL;
            if(credits(id)<cost||salvageFunds>Integer.MAX_VALUE-cost)return Trade.NO_FUNDS;
            return InventoryOps.planAdd(inv,slots,WorkshopContent.ELECTRONICS.get(),quantity)==null?Trade.FULL:Trade.BOUGHT;
        }
        if(MetroCrime.selectedStolen(inv,slots,WorkshopContent.SCRAP.get(),quantity))return Trade.INVALID;
        if(salvageRaw+metroNightExchange.scrap()+quantity>SALVAGE_RAW_CAP)return Trade.FULL;
        int pay=ResourceQuality.quote(inv,slots,WorkshopContent.SCRAP.get(),quantity,SALVAGE_BUY_RAW);
        if(salvageFunds<pay||credits(id)>Integer.MAX_VALUE-pay)return Trade.NO_FUNDS;
        return InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())<quantity?Trade.NO_STOCK:Trade.SOLD;
    }
    Trade salvageTrade(UUID id,Container inv,int slots,boolean purchase,int quantity){
        var result=salvageCheck(id,inv,slots,purchase,quantity);
        if(result!=Trade.BOUGHT&&result!=Trade.SOLD)return result;
        if(purchase){
            int cost=quantity*SALVAGE_SELL_EL;
            var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.ELECTRONICS.get(),quantity);
            if(plan==null)return Trade.FULL;
            InventoryOps.apply(inv,plan);salvageElectronics-=quantity;salvageFunds+=cost;balances.put(id,credits(id)-cost);
            receipt(id,LinkReceipts.Kind.SALVAGE_BUY,cost,"Electrónica ×"+quantity);
        }else{
            int pay=ResourceQuality.quote(inv,slots,WorkshopContent.SCRAP.get(),quantity,SALVAGE_BUY_RAW);
            InventoryOps.take(inv,slots,WorkshopContent.SCRAP.get(),quantity);inv.setChanged();
            salvageRaw+=quantity;salvageFunds-=pay;balances.put(id,credits(id)+pay);
            salvageStanding.put(id,Math.min(100,salvageStanding(id)+quantity));
            factionAward(id,FactionAffinity.Faction.CHATARREROS,quantity*2);
            receipt(id,LinkReceipts.Kind.SALVAGE_SELL,pay,"Chatarra ×"+quantity);
        }
        setDirty();return result;
    }
    private void saveSalvage(CompoundTag tag){
        var row=new CompoundTag();row.putInt("Funds",salvageFunds);row.putInt("Raw",salvageRaw);row.putInt("Electronics",salvageElectronics);row.putInt("Processed",salvageProcessed);
        var standing=new CompoundTag();salvageStanding.forEach((id,n)->standing.putInt(id.toString(),n));row.put("Standing",standing);tag.put("SalvageExchange",row);
    }
    private void loadSalvage(CompoundTag tag){
        if(!tag.contains("SalvageExchange"))return;
        var row=tag.getCompound("SalvageExchange");salvageFunds=row.getInt("Funds");salvageRaw=row.getInt("Raw");salvageElectronics=row.getInt("Electronics");salvageProcessed=row.getInt("Processed");
        if(salvageFunds<0||salvageRaw<0||salvageRaw>SALVAGE_RAW_CAP||salvageElectronics<0||salvageElectronics>SALVAGE_OUTPUT_CAP||salvageProcessed<0||salvageProcessed>2)throw new IllegalStateException("Invalid salvage exchange");
        var standing=row.getCompound("Standing");for(String key:standing.getAllKeys())try{salvageStanding.put(UUID.fromString(key),Math.clamp(standing.getInt(key),0,100));}catch(IllegalArgumentException ignored){}
    }
    // Q01 fictional industrial consumable. External raw stock is finite; only work produces output.
    static final int CHEM_RAW_CAP=12,CHEM_CAP=6,CHEM_PRICE=12;
    private int chemicalFunds=240,chemicalRaw=4,chemicalStock,chemicalPrepared;
    private int chemicalBoards,chemicalCasings,chemicalCalibration=2;
    private final Map<UUID,Integer> chemicalFavors=new HashMap<>();
    private ChemicalJob chemicalJob;
    private long chemicalCompletedDay=-1,chemicalOrganicDay=-1;
    static final int Q01_ORGANIC_PACK=3,Q01_ORGANIC_PAY=9,Q01_ORGANIC_RESERVE=60;
    enum ChemicalResult { OK,CLOSED,BUSY,LOCKED,NO_DEMAND,NOT_OWNER,STALE }
    int chemicalBoards(){return chemicalBoards;}int chemicalCasings(){return chemicalCasings;}int chemicalCalibration(){return chemicalCalibration;}
    int chemicalFavors(UUID id){return Integer.bitCount(chemicalFavors.getOrDefault(id,0));}
    boolean chemicalTrained(UUID id){return specialist(id,Profession.CHEMIST)&&chemicalFavors(id)==2;}
    boolean alchemistTrained(UUID id){return specialist(id,Profession.CHEMIST)&&(chemicalTrained(id)||agriculture.trained(id));}
    ChemicalJob chemicalJob(){return chemicalJob;}
    int chemicalPrepared(){return chemicalPrepared;}
    boolean chemicalApprentices(){return chemicalFavors.containsValue(3);}
    private int chemicalEscrow(){return chemicalJob==null?0:chemicalJob.pay();}
    private boolean chemicalInputs(int n){return chemicalRaw>=2*n&&chemicalStock+n<=CHEM_CAP&&chemicalPrepared+n<=3&&chemicalCalibration+(chemicalBoards>0&&chemicalCasings>0?12:0)>=n;}
    private void convertChemical(int n){
        if(chemicalCalibration<n){chemicalBoards--;chemicalCasings--;chemicalCalibration+=12;if(sewerEnabled)sewerScrap=Math.min(12,sewerScrap+1);}
        chemicalCalibration-=n;chemicalRaw-=2*n;chemicalStock+=n;chemicalPrepared+=n;
    }
    Trade chemicalSupplyCheck(UUID id,Container inv,int slots,boolean board){
        if(!chemicalHours()||!chemicalEligible(id)||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if((board?chemicalBoards:chemicalCasings)>=4)return Trade.FULL;
        int pay=board?18:14,qty=board?1:2;
        if(MetroCrime.selectedStolen(inv,slots,board?WorkshopContent.ELECTRONICS.get():WorkshopContent.SCRAP.get(),qty))return Trade.INVALID;
        if(chemicalFunds<pay||credits(id)>Integer.MAX_VALUE-pay)return Trade.NO_FUNDS;
        return InventoryOps.count(inv,slots,board?WorkshopContent.ELECTRONICS.get():WorkshopContent.SCRAP.get())<qty?Trade.NO_STOCK:Trade.SOLD;
    }
    Trade chemicalSupply(UUID id,Container inv,int slots,boolean board){
        var result=chemicalSupplyCheck(id,inv,slots,board);if(result!=Trade.SOLD)return result;
        int pay=board?18:14,qty=board?1:2,bit=board?1:2;
        InventoryOps.take(inv,slots,board?WorkshopContent.ELECTRONICS.get():WorkshopContent.SCRAP.get(),qty);inv.setChanged();
        if(board)chemicalBoards++;else chemicalCasings++;
        chemicalFunds-=pay;balances.put(id,credits(id)+pay);
        int old=chemicalFavors.getOrDefault(id,0);if(specialist(id,Profession.CHEMIST))chemicalFavors.put(id,old|bit);
        if(specialist(id,Profession.CHEMIST)&&(old&bit)==0){practiceXP(id,15,1);factionAward(id,FactionAffinity.Faction.QUIMIOBARONES,6);}else factionAward(id,FactionAffinity.Faction.QUIMIOBARONES,2);
        if(chemicalTrained(id)&&professionalTalents.has(id,ProfessionalTalents.Node.CHEMIST_SUPPLY))awardProfession(id,Profession.CHEMIST,2);
        receipt(id,LinkReceipts.Kind.CHEMICAL_SUPPLY,pay,board?"Controlador electrónico":"Material de carcasa");setDirty();return Trade.SOLD;
    }
    ItemStack[] chemicalOrganicPlan(UUID id,Container inv,int slots){
        if(!playerMarketEligible(id)||!chemicalHours()||!chemicalEligible(id)||!(specialist(id,Profession.TRADER)||alchemistTrained(id))||
            chemicalOrganicDay>=activeTicks/DAY||chemicalRaw>3||chemicalStock>CHEM_CAP-2||chemicalFunds<Q01_ORGANIC_RESERVE+Q01_ORGANIC_PAY||!canPayWorks(id,Q01_ORGANIC_PAY))return null;
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return null;
        int left=Q01_ORGANIC_PACK;
        for(int i=0;i<copy.getContainerSize()&&left>0;i++){
            var stack=copy.getItem(i);
            if(!stack.is(WorkshopContent.RAT_DUNG.get())||!ResourceQuality.harvested(stack)||ResourceQuality.tier(stack)!=1||ResourceQuality.grade(stack)!=ResourceQuality.STANDARD||MetroCrime.stolen(stack))continue;
            int n=Math.min(left,stack.getCount());left-=n;
            var remaining=stack.copy();remaining.shrink(n);copy.setItem(i,remaining.isEmpty()?ItemStack.EMPTY:remaining);
        }
        return left==0?IndustrialInventory.snapshot(copy):null;
    }
    boolean supplyChemicalOrganic(UUID id,Container inv,int slots){
        var plan=chemicalOrganicPlan(id,inv,slots);if(plan==null)return false;
        InventoryOps.apply(inv,plan);chemicalRaw+=Q01_ORGANIC_PACK;chemicalFunds-=Q01_ORGANIC_PAY;chemicalOrganicDay=activeTicks/DAY;
        balances.put(id,credits(id)+Q01_ORGANIC_PAY);receipt(id,LinkReceipts.Kind.CHEMICAL_ORGANIC,Q01_ORGANIC_PAY,"3 unidades T1 para la reserva de insumos Q01");setDirty();return true;
    }
    int chemicalOffer(UUID id){
        if(!canAcceptJob(id,false)||!chemicalHours()||!chemicalEligible(id)||!chemicalTrained(id)||chemicalJob!=null||chemicalCompletedDay==activeTicks/DAY)return 0;
        int cap=professionalTalents.has(id,ProfessionalTalents.Node.CHEMIST_BATCH)?2:1;
        for(int n=cap;n>0;n--)if(chemicalInputs(n)&&chemicalFunds>=ChemicalJob.PAY*n)return n;
        return 0;
    }
    ChemicalResult acceptChemical(UUID id,int n){
        if(!chemicalHours())return ChemicalResult.CLOSED;
        if(!chemicalTrained(id)||!chemicalEligible(id))return ChemicalResult.LOCKED;
        if(chemicalJob!=null)return ChemicalResult.BUSY;
        if(!canAcceptJob(id,false)||n<1||n>chemicalOffer(id))return ChemicalResult.NO_DEMAND;
        chemicalJob=new ChemicalJob(UUID.randomUUID(),id,n,Math.min(activeTicks+2400,(activeTicks/PHASE+1)*PHASE));
        chemicalFunds-=chemicalJob.pay();setDirty();return ChemicalResult.OK;
    }
    ChemicalResult completeChemical(UUID job,UUID owner){
        var j=chemicalJob;if(j==null||!j.id().equals(job))return ChemicalResult.STALE;
        if(!owner.equals(j.owner()))return ChemicalResult.NOT_OWNER;
        if(!chemicalHours()||!chemicalEligible(owner)||!chemicalTrained(owner)||activeTicks>=j.deadline()||!chemicalInputs(j.quantity())||credits(owner)>Integer.MAX_VALUE-j.pay())return ChemicalResult.CLOSED;
        convertChemical(j.quantity());balances.put(owner,credits(owner)+j.pay());chemicalJob=null;chemicalCompletedDay=activeTicks/DAY;
        awardProfession(owner,Profession.CHEMIST,j.quantity()*(ChemicalJob.XP+professionalTalents.chemistXp(owner)),j.quantity()>1?2:1);story.contribute(this,owner,DistrictStory.Work.CHEMISTRY);settleJob(owner,false,j.quantity()>1?125:75,j.quantity()>1?2:1,WelcomeContract.Path.TECHNICAL);
        factionAward(owner,FactionAffinity.Faction.QUIMIOBARONES,6);receipt(owner,LinkReceipts.Kind.CHEMICAL_WORK,j.pay(),"Celdas de esfuerzo ×"+j.quantity());setDirty();return ChemicalResult.OK;
    }
    ChemicalResult cancelChemical(UUID owner){return releaseChemical(owner,CivilOutcomes.Reason.CANCELLED);}
    private ChemicalResult releaseChemical(UUID owner,CivilOutcomes.Reason reason){
        if(chemicalJob==null||!owner.equals(chemicalJob.owner()))return ChemicalResult.NOT_OWNER;
        chemicalFunds=Math.addExact(chemicalFunds,chemicalJob.pay());chemicalJob=null;civilOutcome(owner,CivilOutcomes.Kind.CHEMIST,reason,0);setDirty();return ChemicalResult.OK;
    }
    private void expireChemical(){if(chemicalJob!=null&&activeTicks>=chemicalJob.deadline())releaseChemical(chemicalJob.owner(),CivilOutcomes.Reason.EXPIRED);}

    int mutantPay(Container inv,int slots){return ResourceQuality.quote(inv,slots,WorkshopContent.MUTANT_MEAT.get(),1,DistrictBalance.MUTANT_MEAT);}
    boolean canSellMutant(UUID id,Container inv,int slots){int pay=mutantPay(inv,slots);return danger.installed()&&chemicalEligible(id)&&chemicalFunds>=pay&&chemicalRaw<CHEM_RAW_CAP&&credits(id)<=Integer.MAX_VALUE-pay&&InventoryOps.count(inv,slots,WorkshopContent.MUTANT_MEAT.get())>=1;}
    boolean sellMutantMeat(UUID id,Container inv,int slots){
        int pay=mutantPay(inv,slots);if(!canSellMutant(id,inv,slots))return false;
        InventoryOps.take(inv,slots,WorkshopContent.MUTANT_MEAT.get(),1);inv.setChanged();chemicalRaw++;chemicalFunds-=pay;balances.put(id,credits(id)+pay);awardProfession(id,Profession.TRADER,10,3);factionAward(id,FactionAffinity.Faction.QUIMIOBARONES,2);setDirty();return true;
    }
    int chemicalFunds(){return chemicalFunds;}
    int chemicalRaw(){return chemicalRaw;}
    int chemicalStock(){return chemicalStock;}
    boolean chemicalHours(){return mapBound&&phase()==1;}
    boolean chemicalEligible(UUID id){
        var c=combat.contract(id,activeTicks);
        return affinity.score(id,FactionAffinity.Faction.QUIMIOBARONES)>-12&&combat.reputation(id,dev.cyberspace.core.Rules.Role.B)>=-5&&(c==null||c.sponsor()!=dev.cyberspace.core.Rules.Role.A);
    }
    boolean prepareChemical(){
        if(!chemicalHours()||chemicalJob!=null||chemicalPrepared>=2||!chemicalInputs(1))return false;
        convertChemical(1);setDirty();return true;
    }
    Trade chemicalCheck(UUID id,Container inv,int slots,int quantity){
        if(!chemicalHours()||!chemicalEligible(id)||slots<1||slots>inv.getContainerSize()||(quantity!=1&&quantity!=2))return Trade.INVALID;
        if(chemicalStock<quantity)return Trade.NO_STOCK;
        int cost=quantity*CHEM_PRICE;
        if(credits(id)<cost||chemicalFunds>Integer.MAX_VALUE-cost-chemicalEscrow())return Trade.NO_FUNDS;
        return InventoryOps.planAdd(inv,slots,WorkshopContent.EFFORT_CELL.get(),quantity)==null?Trade.FULL:Trade.BOUGHT;
    }
    Trade buyChemical(UUID id,Container inv,int slots,int quantity){
        Trade check=chemicalCheck(id,inv,slots,quantity);if(check!=Trade.BOUGHT)return check;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.EFFORT_CELL.get(),quantity);if(plan==null)return Trade.FULL;
        int cost=quantity*CHEM_PRICE;
        InventoryOps.apply(inv,plan);chemicalStock-=quantity;chemicalFunds+=cost;balances.put(id,credits(id)-cost);
        receipt(id,LinkReceipts.Kind.CHEMICAL_BUY,cost,"Celda de esfuerzo ×"+quantity);setDirty();return Trade.BOUGHT;
    }
    private void saveChemical(CompoundTag tag){
        var row=new CompoundTag();row.putInt("Funds",chemicalFunds);row.putInt("Raw",chemicalRaw);row.putInt("Stock",chemicalStock);row.putInt("Prepared",chemicalPrepared);row.putInt("Boards",chemicalBoards);row.putInt("Casings",chemicalCasings);row.putInt("Calibration",chemicalCalibration);row.putLong("CompletedDay",chemicalCompletedDay);row.putLong("OrganicDay",chemicalOrganicDay);
        var favors=new CompoundTag();chemicalFavors.forEach((id,bits)->favors.putInt(id.toString(),bits));row.put("Favors",favors);
        if(chemicalJob!=null){var j=new CompoundTag();j.putUUID("Id",chemicalJob.id());j.putUUID("Owner",chemicalJob.owner());j.putInt("Quantity",chemicalJob.quantity());j.putLong("Deadline",chemicalJob.deadline());row.put("Job",j);}tag.put("ChemicalExchange",row);
    }
    private void loadChemical(CompoundTag tag){
        if(!tag.contains("ChemicalExchange"))return;
        var row=tag.getCompound("ChemicalExchange");chemicalFunds=row.getInt("Funds");chemicalRaw=row.getInt("Raw");chemicalStock=row.getInt("Stock");chemicalPrepared=row.getInt("Prepared");chemicalBoards=row.getInt("Boards");chemicalCasings=row.getInt("Casings");chemicalCalibration=row.contains("Calibration")?row.getInt("Calibration"):2;
        chemicalCompletedDay=row.contains("CompletedDay")?row.getLong("CompletedDay"):-1;chemicalOrganicDay=row.contains("OrganicDay")?row.getLong("OrganicDay"):-1;
        var favors=row.getCompound("Favors");for(String key:favors.getAllKeys())try{int bits=favors.getInt(key);if(bits>0&&bits<=3)chemicalFavors.put(UUID.fromString(key),bits);}catch(IllegalArgumentException ignored){}
        if(row.contains("Job")){var j=row.getCompound("Job");chemicalJob=new ChemicalJob(j.getUUID("Id"),j.getUUID("Owner"),j.getInt("Quantity"),j.getLong("Deadline"));}
        if(chemicalBoards<0||chemicalBoards>4||chemicalCasings<0||chemicalCasings>4||chemicalCalibration<0||chemicalCalibration>12||chemicalOrganicDay< -1||chemicalOrganicDay>activeTicks/DAY||chemicalCompletedDay< -1||chemicalCompletedDay>activeTicks/DAY||chemicalJob!=null&&(!chemicalTrained(chemicalJob.owner())||!chemicalInputs(chemicalJob.quantity())||chemicalFunds>Integer.MAX_VALUE-chemicalEscrow()))throw new IllegalStateException("Invalid Q01 reservation");
        if(chemicalFunds<0||chemicalRaw<0||chemicalRaw>CHEM_RAW_CAP||chemicalStock<0||chemicalStock>CHEM_CAP||chemicalPrepared<0||chemicalPrepared>3)throw new IllegalStateException("Invalid chemical exchange");
    }
    private int foodBudget=100,rations=20;
    // Mapped food service: finite imported ingredients; actual prep and bounded outside demand.
    static final int FOOD_CAP=30, INGREDIENT_CAP=24, FOOD_TARGET=20, FOOD_PHASE_CAP=8;
    private int ingredients=12,foodPreparedPhase,mealDemand,mealServed,residentMeals,missedResidentMeals;
    private boolean bioFood;
    private int protein=4,localCulturesHarvested,pizzaStock,freshStock,freshIngredients;
    int freshIngredients(){return freshIngredients;}
    int freshProducePay(Container inv,int slots){var q=FreshProduce.quote(inv,slots);return q==null?0:q.pay();}
    Trade freshProduceCheck(UUID id,Container inv,int slots){
        if(id==null||!mapBound||!bioFood||!agriculture.enabled()||!workHours()||!FreshProduceBalance.stable(rations)||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(!FreshProduceBalance.room(freshIngredients,freshStock))return Trade.FULL;
        var q=FreshProduce.quote(inv,slots);if(q==null)return Trade.NO_STOCK;
        return !FreshProduceBalance.affordable(q.pay(),foodBudget)||credits(id)>Integer.MAX_VALUE-q.pay()?Trade.NO_FUNDS:Trade.SOLD;
    }
    Trade sellFreshProduce(UUID id,Container inv,int slots){
        var check=freshProduceCheck(id,inv,slots);if(check!=Trade.SOLD)return check;
        var q=FreshProduce.quote(inv,slots);if(q==null)return Trade.NO_STOCK;
        InventoryOps.apply(inv,q.plan());freshIngredients++;foodBudget-=q.pay();balances.put(id,credits(id)+q.pay());
        awardSupplyTrade(id,1);receipt(id,LinkReceipts.Kind.FOOD_SELL,q.pay(),"Lote de remolachas frescas · U02");setDirty();return Trade.SOLD;
    }
    int menuStock(MenuFood food){return switch(food){case HOTDOG->rations;case PIZZA->pizzaStock;case FRESH->freshStock;};}
    private void addMenu(MenuFood food,int amount){switch(food){case HOTDOG->rations+=amount;case PIZZA->pizzaStock+=amount;case FRESH->freshStock+=amount;}}
    private boolean recipeInputs(MenuFood food,int quantity){return (food==MenuFood.HOTDOG?cookingStock()>=quantity:bioFood&&protein>=food.protein*quantity&&ingredients>=food.substrate*quantity&&freshIngredients>=food.fresh*quantity&&(!agriculture.enabled()||food!=MenuFood.PIZZA||agriculture.flour()>=quantity));}
    private void consumeRecipe(MenuFood food,int quantity){if(food==MenuFood.HOTDOG)consumeCookingStock(quantity);else{protein-=food.protein*quantity;ingredients-=food.substrate*quantity;freshIngredients-=food.fresh*quantity;if(agriculture.enabled()&&food==MenuFood.PIZZA&&!agriculture.useFlour(quantity))throw new IllegalStateException("Missing reserved flour");}if(sewerEnabled&&bioFood)sewerEcology.waste(food==MenuFood.HOTDOG?quantity/2:quantity);}
    private boolean canMenu(MenuFood food,int n){return recipeInputs(food,n)&&menuStock(food)+n<=food.cap&&foodPreparedPhase+n<=FOOD_PHASE_CAP;}
    boolean canPreparePizza(){return bioFood&&workHours()&&kitchenJob==null&&rations>=16&&protein>=6&&pizzaStock<2&&canMenu(MenuFood.PIZZA,1);}
    boolean canPrepareFresh(){return mapBound&&bioFood&&agriculture.enabled()&&workHours()&&kitchenJob==null&&rations>=16&&freshStock==0&&(freshIngredients>=2||freshIngredients>=1&&activeTicks%DAY>=15000)&&canMenu(MenuFood.FRESH,1);}
    boolean prepareFresh(){if(!canPrepareFresh())return false;consumeRecipe(MenuFood.FRESH,1);addMenu(MenuFood.FRESH,1);foodPreparedPhase++;setDirty();return true;}
    boolean preparePizza(){if(!canPreparePizza())return false;consumeRecipe(MenuFood.PIZZA,1);addMenu(MenuFood.PIZZA,1);foodPreparedPhase++;setDirty();return true;}
    boolean specialOffer(UUID id,MenuFood food){return canAcceptJob(id,false)&&bioFood&&food!=MenuFood.HOTDOG&&workHours()&&kitchenJob==null&&kitchenCompletedPhase!=activeTicks/PHASE&&rations>=12&&foodBudget>=food.wage&&canMenu(food,1)&&professionalTalents.has(id,food==MenuFood.PIZZA?ProfessionalTalents.Node.COOK_SUPPLY:ProfessionalTalents.Node.COOK_PRECISION);}
    KitchenResult acceptSpecial(UUID id,MenuFood food){if(!workHours())return KitchenResult.CLOSED;if(kitchenJob!=null)return KitchenResult.BUSY;if(!canAcceptJob(id,false)||!specialOffer(id,food))return KitchenResult.NO_DEMAND;long end=Math.min(activeTicks+2400,(activeTicks/PHASE+1)*PHASE);kitchenJob=new KitchenJob(UUID.randomUUID(),id,1,end,food);foodBudget-=kitchenJob.pay();setDirty();return KitchenResult.OK;}
    Trade menuCheck(UUID id,Container inv,int slots,MenuFood food){if(!bioFood||!workHours()||food==MenuFood.HOTDOG||slots<1||slots>inv.getContainerSize())return Trade.INVALID;if(menuStock(food)<1)return Trade.NO_STOCK;if(credits(id)<food.price||foodBudget>Integer.MAX_VALUE-food.price-foodEscrow())return Trade.NO_FUNDS;return InventoryOps.planAdd(inv,slots,food.item(),1)==null?Trade.FULL:Trade.BOUGHT;}
    Trade buyMenu(UUID id,Container inv,int slots,MenuFood food){var check=menuCheck(id,inv,slots,food);if(check!=Trade.BOUGHT)return check;var plan=InventoryOps.planAdd(inv,slots,food.item(),1);if(plan==null)return Trade.FULL;InventoryOps.apply(inv,plan);addMenu(food,-1);foodBudget+=food.price;balances.put(id,credits(id)-food.price);receipt(id,LinkReceipts.Kind.FOOD_BUY,food.price,food.label);setDirty();return Trade.BOUGHT;}
    private final long[] cultureReady={-1,-1};
    // The public batch is leased to its starter until one minute of service time after maturity.
    private UUID cultureOwner;
    private long industrialCultureDay=-1;
    private int industrialCultureBatches;
    static final int CULTURE_POWER_COST=4;
    int industrialBatchesToday(){return industrialCultureDay==activeTicks/DAY?industrialCultureBatches:0;}
    boolean canStartIndustrialCulture(){
        if(!mapBound||!bioFood||!workHours()||cultureReady[0]>=0||rations>8||protein>2||sewerEcology.stored()!=0||ingredients<2||foodBudget<CULTURE_POWER_COST||agriculture.enabled()&&agriculture.drinkingStock()<=2)return false;
        int batches=industrialBatchesToday();
        if(batches==0)return true;
        // A second paid batch is exceptional: acute staple shortage, future resident
        // meals still due and enough time to mature before the kitchen closes.
        return batches==1&&agriculture.enabled()&&rations<=2&&protein==0
            &&residentRationReserve()>rations&&activeTicks%DAY<=3L*PHASE-CULTURE_GROW-200;
    }
    static final int CULTURE_CLAIM=1200;
    static final int PROTEIN_CAP=24,CULTURE_GROW=3600,CULTURE_YIELD=4,PROTEIN_PRICE=2;
    boolean bioFood(){return bioFood;}
    void enableBioFood(){if(!bioFood){bioFood=true;setDirty();}}
    int protein(){return protein;}
    int localCulturesHarvested(){return localCulturesHarvested;}
    int cookingStock(){return bioFood?protein:ingredients;}
    long cultureRemaining(int tank){return tank<0||tank>=2||cultureReady[tank]<0?-1:Math.max(0,cultureReady[tank]-activeTicks);}
    static long cultureClaimDeadline(long ready){
        long phase=ready%DAY, start=ready;
        if(phase<PHASE)start+=PHASE-phase;
        else if(phase>=3L*PHASE)start+=DAY-phase+PHASE;
        long end=start+CULTURE_CLAIM;
        long close=start-start%DAY+3L*PHASE;
        return end>close?end+DAY-2L*PHASE:end;
    }
    boolean cultureReservedForOther(UUID id){
        return cultureOwner!=null&&!cultureOwner.equals(id)&&cultureReady[1]>=0&&activeTicks<cultureClaimDeadline(cultureReady[1]);
    }
    boolean cultureReservedFor(UUID id){
        return id!=null&&id.equals(cultureOwner)&&cultureReady[1]>=0&&activeTicks<cultureClaimDeadline(cultureReady[1]);
    }
    boolean feedCulture(int tank,UUID owner){
        if(tank!=0||owner!=null||!canStartIndustrialCulture())return false;
        if(agriculture.enabled()&&!agriculture.takeDrink())return false;
        ingredients-=2;foodBudget-=CULTURE_POWER_COST;industrialCultureBatches=industrialBatchesToday()+1;industrialCultureDay=activeTicks/DAY;cultureReady[0]=activeTicks+CULTURE_GROW;setDirty();return true;
    }
    boolean harvestCulture(int tank,UUID owner,Container inv,int slots){
        if(tank==0&&(owner!=null||inv!=null)||tank==1&&(owner==null||inv==null||cultureReservedForOther(owner)))return false;
        if(!bioFood||!workHours()||cultureRemaining(tank)!=0)return false;
        if(inv==null){
            if(protein+CULTURE_YIELD+(community.order()==null?0:CommunitySupply.ORDER_QTY)>PROTEIN_CAP)return false;
            protein+=CULTURE_YIELD;localCulturesHarvested=Math.min(Integer.MAX_VALUE-1,localCulturesHarvested)+1;
        }else{
            if(slots<1||slots>inv.getContainerSize())return false;
            var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.BIOPROTEIN.get(),CULTURE_YIELD);
            if(plan==null)return false;InventoryOps.apply(inv,plan);
        }
        cultureReady[tank]=-1;if(tank==1)cultureOwner=null;setDirty();return true;
    }
    int proteinPay(UUID id,int quantity){return quantity*PROTEIN_PRICE+professionalTalents.traderMargin(id,quantity);}
    private void awardSupplyTrade(UUID id,int units){awardProfession(id,Profession.TRADER,professionalTalents.traderXp(id,units));}
    Trade proteinCheck(UUID id,Container inv,int slots,int quantity){
        if(!bioFood||!workHours()||(quantity!=1&&quantity!=4)||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(protein+quantity+(community.order()==null?0:CommunitySupply.ORDER_QTY)>PROTEIN_CAP)return Trade.FULL;
        int pay=proteinPay(id,quantity);
        if(foodBudget<pay||credits(id)>Integer.MAX_VALUE-pay)return Trade.NO_FUNDS;
        return InventoryOps.count(inv,slots,WorkshopContent.BIOPROTEIN.get())>=quantity?Trade.SOLD:Trade.NO_STOCK;
    }
    int proteinXp(UUID id,int quantity){return quantity*(professionalTalents.has(id,ProfessionalTalents.Node.COOK_SUPPLY)?2:1);}
    Trade sellProtein(UUID id,Container inv,int slots,int quantity){
        var result=proteinCheck(id,inv,slots,quantity);if(result!=Trade.SOLD)return result;
        int pay=proteinPay(id,quantity);
        InventoryOps.take(inv,slots,WorkshopContent.BIOPROTEIN.get(),quantity);inv.setChanged();
        protein+=quantity;foodBudget-=pay;balances.put(id,credits(id)+pay);
        // Paid raw food deliveries are entry-level professional work; no XP on rejected sales.
        awardSupplyTrade(id,quantity);
        receipt(id,LinkReceipts.Kind.FOOD_SELL,pay,"Bioproteína ×"+quantity);setDirty();return Trade.SOLD;
    }
    static final int SEWER_MEAT_PRICE=1;
    /** Spare raw capacity after both kinds of committed procurement. */
    int freeRawFoodRoom(){
        return Math.max(0,SewerEcology.RAW_CAP-sewerEcology.stored()-(huntOrder==null?0:HuntOrder.QUANTITY)-(community.order()==null?0:CommunitySupply.ORDER_QTY));
    }
    Trade sewerMeatCheck(UUID id,Container inv,int slots){return sewerSupplyCheck(id,inv,slots,false);}
    int sewerSupplyPay(UUID id,int quantity){return quantity*4+professionalTalents.traderMargin(id,quantity);}
    int sewerSupplyPay(UUID id,Container inv,int slots,boolean carcass,int quantity){return ResourceQuality.quote(inv,slots,carcass?WorkshopContent.RAT_CARCASS.get():WorkshopContent.SEWER_MEAT.get(),quantity,4)+professionalTalents.traderMargin(id,quantity);}
    Trade sewerSupplyCheck(UUID id,Container inv,int slots,boolean carcass){return sewerSupplyCheck(id,inv,slots,carcass,1);}
    Trade sewerSupplyCheck(UUID id,Container inv,int slots,boolean carcass,int quantity){
        if(!sewerEnabled||!bioFood||!workHours()||slots<1||slots>inv.getContainerSize()||quantity!=1&&(quantity!=3||!professionalTalents.traderBulk(id)))return Trade.INVALID;
        if(quantity>freeRawFoodRoom())return Trade.FULL;
        int pay=sewerSupplyPay(id,inv,slots,carcass,quantity);if(foodBudget<pay||credits(id)>Integer.MAX_VALUE-pay)return Trade.NO_FUNDS;
        return InventoryOps.count(inv,slots,carcass?WorkshopContent.RAT_CARCASS.get():WorkshopContent.SEWER_MEAT.get())>=quantity?Trade.SOLD:Trade.NO_STOCK;
    }
    Trade sellSewerMeat(UUID id,Container inv,int slots){return sellSewerSupply(id,inv,slots,false);}
    Trade sellSewerSupply(UUID id,Container inv,int slots,boolean carcass){return sellSewerSupply(id,inv,slots,carcass,1);}
    Trade sellSewerSupply(UUID id,Container inv,int slots,boolean carcass,int quantity){
        var result=sewerSupplyCheck(id,inv,slots,carcass,quantity);if(result!=Trade.SOLD)return result;
        for(int i=0;i<quantity;i++)if(!(carcass?sewerEcology.acceptCarcass():sewerEcology.acceptRaw()))throw new IllegalStateException("Supply capacity changed");
        int pay=sewerSupplyPay(id,inv,slots,carcass,quantity);
        InventoryOps.take(inv,slots,carcass?WorkshopContent.RAT_CARCASS.get():WorkshopContent.SEWER_MEAT.get(),quantity);inv.setChanged();foodBudget-=pay;balances.put(id,credits(id)+pay);
        awardSupplyTrade(id,quantity);
        receipt(id,LinkReceipts.Kind.FOOD_SELL,pay,(carcass?"Cuerpo de rata U01":"Carne de U01 sin procesar")+" ×"+quantity);setDirty();return Trade.SOLD;
    }
    private HuntOrder huntOrder;
    private long huntCompletedDay=-1;
    HuntOrder huntOrder(){return huntOrder;}
    enum HuntResult { OK,CLOSED,LOCKED,BUSY,NO_DEMAND,NOT_OWNER,STALE,NO_STOCK,FULL }
    private int huntStock(Container inv,int slots){return InventoryOps.count(inv,slots,WorkshopContent.RAT_CARCASS.get())+InventoryOps.count(inv,slots,WorkshopContent.SEWER_MEAT.get());}
    boolean huntOffer(UUID id,Container inv,int slots){
        if(!trialJob(id,Profession.COOK)||!canAcceptJob(id,false)||!sewerEnabled||!bioFood||!workHours()||huntOrder!=null||huntCompletedDay==activeTicks/DAY
            ||profession(id,Profession.COOK).level()<HuntOrder.RANK||foodBudget<HuntOrder.PAY
            ||protein+sewerEcology.stored()>=12||freeRawFoodRoom()<HuntOrder.QUANTITY
            ||inv==null||slots<1||slots>inv.getContainerSize())return false;
        return sewerEcology.count()+sewerEcology.organic()/SewerEcology.BREED_COST+huntStock(inv,slots)>=HuntOrder.QUANTITY;
    }
    HuntResult acceptHunt(UUID id,Container inv,int slots){
        if(!workHours())return HuntResult.CLOSED;
        if(!trialJob(id,Profession.COOK)||profession(id,Profession.COOK).level()<HuntOrder.RANK)return HuntResult.LOCKED;
        if(huntOrder!=null)return HuntResult.BUSY;
        if(!canAcceptJob(id,false)||!huntOffer(id,inv,slots))return HuntResult.NO_DEMAND;
        huntOrder=new HuntOrder(UUID.randomUUID(),id,activeTicks+DAY);
        foodBudget-=huntOrder.pay();setDirty();return HuntResult.OK;
    }
    HuntResult huntDeliveryCheck(UUID job,UUID id,Container inv,int slots){
        var j=huntOrder;if(j==null||!j.id().equals(job))return HuntResult.STALE;
        if(!j.owner().equals(id))return HuntResult.NOT_OWNER;
        if(!workHours()||activeTicks>=j.deadline()||!sewerEnabled||!bioFood)return HuntResult.CLOSED;
        if(inv==null||slots<1||slots>inv.getContainerSize()||huntStock(inv,slots)<HuntOrder.QUANTITY)return HuntResult.NO_STOCK;
        if(sewerEcology.stored()+HuntOrder.QUANTITY>SewerEcology.RAW_CAP||credits(id)>Integer.MAX_VALUE-j.pay())return HuntResult.FULL;
        return HuntResult.OK;
    }
    HuntResult deliverHunt(UUID job,UUID id,Container inv,int slots){
        var result=huntDeliveryCheck(job,id,inv,slots);if(result!=HuntResult.OK)return result;
        int bodies=Math.min(HuntOrder.QUANTITY,InventoryOps.count(inv,slots,WorkshopContent.RAT_CARCASS.get()));
        InventoryOps.take(inv,slots,WorkshopContent.RAT_CARCASS.get(),bodies);
        InventoryOps.take(inv,slots,WorkshopContent.SEWER_MEAT.get(),HuntOrder.QUANTITY-bodies);inv.setChanged();
        for(int i=0;i<HuntOrder.QUANTITY;i++)if(!(i<bodies?sewerEcology.acceptCarcass():sewerEcology.acceptRaw()))throw new IllegalStateException("Reserved raw storage unavailable");
        int pay=huntOrder.pay();balances.put(id,credits(id)+pay);huntOrder=null;huntCompletedDay=activeTicks/DAY;
        settleJob(id,false,60,1,WelcomeContract.Path.FOOD);
        receipt(id,LinkReceipts.Kind.HUNT,pay,"Carne U01 ×"+HuntOrder.QUANTITY);setDirty();return HuntResult.OK;
    }
    HuntResult cancelHunt(UUID id){return releaseHunt(id,CivilOutcomes.Reason.CANCELLED);}
    private HuntResult releaseHunt(UUID id,CivilOutcomes.Reason reason){
        if(huntOrder==null||!huntOrder.owner().equals(id))return HuntResult.NOT_OWNER;
        foodBudget=Math.addExact(foodBudget,huntOrder.pay());huntOrder=null;
        civilOutcome(id,CivilOutcomes.Kind.HUNT,reason,0);setDirty();return HuntResult.OK;
    }
    private void expireHunt(){if(huntOrder!=null&&activeTicks>=huntOrder.deadline())releaseHunt(huntOrder.owner(),CivilOutcomes.Reason.EXPIRED);}
    boolean canProcessSewerMeat(){
        return sewerEnabled&&bioFood&&workHours()&&kitchenJob==null&&sewerEcology.stored()>0&&protein+(community.order()==null?0:CommunitySupply.ORDER_QTY)<PROTEIN_CAP&&(sewerEcology.carcasses()>0||foodBudget>=1)&&foodPreparedPhase<FOOD_PHASE_CAP;
    }
    boolean processSewerMeat(){
        if(!canProcessSewerMeat())return false;
        if(sewerEcology.carcasses()>0){if(!sewerEcology.butcher())return false;foodPreparedPhase++;setDirty();return true;}
        if(!sewerEcology.process())return false;
        foodBudget--;protein++;foodPreparedPhase++;setDirty();return true;
    }
    Trade agricultureCheck(UUID id,Container inv,int slots,boolean buy){return agricultureCheck(id,inv,slots,buy,false);}
    Trade agricultureCheck(UUID id,Container inv,int slots,boolean buy,boolean refill){
        if(!agriculture.enabled()||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(buy){
            if(agriculture.supplies()==0)return Trade.NO_STOCK;
            int price=refill?1:2;if(credits(id)<price||foodBudget>Integer.MAX_VALUE-price-foodEscrow())return Trade.NO_FUNDS;
            return InventoryOps.planExchange(inv,slots,new ItemStack[]{},cultivationPack(refill))==null?Trade.FULL:Trade.BOUGHT;
        }
        return flourCheck(id,inv,slots,1);
    }
    private static ItemStack[] cultivationPack(boolean refill){return refill?new ItemStack[]{new ItemStack(net.minecraft.world.item.Items.WHEAT_SEEDS),new ItemStack(net.minecraft.world.item.Items.BEETROOT_SEEDS)}:new ItemStack[]{new ItemStack(net.minecraft.world.item.Items.WHEAT_SEEDS),new ItemStack(net.minecraft.world.item.Items.GLASS_BOTTLE),new ItemStack(net.minecraft.world.item.Items.BEETROOT_SEEDS),new ItemStack(net.minecraft.world.item.Items.STICK,2)};}
    Trade agricultureTrade(UUID id,Container inv,int slots,boolean buy){return agricultureTrade(id,inv,slots,buy,false);}
    Trade agricultureTrade(UUID id,Container inv,int slots,boolean buy,boolean refill){
        var check=agricultureCheck(id,inv,slots,buy,refill);
        if(buy&&check==Trade.BOUGHT){
            var items=cultivationPack(refill);
            if(!InventoryOps.exchange(inv,slots,new ItemStack[]{},items))return Trade.FULL;
            if(!agriculture.takeSupply())throw new IllegalStateException("Supply quote changed");
            int price=refill?1:2;foodBudget+=price;balances.put(id,credits(id)-price);receipt(id,LinkReceipts.Kind.FOOD_BUY,price,refill?"Recarga de cultivo":"Kit de cultivo");setDirty();
        }else if(!buy&&check==Trade.SOLD)return sellFlour(id,inv,slots,1);
        return check;
    }
    int flourPay(UUID id,int quantity){return 4*quantity+professionalTalents.traderMargin(id,quantity);}
    int flourPay(UUID id,Container inv,int slots,int quantity){return flourPay(id,quantity)+ResourceQuality.bonus(inv,slots,WorkshopContent.FLOUR.get(),quantity);}
    Trade flourCheck(UUID id,Container inv,int slots,int quantity){
        if(!agriculture.enabled()||!workHours()||slots<1||slots>inv.getContainerSize()||quantity!=1&&(quantity!=3||!professionalTalents.traderBulk(id)))return Trade.INVALID;
        if(agriculture.flour()+quantity>DistrictAgriculture.FLOUR_CAP)return Trade.FULL;
        int pay=flourPay(id,inv,slots,quantity);if(foodBudget<pay||credits(id)>Integer.MAX_VALUE-pay)return Trade.NO_FUNDS;
        return InventoryOps.count(inv,slots,WorkshopContent.FLOUR.get())>=quantity?Trade.SOLD:Trade.NO_STOCK;
    }
    Trade sellFlour(UUID id,Container inv,int slots,int quantity){
        var check=flourCheck(id,inv,slots,quantity);if(check!=Trade.SOLD)return check;
        for(int i=0;i<quantity;i++)if(!agriculture.addFlour())throw new IllegalStateException("Flour capacity changed");
        int pay=flourPay(id,inv,slots,quantity);
        InventoryOps.take(inv,slots,WorkshopContent.FLOUR.get(),quantity);inv.setChanged();foodBudget-=pay;balances.put(id,credits(id)+pay);
        awardSupplyTrade(id,quantity);
        receipt(id,LinkReceipts.Kind.FOOD_SELL,pay,"Harina ×"+quantity);setDirty();return Trade.SOLD;
    }
    enum PersonalFood { KNIFE, RAT_BUTCHER, RAT_SKEWER, BAT_BUTCHER, BAT_SKEWER }
    private ItemStack[] personalFoodPlan(UUID id,Container inv,int slots,PersonalFood recipe){
        if(!mapBound||!bioFood||!workHours()||id==null||inv==null||slots<1||slots>inv.getContainerSize()||recipe==null)return null;
        boolean bat=recipe==PersonalFood.BAT_BUTCHER||recipe==PersonalFood.BAT_SKEWER;
        if(bat&&!ResourceAccess.butcher(DistrictTalents.level(this,id),profession(id,Profession.COOK).level(),2))return null;
        ItemStack[] inputs;ItemStack output;
        switch(recipe){
            case KNIFE->{inputs=new ItemStack[]{new ItemStack(WorkshopContent.SCRAP.get()),new ItemStack(net.minecraft.world.item.Items.STICK)};output=new ItemStack(WorkshopContent.BUTCHER_KNIFE.get());}
            case RAT_BUTCHER,BAT_BUTCHER->{
                if(InventoryOps.count(inv,slots,WorkshopContent.BUTCHER_KNIFE.get())<1)return null;
                Item body=bat?WorkshopContent.BAT_CARCASS.get():WorkshopContent.RAT_CARCASS.get();
                if(InventoryOps.count(inv,slots,body)<1)return null;
                inputs=new ItemStack[]{new ItemStack(body)};
                Item meat=bat?WorkshopContent.BAT_MEAT.get():WorkshopContent.SEWER_MEAT.get();
                int grade=ResourceQuality.firstGrade(inv,slots,body),tier=bat?2:1;
                output=ResourceQuality.firstHarvested(inv,slots,body)?ResourceQuality.harvested(meat,1,grade,tier):ResourceQuality.retail(meat,1,grade,tier);
            }
            case RAT_SKEWER,BAT_SKEWER->{
                Item meat=bat?WorkshopContent.BAT_MEAT.get():WorkshopContent.SEWER_MEAT.get();
                if(ResourceQuality.firstGrade(inv,slots,meat)==ResourceQuality.CONTAMINATED)return null;
                inputs=new ItemStack[]{new ItemStack(meat),new ItemStack(net.minecraft.world.item.Items.STICK)};
                output=new ItemStack(bat?WorkshopContent.BAT_SKEWER.get():WorkshopContent.RAT_SKEWER.get());
            }
            default->throw new IllegalStateException("Unknown cooking recipe");
        }
        return InventoryOps.planExchange(inv,slots,inputs,new ItemStack[]{output});
    }
    boolean canPersonalFood(UUID id,Container inv,int slots,PersonalFood recipe){return personalFoodPlan(id,inv,slots,recipe)!=null;}
    private boolean makePersonalFood(UUID id,Container inv,int slots,PersonalFood recipe){
        var plan=personalFoodPlan(id,inv,slots,recipe);if(plan==null)return false;
        InventoryOps.apply(inv,plan);
        switch(recipe){
            case RAT_BUTCHER->{awardProfession(id,Profession.COOK,5);practiceXP(id,1,1);}
            case RAT_SKEWER->{awardProfession(id,Profession.COOK,8);practiceXP(id,2,1);}
            case BAT_BUTCHER->{awardProfession(id,Profession.COOK,12,2);practiceXP(id,3,2);}
            case BAT_SKEWER->{awardProfession(id,Profession.COOK,16,2);practiceXP(id,4,2);}
            case KNIFE->{}
        }
        setDirty();return true;
    }
    boolean knifePlayer(UUID id,Container inv,int slots){return makePersonalFood(id,inv,slots,PersonalFood.KNIFE);}
    boolean butcherPlayer(UUID id,Container inv,int slots){return makePersonalFood(id,inv,slots,PersonalFood.RAT_BUTCHER);}
    boolean skewerPlayer(UUID id,Container inv,int slots){return makePersonalFood(id,inv,slots,PersonalFood.RAT_SKEWER);}
    private int batBodies,batRaw,batMeals;
    static final int BAT_MEAL_PRICE=42,BAT_FOOD_CAP=4;
    int batMealStock(){return batMeals;}
    int batRawStock(){return batBodies+batRaw;}
    boolean canButcherBat(UUID id,Container inv,int slots){return canPersonalFood(id,inv,slots,PersonalFood.BAT_BUTCHER);}
    boolean butcherBat(UUID id,Container inv,int slots){return makePersonalFood(id,inv,slots,PersonalFood.BAT_BUTCHER);}
    boolean canCookBat(UUID id,Container inv,int slots){return canPersonalFood(id,inv,slots,PersonalFood.BAT_SKEWER);}
    boolean cookBat(UUID id,Container inv,int slots){return makePersonalFood(id,inv,slots,PersonalFood.BAT_SKEWER);}
    Item batSupplyItem(boolean carcass){return carcass?WorkshopContent.BAT_CARCASS.get():WorkshopContent.BAT_MEAT.get();}
    int batSupplyPay(Container inv,int slots,boolean carcass){return ResourceQuality.quote(inv,slots,batSupplyItem(carcass),1,carcass?16:24);}
    Trade batSupplyCheck(UUID id,Container inv,int slots,boolean carcass){
        if(!mapBound||!bioFood||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(batRawStock()+batMeals>=BAT_FOOD_CAP)return Trade.FULL;
        int pay=batSupplyPay(inv,slots,carcass);
        if(InventoryOps.count(inv,slots,batSupplyItem(carcass))<1)return Trade.NO_STOCK;
        return foodBudget<pay||credits(id)>Integer.MAX_VALUE-pay?Trade.NO_FUNDS:Trade.SOLD;
    }
    Trade sellBatSupply(UUID id,Container inv,int slots,boolean carcass){
        var check=batSupplyCheck(id,inv,slots,carcass);if(check!=Trade.SOLD)return check;
        int pay=batSupplyPay(inv,slots,carcass);var item=batSupplyItem(carcass);boolean original=ResourceQuality.harvestedUnits(inv,slots,item,1)>0;
        InventoryOps.take(inv,slots,item,1);inv.setChanged();if(carcass)batBodies++;else batRaw++;
        foodBudget-=pay;balances.put(id,credits(id)+pay);if(original)awardProfession(id,Profession.TRADER,6,2);
        receipt(id,LinkReceipts.Kind.FOOD_SELL,pay,carcass?"Cuerpo de murciélago":"Carne de murciélago");setDirty();return Trade.SOLD;
    }
    boolean canProcessBatFood(){return mapBound&&bioFood&&workHours()&&kitchenJob==null&&rations>=6&&batRawStock()>0&&batMeals<BAT_FOOD_CAP&&foodPreparedPhase<FOOD_PHASE_CAP&&(batBodies>0||foodBudget>0);}
    boolean processBatFood(){if(!canProcessBatFood())return false;if(batBodies>0){batBodies--;batRaw++;}else{batRaw--;foodBudget--;batMeals++;}foodPreparedPhase++;setDirty();return true;}
    Trade batMealCheck(UUID id,Container inv,int slots){if(!mapBound||!bioFood||!workHours())return Trade.INVALID;if(batMeals==0)return Trade.NO_STOCK;if(credits(id)<BAT_MEAL_PRICE||foodBudget>Integer.MAX_VALUE-BAT_MEAL_PRICE-foodEscrow())return Trade.NO_FUNDS;return InventoryOps.planAdd(inv,slots,WorkshopContent.BAT_SKEWER.get(),1)==null?Trade.FULL:Trade.BOUGHT;}
    Trade buyBatMeal(UUID id,Container inv,int slots){var check=batMealCheck(id,inv,slots);if(check!=Trade.BOUGHT)return check;var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.BAT_SKEWER.get(),1);if(plan==null)return Trade.FULL;InventoryOps.apply(inv,plan);batMeals--;foodBudget+=BAT_MEAL_PRICE;balances.put(id,credits(id)-BAT_MEAL_PRICE);receipt(id,LinkReceipts.Kind.FOOD_BUY,BAT_MEAL_PRICE,"Brocheta de murciélago");setDirty();return Trade.BOUGHT;}
    private void consumeCookingStock(int quantity){if(bioFood)protein-=quantity;else ingredients-=quantity;}

    private long mealDay=-1,kitchenCompletedPhase=-1;
    private KitchenJob kitchenJob;
    KitchenJob kitchenJob(){return kitchenJob;}
    enum KitchenResult { OK,CLOSED,BUSY,NO_DEMAND,NOT_OWNER,STALE }
    int kitchenOffer(UUID id){
        if(!trialJob(id,Profession.COOK)||!canAcceptJob(id,false)||!workHours()||kitchenJob!=null||kitchenCompletedPhase==activeTicks/PHASE)return 0;
        int max=profession(id,Profession.COOK).level()>=3?4:2;
        int n=Math.min(max,Math.min(cookingStock(),Math.min(FOOD_TARGET-rations,Math.min(FOOD_PHASE_CAP-foodPreparedPhase,foodBudget/KitchenJob.PAY))));
        return Math.max(0,n/2*2);
    }
    KitchenResult acceptKitchen(UUID owner,int quantity){
        if(!mapBound||!workHours())return KitchenResult.CLOSED;
        if(kitchenJob!=null)return KitchenResult.BUSY;
        if(!canAcceptJob(owner,false)||(quantity!=2&&quantity!=4)||quantity>kitchenOffer(owner))return KitchenResult.NO_DEMAND;
        long end=Math.min(activeTicks+2400,(activeTicks/PHASE+1)*PHASE);
        kitchenJob=new KitchenJob(UUID.randomUUID(),owner,quantity,end);foodBudget-=kitchenJob.pay();setDirty();return KitchenResult.OK;
    }
    KitchenResult completeKitchen(UUID id,UUID owner){
        var j=kitchenJob;if(j==null||!j.id().equals(id))return KitchenResult.STALE;
        if(!j.owner().equals(owner))return KitchenResult.NOT_OWNER;
        if(!workHours()||activeTicks>=j.deadline()||!canMenu(j.recipe(),j.quantity())||credits(owner)>Integer.MAX_VALUE-j.pay())return KitchenResult.CLOSED;
        consumeRecipe(j.recipe(),j.quantity());addMenu(j.recipe(),j.quantity());foodPreparedPhase+=j.quantity();balances.put(owner,credits(owner)+j.pay());
        kitchenJob=null;kitchenCompletedPhase=activeTicks/PHASE;awardProfession(owner,Profession.COOK,j.quantity()*(j.recipe().xp+professionalTalents.cookXp(owner)),j.recipe()==MenuFood.FRESH?3:j.recipe()==MenuFood.PIZZA||j.quantity()>2?2:1);settleJob(owner,false,j.quantity()>2?100:55,j.quantity()>2?2:1,WelcomeContract.Path.FOOD);receipt(owner,LinkReceipts.Kind.COOK,j.pay(),j.label()+" preparado");story.contribute(this,owner,DistrictStory.Work.COOK);setDirty();return KitchenResult.OK;
    }
    KitchenResult cancelKitchen(UUID owner){return releaseKitchen(owner,CivilOutcomes.Reason.CANCELLED);}
    private KitchenResult releaseKitchen(UUID owner,CivilOutcomes.Reason reason){
        if(kitchenJob==null||!kitchenJob.owner().equals(owner))return KitchenResult.NOT_OWNER;
        foodBudget=Math.addExact(foodBudget,kitchenJob.pay());kitchenJob=null;civilOutcome(owner,CivilOutcomes.Kind.COOK,reason,0);setDirty();return KitchenResult.OK;
    }
    private void expireKitchen(){if(kitchenJob!=null&&activeTicks>=kitchenJob.deadline())releaseKitchen(kitchenJob.owner(),CivilOutcomes.Reason.EXPIRED);}
    private int foodEscrow(){return (kitchenJob==null?0:kitchenJob.pay())+(huntOrder==null?0:huntOrder.pay())+community.escrow();}
    boolean communityInterest(UUID id,boolean yes){if(!agriculture.enabled()||!workHours()||id==null)return false;boolean changed=community.interest(id,yes);if(changed)setDirty();return changed;}
    enum CommunityResult { OK, NO_DEMAND, NOT_OWNER, NO_STOCK, FULL, CLOSED }
    CommunityResult acceptCommunity(UUID id,boolean emergency){
        if(!canAcceptJob(id,emergency)||!community.reserve(this,id,emergency))return CommunityResult.NO_DEMAND;
        foodBudget-=community.order().pay();setDirty();return CommunityResult.OK;
    }
    CommunityResult communityDeliveryCheck(UUID id,Container inv,int slots){
        var j=community.order();if(j==null||!j.owner().equals(id))return CommunityResult.NOT_OWNER;
        if(!workHours()||activeTicks>=j.deadline())return CommunityResult.CLOSED;
        if(inv==null||slots<1||slots>inv.getContainerSize())return CommunityResult.NO_STOCK;
        int cultured=Math.min(CommunitySupply.ORDER_QTY,InventoryOps.count(inv,slots,WorkshopContent.BIOPROTEIN.get()));
        int raw=CommunitySupply.ORDER_QTY-cultured;
        if(huntStock(inv,slots)<raw)return CommunityResult.NO_STOCK;
        if(protein+cultured>PROTEIN_CAP||sewerEcology.stored()+raw+(huntOrder==null?0:HuntOrder.QUANTITY)>SewerEcology.RAW_CAP||credits(id)>Integer.MAX_VALUE-j.pay())return CommunityResult.FULL;
        return CommunityResult.OK;
    }
    CommunityResult deliverCommunity(UUID id,Container inv,int slots){
        var check=communityDeliveryCheck(id,inv,slots);if(check!=CommunityResult.OK)return check;
        int cultured=Math.min(CommunitySupply.ORDER_QTY,InventoryOps.count(inv,slots,WorkshopContent.BIOPROTEIN.get()));
        int raw=CommunitySupply.ORDER_QTY-cultured,meat=Math.min(raw,InventoryOps.count(inv,slots,WorkshopContent.SEWER_MEAT.get()));
        int bodies=raw-meat;
        if(cultured>0)InventoryOps.take(inv,slots,WorkshopContent.BIOPROTEIN.get(),cultured);
        if(meat>0)InventoryOps.take(inv,slots,WorkshopContent.SEWER_MEAT.get(),meat);
        if(bodies>0)InventoryOps.take(inv,slots,WorkshopContent.RAT_CARCASS.get(),bodies);
        for(int i=0;i<meat;i++)if(!sewerEcology.acceptRaw())throw new IllegalStateException("Raw capacity changed");
        for(int i=0;i<bodies;i++)if(!sewerEcology.acceptCarcass())throw new IllegalStateException("Body capacity changed");
        inv.setChanged();protein+=cultured;
        boolean emergency=community.order().emergency();int pay=community.order().pay();balances.put(id,credits(id)+pay);community.finish(activeTicks/DAY);
        awardProfession(id,Profession.LOGISTICS,20,emergency?2:1);settleJob(id,emergency,emergency?130:65,emergency?2:1,WelcomeContract.Path.FOOD);story.contribute(this,id,DistrictStory.Work.DELIVER);
        String detail="Provisiones: "+cultured+" bioproteína, "+meat+" carne, "+bodies+" cuerpos";
        receipt(id,LinkReceipts.Kind.COMMUNITY_FOOD,pay,detail);setDirty();return CommunityResult.OK;
    }
    CommunityResult cancelCommunity(UUID id){
        return releaseCommunity(id,CivilOutcomes.Reason.CANCELLED);
    }
    private CommunityResult releaseCommunity(UUID id,CivilOutcomes.Reason reason){
        var j=community.order();if(j==null||!j.owner().equals(id))return CommunityResult.NOT_OWNER;
        foodBudget=Math.addExact(foodBudget,j.pay());community.release();
        civilOutcome(id,CivilOutcomes.Kind.COMMUNITY,reason,0);setDirty();return CommunityResult.OK;
    }
    void expireCommunityOrder(){var j=community.order();if(j!=null&&activeTicks>=j.deadline())releaseCommunity(j.owner(),CivilOutcomes.Reason.EXPIRED);}
    boolean loadCommunityCargo(){if(hasSupplyCargo()||carrierKits>0||!community.loadCargo(this))return false;setDirty();return true;}
    boolean returnCommunityCargo(){if(!community.returnCargo(this))return false;setDirty();return true;}
    boolean deliverCommunityCargo(){int n=community.unloadCargo(this);if(n==0)return false;ingredients+=n;setDirty();return true;}
    int ingredients(){return ingredients;}
    Item substrateItem(Container inv,int slots){return WorkshopContent.RAT_DUNG.get();}
    int substrateUnits(Container inv,int slots){return 1;}
    int substratePay(Container inv,int slots){return ResourceQuality.quote(inv,slots,WorkshopContent.RAT_DUNG.get(),1,3);}
    Trade substrateCheck(UUID id,Container inv,int slots){if(!agriculture.enabled()||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;if(ingredients>=INGREDIENT_CAP)return Trade.FULL;if(InventoryOps.count(inv,slots,WorkshopContent.RAT_DUNG.get())<1)return Trade.NO_STOCK;int pay=substratePay(inv,slots);return foodBudget<pay||credits(id)>Integer.MAX_VALUE-pay?Trade.NO_FUNDS:Trade.SOLD;}
    Trade sellSubstrate(UUID id,Container inv,int slots){var check=substrateCheck(id,inv,slots);if(check!=Trade.SOLD)return check;int pay=substratePay(inv,slots);boolean original=ResourceQuality.harvestedUnits(inv,slots,WorkshopContent.RAT_DUNG.get(),1)>0;InventoryOps.take(inv,slots,WorkshopContent.RAT_DUNG.get(),1);inv.setChanged();ingredients++;foodBudget-=pay;balances.put(id,credits(id)+pay);if(original)awardSupplyTrade(id,1);receipt(id,LinkReceipts.Kind.FOOD_SELL,pay,"Sustrato T1 para biocultivo");setDirty();return Trade.SOLD;}
    static final int CIVIC_SERUM_PAY=14;
    int civicSerumSlot(UUID id,Container inv,int slots){
        if(!playerMarketEligible(id)||!alchemistTrained(id)||inv==null||slots<1||slots>inv.getContainerSize()||!civicGarden.needsNutrient(this)||civicFertilizerKey()>=0||
           !CivicProcurement.affordable(CIVIC_SERUM_PAY,foodBudget)||!canPayWorks(id,CIVIC_SERUM_PAY))return -1;
        for(int i=0;i<DistrictInventory.usable(inv,slots);i++)if(MetroPlayerMarket.canonicalSerum(inv.getItem(i),9))return i;
        return -1;
    }
    boolean supplyCivicSerum(UUID id,Container inv,int slots){
        int slot=civicSerumSlot(id,inv,slots);if(slot<0)return false;
        var remainder=inv.getItem(slot).copy();remainder.shrink(1);
        civicGarden.receiveNutrient();inv.setItem(slot,remainder.isEmpty()?ItemStack.EMPTY:remainder);inv.setChanged();
        foodBudget-=CIVIC_SERUM_PAY;balances.put(id,credits(id)+CIVIC_SERUM_PAY);
        receipt(id,LinkReceipts.Kind.CIVIC_SERUM,CIVIC_SERUM_PAY,"Huerto vecinal · reserva de nutriente T2");setDirty();return true;
    }
    int civicFertilizerKey(){int key=materialLots.civicKey(foodBudget);return key>=0&&merchantBudget<=Integer.MAX_VALUE-MaterialLots.price(key)?key:-1;}
    boolean purchaseCivicFertilizer(){
        if(!mapBound||!civicGarden.wantsFertilizer(this))return false;
        int key=civicFertilizerKey();if(key<0)return false;int cost=MaterialLots.price(key);
        materialLots.take(key);foodBudget-=cost;merchantBudget+=cost;civicGarden.receiveNutrient();setDirty();return true;
    }
    String fertilizerDemand(){return civicGarden.needsNutrient(this)?(civicFertilizerKey()>=0?"Huerto vecinal: compra de emergencia disponible.":"Huerto vecinal: faltan insumos limpios o presupuesto."):"Sin pedido vecinal; existencias para cultivadores y distribución externa.";}
    Item fertilizerItem(boolean condensed){return condensed?WorkshopContent.SUBSTRATE.get():WorkshopContent.BAT_GUANO.get();}
    int fertilizerPay(Container inv,int slots,boolean condensed){return ResourceQuality.quote(inv,slots,fertilizerItem(condensed),1,condensed?40:20);}
    Trade fertilizerCheck(UUID id,Container inv,int slots,boolean condensed){
        if(!agriculture.enabled()||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        var item=fertilizerItem(condensed);if(InventoryOps.count(inv,slots,item)<1)return Trade.NO_STOCK;
        if(ResourceQuality.firstTier(inv,slots,item)!=(condensed?3:2))return Trade.INVALID;
        var lots=MaterialLots.select(inv,slots,item,1);if(!materialLots.canReceive(lots,MaterialLots.base(item),0))return Trade.FULL;
        int pay=fertilizerPay(inv,slots,condensed);return merchantBudget<pay||credits(id)>Integer.MAX_VALUE-pay?Trade.NO_FUNDS:Trade.SOLD;
    }
    Trade sellFertilizer(UUID id,Container inv,int slots,boolean condensed){var check=fertilizerCheck(id,inv,slots,condensed);if(check!=Trade.SOLD)return check;
        var item=fertilizerItem(condensed);int pay=fertilizerPay(inv,slots,condensed),tier=ResourceQuality.firstTier(inv,slots,item);var lots=MaterialLots.select(inv,slots,item,1);boolean original=ResourceQuality.harvestedUnits(inv,slots,item,1)>0;
        InventoryOps.take(inv,slots,item,1);inv.setChanged();materialLots.receive(lots);merchantBudget-=pay;balances.put(id,credits(id)+pay);
        if(original)awardProfession(id,Profession.TRADER,tier==3?8:5,tier);receipt(id,LinkReceipts.Kind.RETAIL_SELL,pay,"Insumo agrícola T"+tier+" · depósito de Nela para reventa");setDirty();return Trade.SOLD;
    }
    int mealDemand(){return mealDemand;}
    int mealServed(){return mealServed;}
    int foodPreparedPhase(){return foodPreparedPhase;}
    boolean canPrepareFood(){return mapBound&&workHours()&&kitchenJob==null&&cookingStock()>=2&&rations+2<=16&&foodPreparedPhase+2<=FOOD_PHASE_CAP;}
    boolean prepareFood(){
        if(!canPrepareFood())return false;
        consumeRecipe(MenuFood.HOTDOG,2);rations+=2;foodPreparedPhase+=2;setDirty();return true;
    }
    /** Reserve existing staple stock for upcoming resident breaks, not for expired ones.
     * The civic garden is an alternative local food source, never sold to outside demand.
     * This is a dispatch priority, not a new inventory or a guarantee of meals.
     */
    int residentRationReserve(){
        if(!mapBound||!agriculture.enabled()||!workHours()||mealDay!=activeTicks/DAY)return 0;
        long t=activeTicks%DAY;
        int pending=0;
        for(var role:WorkerNpc.Role.values()){
            int bit=mealBit(role);
            if(bit!=0&&(residentMeals&bit)==0&&t<Math.min(18000,mealStart(role)+1400))pending++;
        }
        return Math.max(0,pending-civicGarden.stock());
    }
    /** Explicit aggregate outside purchase; not a fabricated visit by an individual NPC. */
    boolean serveNeighborhood(){
        if(!mapBound||!workHours()||mealDemand==0||rations<=residentRationReserve()||foodBudget>Integer.MAX_VALUE-3-foodEscrow())return false;
        rations--;mealDemand--;mealServed++;foodBudget+=3;if(sewerEnabled&&bioFood)sewerEcology.waste(1);setDirty();return true;
    }
    // Named residents have staggered breaks and a finite daily meal allowance (Ivo eats at cost).
    // Mask is keyed by stable roles, not entity instance/UUID; duplicate identities cannot buy twice.
    private int mealBit(WorkerNpc.Role role){return switch(role){case VERA->1;case ADA->2;case SIMA->agriculture.enabled()?4:0;case ROOK->agriculture.enabled()?8:0;case TARO->agriculture.enabled()?16:0;case NELA->agriculture.enabled()?32:0;case IVO->agriculture.enabled()?64:0;case LIO->agriculture.enabled()?128:0;case MARA->agriculture.enabled()?256:0;};}
    int residentMealTarget(){return agriculture.enabled()?9:2;}
    boolean residentHungry(WorkerNpc.Role role){return (missedResidentMeals&mealBit(role))!=0;}
    int residentMissed(){return Integer.bitCount(missedResidentMeals);}
    private static int mealStart(WorkerNpc.Role role){
        return switch(role){case SIMA->7200;case LIO->8400;case NELA->9600;case TARO->10800;case ROOK->12000;case VERA->12900;case ADA->14500;case MARA->15900;case IVO->17000;};
    }
    boolean residentMealDue(WorkerNpc.Role role){
        int bit=mealBit(role);long t=activeTicks%DAY;
        int start=mealStart(role);
        return mapBound&&workHours()&&mealDay==activeTicks/DAY&&bit!=0&&(residentMeals&bit)==0&&t>=start&&t<Math.min(18000,start+1400);
    }
    int residentMealsServed(){return Integer.bitCount(residentMeals);}
    boolean serveResident(WorkerNpc.Role role){
        int subsidy=role==WorkerNpc.Role.IVO?0:3;
        if(!residentMealDue(role)||rations==0&&civicGarden.stock()==0||foodBudget>Integer.MAX_VALUE-subsidy-foodEscrow())return false;
        if(rations>0){rations--;foodBudget+=subsidy;}else if(!civicGarden.serve())return false;if(sewerEnabled&&bioFood)sewerEcology.waste(1);residentMeals|=mealBit(role);missedResidentMeals&=~mealBit(role);setDirty();return true;
    }
    private void openMealDemand(){
        long day=activeTicks/DAY;
        if(mealDay==day)return;
        if(mealDay>=0&&agriculture.enabled())missedResidentMeals=511&~residentMeals;
        mealDay=day;mealDemand=8;mealServed=0;residentMeals=0;
    }
    private void saveFood(CompoundTag tag){
        if(agriculture.enabled())tag.put("Agriculture",agriculture.save());
        tag.put("Hydration",hydration.save());tag.put("CommunitySupply",community.save());tag.put("CivicGarden",civicGarden.save());tag.put("MilitechSecurity",security.save());
        var row=new CompoundTag();row.putIntArray("BatFood",new int[]{batBodies,batRaw,batMeals});row.putInt("Ingredients",ingredients);row.putInt("PreparedPhase",foodPreparedPhase);row.putBoolean("BioFood",bioFood);row.putInt("Protein",protein);row.putInt("LocalHarvests",localCulturesHarvested);row.putInt("PizzaStock",pizzaStock);row.putInt("FreshStock",freshStock);row.putInt("FreshIngredients",freshIngredients);row.putLongArray("CultureReady",cultureReady);row.putLong("IndustrialCultureDay",industrialCultureDay);row.putInt("IndustrialCultureBatches",industrialCultureBatches);if(cultureOwner!=null)row.putUUID("CultureOwner",cultureOwner);
        row.putInt("Demand",mealDemand);row.putInt("Served",mealServed);row.putInt("ResidentMeals",residentMeals);row.putInt("MissedResidentMeals",missedResidentMeals);row.putLong("Day",mealDay);row.putLong("CompletedPhase",kitchenCompletedPhase);row.putLong("HuntCompletedDay",huntCompletedDay);
        if(huntOrder!=null){var hunt=new CompoundTag();hunt.putUUID("Id",huntOrder.id());hunt.putUUID("Owner",huntOrder.owner());hunt.putLong("Deadline",huntOrder.deadline());hunt.putInt("Pay",huntOrder.pay());row.put("HuntOrder",hunt);}
        if(kitchenJob!=null){var j=new CompoundTag();j.putUUID("Id",kitchenJob.id());j.putUUID("Owner",kitchenJob.owner());j.putInt("Quantity",kitchenJob.quantity());j.putString("Recipe",kitchenJob.recipe().name());j.putLong("Deadline",kitchenJob.deadline());row.put("Job",j);}tag.put("FoodProduction",row);
    }
    private void loadFood(CompoundTag tag){
        if(tag.contains("Agriculture"))agriculture.load(tag.getCompound("Agriculture"),activeTicks);
        if(tag.contains("Hydration"))hydration.load(tag.getCompound("Hydration"),activeTicks/DAY);
        if(tag.contains("CommunitySupply"))community.load(tag.getCompound("CommunitySupply"),activeTicks);
        if(tag.contains("CivicGarden"))civicGarden.load(tag.getCompound("CivicGarden"),activeTicks);
        if(tag.contains("MilitechSecurity"))security.load(tag.getCompound("MilitechSecurity"),activeTicks);
        if(!tag.contains("FoodProduction"))return;
        var row=tag.getCompound("FoodProduction");var batFood=row.getIntArray("BatFood");if(batFood.length==3&&java.util.Arrays.stream(batFood).allMatch(n->n>=0&&n<=BAT_FOOD_CAP)&&java.util.Arrays.stream(batFood).sum()<=BAT_FOOD_CAP){batBodies=batFood[0];batRaw=batFood[1];batMeals=batFood[2];}
        bioFood=row.getBoolean("BioFood");if(row.contains("Protein"))protein=row.getInt("Protein");localCulturesHarvested=Math.max(0,row.getInt("LocalHarvests"));pizzaStock=row.getInt("PizzaStock");freshStock=row.getInt("FreshStock");freshIngredients=row.getInt("FreshIngredients");
        if(pizzaStock<0||pizzaStock>MenuFood.PIZZA.cap||freshStock<0||freshStock>MenuFood.FRESH.cap||freshIngredients<0||freshIngredients>2)throw new IllegalStateException("Invalid menu stock");
        if(row.contains("CultureReady")){long[] ready=row.getLongArray("CultureReady");if(ready.length!=2)throw new IllegalStateException("Invalid cultures");for(int i=0;i<2;i++){if(ready[i]< -1||ready[i]>activeTicks+CULTURE_GROW)throw new IllegalStateException("Invalid culture deadline");cultureReady[i]=ready[i];}}
        industrialCultureDay=row.contains("IndustrialCultureDay")?Math.clamp(row.getLong("IndustrialCultureDay"),-1,activeTicks/DAY):cultureReady[0]>=0?activeTicks/DAY:-1;
        industrialCultureBatches=row.contains("IndustrialCultureBatches")?row.getInt("IndustrialCultureBatches"):industrialCultureDay>=0?1:0;
        if(industrialCultureBatches<0||industrialCultureBatches>2||(industrialCultureDay<0)!=(industrialCultureBatches==0))throw new IllegalStateException("Invalid industrial culture quota");
        // Legacy batches had no owner and remain public; never invent a claim on migration.
        if(cultureReady[1]>=0&&row.hasUUID("CultureOwner"))cultureOwner=row.getUUID("CultureOwner");
        if(protein<0||protein>PROTEIN_CAP)throw new IllegalStateException("Invalid protein");
        ingredients=row.getInt("Ingredients");foodPreparedPhase=row.getInt("PreparedPhase");mealDemand=row.getInt("Demand");mealServed=row.getInt("Served");residentMeals=row.getInt("ResidentMeals");missedResidentMeals=row.getInt("MissedResidentMeals");mealDay=row.getLong("Day");
        kitchenCompletedPhase=row.contains("CompletedPhase")?row.getLong("CompletedPhase"):-1;
        if(row.contains("Job")){var j=row.getCompound("Job");kitchenJob=new KitchenJob(j.getUUID("Id"),j.getUUID("Owner"),j.getInt("Quantity"),j.getLong("Deadline"),j.contains("Recipe")?MenuFood.valueOf(j.getString("Recipe")):MenuFood.HOTDOG);}
        huntCompletedDay=row.contains("HuntCompletedDay")?row.getLong("HuntCompletedDay"):-1;
        if(row.contains("HuntOrder")){var h=row.getCompound("HuntOrder");huntOrder=new HuntOrder(h.getUUID("Id"),h.getUUID("Owner"),h.getLong("Deadline"),h.contains("Pay")?h.getInt("Pay"):5);}
        if(huntCompletedDay< -1||huntCompletedDay>activeTicks/DAY||huntOrder!=null&&(!sewerEnabled||!bioFood||huntOrder.deadline()>activeTicks+DAY||sewerEcology.stored()+HuntOrder.QUANTITY>SewerEcology.RAW_CAP))throw new IllegalStateException("Invalid hunt reservation");
        if(community.order()!=null&&(!agriculture.enabled()||protein+CommunitySupply.ORDER_QTY>PROTEIN_CAP))throw new IllegalStateException("Invalid community reservation");
        if(kitchenCompletedPhase< -1||kitchenCompletedPhase>activeTicks/PHASE||kitchenJob!=null&&!canMenu(kitchenJob.recipe(),kitchenJob.quantity())||foodBudget>Integer.MAX_VALUE-foodEscrow())throw new IllegalStateException("Invalid kitchen reservation");
        if(ingredients<0||ingredients>INGREDIENT_CAP||foodPreparedPhase<0||foodPreparedPhase>FOOD_PHASE_CAP||mealDemand<0||mealServed<0||mealDemand+mealServed>8||residentMeals<0||residentMeals>(agriculture.enabled()?511:3)||missedResidentMeals<0||missedResidentMeals>511||mealDay< -1||mealDay>activeTicks/DAY||rations<0||rations>FOOD_CAP||foodBudget<0)throw new IllegalStateException("Invalid kitchen record");
    }
    enum Trade { SOLD, BOUGHT, NO_STOCK, NO_FUNDS, FULL, INVALID }
    int merchantBudget(){return merchantBudget;}
    int merchantScrap(){return merchantScrap;}
    int merchantElectronics(){return merchantElectronics;}
    int merchantKits(){return merchantKits;}
    int foodBudget(){return foodBudget;}
    int rations(){return rations;}
    enum Result { ACCEPTED, DELIVERED, CANCELLED, BUSY, NO_DEMAND, INSUFFICIENT, NO_CONTRACT }
    static WorkshopLedger get(ServerLevel level){return level.getDataStorage().computeIfAbsent(FACTORY,"cyberspace_workshop_experiment");}
    int trust(UUID id){return trust.getOrDefault(id,0);}
    long activeTicks(){return activeTicks;}
    int workshopKits(){return workshopKits;}
    int workshopFunds(){return workshopFunds;}
    int contractTicks(){return contractTicks;}
    /** Clock only. Local production and deliveries require a worker at the relevant station.
     * Daily external trade remains an explicitly abstract GDD import/export.
     */
    void advance(boolean districtActive,boolean ownerOnline){
        if(!districtActive||alphaProvisioning||alphaInstalled&&!alphaOpened)return;
        activeTicks++;
        story.expire(this);
        combat.expire(activeTicks);
        expireDeliveries();metroCollective.expire(this);if(metroEnabled&&metroExport.expire(activeTicks))setDirty();if(metroEnabled&&metroTrauma.expire(activeTicks))setDirty();if(metroEnabled&&metroNeighborhoodWater.expire(activeTicks))setDirty();if(metroEnabled&&metroRecovery.expire(activeTicks))setDirty();if(metroEnabled&&metroMeals.expire(activeTicks))setDirty();if(metroEnabled&&metroKitFreight.expire(activeTicks))setDirty();if(metroEnabled&&metroMicrozones.expire(activeTicks))setDirty();if(metroEnabled&&metroSubstation.expire(activeTicks))setDirty();if(metroEnabled&&metroTriage.expire(activeTicks))setDirty();if(metroEnabled&&metroNightExchange.expire(activeTicks))setDirty();
        expireCleanup();
        expireMechanic();expireFoundry();expireKitchen();expireHunt();expireChemical();
        if(mapBound){if(!criticalSupply())criticalSupplySince=-1;else if(criticalSupplySince<0&&published()&&!supplyPriority)criticalSupplySince=activeTicks;}
        if(offerUntil!=0&&(activeTicks>=offerUntil||!workHours()))closeOffer();
        if(owner!=null&&ownerOnline)contractTicks++;
        expireSupply();
        long phaseTick=activeTicks%DAY;
        if(phaseTick%PHASE==0){collectedPhase=0;producedPhase=0;deliveredPhase=0;loadedPhase=0;scrapNodesPhase=0;scrapLoadedPhase=0;foodPreparedPhase=0;salvageProcessed=0;chemicalPrepared=0;}
        if(phaseTick==0){dailyTrade();if(metroEnabled&&metroTrauma.prune(activeTicks))setDirty();if(metroEnabled&&metroLicenses.prune(activeTicks))setDirty();}
        if(mapBound&&phaseTick==PHASE)openMealDemand();
        if(mapBound)community.monitor(this);
        setDirty();
    }
    boolean produceOne(){
        if(!canProduce())return false;
        // Reserve room for a returning lot.
        if(workshopKits+carrierKits>=6)return false;
        scrap-=2;electronics--;workshopKits++;producedPhase++;workshopWaste(1);setDirty();return true;
    }
    private void dailyTrade(){
        // Export only surplus and cap external income to 120 credits per active day.
        int allowance=Math.min(120,Integer.MAX_VALUE-merchantBudget),limit=allowance;
        int k=Math.min(4,Math.min(Math.max(0,merchantKits-1),limit/32));
        merchantKits-=k;limit-=32*k;
        int e=Math.min(4,Math.min(Math.max(0,merchantElectronics-2),limit/18));
        merchantElectronics-=e;limit-=18*e;
        int s=Math.min(8,Math.min(Math.max(0,merchantScrap-reservedMerchantScrap()-4),limit/6));
        merchantScrap-=s;limit-=6*s;
        int reserve=civicGarden.needsNutrient(this)?civicFertilizerKey():-1;
        int export=materialLots.exportOne(limit,reserve);limit-=export;
        merchantBudget+=allowance-limit;
        if(metroEnabled){merchantBudget-=metroResidues.procure(merchantBudget);merchantBudget-=metroRecovery.replenish(merchantBudget);}
        // Explicit GDD outside allocations and food imports, not automatic infinite sales.
        if(metroEnabled&&story.frontierOpen()&&!metroCollective.open())budget+=metroCollective.allocate(budget,true);
        else if(budget<600)budget+=Math.min(120,600-budget);
        if(foodBudget<100)foodBudget+=Math.min(30,100-foodBudget);
        if(mapBound){
            // Import raw portions, not finished rations. No external debt or infinite refill.
            // Clean water and seed packs are essential supplies; buy them before industrial substrate.
            if(agriculture.enabled()){
                int drinks=Math.min(metroEnabled?metroUtility.importLimit(metroCollective.open()):4,Math.min(agriculture.drinkRoom(),foodBudget/3));agriculture.importDrinks(drinks);foodBudget-=3*drinks;
                if(metroEnabled)metroUtility.imported(drinks,metroCollective.open());
                int packs=Math.min(2,Math.min(agriculture.supplyRoom(),foodBudget));agriculture.restock(packs);foodBudget-=packs;
            }
            int need=agriculture.enabled()?community.rawImportNeed(this):Math.min(12,INGREDIENT_CAP-ingredients);
            int n=Math.min(need,foodBudget/2);
            if(agriculture.enabled())community.importRaw(n);else ingredients+=n;
            foodBudget-=2*n;
            // Rare real food arrives as a paid raw parcel, never as a finished dish.
            if(bioFood&&(agriculture.enabled()?FreshProduceBalance.importFallback(rations,freshIngredients,freshStock,foodBudget):freshIngredients<2&&foodBudget>=40)){freshIngredients++;foodBudget-=12;}
            int reagent=Math.min(6,Math.min(Math.max(0,4-chemicalRaw),chemicalFunds/3));chemicalRaw+=reagent;chemicalFunds-=3*reagent;
        }else{
            int n=Math.min(10,Math.min(30-rations,foodBudget/3));
            rations+=n;foodBudget-=3*n;
        }
    }
    enum CommissionResult { OK, CLOSED, LOCKED, NO_ASSET, NO_FUNDS, MATERIALS_OR_SPACE }
    /** One server-thread settlement. No escrow, no job XP, no public stock or procurement money spent. */
    CommissionResult commission(UUID id,Container inv,int slots,dev.cyberspace.core.CombatRules.Weapon w,net.minecraft.world.item.ItemStack output){
        if(!mapBound||!workHours())return CommissionResult.CLOSED;
        if(w==null||!dev.cyberspace.core.WeaponProgression.mayCommission(w,DistrictTalents.level(this,id),combat.blueprint(id,w),completedDistrictJobs(id)))return CommissionResult.LOCKED;
        if(output.isEmpty()||CombatArsenal.weapon(output)!=w||!TaczCompatibility.playable(output,w)||WeaponQuality.tier(output,w)!=dev.cyberspace.core.WeaponProgression.base(w).number||CombatArsenal.magazine(output,w)!=0||WeaponFirmware.installed(output,w)!=null)return CommissionResult.NO_ASSET;
        int fee=dev.cyberspace.core.WeaponProgression.commissionFee(w);
        if(credits(id)<fee||workshopFunds>Integer.MAX_VALUE-fee)return CommissionResult.NO_FUNDS;
        if(!CombatArsenal.craft(inv,slots,output,1,dev.cyberspace.core.WeaponProgression.fabricationScrap(w),dev.cyberspace.core.WeaponProgression.fabricationElectronics(w)))return CommissionResult.MATERIALS_OR_SPACE;
        balances.put(id,credits(id)-fee);workshopFunds+=fee;receipt(id,LinkReceipts.Kind.EQUIPMENT_SERVICE,fee);setDirty();return CommissionResult.OK;
    }
    boolean refit(UUID id,Container inv,int slots,net.minecraft.world.item.ItemStack stack,String action){
        var q=EquipmentRefit.quote(this,id,inv,slots,stack,action);
        if(q==null||!q.blocked().isEmpty()||workshopFunds>Integer.MAX_VALUE-q.fee())return false;
        if(!EquipmentRefit.apply(this,id,inv,slots,stack,action))return false;
        balances.put(id,credits(id)-q.fee());workshopFunds+=q.fee();receipt(id,LinkReceipts.Kind.EQUIPMENT_SERVICE,q.fee());setDirty();return true;
    }
    static final int WATER_PRICE=7, RELIEF_MAX_CREDITS=12, RELIEF_MAX_LEVEL=4;
    Trade drinkingCheck(UUID id,Container inv,int slots,boolean relief){
        if(!agriculture.enabled()||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(agriculture.drinkingStock()==0)return Trade.NO_STOCK;
        if(relief){
            if(credits(id)>=RELIEF_MAX_CREDITS||DistrictTalents.level(this,id)>RELIEF_MAX_LEVEL||!hydration.canRelief(id,activeTicks/DAY))return Trade.INVALID;
            if(rations<1)return Trade.NO_STOCK;
            return InventoryOps.planExchange(inv,slots,new ItemStack[]{},reliefPack())==null?Trade.FULL:Trade.BOUGHT;
        }
        if(credits(id)<WATER_PRICE||foodBudget>Integer.MAX_VALUE-WATER_PRICE-foodEscrow())return Trade.NO_FUNDS;
        return InventoryOps.planAdd(inv,slots,WorkshopContent.FILTERED_WATER.get(),1)==null?Trade.FULL:Trade.BOUGHT;
    }
    private static ItemStack[] reliefPack(){return new ItemStack[]{new ItemStack(WorkshopContent.FILTERED_WATER.get()),new ItemStack(WorkshopContent.AID_RATION.get())};}
    Trade drinkingTrade(UUID id,Container inv,int slots,boolean relief){
        var check=drinkingCheck(id,inv,slots,relief);if(check!=Trade.BOUGHT)return check;
        if(relief){if(!InventoryOps.exchange(inv,slots,new ItemStack[]{},reliefPack()))return Trade.FULL;if(!hydration.relief(id,activeTicks/DAY))throw new IllegalStateException("Relief changed");rations--;}
        else{var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.FILTERED_WATER.get(),1);if(plan==null)return Trade.FULL;InventoryOps.apply(inv,plan);balances.put(id,credits(id)-WATER_PRICE);foodBudget+=WATER_PRICE;receipt(id,LinkReceipts.Kind.FOOD_BUY,WATER_PRICE,"Agua potable");}
        if(!agriculture.takeDrink())throw new IllegalStateException("Water stock changed");setDirty();return Trade.BOUGHT;
    }
    void payFilterSupplier(UUID id,int pay,boolean original){if(pay<=0||credits(id)>Integer.MAX_VALUE-pay)throw new IllegalStateException("Utility settlement invalid");balances.put(id,credits(id)+pay);if(original)awardProfession(id,Profession.TRADER,8,3);receipt(id,LinkReceipts.Kind.UTILITY_SUPPLY,pay,"Medio filtrante U02 · sustrato T3");setDirty();}
    void payWaterTreatment(UUID id,int fee){if(fee<=0||credits(id)<fee)throw new IllegalStateException("Water charge invalid");balances.put(id,credits(id)-fee);receipt(id,LinkReceipts.Kind.WATER_TREATMENT,fee,"Tratamiento U02");setDirty();}
    int credits(UUID id){return balances.getOrDefault(id,0);}
    int scrap(){return scrap;} int electronics(){return electronics;} int budget(){return budget;}
    UUID owner(){return owner;}
    boolean available(){return owner==null&&budget-reservedDeliveryBudget()>=supplyPay()&&(scrap<6||electronics<3)&&scrap+carrierScrap+reservedCoreDeliveryUnits()+3<=12&&electronics+carrierElectronics+1<=6;}
    Result supplyAcceptCheck(UUID player){
        if(player==null)return Result.NO_DEMAND;
        if(owner!=null)return Result.BUSY;
        // A published offer is a reserved commitment, not a fresh demand calculation.
        if(mapBound){
            if(!canAcceptJob(player,supplyPriority)||!workHours()||!published()||budget-reservedDeliveryBudget()<supplyPay()||scrap+carrierScrap+reservedCoreDeliveryUnits()+3>12||electronics+carrierElectronics+1>6)return Result.NO_DEMAND;
        }else if(!available())return Result.NO_DEMAND;
        return Result.ACCEPTED;
    }
    Result accept(UUID player){
        var quote=supplyAcceptCheck(player);if(quote!=Result.ACCEPTED)return quote;
        owner=player;supplyContractId=UUID.randomUUID();supplyDeadline=mapBound?Math.addExact(activeTicks,DAY):0;offerUntil=0;supplyOfferId=null;contractTicks=0;setDirty();return Result.ACCEPTED;
    }
    Result cancel(UUID player){
        if(!player.equals(owner))return Result.NO_CONTRACT;
        var issuer=mapBound&&!supplyPriority?CivilOutcomes.Kind.SUPPLY_WORKSHOP:CivilOutcomes.Kind.SUPPLY;
        releaseSupply();civilOutcome(player,issuer,CivilOutcomes.Reason.CANCELLED,0);setDirty();return Result.CANCELLED;
    }
    Result supplyDeliveryCheck(UUID player,Container inv,int slots){
        if(player==null||!player.equals(owner))return Result.NO_CONTRACT;
        if(budget-reservedDeliveryBudget()<supplyPay()||scrap+carrierScrap+reservedCoreDeliveryUnits()+3>12||electronics+carrierElectronics+1>6||credits(player)>Integer.MAX_VALUE-supplyPay())return Result.NO_DEMAND;
        if(inv==null||slots<1||slots>inv.getContainerSize()||InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get())<3||InventoryOps.count(inv,slots,WorkshopContent.ELECTRONICS.get())<1)return Result.INSUFFICIENT;
        return Result.DELIVERED;
    }
    Result deliver(UUID player,Container inv,int slots){
        var quote=supplyDeliveryCheck(player,inv,slots);if(quote!=Result.DELIVERED)return quote;
        int pay=supplyPay();int balance=Math.addExact(credits(player),pay);
        boolean urgent=supplyPriority;int nextTrust=Math.addExact(trust(player),urgent?5:0);
        if(!InventoryOps.takeDelivery(inv,slots))return Result.INSUFFICIENT;
        // Single server-thread operation. Repeated clicks cannot settle the same contract.
        scrap+=3;electronics++;budget-=pay;balances.put(player,balance);trust.put(player,nextTrust);releaseSupply();awardProfession(player,Profession.LOGISTICS,12,urgent?2:1);settleJob(player,urgent,urgent?150:70,urgent?2:1,WelcomeContract.Path.LOGISTICS);receipt(player,mapBound&&!urgent?LinkReceipts.Kind.SUPPLY_WORKSHOP:LinkReceipts.Kind.SUPPLY,pay);story.contribute(this,player,DistrictStory.Work.DELIVER);setDirty();
        return Result.DELIVERED;
    }
    /** Sell one selected material at the GDD buy price. Separate finite inventory and funds. */
    private static String marketDetail(Item item){return item==WorkshopContent.SCRAP.get()?"Chatarra":item==WorkshopContent.ELECTRONICS.get()?"Electrónica":item==WorkshopContent.RATION.get()?"Ración":"Kit de reparación";}
    static int sellPrice(Item item){return item==WorkshopContent.SCRAP.get()?6:item==WorkshopContent.ELECTRONICS.get()?18:item==WorkshopContent.REPAIR_KIT.get()?32:0;}
    static int buyPrice(Item item){return item==WorkshopContent.SCRAP.get()?10:item==WorkshopContent.ELECTRONICS.get()?28:item==WorkshopContent.REPAIR_KIT.get()?55:0;}
    static final int RATION_BUY=5,RATION_SELL=2;
    int tradeStock(Item item){
        if(item==WorkshopContent.SCRAP.get())return Math.max(0,merchantScrap-reservedMerchantScrap());
        if(item==WorkshopContent.ELECTRONICS.get())return merchantElectronics;
        if(item==WorkshopContent.REPAIR_KIT.get())return merchantKits;
        if(item==WorkshopContent.RATION.get())return rations;
        return 0;
    }
    int tradeRoom(Item item){
        if(item==WorkshopContent.SCRAP.get())return Math.max(0,30-merchantScrap-transitMerchantScrap());
        if(item==WorkshopContent.ELECTRONICS.get())return 15-merchantElectronics;
        if(item==WorkshopContent.REPAIR_KIT.get())return 10-merchantKits;
        if(item==WorkshopContent.RATION.get())return FOOD_CAP-rations-(kitchenJob==null||kitchenJob.recipe()!=MenuFood.HOTDOG?0:kitchenJob.quantity());
        return 0;
    }
    /** Shared quote and settlement. No client price, no partial batch and no professional XP. */
    private final MaterialLots materialLots=new MaterialLots();
    int lotStock(int key){return materialLots.count(key);}
    Trade lotCheck(UUID player,Container inv,int slots,int key){if(!MaterialLots.valid(key))return Trade.INVALID;if(lotStock(key)==0)return Trade.NO_STOCK;int price=MaterialLots.price(key);if(credits(player)<price||merchantBudget>Integer.MAX_VALUE-price)return Trade.NO_FUNDS;return InventoryOps.planAdd(inv,slots,ResourceQuality.retail(MaterialLots.item(key),1,MaterialLots.grade(key),MaterialLots.tier(key)),1)==null?Trade.FULL:Trade.BOUGHT;}
    Trade buyLot(UUID player,Container inv,int slots,int key){var check=lotCheck(player,inv,slots,key);if(check!=Trade.BOUGHT)return check;int price=MaterialLots.price(key);var plan=InventoryOps.planAdd(inv,slots,ResourceQuality.retail(MaterialLots.item(key),1,MaterialLots.grade(key),MaterialLots.tier(key)),1);if(plan==null)return Trade.FULL;InventoryOps.apply(inv,plan);materialLots.take(key);merchantBudget+=price;balances.put(player,credits(player)-price);receipt(player,LinkReceipts.Kind.RETAIL_BUY,price,MaterialLots.label(key));setDirty();return Trade.BOUGHT;}
    Trade tradeCheck(UUID player,Container inv,int slots,Item item,boolean buy,int quantity){
        if(player==null||inv==null||slots<1||slots>inv.getContainerSize()||!TradeBatch.validQuantity(quantity))return Trade.INVALID;
        boolean food=item==WorkshopContent.RATION.get();
        int unit=food?(buy?RATION_BUY:RATION_SELL):(buy?buyPrice(item):sellPrice(item));
        if(unit<=0||!buy&&MetroCrime.selectedStolen(inv,slots,item,quantity))return Trade.INVALID;
        int amount=buy?unit*quantity:ResourceQuality.quote(inv,slots,item,quantity,unit),treasury=food?foodBudget:merchantBudget;
        if(buy){
            if(tradeStock(item)<quantity)return Trade.NO_STOCK;
            if(credits(player)<amount||treasury>Integer.MAX_VALUE-amount-(food?foodEscrow():0))return Trade.NO_FUNDS;
            if(InventoryOps.planAdd(inv,slots,item,quantity)==null)return Trade.FULL;
            return Trade.BOUGHT;
        }
        if(MaterialLots.supports(item)){var lots=MaterialLots.select(inv,slots,item,quantity);if(lots==null)return Trade.NO_STOCK;if(!materialLots.canReceive(lots,MaterialLots.base(item),tradeRoom(item)))return Trade.FULL;}else if(tradeRoom(item)<quantity)return Trade.FULL;
        if(treasury<amount||credits(player)>Integer.MAX_VALUE-amount)return Trade.NO_FUNDS;
        if(InventoryOps.count(inv,slots,item)<quantity)return Trade.NO_STOCK;
        return Trade.SOLD;
    }
    Trade trade(UUID player,Container inv,int slots,Item item,boolean buy,int quantity){
        Trade check=tradeCheck(player,inv,slots,item,buy,quantity);
        if(check!=Trade.BOUGHT&&check!=Trade.SOLD)return check;
        boolean food=item==WorkshopContent.RATION.get();
        int unit=food?(buy?RATION_BUY:RATION_SELL):(buy?buyPrice(item):sellPrice(item));int amount=buy?unit*quantity:ResourceQuality.quote(inv,slots,item,quantity,unit);
        int harvested=buy?0:ResourceQuality.harvestedUnits(inv,slots,item,quantity);var lots=!buy&&MaterialLots.supports(item)?MaterialLots.select(inv,slots,item,quantity):null;
        if(buy){
            var plan=InventoryOps.planAdd(inv,slots,item,quantity);
            if(plan==null)return Trade.FULL;
            InventoryOps.apply(inv,plan);
        }else{InventoryOps.take(inv,slots,item,quantity);inv.setChanged();}
        int delta=buy?-quantity:lots==null?quantity:lots[MaterialLots.base(item)];if(lots!=null)materialLots.receive(lots);
        if(food)rations+=delta;
        else if(item==WorkshopContent.SCRAP.get())merchantScrap+=delta;
        else if(item==WorkshopContent.ELECTRONICS.get())merchantElectronics+=delta;
        else merchantKits+=delta;
        if(food)foodBudget+=buy?amount:-amount;else merchantBudget+=buy?amount:-amount;
        balances.put(player,credits(player)+(buy?-amount:amount));
        var kind=food?(buy?LinkReceipts.Kind.FOOD_BUY:LinkReceipts.Kind.FOOD_SELL):(buy?LinkReceipts.Kind.RETAIL_BUY:LinkReceipts.Kind.RETAIL_SELL);
        receipt(player,kind,amount,marketDetail(item)+(quantity==1?"":" ×"+quantity));if(harvested>0){awardProfession(player,Profession.TRADER,Math.min(10,harvested*3),1);story.contribute(this,player,DistrictStory.Work.TRADE);}
        setDirty();return check;
    }
    /** Actual public need, including competing reservations and the existing treasury. */
    boolean metroTheft(UUID id,Container inv,int slots,MetroCrime.Site site,boolean witnessed){
        if(!metroEnabled||!alphaOpened||!welcomeEnabled(id)||phase()!=3||affinity.member(id)==FactionAffinity.Faction.MILITECH||metroCustody.active(site,false,activeTicks)||metroIncidents.active(site,activeTicks)||!metroCrime.available(id,site,activeTicks/DAY))return false;
        var item=site.item();int quantity=site.quantity;
        boolean local=site!=MetroCrime.Site.CALDERAS;
        if((local?metroResidues.raidStock(site):metroMeals.stock(MetroMeals.Route.CALDERAS))<quantity)return false;
        var key=UUID.randomUUID();var plan=InventoryOps.planAdd(inv,slots,MetroIncidents.tagged(site,key,quantity),quantity);if(plan==null)return false;
        if(!metroCrime.take(id,site,activeTicks/DAY))return false;
        InventoryOps.apply(inv,plan);
        if(local){if(!metroResidues.raid(site,quantity))throw new IllegalStateException("Regional raid stock changed");}
        else if(!metroMeals.consume(MetroMeals.Route.CALDERAS,quantity))throw new IllegalStateException("Calderas raid stock changed");
        metroIncidents.record(site,key,id,activeTicks,quantity,false,witnessed);
        // Stolen goods are explicitly marked; no extraction XP or fabricated money.
        security.recordTheft(id,activeTicks,witnessed);factionPenalty(id,FactionAffinity.Faction.MILITECH,witnessed?12:8);setDirty();return true;
    }
    // Full package funding leaves existing delivery/supply reservations and essential cash intact.
    boolean canFundWorks(UUID id,int amount,int immediate){
        return metroEnabled&&id!=null&&amount>=immediate&&immediate>0&&credits(id)<=Integer.MAX_VALUE-immediate
            &&amount==MetroCollective.PACKAGE_COST&&metroCollective.capital()>=amount;
    }
    void fundWorks(UUID id,int amount,int immediate){
        if(!canFundWorks(id,amount,immediate))throw new IllegalStateException("Project funding changed");
        if(!metroCollective.spend(amount))throw new IllegalStateException("Capital debit failed");payWorks(id,immediate,Profession.RECOVERY,35,95);
    }
    boolean donateWorks(UUID id,int amount){
        if(!metroEnabled||!story.frontierOpen()||!DistrictStory.eligible(this,id)||amount!=MetroCollective.DONATION||credits(id)<amount||!metroCollective.acceptDonation(amount))return false;
        balances.put(id,credits(id)-amount);receipt(id,LinkReceipts.Kind.WORKS_DONATION,amount,"Aporte voluntario de capital");setDirty();return true;
    }
    /** An arrived worker eats prepaid ordinary stock first; special meals require employer reimbursement. */
    boolean serveRegionalEmployee(MetroMeals.Break diner){
        if(!metroEnabled||!workHours()||diner==null||metroMeals.due(diner.employee,activeTicks)!=diner)return false;
        boolean observed=metroMeals.observe(diner,activeTicks);
        int cost=metroMeals.stock(diner.route)>0?0:MetroMeals.specialty(diner.route).purchase;
        if(cost>0&&(metroMeals.specialtyStock(diner.route)==0||budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-160<cost||foodBudget>Integer.MAX_VALUE-cost-foodEscrow())){
            if(observed)setDirty();return false;
        }
        if(!metroMeals.serve(diner,activeTicks)){if(observed)setDirty();return false;}
        budget-=cost;foodBudget+=cost;setDirty();return true;
    }
    boolean mealShipmentOffer(UUID id,MetroMeals.Route route){
        if(id==null||route==null||!metroEnabled||!welcomeEnabled(id)||!workHours()||!specialist(id,Profession.LOGISTICS)||!canAcceptJob(id,false)||deliveryLimit(id)<MetroMeals.PACK)return false;
        var shipment=metroMeals.shipment(route);
        if(shipment!=null)return shipment.owner()==null;
        int cost=MetroMeals.PACK*MetroMeals.WHOLESALE+route.wage;
        return metroMeals.needs(route)&&rations-MetroMeals.PACK>=Math.max(12,residentRationReserve()+6)&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-160>=cost&&foodBudget<=Integer.MAX_VALUE-MetroMeals.PACK*MetroMeals.WHOLESALE-foodEscrow();
    }
    boolean pickupMealShipment(UUID id,MetroMeals.Route route){
        if(!mealShipmentOffer(id,route))return false;
        if(metroMeals.shipment(route)==null){
            int cost=MetroMeals.PACK*MetroMeals.WHOLESALE+route.wage;
            if(!metroMeals.procure(route))return false;
            rations-=MetroMeals.PACK;foodBudget+=MetroMeals.PACK*MetroMeals.WHOLESALE;budget-=cost;
        }
        if(!metroMeals.pickup(route,id,activeTicks))return false;
        setDirty();return true;
    }
    boolean deliverMealShipment(UUID id,MetroMeals.Route route){
        if(route==null||!metroEnabled||!welcomeEnabled(id)||!workHours()||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,route.wage)||!metroMeals.deliver(route,id,activeTicks))return false;
        balances.put(id,credits(id)+route.wage);awardProfession(id,Profession.LOGISTICS,15,1);settleJob(id,false,65,1);
        receipt(id,LinkReceipts.Kind.MEAL_FREIGHT,route.wage,route.label);setDirty();return true;
    }
    boolean returnMealShipment(UUID id){if(!metroEnabled||!metroMeals.release(id))return false;setDirty();return true;}
    Trade buyRegionalMeal(UUID id,Container inv,int slots,MetroMeals.Route route){
        if(route==null||!metroEnabled||!welcomeEnabled(id)||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(metroMeals.stock(route)<=0)return Trade.NO_STOCK;
        if(credits(id)<RATION_BUY||budget>Integer.MAX_VALUE-RATION_BUY-10000)return Trade.NO_FUNDS;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.RATION.get(),1);if(plan==null)return Trade.FULL;
        if(!metroMeals.consume(route))return Trade.NO_STOCK;
        InventoryOps.apply(inv,plan);budget+=RATION_BUY;balances.put(id,credits(id)-RATION_BUY);receipt(id,LinkReceipts.Kind.FOOD_BUY,RATION_BUY,route.label);setDirty();return Trade.BOUGHT;
    }
    int regionalSpecialtyOffer(UUID id,Container inv,int slots,int selected,MetroMeals.Route route){
        if(route==null||!playerMarketEligible(id)||!specialist(id,Profession.COOK)||inv==null||slots<1||slots>inv.getContainerSize()||selected<0||selected>=DistrictInventory.usable(inv,slots))return 0;
        var spec=MetroMeals.specialty(route);var stack=inv.getItem(selected);
        // Stock is canonical by SKU; do not strip custom components or stolen provenance.
        if(stack.isEmpty()||!ItemStack.isSameItemSameComponents(stack,new ItemStack(spec.item()))||MetroCrime.stolen(stack)||metroMeals.specialtyStock(route)>=MetroMeals.SPECIAL_CAP||foodBudget<MetroMeals.SPECIAL_RESERVE+spec.purchase||!canPayWorks(id,spec.purchase))return 0;
        return spec.purchase;
    }
    boolean sellRegionalSpecialty(UUID id,Container inv,int slots,int selected,MetroMeals.Route route){
        int pay=regionalSpecialtyOffer(id,inv,slots,selected,route);if(pay==0)return false;
        var rest=inv.getItem(selected).copy();rest.shrink(1);
        if(!metroMeals.stockSpecialty(route))return false;
        inv.setItem(selected,rest.isEmpty()?ItemStack.EMPTY:rest);inv.setChanged();
        foodBudget-=pay;balances.put(id,credits(id)+pay);
        receipt(id,LinkReceipts.Kind.FOOD_SELL,pay,route.label+" · "+MetroMeals.specialty(route).label);setDirty();return true;
    }
    Trade regionalSpecialtyCheck(UUID id,Container inv,int slots,MetroMeals.Route route){
        if(route==null||!metroEnabled||!welcomeEnabled(id)||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        var spec=MetroMeals.specialty(route);
        if(metroMeals.specialtyStock(route)==0)return Trade.NO_STOCK;
        if(credits(id)<spec.retail||foodBudget>Integer.MAX_VALUE-spec.retail-foodEscrow())return Trade.NO_FUNDS;
        return InventoryOps.planAdd(inv,slots,spec.item(),1)==null?Trade.FULL:Trade.BOUGHT;
    }
    Trade buyRegionalSpecialty(UUID id,Container inv,int slots,MetroMeals.Route route){
        var check=regionalSpecialtyCheck(id,inv,slots,route);if(check!=Trade.BOUGHT)return check;
        var spec=MetroMeals.specialty(route);var plan=InventoryOps.planAdd(inv,slots,spec.item(),1);
        if(plan==null)return Trade.FULL;if(!metroMeals.consumeSpecialty(route))return Trade.NO_STOCK;
        InventoryOps.apply(inv,plan);foodBudget+=spec.retail;balances.put(id,credits(id)-spec.retail);
        receipt(id,LinkReceipts.Kind.FOOD_BUY,spec.retail,route.label+" · "+spec.label);setDirty();return Trade.BOUGHT;
    }
    boolean signWalkway(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!MetroWalkway.localHome(home(id))||!metroWalkway.sign(id))return false;
        setDirty();return true;
    }
    boolean walkwayRepairable(UUID id,Container inv,int slots,int section){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.MECHANIC)&&profession(id,Profession.MECHANIC).level()>=2&&canAcceptJob(id,false)&&metroWalkway.requested()&&!metroWalkway.open()&&metroWalkway.completed()==section&&housingFunds>=MetroWalkway.RESERVE+MetroWalkway.PAY&&canPayWorks(id,MetroWalkway.PAY)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get())},new ItemStack[0])!=null;
    }
    boolean repairWalkway(UUID id,Container inv,int slots,int section){
        if(!walkwayRepairable(id,inv,slots,section))return false;
        var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get())},new ItemStack[0]);
        if(plan==null||!metroWalkway.repair(section,id))return false;
        InventoryOps.apply(inv,plan);housingFunds-=MetroWalkway.PAY;balances.put(id,credits(id)+MetroWalkway.PAY);awardProfession(id,Profession.MECHANIC,20,2);settleJob(id,false,85,2);receipt(id,LinkReceipts.Kind.WALKWAY_REPAIR,MetroWalkway.PAY,"Tramo vecinal "+(section+1));setDirty();return true;
    }
    boolean customsInstallable(UUID id,Container inv,int slots){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.MECHANIC)&&profession(id,Profession.MECHANIC).level()>=2&&canAcceptJob(id,false)&&metroCustoms.surveyed()&&!metroCustoms.open()&&canPayWorks(id,MetroCustoms.INSTALL_PAY)&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroCustoms.RESERVE>=MetroCustoms.INSTALL_PAY&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0])!=null;
    }
    boolean installCustoms(UUID id,Container inv,int slots){
        if(!customsInstallable(id,inv,slots))return false;
        var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0]);
        if(plan==null||!metroCustoms.install(id))return false;
        InventoryOps.apply(inv,plan);budget-=MetroCustoms.INSTALL_PAY;balances.put(id,credits(id)+MetroCustoms.INSTALL_PAY);awardProfession(id,Profession.MECHANIC,35,2);settleJob(id,false,120,2);receipt(id,LinkReceipts.Kind.CUSTOMS_INSTALL,MetroCustoms.INSTALL_PAY,"Depósito rehabilitado");setDirty();return true;
    }
    boolean customsDemand(){
        var lot=metroRecovery.shipment(MetroRecovery.Route.DOCK);
        return metroEnabled&&metroCustoms.open()&&!metroCustoms.cleared()&&lot!=null&&lot.owner()==null&&merchantBudget>=MetroRecovery.COMMERCIAL_RESERVE+MetroCustoms.AUDIT_PAY;
    }
    boolean customsAuditOffer(UUID id){
        return customsDemand()&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.TRADER)&&canAcceptJob(id,false)&&!security.flagged(id,activeTicks)&&affinity.score(id,FactionAffinity.Faction.MILITECH)>=0&&canPayWorks(id,MetroCustoms.AUDIT_PAY);
    }
    boolean auditCustoms(UUID id){
        if(!customsAuditOffer(id)||!metroCustoms.audit(id))return false;
        merchantBudget-=MetroCustoms.AUDIT_PAY;balances.put(id,credits(id)+MetroCustoms.AUDIT_PAY);awardProfession(id,Profession.TRADER,12,1);settleJob(id,false,65,1);factionAward(id,FactionAffinity.Faction.MILITECH,3);receipt(id,LinkReceipts.Kind.CUSTOMS_AUDIT,MetroCustoms.AUDIT_PAY,"Consignación T2 liberada");setDirty();return true;
    }
    boolean raidCustoms(UUID id,Container inv,int slots,boolean witnessed){
        var route=MetroRecovery.Route.DOCK;var lot=metroRecovery.shipment(route);
        if(!metroEnabled||!alphaOpened||!welcomeEnabled(id)||!metroCustoms.open()||phase()!=3||affinity.member(id)==FactionAffinity.Faction.MILITECH||metroCustody.active(MetroCrime.Site.PUERTO,true,activeTicks)||lot==null||lot.owner()!=null||lot.quantity()<=2||metroIncidents.active(MetroCrime.Site.PUERTO,activeTicks)||!metroCrime.available(id,MetroCrime.Site.PUERTO,activeTicks/DAY)||merchantBudget>Integer.MAX_VALUE-2)return false;
        var key=UUID.randomUUID();var plan=InventoryOps.planAdd(inv,slots,MetroIncidents.tagged(MetroCrime.Site.PUERTO,key,1),1);if(plan==null)return false;
        if(!metroCrime.take(id,MetroCrime.Site.PUERTO,activeTicks/DAY)||!metroRecovery.raidBonded())throw new IllegalStateException("Bonded cargo changed");
        InventoryOps.apply(inv,plan);merchantBudget+=2;metroIncidents.record(MetroCrime.Site.PUERTO,key,id,activeTicks,1,true,witnessed);security.recordTheft(id,activeTicks,witnessed);factionPenalty(id,FactionAffinity.Faction.MILITECH,witnessed?12:8);setDirty();return true;
    }
    boolean licenseOffer(UUID id,DangerZones.Zone z){
        if(!MetroLicenses.qualified(this,id,z)||!(z==DangerZones.Zone.YARD?salvageHours():chemicalHours())||affinity.score(id,MetroLicenses.faction(z))>=FactionAffinity.ALLY||
            metroLicenses.active(id,z,activeTicks)||credits(id)<MetroLicenses.PRICE)return false;
        if(z==DangerZones.Zone.DEEP&&DangerZones.meritAllowed(DistrictTalents.level(this,id),maraJobs(id)))return false;
        return z==DangerZones.Zone.YARD?salvageFunds<=Integer.MAX_VALUE-MetroLicenses.PRICE:chemicalFunds<=Integer.MAX_VALUE-MetroLicenses.PRICE-chemicalEscrow();
    }
    boolean buyLicense(UUID id,DangerZones.Zone z){
        if(!licenseOffer(id,z)||!metroLicenses.issue(id,z,activeTicks))return false;
        balances.put(id,credits(id)-MetroLicenses.PRICE);
        if(z==DangerZones.Zone.YARD)salvageFunds+=MetroLicenses.PRICE;else chemicalFunds+=MetroLicenses.PRICE;
        receipt(id,LinkReceipts.Kind.FACTION_LICENSE,MetroLicenses.PRICE,z==DangerZones.Zone.YARD?"Permiso S03 · Chatarreros":"Permiso Q03 · Quimiobarones");setDirty();return true;
    }
    boolean custodyEligible(UUID id,MetroCrime.Site site){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||site==null||affinity.score(id,FactionAffinity.Faction.MILITECH)<FactionAffinity.KNOWN||security.flagged(id,activeTicks)||combat.contract(id,activeTicks)!=null)return false;
        var member=affinity.member(id);if(member!=null&&member!=FactionAffinity.Faction.MILITECH)return false;
        var loss=metroIncidents.get(site);
        return loss!=null&&!id.equals(loss.offender())&&metroCustody.eligible(site,loss,activeTicks);
    }
    int custodyMaterialSlot(UUID id,Container inv,int slots,MetroCrime.Site site){
        if(!custodyEligible(id,site)||inv==null||slots<1||slots>inv.getContainerSize())return -1;
        for(int i=0;i<DistrictInventory.usable(inv,slots);i++){
            var s=inv.getItem(i);
            if(s.is(WorkshopContent.SCRAP.get())&&ResourceQuality.harvested(s)&&ResourceQuality.tier(s)==1&&ResourceQuality.grade(s)==ResourceQuality.STANDARD&&!MetroCrime.stolen(s))return i;
        }
        return -1;
    }
    boolean reinforceCustody(UUID id,Container inv,int slots,MetroCrime.Site site){
        int i=custodyMaterialSlot(id,inv,slots,site);if(i<0)return false;
        var rest=inv.getItem(i).copy();rest.shrink(1);
        if(!metroCustody.seal(site,metroIncidents.get(site),activeTicks))return false;
        inv.setItem(i,rest.isEmpty()?ItemStack.EMPTY:rest);inv.setChanged();
        factionAward(id,FactionAffinity.Faction.MILITECH,MetroCustody.AFFINITY);setDirty();return true;
    }
    String custodyStatus(MetroCrime.Site site){return metroIncidents.status(site,activeTicks)+metroCustody.status(site,activeTicks);}
    int restitutionOffer(UUID id,Container inv,int slots,int selected,MetroCrime.Site site){
        if(!metroEnabled||!workHours()||!welcomeEnabled(id)||site==null||inv==null||slots<1||slots>inv.getContainerSize()||selected<0||selected>=DistrictInventory.usable(inv,slots))return 0;
        var loss=metroIncidents.get(site);int n=metroIncidents.returnable(site,inv.getItem(selected),activeTicks);if(n==0||loss==null)return 0;
        int room=loss.bonded()?metroRecovery.restitutionRoom():site==MetroCrime.Site.CALDERAS?metroMeals.restitutionRoom(MetroMeals.Route.CALDERAS):metroResidues.restitutionRoom(site);
        return Math.min(n,room);
    }
    boolean restitute(UUID id,Container inv,int slots,int selected,MetroCrime.Site site){
        int n=restitutionOffer(id,inv,slots,selected,site);if(n<=0)return false;
        var loss=metroIncidents.get(site);var rem=inv.getItem(selected).copy();rem.shrink(n);
        boolean deposited=loss.bonded()?metroRecovery.restitute(n):site==MetroCrime.Site.CALDERAS?metroMeals.restitute(MetroMeals.Route.CALDERAS,n):metroResidues.restitute(site,n);
        if(!deposited||!metroIncidents.restore(site,n,activeTicks))throw new IllegalStateException("Restitution changed during settlement");
        inv.setItem(selected,rem.isEmpty()?ItemStack.EMPTY:rem);inv.setChanged();
        // Voluntary restitution: no wage, XP, affinity or removal of the offender's security record.
        setDirty();return true;
    }
    int replacementOffer(UUID id,Container inv,int slots,int selected,MetroCrime.Site site){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||site==null||inv==null||slots<1||slots>inv.getContainerSize()||selected<0||selected>=DistrictInventory.usable(inv,slots)||security.flagged(id,activeTicks)||affinity.score(id,FactionAffinity.Faction.MILITECH)<0||!canAcceptJob(id,false))return 0;
        var x=metroIncidents.get(site);if(x==null||!x.active(activeTicks)||id.equals(x.offender()))return 0;
        if(!specialist(id,site==MetroCrime.Site.CALDERAS?Profession.COOK:Profession.TRADER))return 0;
        var s=inv.getItem(selected);int n=x.remaining();if(s.getCount()<n||!MetroIncidents.legal(site,x,s))return 0;
        int room=x.bonded()?metroRecovery.restitutionRoom():site==MetroCrime.Site.CALDERAS?metroMeals.restitutionRoom(MetroMeals.Route.CALDERAS):metroResidues.restitutionRoom(site);
        int pay=n*MetroIncidents.unitPrice(site,x);
        return room>=n&&canPayWorks(id,pay)&&(site==MetroCrime.Site.CALDERAS?foodBudget>=20+pay:merchantBudget>=MetroRecovery.COMMERCIAL_RESERVE+pay)?pay:0;
    }
    boolean replaceIncident(UUID id,Container inv,int slots,int selected,MetroCrime.Site site){
        int pay=replacementOffer(id,inv,slots,selected,site);if(pay==0)return false;
        var x=metroIncidents.get(site);int n=x.remaining();var rem=inv.getItem(selected).copy();rem.shrink(n);
        boolean deposited=x.bonded()?metroRecovery.restitute(n):site==MetroCrime.Site.CALDERAS?metroMeals.restitute(MetroMeals.Route.CALDERAS,n):metroResidues.restitute(site,n);
        if(!deposited||!metroIncidents.replace(site,n,activeTicks))throw new IllegalStateException("Replacement changed during settlement");
        inv.setItem(selected,rem.isEmpty()?ItemStack.EMPTY:rem);inv.setChanged();
        if(site==MetroCrime.Site.CALDERAS)foodBudget-=pay;else merchantBudget-=pay;
        balances.put(id,credits(id)+pay);awardProfession(id,site==MetroCrime.Site.CALDERAS?Profession.COOK:Profession.TRADER,8,1);settleJob(id,false,40,1);
        receipt(id,LinkReceipts.Kind.INCIDENT_REPLACEMENT,pay,"Reposición "+MetroIncidents.label(site));setDirty();return true;
    }
    boolean neighborhoodWaterDemand(MetroNeighborhoodWater.Route r){
        if(r==null||!metroEnabled||!agriculture.enabled())return false;
        var lot=metroNeighborhoodWater.shipment(r);if(lot!=null)return lot.owner()==null;
        return metroNeighborhoodWater.needs(r)&&agriculture.drinkingStock()>=MetroNeighborhoodWater.CENTRAL_RESERVE+MetroNeighborhoodWater.PACK&&housingFunds>=MetroNeighborhoodWater.reserve(this)+r.cost()&&foodBudget<=Integer.MAX_VALUE-MetroNeighborhoodWater.PACK*MetroNeighborhoodWater.WHOLESALE-foodEscrow();
    }
    boolean neighborhoodWaterOffer(UUID id,MetroNeighborhoodWater.Route r){
        return workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.LOGISTICS)&&canAcceptJob(id,false)&&deliveryLimit(id)>=MetroNeighborhoodWater.PACK&&canPayWorks(id,r==null?0:r.wage)&&neighborhoodWaterDemand(r);
    }
    boolean pickupNeighborhoodWater(UUID id,MetroNeighborhoodWater.Route r){
        if(!neighborhoodWaterOffer(id,r))return false;
        if(metroNeighborhoodWater.shipment(r)==null){
            if(!metroNeighborhoodWater.prepare(r))return false;
            for(int i=0;i<MetroNeighborhoodWater.PACK;i++)if(!agriculture.takeDrink())throw new IllegalStateException("Neighborhood water reserve changed");
            housingFunds-=r.cost();foodBudget+=MetroNeighborhoodWater.PACK*MetroNeighborhoodWater.WHOLESALE;
        }
        if(!metroNeighborhoodWater.pickup(r,id,activeTicks))throw new IllegalStateException("Neighborhood custody changed");
        setDirty();return true;
    }
    boolean returnNeighborhoodWater(UUID id){if(!metroEnabled||!metroNeighborhoodWater.release(id))return false;setDirty();return true;}
    boolean deliverNeighborhoodWater(UUID id,MetroNeighborhoodWater.Route r){
        if(r==null||!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,r.wage)||!metroNeighborhoodWater.deliver(r,id,activeTicks))return false;
        balances.put(id,credits(id)+r.wage);awardProfession(id,Profession.LOGISTICS,12,1);settleJob(id,false,50,1);
        receipt(id,LinkReceipts.Kind.NEIGHBORHOOD_WATER,r.wage,r.label+" · dos botellas entregadas");setDirty();return true;
    }
    Trade neighborhoodWaterCheck(UUID id,Container inv,int slots,MetroNeighborhoodWater.Route r){
        if(r==null||!metroEnabled||!workHours()||!welcomeEnabled(id)||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(metroNeighborhoodWater.stock(r)==0)return Trade.NO_STOCK;
        if(credits(id)<MetroNeighborhoodWater.PRICE||housingFunds>Integer.MAX_VALUE-MetroNeighborhoodWater.PRICE)return Trade.NO_FUNDS;
        return InventoryOps.planAdd(inv,slots,WorkshopContent.FILTERED_WATER.get(),1)==null?Trade.FULL:Trade.BOUGHT;
    }
    Trade buyNeighborhoodWater(UUID id,Container inv,int slots,MetroNeighborhoodWater.Route r){
        var check=neighborhoodWaterCheck(id,inv,slots,r);if(check!=Trade.BOUGHT)return check;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.FILTERED_WATER.get(),1);
        if(plan==null||!metroNeighborhoodWater.consume(r))return Trade.NO_STOCK;
        InventoryOps.apply(inv,plan);balances.put(id,credits(id)-MetroNeighborhoodWater.PRICE);housingFunds+=MetroNeighborhoodWater.PRICE;
        receipt(id,LinkReceipts.Kind.NEIGHBORHOOD_BUY,MetroNeighborhoodWater.PRICE,r.label+" · agua potable");setDirty();return Trade.BOUGHT;
    }
    boolean traumaFreightOffer(UUID id){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.LOGISTICS)&&canAcceptJob(id,false)&&deliveryLimit(id)>=MetroTrauma.PACK&&canPayWorks(id,MetroTrauma.FREIGHT_PAY)&&metroTrauma.available();
    }
    boolean pickupTrauma(UUID id){if(!traumaFreightOffer(id)||!metroTrauma.pickup(id,activeTicks))return false;setDirty();return true;}
    boolean inspectTrauma(UUID id){if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!metroTrauma.weigh(id,activeTicks))return false;setDirty();return true;}
    boolean returnTrauma(UUID id){if(!metroEnabled||!metroTrauma.release(id))return false;setDirty();return true;}
    boolean deliverTrauma(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroTrauma.FREIGHT_PAY)||!metroTrauma.deliver(id,activeTicks))return false;
        balances.put(id,credits(id)+MetroTrauma.FREIGHT_PAY);awardProfession(id,Profession.LOGISTICS,18,1);settleJob(id,false,65,1);receipt(id,LinkReceipts.Kind.TRAUMA_FREIGHT,MetroTrauma.FREIGHT_PAY,"Lote corporativo recibido");setDirty();return true;
    }
    boolean traumaPrepOffer(UUID id){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&clinicalQualified(id,"arm_r1")&&canAcceptJob(id,false)&&canPayWorks(id,MetroTrauma.PREP_PAY)&&metroTrauma.canPrepare();
    }
    boolean prepareTrauma(UUID id){
        if(!traumaPrepOffer(id)||!metroTrauma.prepare())return false;
        balances.put(id,credits(id)+MetroTrauma.PREP_PAY);awardProfession(id,Profession.RIPPERDOC,12,1);settleJob(id,false,50,1);receipt(id,LinkReceipts.Kind.TRAUMA_PREP,MetroTrauma.PREP_PAY,"Dos paquetes preparados");setDirty();return true;
    }
    boolean traumaPatientOffer(UUID id){
        return metroEnabled&&workHours()&&welcomeEnabled(id)&&credits(id)>=MetroTrauma.PRICE&&metroTrauma.canTreat(id,activeTicks);
    }
    boolean treatTrauma(UUID id){
        if(!traumaPatientOffer(id)||!metroTrauma.treat(id,activeTicks))return false;
        balances.put(id,credits(id)-MetroTrauma.PRICE);receipt(id,LinkReceipts.Kind.TRAUMA_PATIENT,MetroTrauma.PRICE,"Estabilización corporativa presencial");setDirty();return true;
    }
    boolean inspectTriage(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!clinicalQualified(id,"arm_r1")||!metroTriage.inspect(id))return false;
        setDirty();return true;
    }
    boolean triageInstallable(UUID id,Container inv,int slots){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.MECHANIC)&&profession(id,Profession.MECHANIC).level()>=2&&canAcceptJob(id,false)&&metroTriage.inspected()&&!metroTriage.open()&&canPayWorks(id,MetroTriage.INSTALL_PAY)&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroTriage.RESERVE>=MetroTriage.INSTALL_PAY&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0])!=null;
    }
    boolean installTriage(UUID id,Container inv,int slots){
        if(!triageInstallable(id,inv,slots))return false;var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0]);
        if(plan==null||!metroTriage.install(id))return false;
        InventoryOps.apply(inv,plan);budget-=MetroTriage.INSTALL_PAY;balances.put(id,credits(id)+MetroTriage.INSTALL_PAY);
        awardProfession(id,Profession.MECHANIC,35,2);settleJob(id,false,120,2);receipt(id,LinkReceipts.Kind.TRIAGE_INSTALL,MetroTriage.INSTALL_PAY,"Sala de Triaje rehabilitada");setDirty();return true;
    }
    boolean triageDemand(){return metroEnabled&&metroTriage.needs()&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroTriage.RESERVE>=MetroTriage.IMPORT_COST;}
    boolean triageFreightOffer(UUID id){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.LOGISTICS)&&canAcceptJob(id,false)&&deliveryLimit(id)>=MetroTriage.PACK&&(metroTriage.prepared()?metroTriage.carrier()==null:triageDemand());
    }
    boolean pickupTriage(UUID id){
        if(!triageFreightOffer(id))return false;
        if(!metroTriage.prepared()){if(!metroTriage.prepare())return false;budget-=MetroTriage.IMPORT_COST;}
        if(!metroTriage.pickup(id,activeTicks))throw new IllegalStateException("Triage custody changed");setDirty();return true;
    }
    boolean inspectTriageFreight(UUID id){if(!metroEnabled||!workHours()||!welcomeEnabled(id)||!metroTriage.weigh(id,activeTicks))return false;setDirty();return true;}
    boolean deliverTriage(UUID id){
        if(!metroEnabled||!workHours()||!welcomeEnabled(id)||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroTriage.FREIGHT_PAY)||!metroTriage.deliver(id,activeTicks))return false;
        balances.put(id,credits(id)+MetroTriage.FREIGHT_PAY);awardProfession(id,Profession.LOGISTICS,25,2);settleJob(id,false,90,2);receipt(id,LinkReceipts.Kind.TRIAGE_FREIGHT,MetroTriage.FREIGHT_PAY,"Cuatro suministros estériles recibidos");setDirty();return true;
    }
    boolean returnTriage(UUID id){if(!metroEnabled||!metroTriage.release(id))return false;setDirty();return true;}
    boolean triagePatientEligible(UUID patient){
        return patient!=null&&metroEnabled&&workHours()&&welcomeEnabled(patient)&&metroTriage.open()&&metroTriage.stock()>0&&credits(patient)>=MetroTriage.PRICE&&budget<=Integer.MAX_VALUE-(MetroTriage.PRICE-MetroTriage.MEDIC_PAY)-10000;
    }
    boolean triageTreatable(UUID operator,UUID patient){
        return operator!=null&&patient!=null&&!operator.equals(patient)&&triagePatientEligible(patient)&&DistrictStory.eligible(this,operator)&&clinicalQualified(operator,"arm_r1")&&canAcceptJob(operator,false)&&canPayWorks(operator,MetroTriage.MEDIC_PAY);
    }
    /** Called exclusively by the physical, consent-aware service after revalidating both players. */
    boolean treatTriage(UUID operator,UUID patient){
        if(!triageTreatable(operator,patient)||!metroTriage.consume())return false;
        balances.put(patient,credits(patient)-MetroTriage.PRICE);balances.put(operator,credits(operator)+MetroTriage.MEDIC_PAY);budget+=MetroTriage.PRICE-MetroTriage.MEDIC_PAY;
        awardProfession(operator,Profession.RIPPERDOC,12,1);settleJob(operator,false,65,1);receipt(patient,LinkReceipts.Kind.TRIAGE_PATIENT,MetroTriage.PRICE,"Atención de triaje");receipt(operator,LinkReceipts.Kind.TRIAGE_MEDIC,MetroTriage.MEDIC_PAY,"Atención de triaje realizada");setDirty();return true;
    }
    boolean inspectSubstation(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.RECOVERY)||profession(id,Profession.RECOVERY).level()<2||!metroSubstation.survey(id))return false;
        setDirty();return true;
    }
    private boolean substationFunds(UUID id,int cost,int pay){
        return canPayWorks(id,pay)&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroSubstation.RESERVE>=cost;
    }
    boolean supplySubstation(UUID id,Container inv,int slots){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.TRADER)||!canAcceptJob(id,false)||!metroSubstation.surveyed()||metroSubstation.supplied()||!substationFunds(id,MetroSubstation.PARTS_PAY,MetroSubstation.PARTS_PAY))return false;
        var plan=MetroSubstation.parts(inv,slots);if(plan==null||!metroSubstation.supply(id))return false;
        InventoryOps.apply(inv,plan);budget-=MetroSubstation.PARTS_PAY;balances.put(id,credits(id)+MetroSubstation.PARTS_PAY);
        awardProfession(id,Profession.TRADER,25,2);settleJob(id,false,100,2);receipt(id,LinkReceipts.Kind.SUBSTATION_PARTS,MetroSubstation.PARTS_PAY,"Calibradores y blindaje");setDirty();return true;
    }
    boolean substationInstallable(UUID id,Container inv,int slots){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.MECHANIC)&&profession(id,Profession.MECHANIC).level()>=2&&canAcceptJob(id,false)&&metroSubstation.supplied()&&!metroSubstation.open()&&substationFunds(id,MetroSubstation.INSTALL_PAY,MetroSubstation.INSTALL_PAY)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0])!=null;
    }
    boolean installSubstation(UUID id,Container inv,int slots){
        if(!substationInstallable(id,inv,slots))return false;var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0]);
        if(plan==null||!metroSubstation.install(id))return false;
        InventoryOps.apply(inv,plan);budget-=MetroSubstation.INSTALL_PAY;balances.put(id,credits(id)+MetroSubstation.INSTALL_PAY);
        awardProfession(id,Profession.MECHANIC,35,2);settleJob(id,false,120,2);receipt(id,LinkReceipts.Kind.SUBSTATION_INSTALL,MetroSubstation.INSTALL_PAY,"Subestación puesta en servicio");setDirty();return true;
    }
    boolean substationDemand(){return metroEnabled&&metroSubstation.operational()&&!metroSubstation.prepared()&&metroFoundry.electronics()<=3&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroSubstation.RESERVE>=MetroSubstation.SUPPLIER_PAY+MetroSubstation.FREIGHT_PAY;}
    boolean substationMaintenanceOffer(UUID id,Container inv,int slots){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.MECHANIC)&&profession(id,Profession.MECHANIC).level()>=2&&canAcceptJob(id,false)&&metroSubstation.open()&&!metroSubstation.operational()&&substationFunds(id,MetroSubstation.MAINTENANCE_PAY,MetroSubstation.MAINTENANCE_PAY)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get())},new ItemStack[0])!=null;
    }
    boolean maintainSubstation(UUID id,Container inv,int slots){
        if(!substationMaintenanceOffer(id,inv,slots))return false;var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get())},new ItemStack[0]);if(plan==null||!metroSubstation.maintain())return false;
        InventoryOps.apply(inv,plan);budget-=MetroSubstation.MAINTENANCE_PAY;balances.put(id,credits(id)+MetroSubstation.MAINTENANCE_PAY);awardProfession(id,Profession.MECHANIC,20,2);settleJob(id,false,90,2);receipt(id,LinkReceipts.Kind.SUBSTATION_MAINTENANCE,MetroSubstation.MAINTENANCE_PAY,"Calibración restaurada");setDirty();return true;
    }
    boolean substationLotOffer(UUID id,Container inv,int slots){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.TRADER)&&canAcceptJob(id,false)&&substationDemand()&&substationFunds(id,MetroSubstation.SUPPLIER_PAY+MetroSubstation.FREIGHT_PAY,MetroSubstation.SUPPLIER_PAY)&&MetroSubstation.lot(inv,slots)!=null;
    }
    boolean certifySubstationLot(UUID id,Container inv,int slots){
        if(!substationLotOffer(id,inv,slots))return false;var plan=MetroSubstation.lot(inv,slots);
        if(plan==null||!metroSubstation.prepare())return false;
        InventoryOps.apply(inv,plan);budget-=MetroSubstation.SUPPLIER_PAY+MetroSubstation.FREIGHT_PAY;balances.put(id,credits(id)+MetroSubstation.SUPPLIER_PAY);
        awardProfession(id,Profession.TRADER,15,1);settleJob(id,false,70,1);receipt(id,LinkReceipts.Kind.SUBSTATION_CERTIFY,MetroSubstation.SUPPLIER_PAY,"3 EL T1 certificados; flete reservado");setDirty();return true;
    }
    boolean substationFreightOffer(UUID id){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.LOGISTICS)&&canAcceptJob(id,false)&&deliveryLimit(id)>=MetroSubstation.PACK&&metroSubstation.prepared()&&metroSubstation.carrier()==null;
    }
    boolean pickupSubstation(UUID id){if(!substationFreightOffer(id)||!metroSubstation.pickup(id,activeTicks))return false;setDirty();return true;}
    boolean inspectSubstationFreight(UUID id){if(!metroEnabled||!workHours()||!welcomeEnabled(id)||!metroSubstation.inspect(id,activeTicks))return false;setDirty();return true;}
    boolean deliverSubstation(UUID id){
        if(!metroEnabled||!workHours()||!welcomeEnabled(id)||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroSubstation.FREIGHT_PAY)||metroFoundry.electronics()+MetroSubstation.PACK>MetroFoundry.EL_CAP||!metroSubstation.deliver(id,activeTicks))return false;
        metroFoundry.receive(0,MetroSubstation.PACK);balances.put(id,credits(id)+MetroSubstation.FREIGHT_PAY);awardProfession(id,Profession.LOGISTICS,25,2);settleJob(id,false,90,2);receipt(id,LinkReceipts.Kind.SUBSTATION_FREIGHT,MetroSubstation.FREIGHT_PAY,"3 EL recibidos en Fundición");setDirty();return true;
    }
    boolean returnSubstation(UUID id){if(!metroEnabled||!metroSubstation.release(id))return false;setDirty();return true;}
    boolean inspectSorting(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.RECOVERY)||profession(id,Profession.RECOVERY).level()<2||!metroSorting.survey(id))return false;
        setDirty();return true;
    }
    private boolean sortingFunds(UUID id,int amount){
        return canPayWorks(id,amount)&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroSorting.RESERVE>=amount;
    }
    boolean buySortingMaterials(UUID id,Container inv,int slots){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.TRADER)||!canAcceptJob(id,false)||!metroSorting.supplied()||metroSorting.purchased()||!sortingFunds(id,MetroSorting.MATERIAL_PAY))return false;
        var plan=MetroSorting.materials(inv,slots);if(plan==null||!metroSorting.purchase(id))return false;
        InventoryOps.apply(inv,plan);budget-=MetroSorting.MATERIAL_PAY;balances.put(id,credits(id)+MetroSorting.MATERIAL_PAY);
        awardProfession(id,Profession.TRADER,25,2);settleJob(id,false,100,2);receipt(id,LinkReceipts.Kind.SORTING_MATERIALS,MetroSorting.MATERIAL_PAY,"4 CH T2 + 2 EL T2 · inversión única");setDirty();return true;
    }
    boolean sortingInstallable(UUID id,Container inv,int slots){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.MECHANIC)&&profession(id,Profession.MECHANIC).level()>=2&&canAcceptJob(id,false)&&metroSorting.purchased()&&!metroSorting.open()&&sortingFunds(id,MetroSorting.INSTALL_PAY)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0])!=null;
    }
    boolean installSorting(UUID id,Container inv,int slots){
        if(!sortingInstallable(id,inv,slots))return false;
        var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get(),2)},new ItemStack[0]);
        if(plan==null||!metroSorting.install(id))return false;
        InventoryOps.apply(inv,plan);budget-=MetroSorting.INSTALL_PAY;balances.put(id,credits(id)+MetroSorting.INSTALL_PAY);
        awardProfession(id,Profession.MECHANIC,35,2);settleJob(id,false,120,2);receipt(id,LinkReceipts.Kind.SORTING_INSTALL,MetroSorting.INSTALL_PAY,"Dos kits instalados en Cámara de Clasificación");setDirty();return true;
    }
    boolean sortingProcessable(UUID id,Container inv,int slots,MetroSorting.Mode mode){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.RECOVERY)&&profession(id,Profession.RECOVERY).level()>=2&&ResourceAccess.recover(DistrictTalents.level(this,id),2)&&canAcceptJob(id,false)&&metroSorting.room(activeTicks)&&credits(id)>=MetroSorting.FEE&&budget<=Integer.MAX_VALUE-MetroSorting.FEE&&MetroSorting.processing(inv,slots,mode)!=null;
    }
    boolean processSorting(UUID id,Container inv,int slots,MetroSorting.Mode mode){
        if(!sortingProcessable(id,inv,slots,mode))return false;var plan=MetroSorting.processing(inv,slots,mode);
        if(plan==null||!metroSorting.process(activeTicks))return false;
        InventoryOps.apply(inv,plan);balances.put(id,credits(id)-MetroSorting.FEE);budget+=MetroSorting.FEE;
        awardProfession(id,Profession.RECOVERY,12,2);settleJob(id,false,55,2);receipt(id,LinkReceipts.Kind.SORTING_PROCESS,MetroSorting.FEE,mode.label());setDirty();return true;
    }
    boolean inspectGallery(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.RECOVERY)||!metroMicrozones.inspect(id))return false;
        setDirty();return true;
    }
    boolean galleryWaterOffer(UUID id){
        if(id==null||!metroEnabled||!metroMicrozones.open()||!agriculture.enabled()||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.LOGISTICS)||!canAcceptJob(id,false)||deliveryLimit(id)<MetroMicrozones.PACK)return false;
        if(metroMicrozones.prepared())return metroMicrozones.waterCarrier()==null;
        return metroMicrozones.needsWater()&&agriculture.drinkingStock()>=8&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-160>=MetroMicrozones.WAGE;
    }
    boolean pickupGalleryWater(UUID id){
        if(!galleryWaterOffer(id))return false;
        if(!metroMicrozones.prepared()){
            if(!metroMicrozones.prepare())return false;
            for(int i=0;i<MetroMicrozones.PACK;i++)if(!agriculture.takeDrink())throw new IllegalStateException("Water reserve changed");
            budget-=MetroMicrozones.WAGE;
        }
        if(!metroMicrozones.pickup(id,activeTicks))throw new IllegalStateException("Gallery custody changed");
        setDirty();return true;
    }
    boolean deliverGalleryWater(UUID id){
        if(!metroEnabled||!DistrictStory.eligible(this,id)||!workHours()||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroMicrozones.WAGE)||!metroMicrozones.deliver(id,activeTicks))return false;
        balances.put(id,credits(id)+MetroMicrozones.WAGE);awardProfession(id,Profession.LOGISTICS,12,1);settleJob(id,false,55,1);
        receipt(id,LinkReceipts.Kind.GALLERY_WATER,MetroMicrozones.WAGE,"Dos botellas de reserva");setDirty();return true;
    }
    boolean returnGalleryWater(UUID id){if(!metroEnabled||!metroMicrozones.release(id))return false;setDirty();return true;}
    Trade buyGalleryWater(UUID id,Container inv,int slots){
        if(!metroEnabled||!metroMicrozones.open()||!welcomeEnabled(id)||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(metroMicrozones.stock()==0)return Trade.NO_STOCK;
        if(credits(id)<WATER_PRICE||foodBudget>Integer.MAX_VALUE-WATER_PRICE-foodEscrow())return Trade.NO_FUNDS;
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.FILTERED_WATER.get(),1);if(plan==null)return Trade.FULL;
        if(!metroMicrozones.consume())return Trade.NO_STOCK;
        InventoryOps.apply(inv,plan);balances.put(id,credits(id)-WATER_PRICE);foodBudget+=WATER_PRICE;receipt(id,LinkReceipts.Kind.FOOD_BUY,WATER_PRICE,"Galería de Regulación");setDirty();return Trade.BOUGHT;
    }
    boolean pumpKitOffer(UUID id){
        if(id==null||!metroEnabled||!welcomeEnabled(id)||!agriculture.enabled()||!workHours()||!specialist(id,Profession.LOGISTICS)||!canAcceptJob(id,false)||deliveryLimit(id)<1)return false;
        if(metroKitFreight.prepared())return metroKitFreight.owner()==null;
        return metroKitFreight.needs(metroUtility)&&metroFoundry.kits()>=2&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroKitFreight.RESERVE>=MetroKitFreight.WAGE+MetroKitFreight.LABOR;
    }
    boolean pickupPumpKit(UUID id){
        if(!pumpKitOffer(id))return false;
        if(!metroKitFreight.prepared()){
            if(!metroKitFreight.prepare(metroUtility))return false;
            if(!metroFoundry.sellKit())throw new IllegalStateException("Foundry dispatch stock changed");
            budget-=MetroKitFreight.WAGE;
        }
        if(!metroKitFreight.pickup(id,activeTicks))throw new IllegalStateException("Pump custody changed");
        setDirty();return true;
    }
    boolean deliverPumpKit(UUID id){
        if(!metroEnabled||!welcomeEnabled(id)||!workHours()||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroKitFreight.WAGE)||!metroKitFreight.deliver(id,activeTicks))return false;
        metroMicrozones.supplied(id);balances.put(id,credits(id)+MetroKitFreight.WAGE);awardProfession(id,Profession.LOGISTICS,20,2);settleJob(id,false,85,2);
        receipt(id,LinkReceipts.Kind.PUMP_FREIGHT,MetroKitFreight.WAGE,"Reserva de bombeo");setDirty();return true;
    }
    boolean returnPumpKit(UUID id){if(!metroEnabled||!metroKitFreight.release(id))return false;setDirty();return true;}
    int foundryOffer(UUID id){
        if(!metroEnabled||!welcomeEnabled(id)||!workHours()||!specialist(id,Profession.MECHANIC)||!canAcceptJob(id,false)||metroFoundry.job()!=null)return 0;
        int cap=profession(id,Profession.MECHANIC).level()>=3?2:1;
        return Math.max(0,Math.min(cap,Math.min(metroFoundry.productionRoom(),(budget-reservedDeliveryBudget()-supplyPay()*reservedContract())/MetroFoundry.PAY)));
    }
    boolean acceptFoundry(UUID id,int quantity){
        if(quantity<1||quantity>foundryOffer(id)||!metroFoundry.reserve(id,quantity,activeTicks))return false;
        budget-=quantity*MetroFoundry.PAY;setDirty();return true;
    }
    boolean completeFoundry(UUID id,UUID order){
        var j=metroFoundry.job();
        if(j==null||!j.id().equals(order)||!j.owner().equals(id)||!metroEnabled||!welcomeEnabled(id)||!specialist(id,Profession.MECHANIC)||!workHours()||!daily(id).can(false)||!canPayWorks(id,j.pay())||!metroFoundry.complete(id,order,activeTicks))return false;
        metroResidues.manufactured(j.quantity());balances.put(id,credits(id)+j.pay());awardProfession(id,Profession.MECHANIC,20*j.quantity(),2);settleJob(id,false,95*j.quantity(),2,WelcomeContract.Path.TECHNICAL);
        receipt(id,LinkReceipts.Kind.FOUNDRY_PRODUCTION,j.pay(),j.quantity()+" kits fabricados");story.contribute(this,id,DistrictStory.Work.FABRICATE);setDirty();return true;
    }
    boolean cancelFoundry(UUID id){
        var j=metroFoundry.job();if(j==null||!j.owner().equals(id)||!metroFoundry.cancel(id))return false;
        budget=Math.addExact(budget,j.pay());setDirty();return true;
    }
    private void expireFoundry(){var j=metroFoundry.job();if(j!=null&&activeTicks>=j.deadline())cancelFoundry(j.owner());}
    boolean foundryExportOffer(UUID id){
        return metroEnabled&&workHours()&&DistrictStory.eligible(this,id)&&specialist(id,Profession.LOGISTICS)&&canAcceptJob(id,false)&&deliveryLimit(id)>=MetroExport.PACK&&canPayWorks(id,MetroExport.WAGE)&&budget<=Integer.MAX_VALUE-MetroExport.NET-10000&&metroExport.available(activeTicks)&&(metroExport.prepared()||metroExport.canPrepare(metroFoundry.kits(),activeTicks));
    }
    boolean pickupFoundryExport(UUID id){
        if(!foundryExportOffer(id))return false;
        if(!metroExport.prepared()){
            if(!metroExport.prepare(metroFoundry.kits(),activeTicks))return false;
            for(int k=0;k<MetroExport.PACK;k++)if(!metroFoundry.sellKit())throw new IllegalStateException("Export stock changed");
        }
        if(!metroExport.pickup(id,activeTicks))throw new IllegalStateException("Export custody changed");
        setDirty();return true;
    }
    boolean inspectFoundryExport(UUID id){if(!metroEnabled||!workHours()||!welcomeEnabled(id)||!metroExport.inspect(id,activeTicks))return false;setDirty();return true;}
    boolean deliverFoundryExport(UUID id){
        if(!metroEnabled||!workHours()||!DistrictStory.eligible(this,id)||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroExport.WAGE)||budget>Integer.MAX_VALUE-MetroExport.NET-10000||!metroExport.deliver(id,activeTicks))return false;
        budget+=MetroExport.NET;balances.put(id,credits(id)+MetroExport.WAGE);
        awardProfession(id,Profession.LOGISTICS,20,2);settleJob(id,false,80,2);
        receipt(id,LinkReceipts.Kind.FOUNDRY_EXPORT,MetroExport.WAGE,"2 kits exportados; comprador externo "+MetroExport.EXTERNAL_PRICE+" cr");setDirty();return true;
    }
    boolean returnFoundryExport(UUID id){if(!metroEnabled||!metroExport.release(id))return false;setDirty();return true;}
    int localFoundryOffer(UUID id,Container inv,int slots,int selected,MetroFoundry.Input input){
        if(input==null||!playerMarketEligible(id)||!specialist(id,Profession.TRADER)||inv==null||slots<1||slots>inv.getContainerSize()||selected<0||selected>=DistrictInventory.usable(inv,slots))return 0;
        // Preserve existing freight commitments and certified supply after the substation opens.
        int committed=input==MetroFoundry.Input.CH?metroFoundry.scrap()+reservedFoundryDeliveryUnits():metroFoundry.electronics()+metroSubstation.reserved();
        if(committed>=input.limit||input==MetroFoundry.Input.EL&&metroSubstation.open())return 0;
        if(budget-reservedDeliveryBudget()-supplyPay()*reservedContract()-MetroFoundry.LOCAL_RESERVE<input.pay||!canPayWorks(id,input.pay))return 0;
        var stack=inv.getItem(selected);
        return stack.is(input.item())&&ResourceQuality.harvested(stack)&&ResourceQuality.tier(stack)==1&&ResourceQuality.grade(stack)==ResourceQuality.STANDARD&&!MetroCrime.stolen(stack)?input.pay:0;
    }
    boolean sellLocalFoundryInput(UUID id,Container inv,int slots,int selected,MetroFoundry.Input input){
        int pay=localFoundryOffer(id,inv,slots,selected,input);if(pay<=0)return false;
        var rest=inv.getItem(selected).copy();rest.shrink(1);
        metroFoundry.receive(input==MetroFoundry.Input.CH?1:0,input==MetroFoundry.Input.EL?1:0);
        inv.setItem(selected,rest.isEmpty()?ItemStack.EMPTY:rest);inv.setChanged();
        budget-=pay;balances.put(id,credits(id)+pay);
        receipt(id,LinkReceipts.Kind.FOUNDRY_INPUT,pay,input.label+" · compra de contingencia");setDirty();return true;
    }
    Trade foundryKitCheck(UUID id,Container inv,int slots){
        if(!metroEnabled||!welcomeEnabled(id)||!workHours()||inv==null||slots<1||slots>inv.getContainerSize())return Trade.INVALID;
        if(metroFoundry.kits()==0)return Trade.NO_STOCK;
        int price=buyPrice(WorkshopContent.REPAIR_KIT.get());
        if(credits(id)<price||budget>Integer.MAX_VALUE-price-10000)return Trade.NO_FUNDS;
        return InventoryOps.planAdd(inv,slots,WorkshopContent.REPAIR_KIT.get(),1)==null?Trade.FULL:Trade.BOUGHT;
    }
    Trade buyFoundryKit(UUID id,Container inv,int slots){
        var check=foundryKitCheck(id,inv,slots);if(check!=Trade.BOUGHT)return check;
        int price=buyPrice(WorkshopContent.REPAIR_KIT.get());
        var plan=InventoryOps.planAdd(inv,slots,WorkshopContent.REPAIR_KIT.get(),1);if(plan==null)return Trade.FULL;
        if(!metroFoundry.sellKit())return Trade.NO_STOCK;
        InventoryOps.apply(inv,plan);budget+=price;balances.put(id,credits(id)-price);receipt(id,LinkReceipts.Kind.RETAIL_BUY,price,"Kit de Fundición");setDirty();return Trade.BOUGHT;
    }
    int regionalSupplyOffer(UUID id,MetroRecovery.Route r){
        var manifest=r==null?null:metroRecovery.shipment(r);
        if(r==MetroRecovery.Route.DOCK&&metroCustoms.open()&&!metroCustoms.cleared())return 0;
        if(id==null||manifest==null||manifest.owner()!=null||manifest.quantity()>deliveryLimit(id)||!metroEnabled||!welcomeEnabled(id)||!workHours()||!specialist(id,Profession.LOGISTICS)||!canAcceptJob(id,false))return 0;
        return manifest.quantity();
    }
    boolean pickupRegionalSupply(UUID id,MetroRecovery.Route r){
        if(regionalSupplyOffer(id,r)==0||!metroRecovery.pickup(r,id,activeTicks))return false;
        setDirty();return true;
    }
    boolean inspectRegionalSupply(UUID id,MetroRecovery.Route r){
        if(!metroEnabled||!welcomeEnabled(id)||!workHours()||!metroRecovery.inspect(r,id,activeTicks))return false;
        setDirty();return true;
    }
    boolean deliverRegionalSupply(UUID id,MetroRecovery.Route r){
        int pay=metroRecovery.deliveryPay(r,id,activeTicks);
        if(!metroEnabled||!welcomeEnabled(id)||!specialist(id,Profession.LOGISTICS)||!workHours()||!daily(id).can(false)||!canPayWorks(id,pay)||!metroRecovery.deliver(r,id,activeTicks))return false;
        balances.put(id,credits(id)+pay);awardProfession(id,Profession.LOGISTICS,25,2);settleJob(id,false,90,2);
        if(r==MetroRecovery.Route.SUMP)metroSorting.delivered(id);
        if(r==MetroRecovery.Route.DOCK){metroCustoms.witness(id);metroCustoms.reset();}
        receipt(id,LinkReceipts.Kind.REGIONAL_IMPORT,pay,r.label);setDirty();return true;
    }
    boolean returnRegionalSupply(UUID id){if(!metroEnabled||!metroRecovery.release(id))return false;setDirty();return true;}
    boolean canPayWorks(UUID id,int amount){return id!=null&&amount>0&&credits(id)<=Integer.MAX_VALUE-amount;}
    void payWorks(UUID id,int amount,Profession skill,int xp,int character){
        if(!canPayWorks(id,amount))throw new IllegalStateException("Project payment overflow");
        balances.put(id,credits(id)+amount);awardProfession(id,skill,xp,2);settleJob(id,false,character,2);
        receipt(id,LinkReceipts.Kind.PUBLIC_WORKS,amount,"Obra del paso oriental · "+skill.name());setDirty();
    }
    boolean repairMetroPump(UUID id,Container inv,int slots){
        boolean local=metroKitFreight.stocked();int pay=local?MetroKitFreight.LABOR:MetroUtility.PAY;
        if(!metroEnabled||!welcomeEnabled(id)||!agriculture.enabled()||!workHours()||!metroUtility.degraded()
            ||!canAcceptJob(id,false)||!specialist(id,Profession.MECHANIC)||profession(id,Profession.MECHANIC).level()<2
            ||budget-reservedDeliveryBudget()-supplyPay()*reservedContract()<pay||credits(id)>Integer.MAX_VALUE-pay
            ||inv==null||slots<1||slots>inv.getContainerSize())return false;
        var plan=local?null:InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get())},new ItemStack[0]);
        if(!local&&plan==null||!metroUtility.repair())return false;
        if(local){if(!metroKitFreight.consume())throw new IllegalStateException("Pump reserve changed");metroMicrozones.repaired(id);}else InventoryOps.apply(inv,plan);
        metroResidues.repaired();budget-=pay;balances.put(id,credits(id)+pay);
        awardProfession(id,Profession.MECHANIC,20,2);settleJob(id,false,105,2,WelcomeContract.Path.TECHNICAL);
        receipt(id,LinkReceipts.Kind.UTILITY_REPAIR,pay,local?"Bomba · repuesto de Fundición":"Bomba · repuesto propio");story.contribute(this,id,DistrictStory.Work.FABRICATE);setDirty();return true;
    }
    static final int PRIVATE_KIT_FEE=8;
    /** Private bench service, not a public job: no salary, XP, quota or stock duplication. */
    ItemStack[] privateKitPlan(UUID id,Container inv,int slots){
        if(!playerMarketEligible(id)||!specialist(id,Profession.MECHANIC)||credits(id)<PRIVATE_KIT_FEE||budget>Integer.MAX_VALUE-PRIVATE_KIT_FEE-10000)return null;
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return null;
        if(!IndustrialInventory.takeClean(copy,WorkshopContent.SCRAP.get(),new IndustrialInputs.Need(2,0,0))||
           !IndustrialInventory.takeClean(copy,WorkshopContent.ELECTRONICS.get(),new IndustrialInputs.Need(1,0,0)))return null;
        return InventoryOps.planAdd(copy,copy.getContainerSize(),WorkshopContent.REPAIR_KIT.get(),1);
    }
    boolean makePrivateKit(UUID id,Container inv,int slots){
        var plan=privateKitPlan(id,inv,slots);if(plan==null)return false;
        InventoryOps.apply(inv,plan);balances.put(id,credits(id)-PRIVATE_KIT_FEE);budget+=PRIVATE_KIT_FEE;
        receipt(id,LinkReceipts.Kind.RETAIL_BUY,PRIVATE_KIT_FEE,"Uso privado del banco de Taro");setDirty();return true;
    }
    boolean playerMarketEligible(UUID id){return metroEnabled&&workHours()&&DistrictStory.eligible(this,id);}
    boolean listPlayerMarket(UUID id,Container inv,int slots,int selected,int quantity,int price){
        if(!playerMarketEligible(id)||!metroPlayerMarket.canList(id,activeTicks))return false;
        var p=MetroPlayerMarket.plan(inv,slots,selected,quantity);if(p==null||!MetroPlayerMarket.supplier(this,id,MetroPlayerMarket.family(p.parcel()))||!metroPlayerMarket.list(id,p.parcel(),price,activeTicks))return false;
        InventoryOps.apply(inv,p.plan());setDirty();return true;
    }
    boolean buyPlayerMarket(UUID buyer,Container inv,int slots,int listingId){
        if(!playerMarketEligible(buyer)||inv==null||slots<1||slots>inv.getContainerSize())return false;
        var lot=metroPlayerMarket.find(listingId,activeTicks);
        if(lot==null||buyer.equals(lot.seller())||credits(buyer)<lot.price()||!canPayWorks(lot.seller(),lot.proceeds())||merchantBudget>Integer.MAX_VALUE-lot.fee())return false;
        var plan=InventoryOps.planAdd(inv,slots,lot.item(),lot.item().getCount());
        if(plan==null||!metroPlayerMarket.remove(lot))return false;
        InventoryOps.apply(inv,plan);balances.put(buyer,credits(buyer)-lot.price());balances.put(lot.seller(),credits(lot.seller())+lot.proceeds());merchantBudget+=lot.fee();
        receipt(buyer,LinkReceipts.Kind.PLAYER_MARKET_BUY,lot.price(),"Lote "+lot.id()+" · "+lot.description());receipt(lot.seller(),LinkReceipts.Kind.PLAYER_MARKET_SELL,lot.proceeds(),"Lote "+lot.id()+" · comisión "+lot.fee()+" cr");setDirty();return true;
    }
    boolean reclaimPlayerMarket(UUID id,Container inv,int slots){
        if(!playerMarketEligible(id)||inv==null||slots<1||slots>inv.getContainerSize())return false;
        var lot=metroPlayerMarket.own(id);if(lot==null)return false;
        var plan=InventoryOps.planAdd(inv,slots,lot.item(),lot.item().getCount());
        if(plan==null||!metroPlayerMarket.remove(lot))return false;
        InventoryOps.apply(inv,plan);setDirty();return true;
    }
    boolean postPlayerOrder(UUID id,int family,int tier,int grade,int count,int price){
        if(!playerMarketEligible(id)||!MetroPlayerOrders.valid(family,tier,grade,count,price)||credits(id)<price||!metroPlayerOrders.post(id,family,tier,grade,count,price,activeTicks))return false;
        balances.put(id,credits(id)-price);receipt(id,LinkReceipts.Kind.PLAYER_ORDER_DEPOSIT,price,"Pedido financiado");setDirty();return true;
    }
    boolean fillPlayerOrder(UUID seller,Container inv,int slots,int selected,int orderId){
        if(!playerMarketEligible(seller))return false;
        var o=metroPlayerOrders.find(orderId,activeTicks);
        if(o==null||!MetroPlayerOrders.supplier(this,seller,o)||seller.equals(o.buyer())||!canPayWorks(seller,o.proceeds())||merchantBudget>Integer.MAX_VALUE-o.fee())return false;
        var p=MetroPlayerOrders.plan(o,inv,slots,selected);
        if(p==null||!metroPlayerOrders.fill(o,p.parcel(),activeTicks))return false;
        InventoryOps.apply(inv,p.plan());balances.put(seller,credits(seller)+o.proceeds());merchantBudget+=o.fee();
        receipt(seller,LinkReceipts.Kind.PLAYER_MARKET_SELL,o.proceeds(),"Pedido "+o.id()+" · "+o.label());linkReceipts.add(o.buyer(),LinkReceipts.Kind.PLAYER_ORDER_READY,0,activeTicks,"Pedido "+o.id()+" disponible en Eren");setDirty();return true;
    }
    boolean cancelPlayerOrder(UUID id){
        if(!playerMarketEligible(id))return false;
        var o=metroPlayerOrders.own(id);
        if(o==null||o.filled()||!canPayWorks(id,o.price())||!metroPlayerOrders.remove(o))return false;
        balances.put(id,credits(id)+o.price());receipt(id,LinkReceipts.Kind.PLAYER_ORDER_REFUND,o.price(),"Pedido retirado");setDirty();return true;
    }
    boolean claimPlayerOrder(UUID id,Container inv,int slots){
        if(!playerMarketEligible(id)||inv==null||slots<1||slots>inv.getContainerSize())return false;
        var o=metroPlayerOrders.own(id);if(o==null||!o.filled())return false;
        var plan=InventoryOps.planAdd(inv,slots,o.parcel(),o.count());
        if(plan==null||!metroPlayerOrders.remove(o))return false;
        InventoryOps.apply(inv,plan);setDirty();return true;
    }
    boolean nightExchangeEligible(UUID id){
        return id!=null&&metroEnabled&&DistrictStory.eligible(this,id)&&salvageEligible(id)&&affinity.member(id)!=FactionAffinity.Faction.MILITECH&&affinity.score(id,FactionAffinity.Faction.CHATARREROS)>=FactionAffinity.KNOWN;
    }
    boolean nightExchangeOffer(UUID id,Container inv,int slots){
        if(!nightExchangeEligible(id)||!MetroNightExchange.hours(activeTicks)||!specialist(id,Profession.TRADER)||!canAcceptJob(id,false)||!metroNightExchange.available(activeTicks))return false;
        var p=MetroNightExchange.plan(inv,slots);
        return p!=null&&salvageFunds>=MetroNightExchange.RESERVE+MetroNightExchange.PAY+p.cost()&&canPayWorks(id,p.cost())&&salvageRaw+p.scrap()<=SALVAGE_RAW_CAP&&salvageElectronics+p.electronics()<=SALVAGE_OUTPUT_CAP;
    }
    boolean sellNightExchange(UUID id,Container inv,int slots){
        if(!nightExchangeOffer(id,inv,slots))return false;
        var p=MetroNightExchange.plan(inv,slots);if(p==null||!metroNightExchange.prepare(p,activeTicks))return false;
        InventoryOps.apply(inv,p.plan());salvageFunds-=p.cost()+MetroNightExchange.PAY;balances.put(id,credits(id)+p.cost());awardProfession(id,Profession.TRADER,12,1);settleJob(id,false,55,1);factionAward(id,FactionAffinity.Faction.CHATARREROS,4);receipt(id,LinkReceipts.Kind.NIGHT_PURCHASE,p.cost(),"Lote clandestino de tres unidades");setDirty();return true;
    }
    boolean nightFreightOffer(UUID id){
        return nightExchangeEligible(id)&&MetroNightExchange.hours(activeTicks)&&specialist(id,Profession.LOGISTICS)&&canAcceptJob(id,false)&&deliveryLimit(id)>=MetroNightExchange.PACK&&metroNightExchange.prepared()&&metroNightExchange.carrier()==null;
    }
    boolean pickupNightFreight(UUID id){if(!nightFreightOffer(id)||!metroNightExchange.pickup(id,activeTicks))return false;setDirty();return true;}
    boolean deliverNightFreight(UUID id){
        if(!nightExchangeEligible(id)||!salvageHours()||!specialist(id,Profession.LOGISTICS)||!daily(id).can(false)||!canPayWorks(id,MetroNightExchange.PAY)||!metroNightExchange.carrying(id))return false;
        int ch=metroNightExchange.scrap(),el=metroNightExchange.electronics();
        if(salvageRaw+ch>SALVAGE_RAW_CAP||salvageElectronics+el>SALVAGE_OUTPUT_CAP||!metroNightExchange.deliver(id,activeTicks))return false;
        salvageRaw+=ch;salvageElectronics+=el;balances.put(id,credits(id)+MetroNightExchange.PAY);awardProfession(id,Profession.LOGISTICS,18,1);settleJob(id,false,65,1);factionAward(id,FactionAffinity.Faction.CHATARREROS,4);receipt(id,LinkReceipts.Kind.NIGHT_FREIGHT,MetroNightExchange.PAY,"Lote recibido en S02");setDirty();return true;
    }
    boolean returnNightFreight(UUID id){if(!metroEnabled||!metroNightExchange.release(id))return false;setDirty();return true;}
    boolean metroFence(UUID id,Container inv,int slots,int selected){
        if(!metroEnabled||!alphaOpened||!salvageHours()||!salvageEligible(id)||affinity.member(id)==FactionAffinity.Faction.MILITECH||inv==null||selected<0||selected>=DistrictInventory.usable(inv,slots))return false;
        var stack=inv.getItem(selected);
        if(stack.isEmpty()||!MetroCrime.stolen(stack))return false;
        boolean scrap=stack.is(WorkshopContent.SCRAP.get()),electronic=stack.is(WorkshopContent.ELECTRONICS.get());
        if(!scrap&&!electronic)return false;
        int pay=scrap?3:8;
        if(salvageFunds<pay||credits(id)>Integer.MAX_VALUE-pay||scrap&&salvageRaw+metroNightExchange.scrap()>=SALVAGE_RAW_CAP||electronic&&salvageElectronics+metroNightExchange.electronics()>=SALVAGE_OUTPUT_CAP)return false;
        var remaining=stack.copy();remaining.shrink(1);inv.setItem(selected,remaining.isEmpty()?ItemStack.EMPTY:remaining);inv.setChanged();
        if(scrap)salvageRaw++;else salvageElectronics++;
        salvageFunds-=pay;balances.put(id,credits(id)+pay);factionAward(id,FactionAffinity.Faction.CHATARREROS,4);
        receipt(id,LinkReceipts.Kind.SALVAGE_SELL,pay,"Mercancía clandestina");setDirty();return true;
    }
    boolean urbanDemand(UrbanEvents.Kind kind){
        if(kind==null)return false;
        return switch(kind){
            case WATER->agriculture.enabled()&&agriculture.drinkingStock()<=8&&agriculture.drinkRoom()>=2&&foodBudget>=kind.pay;
            case INDUSTRY->(metroEnabled?metroFoundry.needsReplacements(reservedFoundryDeliveryUnits())&&metroFoundry.electronics()+metroSubstation.reserved()+1<=MetroFoundry.EL_CAP:(scrap<=6||electronics<=2)&&scrap+carrierScrap+reservedScrap()+2<=12&&electronics+carrierElectronics+reservedElectronics()+1<=6)&&budget-reservedDeliveryBudget()-supplyPay()*reservedContract()>=kind.pay;
            case FOOD->bioFood&&sewerEnabled&&(rations<=12||sewerEcology.stored()<=2)&&freeRawFoodRoom()>=2&&foodBudget>=kind.pay;
        };
    }
    boolean completeUrbanEvent(UUID id,Container inv,int slots,UrbanEvents.Kind kind){
        var offer=urbanEvents.offer(this,kind);
        if(offer==null||!welcomeEnabled(id)||!canAcceptJob(id,false)||credits(id)>Integer.MAX_VALUE-kind.pay)return false;
        var plan=UrbanEvents.inputs(inv,slots,kind);if(plan==null)return false;
        if(!urbanEvents.mark(offer,id,metroEnabled))return false;
        InventoryOps.apply(inv,plan);
        switch(kind){
            case WATER->{agriculture.importDrinks(2);foodBudget-=kind.pay;awardProfession(id,Profession.LOGISTICS,8);}
            case INDUSTRY->{if(metroEnabled)metroFoundry.receive(2,1);else{scrap+=2;electronics++;}budget-=kind.pay;awardProfession(id,Profession.LOGISTICS,12);}
            case FOOD->{if(!sewerEcology.acceptCarcass()||!sewerEcology.acceptCarcass())throw new IllegalStateException("Urban food capacity changed");foodBudget-=kind.pay;awardProfession(id,Profession.COOK,8);}
        }
        balances.put(id,credits(id)+kind.pay);
        settleJob(id,false,65,1,kind==UrbanEvents.Kind.FOOD?WelcomeContract.Path.FOOD:WelcomeContract.Path.LOGISTICS);
        if(kind==UrbanEvents.Kind.FOOD)story.contribute(this,id,DistrictStory.Work.COOK);else story.contribute(this,id,DistrictStory.Work.DELIVER);
        receipt(id,LinkReceipts.Kind.URBAN_EVENT,kind.pay,kind.title);setDirty();return true;
    }
    boolean completeProcurement(UUID id,Container inv,int slots,MarketProcurement.Kind kind){
        var offer=procurement.offer(this,id,kind);if(offer==null)return false;
        var plan=MarketProcurement.plan(inv,slots,offer);if(plan==null)return false;
        if(!procurement.settle(offer))return false;
        InventoryOps.apply(inv,plan);
        if(kind==MarketProcurement.Kind.SCRAP)merchantScrap+=offer.quantity();else merchantElectronics+=offer.quantity();
        merchantBudget-=offer.pay();balances.put(id,credits(id)+offer.pay());
        awardProfession(id,Profession.TRADER,offer.quantity()*(4+professionalTalents.traderXp(id,1)),1);
        settleJob(id,false,45+5*offer.quantity(),1,WelcomeContract.Path.LOGISTICS);
        receipt(id,LinkReceipts.Kind.MARKET_PROCUREMENT,offer.pay(),kind.label+" ×"+offer.quantity());story.contribute(this,id,DistrictStory.Work.TRADE);setDirty();return true;
    }
    Trade sell(UUID player,Container inv,int slots,Item item){return sellPrice(item)==0?Trade.INVALID:trade(player,inv,slots,item,false,1);}
    Trade buyMaterial(UUID player,Container inv,int slots,Item item){return buyPrice(item)==0?Trade.INVALID:trade(player,inv,slots,item,true,1);}
    Trade sellRation(UUID player,Container inv,int slots){return trade(player,inv,slots,WorkshopContent.RATION.get(),false,1);}
    Trade buyRation(UUID player,Container inv,int slots){return trade(player,inv,slots,WorkshopContent.RATION.get(),true,1);}
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registries){
        tag.putInt("Scrap",scrap);tag.putInt("Electronics",electronics);tag.putInt("Budget",budget);
        tag.putInt("MerchantBudget",merchantBudget);tag.putInt("MerchantScrap",merchantScrap);
        tag.putIntArray("MaterialLots",materialLots.save());tag.putInt("MerchantElectronics",merchantElectronics);tag.putInt("MerchantKits",merchantKits);
        tag.putInt("FoodBudget",foodBudget);tag.putInt("Rations",rations);saveFood(tag);saveSalvage(tag);saveChemical(tag);
        tag.putLong("ActiveTicks",activeTicks);tag.putInt("ContractTicks",contractTicks);
        if(supplyContractId!=null)tag.putUUID("SupplyContractId",supplyContractId);if(supplyDeadline>0)tag.putLong("SupplyDeadline",supplyDeadline);tag.put("CivilOutcomes",civilOutcomes.save());
        tag.putInt("WorkshopKits",workshopKits);tag.putInt("WorkshopFunds",workshopFunds);
        if(metroEnabled){tag.put("MetroCrime",metroCrime.save());tag.put("MetroIncidents",metroIncidents.save());tag.put("MetroCustody",metroCustody.save());tag.put("MetroLicenses",metroLicenses.save());tag.put("MetroUtility",metroUtility.save());tag.put("MetroCollective",metroCollective.save());tag.put("MetroRecovery",metroRecovery.save());tag.put("MetroResidues",metroResidues.save());tag.put("MetroFoundry",metroFoundry.save());tag.put("MetroExport",metroExport.save());tag.put("MetroTrauma",metroTrauma.save());tag.put("MetroNeighborhoodWater",metroNeighborhoodWater.save());tag.put("MetroSocialRun",metroSocialRun.save());tag.put("MetroPulseGame",metroPulseGame.save());tag.put("MetroMeals",metroMeals.save());tag.put("MetroKitFreight",metroKitFreight.save());tag.put("MetroMicrozones",metroMicrozones.save());tag.put("MetroSorting",metroSorting.save());tag.put("MetroSubstation",metroSubstation.save());tag.put("MetroTriage",metroTriage.save());tag.put("MetroCustoms",metroCustoms.save());tag.put("MetroWalkway",metroWalkway.save());tag.put("MetroNightExchange",metroNightExchange.save());tag.put("MetroPlayerMarket",metroPlayerMarket.save(registries));tag.put("MetroPlayerOrders",metroPlayerOrders.save(registries));var staff=new CompoundTag();for(int i=0;i<metroEmployees.length;i++)if(metroEmployees[i]!=null)staff.putUUID(MetroLife.EMPLOYEES.get(i).key(),metroEmployees[i]);tag.put("MetroStaff",staff);}tag.putBoolean("MetroEnabled",metroEnabled);tag.putBoolean("MetroProvisioning",metroProvisioning);tag.putBoolean("UrbanEnabled",urbanEnabled);tag.putBoolean("AlphaInstalled",alphaInstalled);tag.putBoolean("AlphaOpened",alphaOpened);tag.putBoolean("AlphaProvisioning",alphaProvisioning);
        var arrivals=new CompoundTag();alphaArrivals.forEach(id->arrivals.putBoolean(id.toString(),true));tag.put("AlphaArrivals",arrivals);if(alphaInstalled){tag.put("WelcomeContract",welcome.save());tag.put("DistrictStory",story.save());tag.put("MarketProcurement",procurement.save());tag.put("UrbanEvents",urbanEvents.save());}
        tag.putBoolean("MapBound",mapBound);tag.putBoolean("SewerEnabled",sewerEnabled);tag.putInt("SewerScrap",sewerScrap);tag.putInt("SewerElectronics",sewerElectronics);tag.putInt("SewerElectronicResidue",sewerElectronicResidue);if(sewerEnabled){tag.put("SewerEcology",sewerEcology.save());tag.put("BatColony",batColony.save());tag.put("WildPatches",wild.save());}tag.putLong("OfferUntil",offerUntil);if(supplyOfferId!=null)tag.putUUID("SupplyOfferId",supplyOfferId);tag.putBoolean("SupplyPriority",supplyPriority);tag.putInt("SupplyQuotedPay",supplyQuotedPay);var dw=new CompoundTag();deliveryWages.forEach((id,v)->dw.putInt(id.toString(),v));tag.put("DeliveryWages",dw);tag.putLong("CriticalSupplySince",criticalSupplySince);
        tag.putInt("CollectorScrap",collectorScrap);tag.putInt("DepotScrap",depotScrap);tag.putInt("CarrierScrap",carrierScrap);
        tag.putInt("ScrapNodesPhase",scrapNodesPhase);tag.putInt("ScrapLoadedPhase",scrapLoadedPhase);
        tag.putInt("CollectorCargo",collectorCargo);tag.putInt("DepotElectronics",depotElectronics);
        tag.putInt("CarrierElectronics",carrierElectronics);tag.putInt("CarrierKits",carrierKits);
        tag.putInt("CollectedPhase",collectedPhase);tag.putInt("ProducedPhase",producedPhase);
        tag.putInt("DeliveredPhase",deliveredPhase);tag.putInt("LoadedPhase",loadedPhase);
        CompoundTag reputation=new CompoundTag();
        trust.forEach((id,n)->reputation.putInt(id.toString(),n));
        tag.put("Trust",reputation);
        var mara=new CompoundTag();maraCompletions.forEach((id,n)->mara.putInt(id.toString(),n));tag.put("MaraCompletions",mara);
        var completed=new CompoundTag();completedDistrictJobs.forEach((id,n)->completed.putInt(id.toString(),n));tag.put("CompletedDistrictJobs",completed);tag.put("LinkReceipts",linkReceipts.save());tag.put("Combat",combat.save());tag.put("FactionAffinity",affinity.save());tag.put("DangerZones",danger.save());
        if(owner!=null)tag.putUUID("Owner",owner);
        CompoundTag credits=new CompoundTag();
        balances.forEach((id,n)->credits.putInt(id.toString(),n));
        tag.put("Balances",credits);
        saveCleanup(tag);saveMechanic(tag);
        tag.put("MechanicProgress",saveProgress(mechanicProgress));tag.put("RipperdocProgress",saveProgress(ripperdocProgress));tag.put("CookProgress",saveProgress(cookProgress));tag.put("ChemistProgress",saveProgress(chemistProgress));tag.put("TraderProgress",saveProgress(traderProgress));tag.put("ProfessionalTalents",professionalTalents.save());
        tag.put("RecoveryProgress",saveProgress(recoveryProgress));tag.put("LogisticsProgress",saveProgress(logisticsProgress));
        var uniforms=new CompoundTag();uniformClaims.forEach((id,bits)->uniforms.putInt(id.toString(),bits));tag.put("ProfessionalUniforms",uniforms);
        CompoundTag homes=new CompoundTag();
        occupants.forEach((unit,id)->homes.putUUID(Integer.toString(unit),id));
        tag.putBoolean("HousingExpansion",housingExpansion);var residents=new CompoundTag();for(int i=0;i<residentialNpc.length;i++)if(residentialNpc[i]!=null)residents.putUUID(Integer.toString(i),residentialNpc[i]);tag.put("ResidentialNpc",residents);tag.putBoolean("InventoryLimited",inventoryLimited);tag.put("HousingOccupants",homes);tag.putInt("HousingFunds",housingFunds);
        var due=new CompoundTag();rentDue.forEach((id,t)->due.putLong(id.toString(),t));tag.put("RentDueEpochMs",due);var debts=new CompoundTag();housingDebt.forEach((id,n)->debts.putInt(id.toString(),n));tag.put("HousingDebt",debts);
        tag.putInt("BalanceSchema",2);var cx=new CompoundTag();characterXp.forEach((id,n)->cx.putInt(id.toString(),n));tag.put("CharacterXP",cx);var dp=new CompoundTag();dailyProgress.forEach((id,d)->{var row=new CompoundTag();row.putLong("Day",d.day());row.putInt("Ordinary",d.ordinary());row.putInt("Priority",d.priority());row.putInt("Practice",d.practice());dp.put(id.toString(),row);});tag.put("DailyBalance",dp);
        var subsidy=new CompoundTag();starterHousingUsed.forEach(id->subsidy.putBoolean(id.toString(),true));tag.put("StarterHousing",subsidy);
        var stashTag=new CompoundTag();stashes.forEach((id,stash)->stashTag.put(id.toString(),stash.save(registries)));tag.put("ResidentialStashes",stashTag);
        var backTag=new CompoundTag();backEquipment.forEach((id,item)->{if(!item.isEmpty())backTag.put(id.toString(),item.save(registries));});tag.put("BackEquipment",backTag);
        CompoundTag lots=new CompoundTag();
        var savedLots=new java.util.LinkedHashMap<UUID,DeliveryLot>(recentDeliveries);savedLots.putAll(deliveryReservations);
        savedLots.forEach((id,lot)->{var row=new CompoundTag();row.putUUID("Player",lot.acceptant());row.putInt("Quantity",lot.quantity());row.putString("Origin",lot.origin());row.putString("Destination",lot.destination());row.putBoolean("Inspected",freightInspected.contains(id));row.putBoolean("Cancelled",lot.state()==DeliveryLot.State.CANCELLED);row.putBoolean("PickedUp",lot.state()==DeliveryLot.State.PICKED_UP);row.putBoolean("Delivered",lot.state()==DeliveryLot.State.DELIVERED);if(deliveryDeadlines.containsKey(id))row.putLong("Deadline",deliveryDeadlines.get(id));lots.put(id.toString(),row);});
        var retired=new net.minecraft.nbt.ListTag();retiredDeliveryIds.stream().sorted().forEach(id->retired.add(net.minecraft.nbt.StringTag.valueOf(id.toString())));tag.put("RetiredDeliveryIds",retired);
        var archiveOrder=new net.minecraft.nbt.ListTag();recentDeliveries.keySet().forEach(id->archiveOrder.add(net.minecraft.nbt.StringTag.valueOf(id.toString())));tag.put("DeliveryArchiveOrder",archiveOrder);
        var outcomes=new CompoundTag();deliveryOutcomes.forEach((id,outcome)->{var row=new CompoundTag();row.putUUID("Lot",outcome.lot());row.putInt("Quantity",outcome.quantity());row.putString("Reason",outcome.reason().name());row.putLong("Tick",outcome.tick());outcomes.put(id.toString(),row);});tag.put("DeliveryOutcomes",outcomes);
        tag.put("DeliveryReservations",lots);
        var cyber=new CompoundTag();
        implants.forEach((id,p)->{
            var row=new CompoundTag();var pieces=new CompoundTag();
            p.installed().forEach((slot,part)->pieces.putString(slot.name(),part));
            row.put("Slots",pieces);row.putLong("ReadyAt",p.readyAt());row.putLong("Revision",p.revision());cyber.put(id.toString(),row);
        });
        tag.put("ClinicProfiles",cyber);var stock=new CompoundTag();clinicStock.forEach(stock::putInt);tag.put("ClinicStock",stock);
        tag.putInt("ClinicFunds",clinicFunds);var practice=new CompoundTag();clinicalPractice.forEach((id,bits)->practice.putInt(id.toString(),bits));tag.put("ClinicalPractice",practice);
        if(clinicStation!=null)tag.putLong("ClinicStation",clinicStation.asLong());
        return tag;
    }
    static WorkshopLedger load(CompoundTag tag,HolderLookup.Provider registries){
        WorkshopLedger ledger=new WorkshopLedger();
        ledger.scrap=tag.getInt("Scrap");ledger.electronics=tag.getInt("Electronics");ledger.budget=tag.getInt("Budget");
        // Prior experimental saves retain initial merchant inventory on upgrade.
        if(tag.contains("MerchantBudget")){
            ledger.materialLots.load(tag.getIntArray("MaterialLots"));ledger.merchantBudget=tag.getInt("MerchantBudget");ledger.merchantScrap=tag.getInt("MerchantScrap");
            ledger.merchantElectronics=tag.getInt("MerchantElectronics");ledger.merchantKits=tag.getInt("MerchantKits");
            ledger.foodBudget=tag.getInt("FoodBudget");ledger.rations=tag.getInt("Rations");
        }
        ledger.activeTicks=tag.getLong("ActiveTicks");ledger.contractTicks=tag.getInt("ContractTicks");
        ledger.workshopKits=tag.getInt("WorkshopKits");ledger.workshopFunds=tag.getInt("WorkshopFunds");
        ledger.alphaInstalled=tag.getBoolean("AlphaInstalled");ledger.urbanEnabled=ledger.alphaInstalled&&tag.getBoolean("UrbanEnabled");ledger.metroEnabled=ledger.urbanEnabled&&tag.getBoolean("MetroEnabled");ledger.metroProvisioning=ledger.urbanEnabled&&!ledger.metroEnabled&&tag.getBoolean("MetroProvisioning");ledger.alphaOpened=ledger.alphaInstalled&&tag.getBoolean("AlphaOpened");ledger.alphaProvisioning=!ledger.alphaInstalled&&tag.getBoolean("AlphaProvisioning");
        var arrivals=tag.getCompound("AlphaArrivals");if(ledger.alphaInstalled)for(String key:arrivals.getAllKeys())try{if(arrivals.getBoolean(key))ledger.alphaArrivals.add(UUID.fromString(key));}catch(IllegalArgumentException ignored){}
        if(!ledger.alphaArrivals.isEmpty())ledger.alphaOpened=true;
        if(ledger.alphaInstalled&&tag.contains("WelcomeContract"))ledger.welcome.load(tag.getCompound("WelcomeContract"));
        if(ledger.alphaInstalled&&tag.contains("DistrictStory"))ledger.story.load(tag.getCompound("DistrictStory"));
        if(ledger.alphaInstalled&&tag.contains("MarketProcurement"))ledger.procurement.load(tag.getCompound("MarketProcurement"));
        if(ledger.metroEnabled){var staff=tag.getCompound("MetroStaff");var ids=new HashSet<UUID>();for(int i=0;i<ledger.metroEmployees.length;i++){String key=MetroLife.EMPLOYEES.get(i).key();if(staff.hasUUID(key)){var id=staff.getUUID(key);if(!ids.add(id))throw new IllegalStateException("Duplicate metro employee");ledger.metroEmployees[i]=id;}}}
        if(ledger.metroEnabled&&tag.contains("MetroMeals"))ledger.metroMeals.load(tag.getCompound("MetroMeals"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroKitFreight"))ledger.metroKitFreight.load(tag.getCompound("MetroKitFreight"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroMicrozones"))ledger.metroMicrozones.load(tag.getCompound("MetroMicrozones"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroSorting"))ledger.metroSorting.load(tag.getCompound("MetroSorting"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroSubstation"))ledger.metroSubstation.load(tag.getCompound("MetroSubstation"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroTriage"))ledger.metroTriage.load(tag.getCompound("MetroTriage"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroCustoms"))ledger.metroCustoms.load(tag.getCompound("MetroCustoms"));
        if(ledger.metroEnabled&&tag.contains("MetroWalkway"))ledger.metroWalkway.load(tag.getCompound("MetroWalkway"));
        if(ledger.metroEnabled&&tag.contains("MetroNightExchange"))ledger.metroNightExchange.load(tag.getCompound("MetroNightExchange"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroPlayerMarket"))ledger.metroPlayerMarket.load(tag.getCompound("MetroPlayerMarket"),registries,ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroPlayerOrders"))ledger.metroPlayerOrders.load(tag.getCompound("MetroPlayerOrders"),registries,ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroPulseGame"))ledger.metroPulseGame.load(tag.getCompound("MetroPulseGame"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroSocialRun"))ledger.metroSocialRun.load(tag.getCompound("MetroSocialRun"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroNeighborhoodWater"))ledger.metroNeighborhoodWater.load(tag.getCompound("MetroNeighborhoodWater"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroTrauma"))ledger.metroTrauma.load(tag.getCompound("MetroTrauma"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroExport"))ledger.metroExport.load(tag.getCompound("MetroExport"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroFoundry"))ledger.metroFoundry.load(tag.getCompound("MetroFoundry"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroRecovery"))ledger.metroRecovery.load(tag.getCompound("MetroRecovery"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroResidues"))ledger.metroResidues.load(tag.getCompound("MetroResidues"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroCollective"))ledger.metroCollective.load(tag.getCompound("MetroCollective"));
        if(ledger.metroEnabled&&tag.contains("MetroUtility"))ledger.metroUtility.load(tag.getCompound("MetroUtility"));
        if(ledger.metroEnabled&&tag.contains("MetroCrime"))ledger.metroCrime.load(tag.getCompound("MetroCrime"),ledger.activeTicks/DAY);
        if(ledger.metroEnabled&&tag.contains("MetroLicenses"))ledger.metroLicenses.load(tag.getCompound("MetroLicenses"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroCustody"))ledger.metroCustody.load(tag.getCompound("MetroCustody"),ledger.activeTicks);
        if(ledger.metroEnabled&&tag.contains("MetroIncidents"))ledger.metroIncidents.load(tag.getCompound("MetroIncidents"),ledger.activeTicks);
        if(ledger.urbanEnabled&&tag.contains("UrbanEvents"))ledger.urbanEvents.load(tag.getCompound("UrbanEvents"),ledger.activeTicks);
        ledger.mapBound=tag.getBoolean("MapBound");ledger.sewerEnabled=ledger.mapBound&&tag.getBoolean("SewerEnabled");
        if(ledger.sewerEnabled){ledger.sewerScrap=tag.contains("SewerScrap")?tag.getInt("SewerScrap"):2;ledger.sewerElectronics=tag.contains("SewerElectronics")?tag.getInt("SewerElectronics"):1;ledger.sewerElectronicResidue=tag.getInt("SewerElectronicResidue");
            if(ledger.sewerScrap<0||ledger.sewerScrap>12||ledger.sewerElectronics<0||ledger.sewerElectronics>6||ledger.sewerElectronicResidue<0||ledger.sewerElectronicResidue>3)throw new IllegalStateException("Invalid U01 waste stock");if(tag.contains("SewerEcology"))ledger.sewerEcology.load(tag.getCompound("SewerEcology"),ledger.activeTicks);if(tag.contains("BatColony"))ledger.batColony.load(tag.getCompound("BatColony"),ledger.activeTicks);if(tag.contains("WildPatches"))ledger.wild.load(tag.getCompound("WildPatches"),ledger.activeTicks);}ledger.offerUntil=tag.getLong("OfferUntil");ledger.supplyOfferId=ledger.offerUntil>0&&tag.hasUUID("SupplyOfferId")?tag.getUUID("SupplyOfferId"):null;ledger.supplyPriority=tag.getBoolean("SupplyPriority");ledger.supplyQuotedPay=tag.contains("SupplyQuotedPay")?Math.clamp(tag.getInt("SupplyQuotedPay"),70,138):PAYMENT;var dw=tag.getCompound("DeliveryWages");for(String k:dw.getAllKeys())try{ledger.deliveryWages.put(UUID.fromString(k),Math.clamp(dw.getInt(k),0,80));}catch(IllegalArgumentException ignored){}ledger.criticalSupplySince=tag.contains("CriticalSupplySince")?tag.getLong("CriticalSupplySince"):-1;ledger.loadFood(tag);ledger.loadSalvage(tag);ledger.loadChemical(tag);
        ledger.collectorScrap=tag.getInt("CollectorScrap");ledger.depotScrap=tag.getInt("DepotScrap");ledger.carrierScrap=tag.getInt("CarrierScrap");
        ledger.scrapNodesPhase=tag.getInt("ScrapNodesPhase");ledger.scrapLoadedPhase=tag.getInt("ScrapLoadedPhase");
        ledger.collectorCargo=tag.getInt("CollectorCargo");ledger.depotElectronics=tag.getInt("DepotElectronics");
        ledger.carrierElectronics=tag.getInt("CarrierElectronics");ledger.carrierKits=tag.getInt("CarrierKits");
        ledger.collectedPhase=tag.getInt("CollectedPhase");ledger.producedPhase=tag.getInt("ProducedPhase");
        ledger.deliveredPhase=tag.getInt("DeliveredPhase");ledger.loadedPhase=tag.getInt("LoadedPhase");
        CompoundTag reputation=tag.getCompound("Trust");
        for(String id:reputation.getAllKeys())ledger.trust.put(UUID.fromString(id),reputation.getInt(id));
        if(tag.contains("MaraCompletions")){var mara=tag.getCompound("MaraCompletions");for(String key:mara.getAllKeys())try{ledger.maraCompletions.put(UUID.fromString(key),Math.clamp(mara.getInt(key),0,10000));}catch(IllegalArgumentException ignored){}}
        else ledger.trust.forEach((id,n)->ledger.maraCompletions.put(id,Math.clamp(n/5,0,10000)));
        if(tag.contains("CompletedDistrictJobs")){
            var completed=tag.getCompound("CompletedDistrictJobs");
            for(String id:completed.getAllKeys()){
                try{ledger.completedDistrictJobs.put(UUID.fromString(id),Math.max(0,Math.min(10000,completed.getInt(id))));}
                catch(IllegalArgumentException malformed){/* ignore invalid legacy UUID */}
            }
        }else if(ledger.mapBound){
            // Legacy Fixer trust was earned at +5 per settled supply contract.
            ledger.trust.forEach((id,n)->ledger.completedDistrictJobs.put(id,Math.max(0,Math.min(10000,n/5))));
        }
        if(tag.hasUUID("Owner")){
            ledger.owner=tag.getUUID("Owner");ledger.supplyContractId=tag.hasUUID("SupplyContractId")?tag.getUUID("SupplyContractId"):UUID.randomUUID();
            ledger.supplyDeadline=ledger.mapBound?(tag.contains("SupplyDeadline")?tag.getLong("SupplyDeadline"):Math.addExact(ledger.activeTicks,DAY)):0;
        }
        ledger.civilOutcomes.load(tag.getCompound("CivilOutcomes"),ledger.activeTicks);
        ledger.expireSupply();
        CompoundTag credits=tag.getCompound("Balances");
        for(String id:credits.getAllKeys())ledger.balances.put(UUID.fromString(id),credits.getInt(id));
        ledger.housingExpansion=tag.getBoolean("HousingExpansion");var residents=tag.getCompound("ResidentialNpc");var residentIds=new HashSet<UUID>();for(int i=0;i<ledger.residentialNpc.length;i++){String key=Integer.toString(i);if(residents.hasUUID(key)&&residentIds.add(residents.getUUID(key)))ledger.residentialNpc[i]=residents.getUUID(key);ledger.residentSeen[i]=ledger.activeTicks;}var homes=tag.getCompound("HousingOccupants");
        for(String key:homes.getAllKeys()){
            int unit=Integer.parseInt(key);
            if(!HousingService.available(ledger,unit)||!homes.hasUUID(key)||ledger.home(homes.getUUID(key))!=0)
                throw new IllegalStateException("Invalid housing record "+key);
            ledger.occupants.put(unit,homes.getUUID(key));
        }
        var due=tag.getCompound("RentDueEpochMs");for(String key:due.getAllKeys()){var id=UUID.fromString(key);long t=due.getLong(key);if(ledger.home(id)!=0&&t>0)ledger.rentDue.put(id,Math.min(t,wallNow()+RENT_PERIOD+GRACE));}
        if(!tag.contains("RentDueEpochMs")&&tag.contains("RentDue")){var legacy=tag.getCompound("RentDue");for(String key:legacy.getAllKeys()){var id=UUID.fromString(key);if(ledger.home(id)!=0&&legacy.getLong(key)>0)ledger.rentDue.put(id,wallNow()+RENT_PERIOD);}}
        var subsidy=tag.getCompound("StarterHousing");for(String key:subsidy.getAllKeys())if(subsidy.getBoolean(key))ledger.starterHousingUsed.add(UUID.fromString(key));ledger.starterHousingUsed.addAll(ledger.occupants.values());
        var stashTag=tag.getCompound("ResidentialStashes");for(String key:stashTag.getAllKeys())ledger.stash(UUID.fromString(key)).load(stashTag.getCompound(key),registries);
        var backTag=tag.getCompound("BackEquipment");for(String key:backTag.getAllKeys()){var stack=ItemStack.parseOptional(registries,backTag.getCompound(key));if(BackpackStorage.valid(stack))ledger.backEquipment.put(UUID.fromString(key),stack);else if(!stack.isEmpty())throw new IllegalStateException("Invalid equipped backpack; reconcile save before loading");}
        ledger.inventoryLimited=tag.getBoolean("InventoryLimited");ledger.housingFunds=tag.getInt("HousingFunds");
        if(ledger.housingFunds<0)throw new IllegalStateException("Invalid housing funds");
        var retired=tag.getList("RetiredDeliveryIds",8);
        for(int i=0;i<retired.size();i++)ledger.retiredDeliveryIds.add(UUID.fromString(retired.getString(i)));
        var lots=tag.getCompound("DeliveryReservations");
        // Recover recent insertion order; older saves had no order. Deterministic fallback is safe.
        var ordered=new java.util.LinkedHashSet<String>();
        var order=tag.getList("DeliveryArchiveOrder",8);
        for(int i=0;i<order.size();i++)if(lots.contains(order.getString(i)))ordered.add(order.getString(i));
        ordered.addAll(new java.util.TreeSet<>(lots.getAllKeys()));
        for(String key:ordered){
            var row=lots.getCompound(key);UUID id=UUID.fromString(key),player=row.getUUID("Player");
            int quantity=row.getInt("Quantity");
            if(quantity<1||quantity>12||ledger.retiredDeliveryIds.contains(id))throw new IllegalStateException("Invalid cargo record");
            String origin=row.contains("Origin")?row.getString("Origin"):"merchant",destination=row.contains("Destination")?row.getString("Destination"):"workshop";
            var route=MetroFreight.route(origin,destination);
            if(route==null&&(!origin.equals("merchant")||!destination.equals("workshop"))||route!=null&&(!ledger.metroEnabled||quantity>route.max))throw new IllegalStateException("Invalid freight itinerary");
            var lot=DeliveryLot.offer(id,origin,destination,quantity).reserve(player);
            var stored=row.getBoolean("Cancelled")?lot.cancel(player):row.getBoolean("Delivered")?lot.pickUp(player,origin).deliver(player,destination):row.getBoolean("PickedUp")?lot.pickUp(player,origin):lot;
            if(!tag.contains("CompletedDistrictJobs")&&stored.state()==DeliveryLot.State.DELIVERED)ledger.recordDistrictJob(player);
            if(stored.state()==DeliveryLot.State.RESERVED||stored.state()==DeliveryLot.State.PICKED_UP){
                if(ledger.activeDelivery(player)!=null)throw new IllegalStateException("Multiple active lots per player");
                ledger.deliveryReservations.put(id,stored);
                if(row.getBoolean("Inspected")){if(route==null||stored.state()!=DeliveryLot.State.PICKED_UP)throw new IllegalStateException("Invalid freight inspection");ledger.freightInspected.add(id);}
                if(route!=null&&ledger.deliveryWage(stored)!=route.wage(quantity))throw new IllegalStateException("Invalid freight wage");
                long grace=stored.state()==DeliveryLot.State.RESERVED?DELIVERY_DEADLINE:CUSTODY_DEADLINE;
                long deadline=row.contains("Deadline")?row.getLong("Deadline"):Math.addExact(ledger.activeTicks,grace);
                if(deadline<0||deadline>ledger.activeTicks+grace)throw new IllegalStateException("Invalid cargo deadline");
                ledger.deliveryDeadlines.put(id,deadline);
            }else ledger.archiveDelivery(stored);
        }
        var outcomes=tag.getCompound("DeliveryOutcomes");
        for(String key:outcomes.getAllKeys())try{
            UUID player=UUID.fromString(key);var row=outcomes.getCompound(key);
            int quantity=row.getInt("Quantity");long tick=row.getLong("Tick");
            if(quantity>=1&&quantity<=12&&tick>=0&&tick<=ledger.activeTicks&&row.hasUUID("Lot"))
                ledger.deliveryOutcomes.put(player,new DeliveryOutcome(row.getUUID("Lot"),quantity,DeliveryResolution.valueOf(row.getString("Reason")),tick));
        }catch(IllegalArgumentException malformed){/* ignore malformed historical outcome */}
        if(ledger.merchantScrap+ledger.transitMerchantScrap()>30||ledger.reservedMerchantScrap()>ledger.merchantScrap)throw new IllegalStateException("Reserved scrap exceeds stock");
        ledger.expireDeliveries();
        if(ledger.metroEnabled&&ledger.metroFoundry.scrap()+ledger.reservedFoundryDeliveryUnits()>MetroFoundry.CH_CAP)throw new IllegalStateException("Invalid foundry receiving capacity");
        var cyber=tag.getCompound("ClinicProfiles");
        for(String key:cyber.getAllKeys()){
            var row=cyber.getCompound(key);var pieces=row.getCompound("Slots");
            var slots=new java.util.EnumMap<dev.cyberspace.cyberware.Cyberware.Slot,String>(dev.cyberspace.cyberware.Cyberware.Slot.class);
            for(String slot:pieces.getAllKeys())slots.put(dev.cyberspace.cyberware.Cyberware.Slot.valueOf(slot),pieces.getString(slot));
            ledger.implants.put(UUID.fromString(key),new dev.cyberspace.cyberware.Cyberware.Profile(slots,row.getLong("ReadyAt"),row.getLong("Revision")));
        }
        var stock=tag.getCompound("ClinicStock");
        for(String id:stock.getAllKeys()){
            int n=stock.getInt(id);if(!CLINIC_PARTS.contains(id)||n<0||n>2)throw new IllegalStateException("Invalid clinic stock "+id);
            ledger.clinicStock.put(id,n);
        }
        ledger.clinicFunds=tag.getInt("ClinicFunds");var practice=tag.getCompound("ClinicalPractice");for(String key:practice.getAllKeys())try{int bits=practice.getInt(key);if(bits>0&&bits<=3)ledger.clinicalPractice.put(UUID.fromString(key),bits);}catch(IllegalArgumentException ignored){}
        if(ledger.clinicFunds<0)throw new IllegalStateException("Negative clinic funds");
        if(tag.contains("ClinicStation"))ledger.clinicStation=net.minecraft.core.BlockPos.of(tag.getLong("ClinicStation"));
        ledger.legacyProgress=tag.getInt("BalanceSchema")<2;
        var cx=tag.getCompound("CharacterXP");for(String k:cx.getAllKeys())try{ledger.characterXp.put(UUID.fromString(k),Math.clamp(cx.getInt(k),0,DistrictBalance.threshold(DistrictBalance.MAX_LEVEL)));}catch(IllegalArgumentException ignored){}
        var debts=tag.getCompound("HousingDebt");for(String k:debts.getAllKeys())try{ledger.housingDebt.put(UUID.fromString(k),Math.clamp(debts.getInt(k),0,RENEWAL));}catch(IllegalArgumentException ignored){}
        var dp=tag.getCompound("DailyBalance");for(String k:dp.getAllKeys())try{var row=dp.getCompound(k);ledger.dailyProgress.put(UUID.fromString(k),new DistrictBalance.Daily(row.getLong("Day"),row.getInt("Ordinary"),row.getInt("Priority"),row.getInt("Practice")));}catch(IllegalArgumentException ignored){}
        ledger.loadProgress(tag.getCompound("RecoveryProgress"),Profession.RECOVERY);
        ledger.loadProgress(tag.getCompound("LogisticsProgress"),Profession.LOGISTICS);
        var uniforms=tag.getCompound("ProfessionalUniforms");for(String key:uniforms.getAllKeys())ledger.uniformClaims.put(UUID.fromString(key),uniforms.getInt(key)&(7|(1<<Profession.TRADER.ordinal())));
        ledger.loadProgress(tag.getCompound("MechanicProgress"),Profession.MECHANIC);
        ledger.loadProgress(tag.getCompound("RipperdocProgress"),Profession.RIPPERDOC);ledger.loadProgress(tag.getCompound("CookProgress"),Profession.COOK);ledger.loadProgress(tag.getCompound("ChemistProgress"),Profession.CHEMIST);ledger.loadProgress(tag.getCompound("TraderProgress"),Profession.TRADER);ledger.professionalTalents.load(ledger,tag.getCompound("ProfessionalTalents"));
        ledger.linkReceipts.load(tag.getCompound("LinkReceipts"),ledger.activeTicks);ledger.loadCleanup(tag);ledger.loadMechanic(tag);ledger.expireFoundry();ledger.expireKitchen();ledger.expireHunt();ledger.expireChemical();ledger.combat.load(tag.getCompound("Combat"),ledger.activeTicks);ledger.affinity.load(tag.getCompound("FactionAffinity"),ledger.activeTicks/DAY);ledger.danger.load(tag.getCompound("DangerZones"),ledger.activeTicks);
        if(ledger.legacyProgress){var oldXp=new HashMap<UUID,Integer>();ledger.completedDistrictJobs.forEach((id,n)->oldXp.put(id,25*n));for(String skill:new String[]{"Recovery","Logistics","Mechanic","Ripperdoc","Cook","Chemist","Trader"}){var rows=tag.getCompound(skill+"Progress");for(String k:rows.getAllKeys())try{oldXp.merge(UUID.fromString(k),Math.clamp(rows.getCompound(k).getInt("XP"),0,300),Integer::sum);}catch(IllegalArgumentException ignored){}}
            var combatRows=tag.getCompound("Combat");for(String k:combatRows.getAllKeys())try{var id=UUID.fromString(k);oldXp.putIfAbsent(id,0);}catch(IllegalArgumentException ignored){}
            oldXp.forEach((id,x)->{int old=Math.min(30,1+(x+ledger.combat.xp(id))/50);ledger.characterXp.put(id,DistrictBalance.threshold(old));});ledger.setDirty();}
        ledger.legacyProgress=false;
        // Settlement may award affinity, progression and receipts: restore them first.
        ledger.expireCleanup();ledger.expireCommunityOrder();
        if(ledger.alphaInstalled){ledger.story.validateParticipants(ledger);ledger.story.expire(ledger);if(ledger.metroEnabled){ledger.metroCollective.validateParticipants(ledger);ledger.metroMicrozones.validateParticipants(ledger);ledger.metroSorting.validateParticipants(ledger);ledger.metroSubstation.validateParticipants(ledger);ledger.metroTriage.validateParticipants(ledger);ledger.metroCustoms.validateParticipants(ledger);ledger.metroWalkway.validateParticipants(ledger);ledger.metroNightExchange.validateParticipants(ledger);ledger.metroPlayerMarket.validateParticipants(ledger);ledger.metroPlayerOrders.validateParticipants(ledger);ledger.metroExport.validateParticipants(ledger);ledger.metroTrauma.validateParticipants(ledger);ledger.metroNeighborhoodWater.validateParticipants(ledger);var kitOwner=ledger.metroKitFreight.owner();if(kitOwner!=null&&(!ledger.welcomeEnabled(kitOwner)||!ledger.specialist(kitOwner,Profession.LOGISTICS)||ledger.activeDelivery(kitOwner)!=null||ledger.metroRecovery.carrying(kitOwner)||ledger.metroCollective.carrying(kitOwner)||ledger.metroMeals.carrying(kitOwner)))throw new IllegalStateException("Invalid pump kit owner");for(var route:MetroMeals.Route.values()){var shipment=ledger.metroMeals.shipment(route);if(shipment!=null&&shipment.owner()!=null&&(!ledger.welcomeEnabled(shipment.owner())||!ledger.specialist(shipment.owner(),Profession.LOGISTICS)||ledger.activeDelivery(shipment.owner())!=null||ledger.metroRecovery.carrying(shipment.owner())||ledger.metroCollective.carrying(shipment.owner())))throw new IllegalStateException("Invalid meal cargo owner");}var foundryJob=ledger.metroFoundry.job();if(foundryJob!=null&&(!ledger.welcomeEnabled(foundryJob.owner())||!ledger.specialist(foundryJob.owner(),Profession.MECHANIC)||ledger.mechanicJob()!=null&&ledger.mechanicJob().owner().equals(foundryJob.owner())||ledger.activeDelivery(foundryJob.owner())!=null))throw new IllegalStateException("Invalid foundry work owner");for(var route:MetroRecovery.Route.values()){var shipment=ledger.metroRecovery.shipment(route);if(shipment!=null&&shipment.owner()!=null&&(!ledger.welcomeEnabled(shipment.owner())||!ledger.specialist(shipment.owner(),Profession.LOGISTICS)||ledger.activeDelivery(shipment.owner())!=null||ledger.metroCollective.carrying(shipment.owner())))throw new IllegalStateException("Invalid regional supply owner");}}}
        return ledger;
    }
}
