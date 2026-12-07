package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Finite structural assets, funded packages, dedicated custody and installed sections. */
final class MetroCollective {
    static final String ID="story:metro_relay";
    static final BlockPos TERMINAL=MetroDistrict.p(242,34),DEPOT=MetroDistrict.p(480,44),SCALE=MetroDistrict.p(416,228);
    static final int PACKAGES=24,PER_SECTION=6,CH=12,EL=4,KITS=2,RECOVERY_PAY=212,COURIER_PAY=60,INSTALL_PAY=140,
        PACKAGE_COST=RECOVERY_PAY+COURIER_PAY+INSTALL_PAY,CAPITAL_CAP=2*PACKAGE_COST;
    static final long CUSTODY=2L*WorkshopLedger.DAY,WORK_TICKS=600;
    enum Phase { STORED, CARRYING, CHECKED, DELIVERED, INSTALLED }
    private record Lot(int frame,UUID supplier,UUID courier,UUID installer,Phase phase,long deadline,long readyAt){}
    private final ArrayList<Lot> lots=new ArrayList<>();
    private int capital,grants,donations;
    static final int DONATION=50;
    int capital(){return capital;}
    int donations(){return donations;}
    private int capitalTarget(){return Math.min(CAPITAL_CAP,(PACKAGES-lots.size())*PACKAGE_COST);}
    boolean acceptDonation(int amount){
        if(amount!=DONATION||capitalTarget()-capital<amount)return false;
        capital+=amount;donations+=amount;return true;
    }
    int financed(){return lots.size();}
    boolean frameUsed(int frame){return lots.stream().anyMatch(x->x.frame==frame);}
    static int operatingGrant(int operating,int capital,boolean active){
        int need=Math.max(0,600-operating);
        int earmark=active&&operating>=360?Math.min(60,CAPITAL_CAP-capital):0;
        return Math.min(120-earmark,need);
    }
    int allocate(int operating,boolean active){
        int cap=capitalTarget();
        int regular=operatingGrant(operating,capital+CAPITAL_CAP-cap,active);
        if(active){int amount=Math.min(120-regular,cap-capital);capital+=amount;grants+=amount;}
        return regular;
    }
    boolean spend(int amount){if(amount!=PACKAGE_COST||capital<amount)return false;capital-=amount;return true;}
    int count(Phase phase){return (int)lots.stream().filter(x->x.phase==phase).count();}
    int installed(){return count(Phase.INSTALLED);}
    int escrow(){return lots.stream().mapToInt(x->switch(x.phase){case STORED,CARRYING,CHECKED->COURIER_PAY+INSTALL_PAY;case DELIVERED->INSTALL_PAY;case INSTALLED->0;}).sum();}
    boolean open(){return installed()==PACKAGES;}
    boolean carrying(UUID id){return custody(id)>=0;}
    private int custody(UUID id){
        if(id==null)return -1;
        for(int i=0;i<lots.size();i++){var x=lots.get(i);if((x.phase==Phase.CARRYING||x.phase==Phase.CHECKED)&&id.equals(x.courier))return i;}
        return -1;
    }
    private int first(Phase phase){for(int i=0;i<lots.size();i++)if(lots.get(i).phase==phase)return i;return -1;}
    private boolean allowed(WorkshopLedger l,UUID id,WorkshopLedger.Profession skill){
        return l.metroEnabled()&&l.story.frontierOpen()&&DistrictStory.eligible(l,id)&&l.welcome.focus(id)==skill;
    }
    private boolean working(WorkshopLedger l,UUID id,WorkshopLedger.Profession skill,int rank){
        return allowed(l,id,skill)&&l.workHours()&&l.profession(id,skill).level()>=rank;
    }
    // A fixed industrial specification and price. Do not silently consume premium or T3 stock.
    private static boolean takeOriginal(net.minecraft.world.SimpleContainer inv,Item item,int total){
        for(int tier:new int[]{2,1}){
            int left=tier==2?2:total-2;
            for(int i=0;i<inv.getContainerSize()&&left>0;i++){
                var s=inv.getItem(i);if(!s.is(item)||!ResourceQuality.harvested(s)||MetroCrime.stolen(s)||ResourceQuality.tier(s)!=tier||ResourceQuality.grade(s)!=ResourceQuality.STANDARD)continue;
                int n=Math.min(left,s.getCount());left-=n;var rest=s.copy();rest.shrink(n);inv.setItem(i,rest.isEmpty()?ItemStack.EMPTY:rest);
            }
            if(left>0)return false;
        }
        return true;
    }
    static ItemStack[] materialPlan(Container inv,int slots){
        var copy=IndustrialInventory.copy(inv,slots);
        if(copy==null||!takeOriginal(copy,WorkshopContent.SCRAP.get(),CH)||!takeOriginal(copy,WorkshopContent.ELECTRONICS.get(),EL))return null;
        return IndustrialInventory.snapshot(copy);
    }
    boolean depositable(WorkshopLedger l,UUID id,Container inv,int slots,int frame){
        return frame>=0&&frame<PACKAGES&&!frameUsed(frame)&&lots.size()<PACKAGES&&working(l,id,WorkshopLedger.Profession.RECOVERY,2)&&l.canAcceptJob(id,false)&&l.canFundWorks(id,PACKAGE_COST,RECOVERY_PAY)&&materialPlan(inv,slots)!=null;
    }
    boolean deposit(WorkshopLedger l,UUID id,Container inv,int slots,int frame){
        if(!depositable(l,id,inv,slots,frame))return false;
        var plan=materialPlan(inv,slots);if(plan==null)return false;
        InventoryOps.apply(inv,plan);
        lots.add(new Lot(frame,id,null,null,Phase.STORED,0,0));
        l.fundWorks(id,PACKAGE_COST,RECOVERY_PAY);l.setDirty();return true;
    }
    int storedAt(int site){for(int i=0;i<lots.size();i++)if(lots.get(i).phase==Phase.STORED&&MetroCapital.site(lots.get(i).frame)==site)return i;return -1;}
    boolean pickup(WorkshopLedger l,UUID id,int site){
        int i=storedAt(site);
        if(i<0||!working(l,id,WorkshopLedger.Profession.LOGISTICS,1)||!l.canAcceptJob(id,false))return false;
        var x=lots.get(i);if(id.equals(x.supplier))return false;
        lots.set(i,new Lot(x.frame,x.supplier,id,null,Phase.CARRYING,l.activeTicks()+CUSTODY,0));l.setDirty();return true;
    }
    int cargoSite(UUID id){int i=custody(id);return i<0?-1:MetroCapital.site(lots.get(i).frame);}
    boolean inspect(WorkshopLedger l,UUID id){
        int i=custody(id);if(i<0||!working(l,id,WorkshopLedger.Profession.LOGISTICS,1))return false;
        var x=lots.get(i);if(x.phase!=Phase.CARRYING||x.deadline<=l.activeTicks())return false;
        lots.set(i,new Lot(x.frame,x.supplier,id,null,Phase.CHECKED,x.deadline,0));l.setDirty();return true;
    }
    boolean deliver(WorkshopLedger l,UUID id){
        int i=custody(id);if(i<0||!working(l,id,WorkshopLedger.Profession.LOGISTICS,1)||!l.daily(id).can(false)||!l.canPayWorks(id,COURIER_PAY))return false;
        var x=lots.get(i);if(x.phase!=Phase.CHECKED||x.deadline<=l.activeTicks())return false;
        lots.set(i,new Lot(x.frame,x.supplier,id,null,Phase.DELIVERED,0,0));
        l.payWorks(id,COURIER_PAY,WorkshopLedger.Profession.LOGISTICS,25,100);l.setDirty();return true;
    }
    boolean installable(WorkshopLedger l,UUID id,Container inv,int slots){
        int i=first(Phase.DELIVERED);
        if(i<0||!working(l,id,WorkshopLedger.Profession.MECHANIC,2)||!l.canAcceptJob(id,false)||!l.canPayWorks(id,INSTALL_PAY))return false;
        var x=lots.get(i);if(id.equals(x.supplier)||id.equals(x.courier))return false;
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return false;
        int count=0;for(int k=0;k<copy.getContainerSize();k++)if(copy.getItem(k).is(WorkshopContent.REPAIR_KIT.get())&&!MetroCrime.stolen(copy.getItem(k)))count+=copy.getItem(k).getCount();
        return count>=KITS;
    }
    boolean install(WorkshopLedger l,UUID id,Container inv,int slots){
        int i=first(Phase.DELIVERED);
        if(!installable(l,id,inv,slots))return false;
        var x=lots.get(i);
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return false;
        int n=copy.getContainerSize(),left=KITS;
        for(int k=0;k<n&&left>0;k++){var s=copy.getItem(k);if(!s.is(WorkshopContent.REPAIR_KIT.get())||MetroCrime.stolen(s))continue;
            int take=Math.min(left,s.getCount());left-=take;var rest=s.copy();rest.shrink(take);copy.setItem(k,rest.isEmpty()?ItemStack.EMPTY:rest);}
        if(left!=0)return false;
        InventoryOps.apply(inv,IndustrialInventory.snapshot(copy));
        lots.set(i,new Lot(x.frame,x.supplier,x.courier,id,Phase.INSTALLED,0,0));
        l.payWorks(id,INSTALL_PAY,WorkshopLedger.Profession.MECHANIC,35,110);l.setDirty();return true;
    }
    boolean returnCargo(WorkshopLedger l,UUID id){
        int i=custody(id);if(i<0)return false;var x=lots.get(i);
        lots.set(i,new Lot(x.frame,x.supplier,null,null,Phase.STORED,0,0));l.setDirty();return true;
    }
    void expire(WorkshopLedger l){
        for(int i=0;i<lots.size();i++){var x=lots.get(i);if((x.phase==Phase.CARRYING||x.phase==Phase.CHECKED)&&x.deadline<=l.activeTicks()){
            lots.set(i,new Lot(x.frame,x.supplier,null,null,Phase.STORED,0,0));l.setDirty();
        }}
    }
    String detail(WorkshopLedger l){
        if(!l.story.frontierOpen())return "Obra clausurada. Falta el pacto de Folio 17.";
        return "Obra oriental · "+installed()+"/"+PACKAGES+" módulos instalados · "+lots.size()+"/"+PACKAGES+" estructuras recuperadas · almacén "+count(Phase.STORED)+" · tránsito "+(count(Phase.CARRYING)+count(Phase.CHECKED))+" · montaje "+count(Phase.DELIVERED)+" · "+escrow()+" cr reservados · capital "+capital+"/"+capitalTarget()+" cr · aportes vecinales "+donations+" cr. "+(open()?"Paso público operativo; red hidráulica redundante conectada.":"1 bastidor irrepetible + 10 CH T1, 2 CH T2, 2 EL T1, 2 EL T2 originales estándar; 2 kits por montaje. Pagos 212/60/140 cr.");
    }
    static List<BlockPos> terminals(){var result=new ArrayList<>(List.of(DEPOT,SCALE,TERMINAL,MetroCapital.WEST_SCALE));result.addAll(MetroCapital.DEPOTS);result.addAll(MetroCapital.markers());result.addAll(MetroPassage.workstations());return List.copyOf(result);}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id,Container inv,int slots){
        var c=l.metroCollective;if(!l.metroEnabled()||!l.story.frontierOpen()||c.open()||!DistrictStory.eligible(l,id))return null;
        var skill=l.welcome.focus(id);int i=c.custody(id);
        if(i>=0){var x=c.lots.get(i);return new LinkMissionGuide.Objective(ID,"Obra oriental · carga "+(i+1),x.phase==Phase.CHECKED?"Entrega el paquete en obra":"Registra el paquete en la báscula",x.phase==Phase.CHECKED?TERMINAL:MetroCapital.scale(MetroCapital.site(x.frame)),Math.max(0,(x.deadline-l.activeTicks())/20),"s activos");}
        if(!l.canAcceptJob(id,false))return null;
        if(skill==WorkshopLedger.Profession.RECOVERY&&materialPlan(inv,slots)!=null){for(int frame=0;frame<PACKAGES;frame++)if(c.depositable(l,id,inv,slots,frame))return new LinkMissionGuide.Objective(ID,"Obra oriental · recuperación","Desmonta un bastidor industrial con martillo T2 y materiales originales",MetroCapital.marker(frame),-1,"");}
        if(skill==WorkshopLedger.Profession.LOGISTICS)for(int site=0;site<MetroCapital.DEPOTS.size();site++)if(c.storedAt(site)>=0)
            return new LinkMissionGuide.Objective(ID,"Obra oriental · transporte","Retira un paquete de obra en "+MetroCapital.NAMES.get(site),MetroCapital.DEPOTS.get(site),-1,"");
        if(skill==WorkshopLedger.Profession.MECHANIC&&c.installable(l,id,inv,slots))
            return new LinkMissionGuide.Objective(ID,"Obra oriental · montaje","Desciende y trabaja en el siguiente tramo con un kit limpio",MetroPassage.workstation(c.installed()),-1,"");
        return null;
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var c=l.metroCollective;var id=p.getUUID();
        if(!terminals().stream().anyMatch(pos->MetroLife.at(p,pos)))return msg(p,"Visita el almacén, báscula, recepción o banco de montaje de la obra.",false);
        if(!l.story.frontierOpen())return msg(p,c.detail(l),false);
        if("donate".equals(action)){
            boolean ok=MetroLife.at(p,DEPOT)&&l.donateWorks(id, DONATION);
            return msg(p,ok?"Aporte voluntario de 50 cr registrado. No sustituye materiales ni trabajo.":"Aporte no realizado: consulta el capital pendiente y tu saldo en la oficina de Puerto Seco.",ok);
        }
        var skill=l.welcome.focus(id);
        int site=-1,frame=-1;for(int i=0;i<MetroCapital.DEPOTS.size();i++)if(MetroLife.at(p,MetroCapital.DEPOTS.get(i)))site=i;
        for(int i=0;i<PACKAGES;i++)if(MetroLife.at(p,MetroCapital.marker(i)))frame=i;
        int cargo=c.cargoSite(id);
        if("contribute".equals(action)){
            if(frame>=0)action="deposit";else if(site>=0)action="pickup";
            else if(cargo>=0&&MetroLife.at(p,MetroCapital.scale(cargo)))action="inspect";
            else if(MetroLife.at(p,TERMINAL))action=c.carrying(id)?"deliver":"status";
            else action="install";
        }
        if("install".equals(action))return MetroWorksService.start(p,l);
        if("deposit".equals(action))return MetroSalvageWork.start(p,l,frame);
        if(!List.of("pickup","inspect","deliver","return").contains(action))return msg(p,c.detail(l)+" · Agáchate y pulsa para la etapa local; /district metro relay return para devolver carga; en oficina Puerto Seco, relay donate aporta 50 cr sin recompensa.",true);
        boolean ok=switch(action){
            case "pickup"->site>=0&&MetroLife.staffed(p,MetroCapital.DEPOTS.get(site))&&c.pickup(l,id,site);
            case "inspect"->cargo>=0&&MetroLife.at(p,MetroCapital.scale(cargo))&&c.inspect(l,id);
            case "deliver"->MetroLife.at(p,TERMINAL)&&c.deliver(l,id);
            case "return"->cargo>=0&&MetroLife.at(p,MetroCapital.DEPOTS.get(cargo))&&c.returnCargo(l,id);
            default->false;
        };
        
        return msg(p,(ok?"Operación certificada. ":"No disponible: comprueba oficio, rango, plazo, fondos, materiales, horario y cupo. ")+c.detail(l),ok);
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putInt("Schema",3);t.putInt("Capital",capital);t.putInt("Grants",grants);t.putInt("Donations",donations);var list=new net.minecraft.nbt.ListTag();
        for(var x:lots){var row=new CompoundTag();row.putInt("Frame",x.frame);row.putUUID("Supplier",x.supplier);if(x.courier!=null)row.putUUID("Courier",x.courier);if(x.installer!=null)row.putUUID("Installer",x.installer);row.putString("Phase",x.phase.name());row.putLong("Deadline",x.deadline);row.putLong("ReadyAt",x.readyAt);list.add(row);}
        t.put("Lots",list);return t;
    }
    void load(CompoundTag t){
        lots.clear();capital=0;grants=0;donations=0;
        if(!t.contains("Schema")){if(!t.isEmpty())throw new IllegalStateException("V9 prototype project cannot migrate; fresh alpha required");return;}
        if(t.getInt("Schema")!=3)throw new IllegalStateException("Invalid public works schema; V11 requires fresh alpha");
        capital=t.getInt("Capital");grants=t.getInt("Grants");donations=t.getInt("Donations");if(capital<0||capital>CAPITAL_CAP||grants<0||donations<0||donations%DONATION!=0)throw new IllegalStateException("Invalid capital account");
        var list=t.getList("Lots",10);if(list.size()>PACKAGES||capital>(PACKAGES-list.size())*PACKAGE_COST||(long)grants+donations!=capital+(long)list.size()*PACKAGE_COST)throw new IllegalStateException("Too many works packages or excess capital");
        var inTransit=new java.util.HashSet<UUID>();var frames=new java.util.HashSet<Integer>();
        for(int i=0;i<list.size();i++){
            var row=list.getCompound(i);var x=new Lot(row.getInt("Frame"),row.getUUID("Supplier"),row.hasUUID("Courier")?row.getUUID("Courier"):null,row.hasUUID("Installer")?row.getUUID("Installer"):null,Phase.valueOf(row.getString("Phase")),row.getLong("Deadline"),row.getLong("ReadyAt"));
            boolean transit=x.phase==Phase.CARRYING||x.phase==Phase.CHECKED;
            if(x.frame<0||x.frame>=PACKAGES||!frames.add(x.frame)||(x.phase!=Phase.STORED)!=(x.courier!=null)||(x.phase==Phase.INSTALLED)!=(x.installer!=null)||transit!=(x.deadline>0)||x.readyAt!=0||x.deadline<0||x.readyAt<0||x.supplier.equals(x.courier)||x.supplier.equals(x.installer)||x.courier!=null&&x.courier.equals(x.installer)||transit&&!inTransit.add(x.courier))throw new IllegalStateException("Invalid project custody");
            lots.add(x);
        }
    }
    void validateParticipants(WorkshopLedger l){
        for(var x:lots){
            if(!allowed(l,x.supplier,WorkshopLedger.Profession.RECOVERY)||x.courier!=null&&!allowed(l,x.courier,WorkshopLedger.Profession.LOGISTICS)||x.installer!=null&&!allowed(l,x.installer,WorkshopLedger.Profession.MECHANIC)||x.deadline>l.activeTicks()+CUSTODY||x.courier!=null&&carrying(x.courier)&&l.activeDelivery(x.courier)!=null)throw new IllegalStateException("Invalid public works participants");
        }expire(l);
    }
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
