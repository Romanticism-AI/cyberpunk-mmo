package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;

/** Read-only destinations from active contracts; never accepts player coordinates or grants access. */
final class LinkMissionGuide {
    record Objective(String id, String title, String action, BlockPos target, long seconds, String timing) {}
    static List<Objective> objectives(WorkshopLedger ledger, UUID player) {
        return objectives(ledger,player,null,0);
    }
    static List<Objective> objectives(WorkshopLedger ledger, UUID player,net.minecraft.world.Container inventory,int slots) {
        if (!ledger.mapBound()) return List.of();
        var result = new ArrayList<Objective>();
        var g = WorkerCycle.Layout.district();
        if (player.equals(ledger.owner())) {
            boolean known=inventory!=null&&slots>=1&&slots<=inventory.getContainerSize();
            int ch=known?Math.min(3,InventoryOps.count(inventory,slots,WorkshopContent.SCRAP.get())):0;
            int el=known?Math.min(1,InventoryOps.count(inventory,slots,WorkshopContent.ELECTRONICS.get())):0;
            boolean gathering=known&&(ch<3||el<1);
            String action="Entregar 3 CH y 1 EL al emisor";
            BlockPos target=ledger.supplyPriority()?g.fixer():g.mechanic();
            if(gathering){
                String counts=" · CH "+ch+"/3 · EL "+el+"/1";
                if(ch<3){
                    boolean buy=ledger.tradeCheck(player,inventory,slots,WorkshopContent.SCRAP.get(),true,1)==WorkshopLedger.Trade.BOUGHT;
                    target=buy?g.merchant():starterScrap(g);
                    action=(buy?"Compra la chatarra que falta con Nela":"Recupera chatarra T1 con la mano vacía")+counts;
                }else if(ledger.tradeCheck(player,inventory,slots,WorkshopContent.ELECTRONICS.get(),true,1)==WorkshopLedger.Trade.BOUGHT){
                    target=g.merchant();action="Compra el componente con Nela"+counts;
                }else if(hasComponentTool(ledger,player,inventory,slots)){
                    target=g.collect();action="Recupera un componente T1 con tu herramienta compatible"+counts;
                }else if(RecoveryTiers.canMake(ledger,player,inventory,slots,RecoveryTiers.Tool.WRENCH)){
                    target=g.mechanic();action="Fabrica una llave T1 con Taro (2 CH); después recupera el componente y repón la chatarra usada"+counts;
                }else{
                    target=starterScrap(g);action="Necesitas una llave T1 para los componentes. Reúne 2 CH adicionales y consulta a Taro cuando atienda"+counts;
                }
            }
            result.add(new Objective("supply", ledger.supplyPriority()?"Emergencia de Mara":"Suministros de Taro",action,
                    target, Math.max(0,ledger.supplyRemaining()/20), "s de plazo restante"));
        }
        var lot = ledger.activeDelivery(player);
        if (MetroFreight.route(lot)!=null)result.add(MetroFreight.objective(ledger,lot));
        else if (lot != null) {
            boolean pickup = lot.state() == DeliveryLot.State.RESERVED;
            result.add(new Objective("transport", "Transporte", pickup ? "Recoger " + lot.quantity() + " CH con Nela" : "Entregar " + lot.quantity() + " CH a Taro",
                    pickup ? g.merchant() : g.mechanic(), ledger.deliveryRemaining(lot.id()) / 20, "s activos"));
        }
        var mechanic = ledger.mechanicJob();
        if (mechanic != null && player.equals(mechanic.owner())) {
            result.add(new Objective("mechanic", "Fabricación", "Trabajar " + mechanic.quantity() + " kits en el banco de Taro",
                    g.mechanic(), Math.max(0, (mechanic.deadline() - ledger.activeTicks()) / 20), "s activos"));
        }
        var community=ledger.community.order();
        if(community!=null&&player.equals(community.owner())){
            boolean known=inventory!=null&&slots>=1&&slots<=inventory.getContainerSize();
            int carried=known?Math.min(CommunitySupply.ORDER_QTY,InventoryOps.count(inventory,slots,WorkshopContent.BIOPROTEIN.get())
                +InventoryOps.count(inventory,slots,WorkshopContent.RAT_CARCASS.get())+InventoryOps.count(inventory,slots,WorkshopContent.SEWER_MEAT.get())):0;
            boolean gathering=known&&carried<CommunitySupply.ORDER_QTY&&ledger.sewerEnabled();
            String action=gathering?"Reúne provisiones en U01 · "+carried+"/"+CommunitySupply.ORDER_QTY:
                "Entrega "+CommunitySupply.ORDER_QTY+" unidades proteicas (biomasa, carne o cuerpos de rata) a Ivo"+(known?" · "+carried+"/"+CommunitySupply.ORDER_QTY:"");
            result.add(new Objective("community","Abastecimiento comunitario",action,gathering?SewerZone.APPROACH:g.food(),Math.max(0,(community.deadline()-ledger.activeTicks())/20),"s activos"));
        }
        var kitchen=ledger.kitchenJob();
        if(kitchen!=null&&player.equals(kitchen.owner()))result.add(new Objective("cook","Cocina de Ivo","Preparar "+kitchen.label()+" junto a Ivo",g.food(),Math.max(0,(kitchen.deadline()-ledger.activeTicks())/20),"s activos"));
        var hunt=ledger.huntOrder();
        if(hunt!=null&&player.equals(hunt.owner())){
            int carried=inventory==null||slots<1||slots>inventory.getContainerSize()?0:
                Math.min(HuntOrder.QUANTITY,InventoryOps.count(inventory,slots,WorkshopContent.RAT_CARCASS.get())+InventoryOps.count(inventory,slots,WorkshopContent.SEWER_MEAT.get()));
            boolean ready=carried>=HuntOrder.QUANTITY;
            String action=ready?"Entrega las 2 provisiones a Ivo":"Recoge cuerpos de rata o carne en U01 · "+carried+"/"+HuntOrder.QUANTITY;
            result.add(new Objective("hunt","Abastecimiento U01",action,ready?g.food():SewerZone.APPROACH,Math.max(0,(hunt.deadline()-ledger.activeTicks())/20),"s activos"));
        }
        var chemical=ledger.chemicalJob();
        if(chemical!=null&&player.equals(chemical.owner()))result.add(new Objective("chemist","Laboratorio Q01","Preparar "+chemical.quantity()+" celdas junto a Dra. Selene Voss",ChemicalService.OPERATOR,Math.max(0,(chemical.deadline()-ledger.activeTicks())/20),"s activos"));
        for (var kind : CleanupJob.Kind.values()) {
            var job = ledger.cleanup(kind);
            if (job == null || !player.equals(job.owner())) continue;
            boolean finished = job.remaining() == 0;
            result.add(new Objective(kind.name().toLowerCase(java.util.Locale.ROOT), kind.label,
                    finished ? "Cobrar con " + (kind == CleanupJob.Kind.MARKET ? "Nela" : "Mara")+" o esperar liquidación al vencimiento" : "Retirar " + job.remaining() + " residuos",
                    finished ? (kind == CleanupJob.Kind.MARKET ? g.merchant() : g.fixer()) : CleanupService.bin(kind),
                    Math.max(0, (job.deadline() - ledger.activeTicks()) / 20), "s activos"));
        }
        var narrative=DistrictStory.objective(ledger,player,inventory,slots);
        if(narrative!=null)result.add(narrative);
        var metro=MetroCollective.objective(ledger,player,inventory,slots);if(metro!=null)result.add(metro);
        var supply=MetroImportService.objective(ledger,player);if(supply!=null)result.add(supply);
        var foundry=MetroFoundryService.objective(ledger,player);if(foundry!=null)result.add(foundry);
        var export=MetroExport.objective(ledger,player);if(export!=null)result.add(export);
        var social=MetroSocialRun.objective(ledger,player);if(social!=null)result.add(social);
        var neighborhood=MetroNeighborhoodWater.objective(ledger,player);if(neighborhood!=null)result.add(neighborhood);
        var trauma=MetroTrauma.objective(ledger,player);if(trauma!=null)result.add(trauma);
        var meal=MetroMealService.objective(ledger,player);if(meal!=null)result.add(meal);
        var kit=MetroKitFreight.objective(ledger,player);if(kit!=null)result.add(kit);
        var gallery=MetroMicrozones.objective(ledger,player);if(gallery!=null)result.add(gallery);
        var sorting=MetroSorting.objective(ledger,player);if(sorting!=null)result.add(sorting);
        var substation=MetroSubstation.objective(ledger,player);if(substation!=null)result.add(substation);
        var triage=MetroTriage.objective(ledger,player);if(triage!=null)result.add(triage);
        var waiting=MetroTriageWaiting.objective(ledger,player);if(waiting!=null)result.add(waiting);
        var customs=MetroCustoms.objective(ledger,player);if(customs!=null)result.add(customs);
        var walkway=MetroWalkway.objective(ledger,player);if(walkway!=null)result.add(walkway);
        var night=MetroNightExchange.objective(ledger,player);if(night!=null)result.add(night);
        for(var zone:DangerZones.Zone.values()){var permit=MetroLicenses.objective(ledger,player,zone);if(permit!=null)result.add(permit); }
        var order=MetroPlayerOrders.objective(ledger,player);if(order!=null)result.add(0,order);
        // Optional, private navigation for holders of exact, still returnable goods.
        // Case-specific IDs prevent an old tracked route from attaching to a later theft.
        if(ledger.metroEnabled()&&inventory!=null&&slots>=1&&slots<=inventory.getContainerSize()){
            for(var site:MetroCrime.Site.values()){
                var loss=ledger.metroIncidents.get(site);
                if(loss==null||!loss.active(ledger.activeTicks()))continue;
                int units=0;
                for(int slot=0;slot<DistrictInventory.usable(inventory,slots);slot++)
                    units=Math.max(units,ledger.restitutionOffer(player,inventory,slots,slot,site));
                if(units>0)result.add(new Objective("loss_return:"+loss.key(),"Devolución voluntaria · "+MetroIncidents.label(site,loss),
                    "Selecciona la mercancía identificada y acude al control local. Hasta "+units+" u. por operación. Sin pago ni anulación de sanciones.",
                    MetroIncidents.control(site,loss),Math.max(0,(MetroIncidents.WINDOW-(ledger.activeTicks()-loss.tick()))/20),"s activos"));
            }
        }
        return List.copyOf(result);
    }
    static BlockPos starterScrap(WorkerCycle.Layout g){return g.scrapNodes().getFirst().north();}
    private static boolean hasComponentTool(WorkshopLedger l,UUID player,net.minecraft.world.Container inventory,int slots){
        var node=RecoveryTiers.node(WorkerCycle.Layout.district().node(),(RecoveryNodeBlock)WorkshopContent.ELECTRONICS_NODE.get());
        int level=DistrictTalents.level(l,player),rank=l.profession(player,WorkshopLedger.Profession.RECOVERY).level();
        for(int i=0;i<DistrictInventory.usable(inventory,slots);i++)
            if(RecoveryTiers.allowedFor(node,level,rank,inventory.getItem(i)))return true;
        return false;
    }
    static String direction(double dx, double dz) {
        if (Math.hypot(dx, dz) < 2) return "junto al destino";
        double angle = Math.atan2(dx, -dz);
        int sector = Math.floorMod((int)Math.round(angle / (Math.PI / 4)), 8);
        return new String[]{"N", "NE", "E", "SE", "S", "SO", "O", "NO"}[sector];
    }
}
