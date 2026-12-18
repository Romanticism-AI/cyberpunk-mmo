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
    private final PizzaKitchen pizza;private final Clinic clinic;private final IndustrialCooperation industry;
    private final WaterCooperation water;private final RelayCommons relay;private final ContainmentOperation containment;private final NightSupply nightSupply;
    WorkBoard(ResidentEconomy e,Canteen food,UtilityService utility,UrbanServices urban,PriorityContracts priority,ChemicalWorks chemical,DistrictCampaign campaign,Sanitation cleanup,
        PizzaKitchen pizza,Clinic clinic,IndustrialCooperation industry,WaterCooperation water,RelayCommons relay,ContainmentOperation containment,NightSupply nightSupply){
        this.e=e;this.food=food;this.utility=utility;this.urban=urban;this.priority=priority;this.chemical=chemical;this.campaign=campaign;this.cleanup=cleanup;
        this.pizza=pizza;this.clinic=clinic;this.industry=industry;this.water=water;this.relay=relay;this.containment=containment;this.nightSupply=nightSupply;
    }
    List<Entry> entries(UUID p,int tick,int day){
        List<Entry> out=new ArrayList<>();boolean shift=tick%24000>=6000&&tick%24000<18000;
        var career=e.career(p);boolean unclaimed=e.intro(p)!=ResidentEconomy.CLAIMED;
        var cargo=e.delivery(p);int qty=e.deliveryOffer(p,day);
        out.add(new Entry("Transporte de mercancía",cargo!=null?"Custodia "+cargo.quantity()+" CH · "+seconds(cargo.deadline(),tick):qty>0?qty+" CH · "+(20+5*qty)+" cr · 1 cupo":"Sin lote, caja o cupo disponible",
            cargo!=null?State.RESERVED:!shift?State.CLOSED:qty>0?State.READY:State.PREPARE,cargo!=null&&cargo.phase()==2?TARO:NELA));
        if(e.career(p)==ResidentEconomy.Career.LOGISTICS){
            var freight=e.surplus();var lot=freight.custody(p);var offer=freight.quote(p,tick);
            out.add(new Entry("Flete de excedentes a Aduana",lot!=null?"8 CH · "+lot.wage()+" cr · "+seconds(lot.due(),tick):freight.status(tick),lot!=null?State.RESERVED:offer!=null?State.READY:State.PREPARE,lot!=null?WATER_DEPOT:NELA));
        }
        var locker=food.locker();
        if(e.career(p)==ResidentEconomy.Career.TRADER||e.career(p)==ResidentEconomy.Career.COOK||locker.lot(p)>0)
            out.add(new Entry("Consignar raciones nocturnas",locker.status(tick)+" · "+NightLocker.SELLER_PAY+" cr al vender cada ración · propias: "+locker.lot(p),locker.deposit(p,tick)!=null||locker.reclaim(p,tick)!=null?State.READY:State.PREPARE,NIGHT_LOCKER));
        if(e.career(p)==ResidentEconomy.Career.TRADER)
            out.add(new Entry("Revisar lote de cocinero",locker.status(tick)+" · 1 cr por venta · sin pagar anticipo",locker.brokerQuote(p,tick)!=null?State.READY:State.PREPARE,NIGHT_LOCKER));
        if(NightLocker.salesShift(tick))
            out.add(new Entry("Comprar ración nocturna",locker.status(tick)+" · "+NightLocker.PRICE+" cr",locker.quote(p,tick)!=null?State.READY:State.PREPARE,NIGHT_LOCKER));
        var hydraulic=utility.freight();var hydraulicLot=hydraulic.custody(p);
        if(e.career(p)==ResidentEconomy.Career.TRADER)
            out.add(new Entry("Pedido hidráulico en Nela",hydraulic.status(tick)+" · "+PumpFreight.BROKER+" cr de gestión",hydraulic.order(p,tick)!=null?State.READY:State.PREPARE,NELA));
        if(e.career(p)==ResidentEconomy.Career.LOGISTICS)
            out.add(new Entry("Transporte de kit hidráulico",hydraulicLot!=null?"2 CH + 1 EL · "+PumpFreight.COURIER+" cr · "+seconds(hydraulicLot.due(),tick):hydraulic.status(tick),
                hydraulicLot!=null?State.RESERVED:hydraulic.quote(p,tick)!=null?State.READY:State.PREPARE,hydraulicLot!=null?FILTER:NELA));
        var nightLot=nightSupply.custody(p);var nightOffer=nightSupply.quote(p,tick,day);
        if(nightLot!=null||e.career(p)==ResidentEconomy.Career.LOGISTICS){
            out.add(new Entry("Reparto a La Fosa",nightLot!=null?nightLot.rations()+" raciones + "+nightLot.water()+" aguas · "+seconds(nightLot.deadline(),tick)+" · depósito 12–23 tras 45 s":
                nightOffer!=null?nightOffer.rations()+" raciones + "+nightOffer.water()+" aguas · 6 cr · XP solo con cupo":nightSupply.status(tick),
                nightLot!=null?State.RESERVED:nightOffer!=null?State.READY:tick%24000>=12000&&tick%24000<18000?State.PREPARE:State.CLOSED,nightLot!=null?NIGHT_RECEIVER:IVO));
        }
        var coop=food.dispatch();var coopLot=coop.custody(p);
        if(e.career(p)==ResidentEconomy.Career.LOGISTICS){
            var offer=coop.quote(p,tick);
            out.add(new Entry("Reparto cooperativo",coopLot!=null?"4 raciones · 6 cr · "+seconds(coopLot.due(),tick):coop.status(tick),
                coopLot!=null?State.RESERVED:offer!=null?State.READY:State.PREPARE,coopLot!=null?IVO:FOSA_PREP));
        }
        if(career==ResidentEconomy.Career.COOK)
            out.add(new Entry("Consignar al comedor central","4 raciones propias · 17 cr · "+coop.status(tick),coop.producer(p,tick)!=null?State.READY:State.PREPARE,FOSA_PREP));
        var kit=e.mechanic(p);
        if(kit!=null||unclaimed||career==ResidentEconomy.Career.MECHANIC)
        out.add(new Entry("Montaje de kit",kit!=null?(tick>=kit.ready()?"Listo · ":"En preparación · ")+seconds(kit.deadline(),tick):"14 cr · 1 cupo · requiere stock y oficio compatible",
            kit!=null?State.RESERVED:!shift?State.CLOSED:e.mechanicOffer(p,day,tick)?State.READY:State.PREPARE,TARO));
        var kitchen=food.job(p);boolean night=Canteen.nightShift(tick),nightJob=kitchen!=null&&Canteen.nightShift(kitchen.ready());
        if(kitchen!=null||unclaimed||career==ResidentEconomy.Career.COOK)
        out.add(new Entry("Encargo de cocina",kitchen!=null?(tick>=kitchen.ready()?"Listo · ":"En preparación · ")+seconds(kitchen.due(),tick):"4 cr · 1 cupo · lotes "+food.batches(tick)+"/"+Canteen.MAX_BATCHES+" · "+(food.rationsAt(tick)<=Canteen.CRITICAL_RATIONS?"escasez":"turno normal"),
            kitchen!=null?State.RESERVED:!shift&&!night?State.CLOSED:food.offer(p,day,tick)?State.READY:State.PREPARE,kitchen!=null?(nightJob?FOOD:IVO):night?FOOD:IVO));
        if(e.career(p)==ResidentEconomy.Career.COOK)
            out.add(new Entry("Mesa de preparación privada","2 cuerpos + 2 cr → 2 raciones; añade 2 remolachas → 4 · "+food.privateStatus(tick,night)+" · sin cupo",
                !shift&&!night?State.CLOSED:(food.privateQuote(p,tick,night)!=null||food.mixedQuote(p,tick,night)!=null)?State.READY:State.PREPARE,night?FOOD:IVO));
        if(e.career(p)==ResidentEconomy.Career.COOK)
            out.add(new Entry("Cocina cooperativa",food.annexStatus(tick)+" · propia · 2 cuerpos y 2 cr; mezcla 2 remolachas",
                !Canteen.annexShift(tick)?State.CLOSED:food.annexQuote(p,tick)!=null||food.annexMixedQuote(p,tick)!=null?State.READY:State.PREPARE,FOSA_PREP));
        if(e.career(p)==ResidentEconomy.Career.COOK||e.career(p)==ResidentEconomy.Career.TRADER)
            out.add(new Entry("Abastecer comedor", "2 raciones propias · 10 cr · stock bajo",!shift&&!night?State.CLOSED:food.rationSupply(p,tick,night)!=null?State.READY:State.PREPARE,night?FOOD:IVO));
        if(e.career(p)==ResidentEconomy.Career.MECHANIC)
            out.add(new Entry("Recambio hidráulico",utility.pumpStatus(tick)+" · "+(utility.pumpKit()?"Kit municipal presente · 10 cr":"Piezas propias · 2 CH + 1 EL"),
                tick%24000<6000||tick%24000>=23000?State.CLOSED:utility.pumpQuote(p,tick,day)!=null?State.READY:State.PREPARE,FILTER));
        if(e.career(p)==ResidentEconomy.Career.RECOVERY||e.career(p)==ResidentEconomy.Career.TRADER)
            out.add(new Entry("Abastecer kit de bomba",utility.pumpKit()?"Kit sellado: esperar instalación":"2 CH + 1 EL originales · 30 cr · demanda real",utility.partsQuote(p,tick)!=null?State.READY:State.PREPARE,FILTER));
        var south=utility.south();
        if(south.demand(tick/24000)&&(e.career(p)==ResidentEconomy.Career.MECHANIC||e.career(p)==ResidentEconomy.Career.TRADER||e.career(p)==ResidentEconomy.Career.RECOVERY)){
            boolean mechanic=e.career(p)==ResidentEconomy.Career.MECHANIC;
            out.add(new Entry(mechanic?"Drenaje · abrir balsa":"Drenaje · suministrar rejilla",south.status(tick),
                mechanic?south.serviceQuote(p,tick)!=null?State.READY:State.PREPARE:south.screenQuote(p,tick)!=null?State.READY:State.PREPARE,SOUTH_INTAKE));
        }
        if(e.career(p)==ResidentEconomy.Career.CHEMIST){
            var operator=utility.currentOperator();
            out.add(new Entry("Turno de filtración",operator!=null&&operator.player().equals(p)?operator.served()+"/"+UtilityService.OPERATOR_LIMIT+" servicios · "+seconds(operator.due(),tick):"1 cr por filtración pagada de otro residente · presencia en U02",utility.operatorEligible(p,tick)?State.READY:operator!=null&&operator.player().equals(p)?State.RESERVED:State.PREPARE,FILTER));
        }
        var waste=utility.waste();var residue=waste.claim(p);var wasteOffer=waste.quote(p,tick);
        out.add(new Entry("Retirada de residuos del biofiltro",waste.status(p,tick)+" · "+(waste.claim(p)!=null?waste.claim(p).pay():waste.wage())+" cr · sin cupo",
            residue!=null?State.RESERVED:wasteOffer!=null?State.READY:State.PREPARE,residue!=null?INCIDENT_WASTE:FILTER));
        var pizzaJob=pizza.job(p);
        if(pizzaJob!=null||e.career(p)==ResidentEconomy.Career.COOK)
            out.add(new Entry("Horno · pizza",pizzaJob!=null?(tick>=pizzaJob.ready()?"Listo · ":"En preparación · ")+seconds(pizzaJob.due(),tick):"3 cr · harina y proteína · especialización de cocina",
                pizzaJob!=null?State.RESERVED:!shift?State.CLOSED:pizza.offer(p,tick,day)?State.READY:State.PREPARE,IVO));
        var job=chemical.job(p);
        if(job!=null||career==ResidentEconomy.Career.CHEMIST)
        out.add(new Entry("Conversión química",job!=null?"Lote "+job.quantity()+" · "+seconds(job.due(),tick):"Prácticas químicas "+Integer.bitCount(utility.training(p))+"/2 · demanda de Selene",
            job!=null?State.RESERVED:chemical.offer(p,tick,day)?State.READY:State.PREPARE,CHEMICAL));
        if(career==ResidentEconomy.Career.TRADER)for(var m:ResidentEconomy.Material.values()){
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
        if(e.career(p)==ResidentEconomy.Career.RIPPERDOC){
            boolean qualified=clinic.qualified(p);
            out.add(new Entry(qualified?"Abastecimiento clínico":"Acreditación clínica",qualified?"Implantes, stock y caja clínica · consulta recetas en C01":Integer.bitCount(clinic.training(p))+"/2 prácticas · originales 2 CH + 1 EL",
                shift?State.PREPARE:State.CLOSED,CLINIC));
        }
        var industrialStep=industry.pending()?IndustrialCooperation.Step.ASSEMBLE:IndustrialCooperation.Step.SUPPLY;
        var industrialQuote=industry.quote(p,industrialStep,tick,day);
        out.add(new Entry("Cooperación industrial",industry.status(tick)+" · "+(industrialStep==IndustrialCooperation.Step.SUPPLY?"2 CH + 1 EL · 30 cr":"Montaje · 14 cr"),
            industrialQuote!=null?State.READY:State.PREPARE,industrialStep==IndustrialCooperation.Step.ASSEMBLE?TARO:INDUSTRY));
        var step=switch(water.phase()){
            case EMPTY->WaterCooperation.Step.SUPPLY;case STORED->WaterCooperation.Step.PICKUP;
            case CARRYING->WaterCooperation.Step.INSPECT;case INSPECTED->WaterCooperation.Step.DELIVER;case DELIVERED->WaterCooperation.Step.INSTALL;
        };
        boolean waterReady=false;
        if(step==WaterCooperation.Step.SUPPLY){for(int g=1;g<=3;g++)waterReady|=water.quote(p,step,g,tick,day)!=null;}
        else waterReady=water.quote(p,step,water.grade(),tick,day)!=null;
        var waterDest=switch(step){case SUPPLY,PICKUP->WATER_DEPOT;case INSPECT->WATER;case DELIVER,INSTALL->FILTER;};
        out.add(new Entry("Deuda bajo el asfalto",water.status(tick),water.hasCustody(p,tick)?State.RESERVED:waterReady?State.READY:State.PREPARE,waterDest));
        var relayState=relay.state();
        boolean relayCustody=relay.hasCustody(p,tick),relaySupply=relay.canSupply(p,tick,day),relayTest=relay.canTest(p,RelayCommons.Site.SWITCH,tick,day);
        var relayDest=relayCustody?RELAY_ANTENNA:relayState.due()>tick?RELAY_SWITCH:RELAY_EXCHANGE;
        if(relay.powered(tick))relayDest=RELAY_BOARD;
        out.add(new Entry("Relay Commons",relay.status(tick),relayCustody?State.RESERVED:relaySupply||relayTest?State.READY:State.PREPARE,relayDest));
        boolean deep=campaign.permitted(p,DistrictCampaign.Zone.DEEP);
        out.add(new Entry("Blackwater Works",deep?containment.status(tick):campaign.denial(p,DistrictCampaign.Zone.DEEP),
            State.PREPARE,deep?BLACKWATER:MARA));
        var objectives=campaign.guide(p,tick);
        for(var o:objectives)if(o.available())out.add(new Entry(o.label(),o.detail(),State.PREPARE,o.destination()));
        out.sort(Comparator.comparingInt(a->switch(a.state){case RESERVED->0;case READY->1;case PREPARE->2;case CLOSED->3;}));
        return List.copyOf(out);
    }
    private static DistrictWayfinding.Destination site(UrbanServices.Kind k){return switch(k){case WATER->WATER;case INDUSTRY->INDUSTRY;case FOOD->FOOD;};}
    private static String seconds(int deadline,int tick){return Math.max(0,((long)deadline-tick+19)/20)+" s activos";}
}
