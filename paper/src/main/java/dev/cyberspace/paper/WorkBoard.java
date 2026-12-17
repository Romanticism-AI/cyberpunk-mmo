package dev.cyberspace.paper;
import java.util.*;
import static dev.cyberspace.paper.DistrictWayfinding.Destination.*;
/** Read-only work directory. Every opportunity is derived from the real ledger;
 * only the local service can reserve, charge, or settle it. */
final class WorkBoard {
    enum State{READY,RESERVED,PREPARE,CLOSED}
    record Entry(String label,String detail,State state,DistrictWayfinding.Destination destination){}
    private final ResidentEconomy e;private final Canteen food;private final UtilityService utility;
    private final UrbanServices urban;private final PriorityContracts priority;private final ChemicalWorks chemical;
    private final DistrictCampaign campaign;private final Sanitation cleanup;
    WorkBoard(ResidentEconomy e,Canteen food,UtilityService utility,UrbanServices urban,PriorityContracts priority,ChemicalWorks chemical,DistrictCampaign campaign,Sanitation cleanup){
        this.e=e;this.food=food;this.utility=utility;this.urban=urban;this.priority=priority;this.chemical=chemical;this.campaign=campaign;this.cleanup=cleanup;
    }
    List<Entry> entries(UUID p,int tick,int day){
        List<Entry> out=new ArrayList<>();boolean shift=tick%24000>=6000&&tick%24000<18000;
        var cargo=e.delivery(p);int qty=e.deliveryOffer(p,day);
        out.add(new Entry("Transporte de mercancía",cargo!=null?"Custodia "+cargo.quantity()+" CH · "+seconds(cargo.deadline(),tick):qty>0?qty+" CH · "+(20+5*qty)+" cr · 1 cupo":"Sin lote, caja o cupo disponible",
            cargo!=null?State.RESERVED:!shift?State.CLOSED:qty>0?State.READY:State.PREPARE,cargo!=null&&cargo.phase()==2?TARO:NELA));
        var kit=e.mechanic(p);
        out.add(new Entry("Montaje de kit",kit!=null?(tick>=kit.ready()?"Listo · ":"En preparación · ")+seconds(kit.deadline(),tick):"14 cr · 1 cupo · requiere stock y oficio compatible",
            kit!=null?State.RESERVED:!shift?State.CLOSED:e.mechanicOffer(p,day,tick)?State.READY:State.PREPARE,TARO));
        var kitchen=food.job(p);
        out.add(new Entry("Encargo de cocina",kitchen!=null?(tick>=kitchen.ready()?"Listo · ":"En preparación · ")+seconds(kitchen.due(),tick):"4 cr · 1 cupo · depende de proteína y demanda",
            kitchen!=null?State.RESERVED:!shift?State.CLOSED:food.offer(p,day,tick)?State.READY:State.PREPARE,IVO));
        var job=chemical.job(p);
        out.add(new Entry("Conversión química",job!=null?"Lote "+job.quantity()+" · "+seconds(job.due(),tick):"Prácticas químicas "+Integer.bitCount(utility.training(p))+"/2 · demanda de Selene",
            job!=null?State.RESERVED:chemical.offer(p,tick,day)?State.READY:State.PREPARE,CHEMICAL));
        for(var m:ResidentEconomy.Material.values()){
            var quote=e.procurement(p,m,day,tick/24000);
            out.add(new Entry("Pedido · "+m.label,quote==null?"Comerciante · original · depende de demanda y cupo":quote.quantity()+" unidades · "+quote.total()+" cr · 1 cupo",
                !shift?State.CLOSED:quote!=null?State.READY:State.PREPARE,NELA));
        }
        for(var kind:UrbanServices.Kind.values()){
            var q=urban.quote(p,kind,tick,day);
            out.add(new Entry(kind.label,kind.input+" · "+kind.pay+" cr · "+urban.status(kind,tick),
                q!=null?State.READY:kind.regular(tick)||urban.emergency(kind)?State.PREPARE:State.CLOSED,site(kind)));
        }
        var urgent=priority.order(p);
        for(var kind:PriorityContracts.Kind.values()){
            boolean own=urgent!=null&&urgent.kind()==kind;
            var quote=priority.quote(p,kind,tick,day);
            String detail=kind.inputs()+" · "+kind.pay+" cr · "+(own?seconds(urgent.deadline(),tick):quote!=null?"Reserva en Mara":priority.critical(kind)?"Escasez · espera o requisitos":"Sin escasez crítica");
            out.add(new Entry("Prioridad · "+kind.site.label,detail,own?State.RESERVED:!shift?State.CLOSED:quote!=null?State.READY:State.PREPARE,own?site(kind.site):MARA));
        }
        var claim=cleanup.claim(p);
        for(var kind:Sanitation.Kind.values()){
            var j=cleanup.job(kind);boolean own=claim!=null&&claim.kind()==kind;
            out.add(new Entry(kind.label,j.left()+" residuos · "+kind.pay+" cr/unidad · R"+kind.rank,
                own?State.RESERVED:!shift?State.CLOSED:j.left()>0&&j.claimed()==0&&cleanup.eligible(p,kind)&&claim==null?State.READY:State.PREPARE,
                own?(kind==Sanitation.Kind.MARKET?MARKET_WASTE:INCIDENT_WASTE):kind==Sanitation.Kind.MARKET?NELA:MARA));
        }
        var objectives=campaign.guide(p,tick);
        for(var o:objectives)if(o.available())out.add(new Entry(o.label(),o.detail(),State.PREPARE,o.destination()));
        out.sort(Comparator.comparingInt(a->switch(a.state){case RESERVED->0;case READY->1;case PREPARE->2;case CLOSED->3;}));
        return List.copyOf(out);
    }
    private static DistrictWayfinding.Destination site(UrbanServices.Kind k){return switch(k){case WATER->WATER;case INDUSTRY->INDUSTRY;case FOOD->FOOD;};}
    private static String seconds(int deadline,int tick){return Math.max(0,((long)deadline-tick+19)/20)+" s activos";}
}
