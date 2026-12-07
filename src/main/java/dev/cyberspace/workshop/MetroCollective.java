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

/** Eight funded construction packages, real materials, dedicated custody and installed sections. */
final class MetroCollective {
    static final String ID="story:metro_relay";
    static final BlockPos TERMINAL=MetroDistrict.p(242,34),DEPOT=MetroDistrict.p(480,44),SCALE=MetroDistrict.p(416,228);
    static final int PACKAGES=8,CH=6,EL=2,RECOVERY_PAY=106,COURIER_PAY=48,INSTALL_PAY=80,
        PACKAGE_COST=RECOVERY_PAY+COURIER_PAY+INSTALL_PAY,OPERATING_RESERVE=120;
    static final long CUSTODY=2L*WorkshopLedger.DAY,WORK_TICKS=400;
    enum Phase { STORED, CARRYING, CHECKED, DELIVERED, INSTALLED }
    private record Lot(UUID supplier,UUID courier,UUID installer,Phase phase,long deadline,long readyAt){}
    private final ArrayList<Lot> lots=new ArrayList<>();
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
    // Explicitly original, clean recovery. T2 minima are included in totals, not added.
    private static boolean takeOriginal(net.minecraft.world.SimpleContainer inv,Item item,int total){
        int advanced=1;
        for(int minTier:new int[]{2,1}){
            int left=minTier==2?advanced:total-advanced;
            for(int tier=minTier;tier<=3&&left>0;tier++)for(int grade=1;grade<=3&&left>0;grade++)
                for(int i=0;i<inv.getContainerSize()&&left>0;i++){
                    var s=inv.getItem(i);if(!s.is(item)||!ResourceQuality.harvested(s)||MetroCrime.stolen(s)||ResourceQuality.tier(s)!=tier||ResourceQuality.grade(s)!=grade)continue;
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
    boolean deposit(WorkshopLedger l,UUID id,Container inv,int slots){
        if(lots.size()>=PACKAGES||!working(l,id,WorkshopLedger.Profession.RECOVERY,2)||!l.canAcceptJob(id,false)||!l.canFundWorks(id,PACKAGE_COST,RECOVERY_PAY))return false;
        var plan=materialPlan(inv,slots);if(plan==null)return false;
        InventoryOps.apply(inv,plan);
        lots.add(new Lot(id,null,null,Phase.STORED,0,0));
        l.fundWorks(id,PACKAGE_COST,RECOVERY_PAY);l.setDirty();return true;
    }
    boolean pickup(WorkshopLedger l,UUID id){
        int i=first(Phase.STORED);
        if(i<0||!working(l,id,WorkshopLedger.Profession.LOGISTICS,1)||!l.canAcceptJob(id,false))return false;
        var x=lots.get(i);if(id.equals(x.supplier))return false;
        lots.set(i,new Lot(x.supplier,id,null,Phase.CARRYING,l.activeTicks()+CUSTODY,0));l.setDirty();return true;
    }
    boolean inspect(WorkshopLedger l,UUID id){
        int i=custody(id);if(i<0||!working(l,id,WorkshopLedger.Profession.LOGISTICS,1))return false;
        var x=lots.get(i);if(x.phase!=Phase.CARRYING||x.deadline<=l.activeTicks())return false;
        lots.set(i,new Lot(x.supplier,id,null,Phase.CHECKED,x.deadline,0));l.setDirty();return true;
    }
    boolean deliver(WorkshopLedger l,UUID id){
        int i=custody(id);if(i<0||!working(l,id,WorkshopLedger.Profession.LOGISTICS,1)||!l.daily(id).can(false)||!l.canPayWorks(id,COURIER_PAY))return false;
        var x=lots.get(i);if(x.phase!=Phase.CHECKED||x.deadline<=l.activeTicks())return false;
        lots.set(i,new Lot(x.supplier,id,null,Phase.DELIVERED,0,0));
        l.payWorks(id,COURIER_PAY,WorkshopLedger.Profession.LOGISTICS,25,100);l.setDirty();return true;
    }
    boolean installable(WorkshopLedger l,UUID id,Container inv,int slots){
        int i=first(Phase.DELIVERED);
        if(i<0||!working(l,id,WorkshopLedger.Profession.MECHANIC,2)||!l.canAcceptJob(id,false)||!l.canPayWorks(id,INSTALL_PAY))return false;
        var x=lots.get(i);if(id.equals(x.supplier)||id.equals(x.courier))return false;
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return false;
        for(int k=0;k<copy.getContainerSize();k++)if(copy.getItem(k).is(WorkshopContent.REPAIR_KIT.get())&&!MetroCrime.stolen(copy.getItem(k)))return true;
        return false;
    }
    boolean install(WorkshopLedger l,UUID id,Container inv,int slots){
        int i=first(Phase.DELIVERED);
        if(!installable(l,id,inv,slots))return false;
        var x=lots.get(i);
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return false;
        int n=copy.getContainerSize();boolean found=false;
        for(int k=0;k<n;k++){var s=copy.getItem(k);if(!s.is(WorkshopContent.REPAIR_KIT.get())||MetroCrime.stolen(s))continue;
            var rest=s.copy();rest.shrink(1);copy.setItem(k,rest.isEmpty()?ItemStack.EMPTY:rest);found=true;break;}
        if(!found)return false;
        InventoryOps.apply(inv,IndustrialInventory.snapshot(copy));
        lots.set(i,new Lot(x.supplier,x.courier,id,Phase.INSTALLED,0,0));
        l.payWorks(id,INSTALL_PAY,WorkshopLedger.Profession.MECHANIC,35,110);l.setDirty();return true;
    }
    boolean returnCargo(WorkshopLedger l,UUID id){
        int i=custody(id);if(i<0)return false;var x=lots.get(i);
        lots.set(i,new Lot(x.supplier,null,null,Phase.STORED,0,0));l.setDirty();return true;
    }
    void expire(WorkshopLedger l){
        for(int i=0;i<lots.size();i++){var x=lots.get(i);if((x.phase==Phase.CARRYING||x.phase==Phase.CHECKED)&&x.deadline<=l.activeTicks()){
            lots.set(i,new Lot(x.supplier,null,null,Phase.STORED,0,0));l.setDirty();
        }}
    }
    String detail(WorkshopLedger l){
        if(!l.story.frontierOpen())return "Obra clausurada. Falta el pacto de Folio 17.";
        return "Obra oriental · "+installed()+"/8 módulos instalados · "+lots.size()+"/8 financiados · almacén "+count(Phase.STORED)+" · tránsito "+(count(Phase.CARRYING)+count(Phase.CHECKED))+" · montaje "+count(Phase.DELIVERED)+" · "+escrow()+" cr reservados. "+(open()?"Paso público operativo.":"6 CH + 2 EL originales por módulo (1 T2+ de cada familia); 1 kit limpio por montaje. Pagos: 106/48/80 cr; caja industrial financia 234 cr por módulo.");
    }
    static List<BlockPos> terminals(){var result=new ArrayList<>(List.of(DEPOT,SCALE,TERMINAL));result.addAll(MetroPassage.workstations());return List.copyOf(result);}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id,Container inv,int slots){
        var c=l.metroCollective;if(!l.metroEnabled()||!l.story.frontierOpen()||c.open()||!DistrictStory.eligible(l,id))return null;
        var skill=l.welcome.focus(id);int i=c.custody(id);
        if(i>=0){var x=c.lots.get(i);return new LinkMissionGuide.Objective(ID,"Obra oriental · carga "+(i+1),x.phase==Phase.CHECKED?"Entrega el paquete en obra":"Registra el paquete en la báscula",x.phase==Phase.CHECKED?TERMINAL:SCALE,Math.max(0,(x.deadline-l.activeTicks())/20),"s activos");}
        if(!l.canAcceptJob(id,false))return null;
        if(skill==WorkshopLedger.Profession.RECOVERY&&l.profession(id,skill).level()>=2&&c.lots.size()<PACKAGES&&l.canFundWorks(id,PACKAGE_COST,RECOVERY_PAY)&&materialPlan(inv,slots)!=null)
            return new LinkMissionGuide.Objective(ID,"Obra oriental · suministro","Aporta un lote original en Puerto Seco",DEPOT,-1,"");
        if(skill==WorkshopLedger.Profession.LOGISTICS&&c.first(Phase.STORED)>=0)
            return new LinkMissionGuide.Objective(ID,"Obra oriental · transporte","Retira un paquete de obra en Puerto Seco",DEPOT,-1,"");
        if(skill==WorkshopLedger.Profession.MECHANIC&&c.installable(l,id,inv,slots))
            return new LinkMissionGuide.Objective(ID,"Obra oriental · montaje","Desciende y trabaja en el siguiente tramo con un kit limpio",MetroPassage.workstation(c.installed()),-1,"");
        return null;
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var c=l.metroCollective;var id=p.getUUID();
        if(!terminals().stream().anyMatch(pos->MetroLife.at(p,pos)))return msg(p,"Visita el almacén, báscula, recepción o banco de montaje de la obra.",false);
        if(!l.story.frontierOpen())return msg(p,c.detail(l),false);
        var skill=l.welcome.focus(id);
        if("contribute".equals(action)){
            if(MetroLife.at(p,DEPOT))action=skill==WorkshopLedger.Profession.RECOVERY?"deposit":"pickup";
            else if(MetroLife.at(p,SCALE))action="inspect";
            else if(MetroLife.at(p,TERMINAL))action=c.carrying(id)?"deliver":"status";
            else action="install";
        }
        if("install".equals(action))return MetroWorksService.start(p,l);
        boolean ok=switch(action){
            case "deposit"->MetroLife.at(p,DEPOT)&&c.deposit(l,id,p.getInventory(),36);
            case "pickup"->MetroLife.at(p,DEPOT)&&c.pickup(l,id);
            case "inspect"->MetroLife.at(p,SCALE)&&c.inspect(l,id);
            case "deliver"->MetroLife.at(p,TERMINAL)&&c.deliver(l,id);
            case "return"->MetroLife.at(p,DEPOT)&&c.returnCargo(l,id);
            default->{return msg(p,c.detail(l)+" · Agáchate y pulsa para la etapa local; /district metro relay return para devolver carga.",true);}
        };
        
        return msg(p,(ok?"Operación certificada. ":"No disponible: comprueba oficio, rango, plazo, fondos, materiales, horario y cupo. ")+c.detail(l),ok);
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putInt("Schema",2);var list=new net.minecraft.nbt.ListTag();
        for(var x:lots){var row=new CompoundTag();row.putUUID("Supplier",x.supplier);if(x.courier!=null)row.putUUID("Courier",x.courier);if(x.installer!=null)row.putUUID("Installer",x.installer);row.putString("Phase",x.phase.name());row.putLong("Deadline",x.deadline);row.putLong("ReadyAt",x.readyAt);list.add(row);}
        t.put("Lots",list);return t;
    }
    void load(CompoundTag t){
        lots.clear();
        if(!t.contains("Schema")){if(!t.isEmpty())throw new IllegalStateException("V9 prototype project cannot migrate; fresh alpha required");return;}
        if(t.getInt("Schema")!=2)throw new IllegalStateException("Invalid public works schema");
        var list=t.getList("Lots",10);if(list.size()>PACKAGES)throw new IllegalStateException("Too many works packages");
        var inTransit=new java.util.HashSet<UUID>();
        for(int i=0;i<list.size();i++){
            var row=list.getCompound(i);var x=new Lot(row.getUUID("Supplier"),row.hasUUID("Courier")?row.getUUID("Courier"):null,row.hasUUID("Installer")?row.getUUID("Installer"):null,Phase.valueOf(row.getString("Phase")),row.getLong("Deadline"),row.getLong("ReadyAt"));
            boolean transit=x.phase==Phase.CARRYING||x.phase==Phase.CHECKED;
            if((x.phase!=Phase.STORED)!=(x.courier!=null)||(x.phase==Phase.INSTALLED)!=(x.installer!=null)||transit!=(x.deadline>0)||x.readyAt!=0||x.deadline<0||x.readyAt<0||x.supplier.equals(x.courier)||x.supplier.equals(x.installer)||x.courier!=null&&x.courier.equals(x.installer)||transit&&!inTransit.add(x.courier))throw new IllegalStateException("Invalid project custody");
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
