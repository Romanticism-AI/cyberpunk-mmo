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
            String action=gathering?"Consigue materiales en el depósito o mercado · CH "+ch+"/3 · EL "+el+"/1":"Entregar 3 CH y 1 EL al emisor";
            result.add(new Objective("supply", ledger.supplyPriority()?"Emergencia de Mara":"Suministros de Taro",action,
                    gathering?g.depot():ledger.supplyPriority()?g.fixer():g.mechanic(), Math.max(0,ledger.supplyRemaining()/20), "s de plazo restante"));
        }
        var lot = ledger.activeDelivery(player);
        if (lot != null) {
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
        return List.copyOf(result);
    }
    static String direction(double dx, double dz) {
        if (Math.hypot(dx, dz) < 2) return "junto al destino";
        double angle = Math.atan2(dx, -dz);
        int sector = Math.floorMod((int)Math.round(angle / (Math.PI / 4)), 8);
        return new String[]{"N", "NE", "E", "SE", "S", "SO", "O", "NO"}[sector];
    }
}
