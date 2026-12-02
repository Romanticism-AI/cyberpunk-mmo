package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;

/** Closed, server-owned catalogue for finite civilian retail batches. */
record TradeBatch(Product product,boolean buy,int quantity){
    enum Product {
        SCRAP("scrap","Chatarra"), ELECTRONICS("electronics","Electrónica"),
        REPAIR_KIT("repair_kit","Kit de reparación"), RATION("ration","Perrito sintético");
        final String id,label;
        Product(String id,String label){this.id=id;this.label=label;}
        Item item(){return this==RATION?WorkshopContent.RATION.get():LocalServiceRows.item(id);}
    }
    static boolean validQuantity(int quantity){return quantity==1||quantity==3||quantity==5;}
    static TradeBatch parse(String id){
        if(id==null||id.length()>32)return null;
        for(var p:Product.values())for(boolean buy:new boolean[]{true,false})for(int n:new int[]{1,3,5}){
            var batch=new TradeBatch(p,buy,n);if(batch.id().equals(id))return batch;
        }
        return null;
    }
    String id(){return (buy?"buy_":"sell_")+product.id+(quantity==1?"":"_"+quantity);}
    int price(){return quantity*(product==Product.RATION?(buy?WorkshopLedger.RATION_BUY:WorkshopLedger.RATION_SELL):(buy?WorkshopLedger.buyPrice(product.item()):WorkshopLedger.sellPrice(product.item())));}
    String key(){return (buy?"buy:":"sell:")+price();}
    FixerNet.Row quote(WorkshopLedger l,UUID id,Container inv,int slots){
        var item=product.item();
        var result=l.tradeCheck(id,inv,slots,item,buy,quantity);
        boolean ok=result==(buy?WorkshopLedger.Trade.BOUGHT:WorkshopLedger.Trade.SOLD);
        String reason=ok?"Disponible.":switch(result){
            case NO_STOCK->buy?"Existencias libres insuficientes.":"No tienes todas las unidades.";
            case NO_FUNDS->buy?"Saldo insuficiente o caja no disponible.":"Caja insuficiente.";
            case FULL->buy?"No cabe el lote completo.":"No hay capacidad para el lote completo.";
            default->"Operación no disponible.";
        };
        int total=price()+(!buy&&(product==Product.SCRAP||product==Product.ELECTRONICS)?ResourceQuality.bonus(inv,slots,item,quantity):0);
        String info=quantity+" u. · "+total+" cr en total. "+(buy?"Stock libre: "+l.tradeStock(item)+". ":"Espacio comercial: "+l.tradeRoom(item)+". ")+
            "En inventario: "+InventoryOps.count(inv,slots,item)+". "+reason;
        return FixerDesk.row(id(),(buy?"buy:":"sell:")+total,(buy?"Comprar · ":"Vender · ")+product.label+" ×"+quantity,info,buy?"Comprar lote":"Vender lote",ok);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,boolean food){
        var out=new ArrayList<FixerNet.Row>();
        for(var product:Product.values())if((product==Product.RATION)==food)
            for(boolean buy:new boolean[]{true,false})for(int n:new int[]{1,3,5})out.add(new TradeBatch(product,buy,n).quote(l,id,inv,slots));
        return List.copyOf(out);
    }
}
