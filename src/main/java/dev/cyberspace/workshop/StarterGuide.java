package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.world.Container;

/** Optional first-day navigation, derived from the actual economy. Never reserves or grants anything. */
final class StarterGuide {
    static final String ID="starter:guide";
    private StarterGuide(){}
    static LinkMissionGuide.Objective resolve(WorkshopLedger l,UUID id,Container inv,int slots){
        if(!l.alphaInstalled()||!l.alphaOpened()||id==null||DistrictTalents.level(l,id)>4||l.completedDistrictJobs(id)>0||l.credits(id)>=WorkshopLedger.RELIEF_MAX_CREDITS
            ||inv==null||slots<1||slots>inv.getContainerSize())return null;
        var g=WorkerCycle.Layout.district();
        // Already accepted work is more important than recommending another job.
        var jobs=LinkMissionGuide.objectives(l,id,inv,slots);
        if(!jobs.isEmpty()){
            var job=jobs.getFirst();
            return new LinkMissionGuide.Objective(ID,"Primeros pasos · encargo activo",job.action(),job.target(),job.seconds(),job.timing());
        }
        if(l.drinkingCheck(id,inv,slots,true)==WorkshopLedger.Trade.BOUGHT)
            return new LinkMissionGuide.Objective(ID,"Primeros pasos · asistencia de Ivo","Solicita una botella y una ración en el comedor. Depende de existencias y cupo diario.",g.food(),-1,"");
        int scrap=InventoryOps.count(inv,slots,WorkshopContent.SCRAP.get());
        if(l.workHours()&&scrap>0&&l.tradeCheck(id,inv,slots,WorkshopContent.SCRAP.get(),false,1)==WorkshopLedger.Trade.SOLD)
            return new LinkMissionGuide.Objective(ID,"Primeros pasos · vender material","Vende chatarra a Nela si necesitas créditos; también puedes conservar 2 CH para fabricar la llave T1.",g.merchant(),-1,"");
        if(l.deliveryOffer(id)>0)
            return new LinkMissionGuide.Objective(ID,"Primeros pasos · transporte","Consulta a Taro por un transporte sin coste de entrada. Recoge la carga de Nela y entrégala en el taller.",g.mechanic(),-1,"");
        if(l.kitchenOffer(id)>=2)
            return new LinkMissionGuide.Objective(ID,"Primeros pasos · cocina","Consulta el pedido de raciones de Ivo: usa insumos del comedor, sin adelantar créditos.",g.food(),-1,"");
        if(l.cleanupOffer(CleanupJob.Kind.MARKET,id)==WorkshopLedger.CleanupResult.OK)
            return new LinkMissionGuide.Objective(ID,"Primeros pasos · limpieza","Consulta a Nela por residuos del mercado. No necesitas comprar materiales.",g.merchant(),-1,"");
        return new LinkMissionGuide.Objective(ID,"Primeros pasos · recuperación","Acércate al nodo de chatarra T1 y pulsa clic derecho con la mano vacía. Hay otro nodo cuatro bloques al sur. Los depósitos son compartidos y se agotan.",LinkMissionGuide.starterScrap(g),-1,"");
    }
    static LinkPhoneView.Row row(LinkMissionGuide.Objective o,double x,double y,double z,String tracking){
        return new LinkPhoneView.Row(o.id(),"guide",o.title(),"Orientación opcional · "+LinkTracking.detail3d(o,x,y,z),
            o.action()+" No es un contrato ni garantiza atención. Puedes seguir otra profesión cuando quieras.",false,false,o.id().equals(tracking)?"TRACKED":"");
    }
}
