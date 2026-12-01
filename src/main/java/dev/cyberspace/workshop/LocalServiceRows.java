package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Read-only local service menus. Settlement always goes through existing ledger/services. */
final class LocalServiceRows {
    private LocalServiceRows(){}
    static Item item(String id){return switch(id){
        case "scrap"->WorkshopContent.SCRAP.get();
        case "electronics"->WorkshopContent.ELECTRONICS.get();
        case "repair_kit"->WorkshopContent.REPAIR_KIT.get();
        default->null;
    };}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role,Container inv,int slots,boolean marketSite,boolean busy){
        return rows(l,id,role,inv,slots,marketSite,busy,unit->false);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role,Container inv,int slots,boolean marketSite,boolean busy,java.util.function.IntPredicate readyUnit){
        if(!l.mapBound()||!l.workHours())return List.of();
        var rows=new ArrayList<FixerNet.Row>();
        var lot=l.activeDelivery(id);
        if(role==WorkerNpc.Role.NELA){
            if(lot!=null){
                String key=lot.id()+":"+lot.state();
                if(lot.state()==DeliveryLot.State.RESERVED)rows.add(FixerDesk.row("transport_pickup",key,"Recoger carga · "+lot.quantity()+" CH","La carga reservada se registra en tu contrato. Entrega a Taro.","Recoger",l.deliveryRemaining(lot.id())>0));
                else rows.add(FixerDesk.row("transport_return",key,"Devolver carga · "+lot.quantity()+" CH","Devuelve la carga completa al origen. Sin pago por entrega.","Devolver",true));
            }
            var job=l.cleanup(CleanupJob.Kind.MARKET);
            if(job!=null&&id.equals(job.owner())){
                String key=job.source()+":"+job.deadline()+":"+job.remaining();
                rows.add(FixerDesk.row("market_finish",key,"Limpieza comercial","Quedan "+job.remaining()+" residuos. Regresa al terminar.","Finalizar",marketSite&&job.remaining()==0));
                rows.add(FixerDesk.row("market_cancel",key,"Limpieza · cancelar","Liquida el trabajo ya realizado.","Cancelar",marketSite));
            }else rows.add(FixerDesk.row("market_accept",job==null?"none":Long.toString(job.source()),"Limpieza comercial",
                job==null||job.owner()!=null?"Sin encargo libre.":"Retira "+job.remaining()+" residuos del mercado.","Aceptar",marketSite&&job!=null&&job.owner()==null&&job.remaining()>0&&l.profession(id,WorkshopLedger.Profession.RECOVERY).level()>=CleanupJob.Kind.MARKET.rank));
            String[] ids={"scrap","electronics","repair_kit"};String[] names={"Chatarra","Electrónica","Kit de reparación"};
            int[] stock={l.merchantScrap()-l.reservedMerchantScrap(),l.merchantElectronics(),l.merchantKits()};
            boolean[] room={l.merchantScrap()+l.transitMerchantScrap()<30,l.merchantElectronics()<15,l.merchantKits()<10};
            for(int i=0;i<ids.length;i++){
                var item=item(ids[i]);int buy=WorkshopLedger.buyPrice(item),sell=WorkshopLedger.sellPrice(item);
                int owned=InventoryOps.count(inv,slots,item);
                boolean canBuy=stock[i]>0&&l.credits(id)>=buy&&InventoryOps.planAdd(inv,slots,item,1)!=null;
                boolean canSell=owned>0&&room[i]&&l.merchantBudget()>=sell;
                rows.add(FixerDesk.row("buy_"+ids[i],"buy:"+buy,"Comprar · "+names[i],"1 unidad · "+buy+" cr. Stock libre: "+stock[i]+". En inventario: "+owned+".","Comprar",canBuy));
                rows.add(FixerDesk.row("sell_"+ids[i],"sell:"+sell,"Vender · "+names[i],"1 unidad · "+sell+" cr. En inventario: "+owned+". "+(room[i]?"":"Almacén lleno."),"Vender",canSell));
            }
        }else if(role==WorkerNpc.Role.TARO){
            if(lot!=null&&lot.state()==DeliveryLot.State.PICKED_UP)rows.add(FixerDesk.row("transport_deliver",lot.id()+":"+lot.state(),"Entregar carga · "+lot.quantity()+" CH","Completa el transporte y liquida "+(2*lot.quantity())+" cr.","Entregar",true));
            var job=l.mechanicJob();
            if(job!=null&&id.equals(job.owner())){
                rows.add(FixerDesk.row("mechanic_work",job.id().toString(),"Fabricar · "+job.quantity()+" kits","Pedido profesional. Permanece junto al banco durante la fabricación. Pago: "+job.pay()+" cr.","Trabajar",!busy));
                rows.add(FixerDesk.row("mechanic_cancel",job.id().toString(),"Cancelar fabricación","Libera el pedido sin liquidar una fabricación incompleta.","Cancelar",true));
            }else{
                int offer=l.mechanicOffer(id);
                if(offer==0)rows.add(FixerDesk.row("mechanic_1","none","Pedido profesional","Sin demanda disponible.","Aceptar",false));
                for(int n=1;n<=offer;n++)rows.add(FixerDesk.row("mechanic_"+n,"mechanic:"+n,"Fabricación · "+n+" kits","Pedido del taller con materiales del taller. Pago: "+(n*MechanicJob.PAY)+" cr.","Aceptar",true));
            }
            rows.add(FixerDesk.row("open_equipment","equipment","Equipamiento y suministros","Fabricación personal, servicios de mejora y suministros. Usa tus propios materiales.","Abrir taller",true));
        }else if(role==WorkerNpc.Role.IVO){
            var item=WorkshopContent.RATION.get();int owned=InventoryOps.count(inv,slots,item);
            rows.add(FixerDesk.row("buy_ration","ration_buy","Comprar ración",
                "Una ración · "+WorkshopLedger.RATION_BUY+" cr. Existencias: "+l.rations()+". En inventario: "+owned+".","Comprar",
                l.rations()>0&&l.credits(id)>=WorkshopLedger.RATION_BUY&&InventoryOps.planAdd(inv,slots,item,1)!=null));
            rows.add(FixerDesk.row("sell_ration","ration_sell","Vender ración",
                "Una ración · "+WorkshopLedger.RATION_SELL+" cr. En inventario: "+owned+".","Vender",
                owned>0&&l.rations()<30&&l.foodBudget()>=WorkshopLedger.RATION_SELL));
        }else if(role==WorkerNpc.Role.VERA){
            int home=l.home(id);
            if(home>0){
                var unit=HousingService.unit(home);
                rows.add(FixerDesk.row("home_info","home:"+home,"Tu vivienda · H01-0"+home,
                    "Entrada: "+unit.entrance().toShortString()+". Uso privado de cama y almacenamiento. No hay renovación automática.","Asignada",false));
            }else for(int n=5;n<=8;n++){
                var unit=HousingService.unit(n);boolean occupied=l.occupant(n)!=null,ready=readyUnit.test(n);
                rows.add(FixerDesk.row("rent_"+n,"unit:"+n,"Vivienda · H01-0"+n,
                    occupied?"Ocupada.":!ready?"Unidad no habilitada o sin información de construcción.":"Asignación piloto: "+WorkshopLedger.RENT+" cr, sin renovación automática. Planta "+unit.entrance().getY()+".",
                    "Asignar",!occupied&&ready&&l.credits(id)>=WorkshopLedger.RENT));
            }
        }
        return List.copyOf(rows);
    }
}
