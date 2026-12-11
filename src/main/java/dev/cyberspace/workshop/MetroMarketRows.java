package dev.cyberspace.workshop;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

final class MetroMarketRows {
    static boolean action(String id){
        return id!=null&&(id.equals("pm_info")||id.equals("pm_reclaim")||id.equals("pm_cancel")||id.equals("pm_claim")||
            id.matches("pm_(?:buy|fill)_[1-9][0-9]{0,9}")||id.matches("pm_list_[123]_[012]")||id.matches("pm_order_(?:[0-9]|1[012])_[123]_[12]_[13]"));
    }
    static int listingPrice(int value,int option){return switch(option){case 0->Math.max(2,(value*3+3)/4);case 1->Math.max(2,value);default->Math.max(2,(value*5+3)/4);};}
    static String material(ItemStack s){return MetroPlayerMarket.material(s);}
    static String quote(int selected,ItemStack s,int price){return selected+":"+MetroPlayerMarket.family(s)+":"+ResourceQuality.tier(s)+":"+ResourceQuality.grade(s)+":"+s.getCount()+":"+price;}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,int selected,boolean deposit){
        var rows=new ArrayList<FixerNet.Row>();long now=l.activeTicks();
        boolean eligible=l.playerMarketEligible(id);
        rows.add(FixerDesk.row("pm_info","info",deposit?"Alma · Depósito y pedidos":"Eren · Compras y recogida","Lotes "+l.metroPlayerMarket.active(now).size()+"/8 · pedidos "+l.metroPlayerOrders.active(now).size()+"/8. Comisión 5% redondeada hacia arriba. No hay XP ni dinero público. Los pedidos se financian antes de publicarse.","Consultar",false));
        var own=l.metroPlayerMarket.own(id);var request=l.metroPlayerOrders.own(id);
        if(deposit){
            if(own!=null)rows.add(FixerDesk.row("pm_reclaim","lot:"+own.id(),"Recuperar lote "+own.id(),material(own.item())+" · "+(own.active(now)?"Cancelar venta":"Depósito vencido")+". Sin comisión.","Recuperar",eligible&&InventoryOps.planAdd(inv,slots,own.item(),own.item().getCount())!=null));
            else for(int n=1;n<=3;n++){
                var d=MetroPlayerMarket.plan(inv,slots,selected,n);if(d==null)continue;
                for(int option=0;option<3;option++){
                    int price=listingPrice(MetroPlayerMarket.value(d.parcel()),option);
                    rows.add(FixerDesk.row("pm_list_"+n+"_"+option,quote(selected,d.parcel(),price),"Vender "+n+" · "+price+" cr",material(d.parcel())+" · neto "+(price-Math.max(1,(price+19)/20))+" cr. Se deposita la mercancía real por dos días activos.","Depositar",eligible&&MetroPlayerMarket.supplier(l,id,MetroPlayerMarket.family(d.parcel()))&&l.metroPlayerMarket.canList(id,now)&&MetroPlayerMarket.priceValid(d.parcel(),price)));
                }
            }
            for(var o:l.metroPlayerOrders.active(now)){
                var d=MetroPlayerOrders.plan(o,inv,slots,selected);
                boolean ready=eligible&&MetroPlayerOrders.supplier(l,id,o)&&!id.equals(o.buyer())&&d!=null&&l.canPayWorks(id,o.proceeds())&&l.merchantBudget()<=Integer.MAX_VALUE-o.fee();
                rows.add(FixerDesk.row("pm_fill_"+o.id(),"order:"+o.id()+":"+o.price()+":"+(d==null?"none":quote(selected,d.parcel(),o.price())),(MetroPlayerOrders.wholesale(l,o)?"Mayorista #":"Pedido #")+o.id()+" · "+o.label(),"Comprador ya financió "+o.price()+" cr. Recibes "+o.proceeds()+" cr al entregar el lote exacto de tu mano. "+(MetroPlayerOrders.wholesale(l,o)?"Admite recolectores y comerciantes. ":"")+(d==null?"Material de mano no coincide.":""),"Entregar",ready));
            }
            if(request!=null&&!request.filled())rows.add(FixerDesk.row("pm_cancel","order:"+request.id(),"Cancelar pedido propio",request.label()+" · devolución de "+request.price()+" cr"+(request.active(now)?".":". Pedido vencido."),"Reembolso",eligible&&l.canPayWorks(id,request.price())));
            if(request==null)for(int family=0;family<=12;family++)for(int tier=1;tier<=(family<=1?3:1);tier++)for(int grade=1;grade<=(family<=1?2:1);grade++)for(int n:new int[]{1,3}){
                int price=MetroPlayerMarket.reference(family,tier,grade)*n;
                boolean wholesale=family<=1&&l.specialist(id,WorkshopLedger.Profession.TRADER)||family>=11&&(l.specialist(id,WorkshopLedger.Profession.TRADER)||l.alchemistTrained(id));
                var label=MetroPlayerMarket.label(family)+(family<=1?" T"+tier+" "+(grade==2?"select.":"estándar"):"")+" ×"+n;
                rows.add(FixerDesk.row("pm_order_"+family+"_"+tier+"_"+grade+"_"+n,"price:"+price,(wholesale?"Comprar al por mayor · ":"Pedir ")+label,"Reserva "+price+" cr durante dos días activos. "+(wholesale?"Admite proveedores recolectores. ":"")+" Si nadie entrega, recupera todo el saldo con Alma. Si se cumple, recoge con Eren.","Financiar",eligible&&l.credits(id)>=price&&l.metroPlayerOrders.canPost(id,now)&&MetroPlayerOrders.valid(family,tier,grade,n,price)));
            }
        }else{
            for(var lot:l.metroPlayerMarket.active(now))rows.add(FixerDesk.row("pm_buy_"+lot.id(),"lot:"+lot.id()+":"+lot.price(),"#"+lot.id()+" · "+material(lot.item()),"Precio total "+lot.price()+" cr. Se entrega el material exacto depositado por otro jugador.","Comprar",eligible&&!id.equals(lot.seller())&&l.credits(id)>=lot.price()&&l.canPayWorks(lot.seller(),lot.proceeds())&&l.merchantBudget()<=Integer.MAX_VALUE-lot.fee()&&InventoryOps.planAdd(inv,slots,lot.item(),lot.item().getCount())!=null));
            if(request!=null)rows.add(FixerDesk.row("pm_claim","order:"+request.id(),"Pedido #"+request.id()+" · "+request.label(),request.filled()?"Mercancía lista, ya pagada.":request.active(now)?"En espera de proveedor.":"Vencido; solicita reembolso con Alma.","Recoger",eligible&&request.filled()&&InventoryOps.planAdd(inv,slots,request.parcel(),request.count())!=null));
        }
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String id,boolean deposit){
        var l=WorkshopLedger.get(p.serverLevel());var u=p.getUUID();var inv=p.getInventory();int selected=inv.selected;boolean ok=false;
        try{
            var a=id.split("_");
            if(deposit&&id.startsWith("pm_list_")){
                int n=Integer.parseInt(a[2]),option=Integer.parseInt(a[3]);var d=MetroPlayerMarket.plan(inv,36,selected,n);
                if(d!=null)ok=l.listPlayerMarket(u,inv,36,selected,n,listingPrice(MetroPlayerMarket.value(d.parcel()),option));
            }else if(deposit&&id.startsWith("pm_order_")){
                int family=Integer.parseInt(a[2]),tier=Integer.parseInt(a[3]),grade=Integer.parseInt(a[4]),n=Integer.parseInt(a[5]);
                ok=l.postPlayerOrder(u,family,tier,grade,n,MetroPlayerMarket.reference(family,tier,grade)*n);
            }else if(deposit&&id.startsWith("pm_fill_"))ok=l.fillPlayerOrder(u,inv,36,selected,Integer.parseInt(a[2]));
            else if(!deposit&&id.startsWith("pm_buy_"))ok=l.buyPlayerMarket(u,inv,36,Integer.parseInt(a[2]));
            else if(deposit&&id.equals("pm_reclaim"))ok=l.reclaimPlayerMarket(u,inv,36);
            else if(deposit&&id.equals("pm_cancel"))ok=l.cancelPlayerOrder(u);
            else if(!deposit&&id.equals("pm_claim"))ok=l.claimPlayerOrder(u,inv,36);
        }catch(NumberFormatException ignored){}
        p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Lonja · operación registrada.":"La oferta o tu inventario cambió; vuelve a consultar."));
    }
}
