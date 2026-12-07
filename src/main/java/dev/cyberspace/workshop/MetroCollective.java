package dev.cyberspace.workshop;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** One permanent municipal project. Three actual professions, three accounts, no private unlocks. */
final class MetroCollective {
    static final String ID="story:metro_relay";
    static final BlockPos TERMINAL=MetroDistrict.p(242,34);
    private UUID recovery,logistics,mechanic;
    boolean open(){return mechanic!=null;}
    private boolean allowed(WorkshopLedger l,UUID id,WorkshopLedger.Profession profession){
        return l.metroEnabled()&&l.story.frontierOpen()&&DistrictStory.eligible(l,id)&&l.welcome.focus(id)==profession;
    }
    boolean contribute(WorkshopLedger l,UUID id,Container inv,int slots){
        if(id==null||!l.workHours()||open()||inv==null||slots<1||slots>inv.getContainerSize())return false;
        if(recovery==null&&allowed(l,id,WorkshopLedger.Profession.RECOVERY)){
            var plan=UrbanEvents.inputs(inv,slots,UrbanEvents.Kind.INDUSTRY);if(plan==null)return false;
            InventoryOps.apply(inv,plan);recovery=id;l.setDirty();return true;
        }
        if(recovery!=null&&logistics!=null&&!id.equals(recovery)&&!id.equals(logistics)&&allowed(l,id,WorkshopLedger.Profession.MECHANIC)){
            var plan=InventoryOps.planExchange(inv,slots,new ItemStack[]{new ItemStack(WorkshopContent.REPAIR_KIT.get())},new ItemStack[0]);
            if(plan==null)return false;
            InventoryOps.apply(inv,plan);mechanic=id;l.setDirty();return true;
        }
        return false;
    }
    // Called only by successful regional freight settlement, after money and stock move.
    boolean freight(WorkshopLedger l,UUID id){
        if(id==null||recovery==null||logistics!=null||id.equals(recovery)||!allowed(l,id,WorkshopLedger.Profession.LOGISTICS))return false;
        logistics=id;l.setDirty();return true;
    }
    String detail(WorkshopLedger l){
        if(!l.story.frontierOpen())return "Clausurado por daños estructurales. Primero debe concluir el pacto del distrito (Folio 17).";
        if(recovery==null)return "0/3 · Un recolector especializado aporta 2 CH y 1 EL T1 estándar de recuperación original en la consola.";
        if(logistics==null)return "1/3 · Un repartidor especializado distinto completa un flete de Calderas o Puerto Seco.";
        if(mechanic==null)return "2/3 · Un mecánico especializado distinto instala un kit de reparación en la consola.";
        return "3/3 · Compuerta habilitada para todo el distrito. Usa las escaleras del conducto inferior; no hay teletransporte.";
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id,Container inv,int slots){
        var c=l.metroCollective;if(!l.metroEnabled()||!l.story.frontierOpen()||c.open()||!DistrictStory.eligible(l,id))return null;
        var skill=l.welcome.focus(id);
        if(c.recovery==null&&skill==WorkshopLedger.Profession.RECOVERY&&UrbanEvents.inputs(inv,slots,UrbanEvents.Kind.INDUSTRY)!=null)
            return new LinkMissionGuide.Objective(ID,"Paso oriental · contribución",c.detail(l),TERMINAL,-1,"");
        if(c.logistics==null&&c.recovery!=null&&skill==WorkshopLedger.Profession.LOGISTICS&&!id.equals(c.recovery)&&l.activeDelivery(id)==null&&l.metroDeliveryOffer(id,MetroFreight.Route.EAST)>0)
            return new LinkMissionGuide.Objective(ID,"Paso oriental · flete",c.detail(l),MetroFreight.Route.EAST.pickup,-1,"");
        if(c.logistics!=null&&skill==WorkshopLedger.Profession.MECHANIC&&!id.equals(c.recovery)&&!id.equals(c.logistics)&&inv!=null&&slots>0&&slots<=inv.getContainerSize()&&InventoryOps.count(inv,slots,WorkshopContent.REPAIR_KIT.get())>=1)
            return new LinkMissionGuide.Objective(ID,"Paso oriental · instalación",c.detail(l),TERMINAL,-1,"");
        return null;
    }
    static int execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var c=l.metroCollective;
        if(!MetroLife.at(p,TERMINAL))return msg(p,"Acércate a la consola de la compuerta oriental.",false);
        if(!"contribute".equals(action))return msg(p,c.detail(l)+" · Clic agachado para aportar, sin salario adicional.",true);
        boolean ok=c.contribute(l,p.getUUID(),p.getInventory(),36);
        if(ok&&c.open())MetroPassage.openEast(p.serverLevel());
        return msg(p,ok?"Contribución registrada para todo el distrito. "+c.detail(l):"Contribución no disponible. "+c.detail(l),ok);
    }
    CompoundTag save(){
        var t=new CompoundTag();if(recovery!=null)t.putUUID("Recovery",recovery);if(logistics!=null)t.putUUID("Logistics",logistics);if(mechanic!=null)t.putUUID("Mechanic",mechanic);return t;
    }
    void load(CompoundTag t){
        recovery=t.hasUUID("Recovery")?t.getUUID("Recovery"):null;logistics=t.hasUUID("Logistics")?t.getUUID("Logistics"):null;mechanic=t.hasUUID("Mechanic")?t.getUUID("Mechanic"):null;
        if(logistics!=null&&(recovery==null||logistics.equals(recovery))||mechanic!=null&&(logistics==null||mechanic.equals(logistics)||mechanic.equals(recovery)))throw new IllegalStateException("Invalid metro collective sequence");
    }
    void validateParticipants(WorkshopLedger l){
        if(recovery!=null&&!allowed(l,recovery,WorkshopLedger.Profession.RECOVERY)||logistics!=null&&!allowed(l,logistics,WorkshopLedger.Profession.LOGISTICS)||mechanic!=null&&!allowed(l,mechanic,WorkshopLedger.Profession.MECHANIC))throw new IllegalStateException("Invalid metro collective participants");
    }
    private static int msg(ServerPlayer p,String text,boolean ok){p.sendSystemMessage(Component.literal(text));return ok?1:0;}
}
