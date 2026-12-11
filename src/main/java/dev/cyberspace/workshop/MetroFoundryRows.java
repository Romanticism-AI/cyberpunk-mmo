package dev.cyberspace.workshop;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

/** Quotes from the same ledger used by the physical foundry service. */
final class MetroFoundryRows {
    static final String DESK="FOUNDRY";
    static boolean action(String id){
        return id!=null&&switch(id){
            case "mf_info","mf_buy","mf_ch","mf_el","mf_accept_1","mf_accept_2","mf_work","mf_cancel","mf_pump_pickup","mf_pump_return","mf_export_pickup","mf_export_return"->true;
            default->false;
        };
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,int selected,boolean busy){
        var rows=new ArrayList<FixerNet.Row>();var f=l.metroFoundry;
        rows.add(FixerDesk.row("mf_info","info","Bram · Fundición",f.status()+" "+l.metroKitFreight.status(l.metroUtility),"Consultar",false));
        var job=f.job();
        if(job!=null&&id.equals(job.owner())){
            rows.add(FixerDesk.row("mf_work",job.id().toString(),"Montaje · "+job.quantity()+" kits","Permanece junto al banco. Salario reservado: "+job.pay()+" cr.","Trabajar",!busy&&l.workHours()));
            rows.add(FixerDesk.row("mf_cancel",job.id().toString(),"Cancelar montaje","Libera salario y reserva de materiales. No hay pago.","Cancelar",true));
        }else for(int n=1;n<=2;n++){
            rows.add(FixerDesk.row("mf_accept_"+n,"order:"+n,"Montaje · "+n+" kits","Materiales del almacén industrial. "+(n*MetroFoundry.PAY)+" cr y experiencia profesional al completar.","Reservar",n<=l.foundryOffer(id)));
        }
        int price=WorkshopLedger.buyPrice(WorkshopContent.REPAIR_KIT.get());
        rows.add(FixerDesk.row("mf_buy","kit:"+f.kits()+":"+price,"Comprar kit · "+price+" cr","Existencias locales: "+f.kits()+"/"+MetroFoundry.KIT_CAP+".","Comprar",l.foundryKitCheck(id,inv,slots)==WorkshopLedger.Trade.BOUGHT));
        for(var input:MetroFoundry.Input.values()){
            int pay=l.localFoundryOffer(id,inv,slots,selected,input);
            int committed=input==MetroFoundry.Input.CH?f.scrap()+l.reservedFoundryDeliveryUnits():f.electronics()+l.metroSubstation.reserved();
            rows.add(FixerDesk.row(input==MetroFoundry.Input.CH?"mf_ch":"mf_el","input:"+selected+":"+committed+":"+pay,"Compra de contingencia · "+input.label,
                "Comerciante acreditado: 1 unidad original T1 estándar, "+input.pay+" cr. Stock y fletes comprometidos "+committed+"/"+input.limit+(input==MetroFoundry.Input.EL&&l.metroSubstation.open()?" · Derivado a Subestación certificada.":". Sin XP ni cupo."),
                "Vender",pay>0));
        }
        if(l.metroKitFreight.carrying(id))rows.add(FixerDesk.row("mf_pump_return","pump:return","Devolver repuesto","Devuelve el kit en custodia a Bram. Sin salario.","Devolver",true));
        else rows.add(FixerDesk.row("mf_pump_pickup","pump:"+f.kits()+":"+l.metroUtility.wear()+":"+l.metroKitFreight.prepared(),"Repuesto para bombeo","Retira el kit sellado para Niko. Salario reservado "+MetroKitFreight.WAGE+" cr al entregar.","Recoger",l.pumpKitOffer(id)));
        if(l.metroExport.carrying(id))rows.add(FixerDesk.row("mf_export_return","export:"+l.metroExport.deadline(),"Devolver consignación de exportación","Se conserva el mismo lote para otro transportista. Sin salario.","Devolver",true));
        else rows.add(FixerDesk.row("mf_export_pickup","export:"+f.kits()+":"+l.metroExport.prepared()+":"+l.metroExport.lastDeliveryDay(),"Exportación industrial · 2 kits",l.metroExport.status(l)+" Registra la carga en báscula este y entrega con Ciro en Puerto Seco.","Recoger",l.foundryExportOffer(id)));
        return List.copyOf(rows);
    }
    static void execute(ServerPlayer p,String action){
        var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
        switch(action){
            case "mf_buy"->MetroFoundryService.execute(p,"buy");
            case "mf_accept_1"->MetroFoundryService.execute(p,"1");
            case "mf_accept_2"->MetroFoundryService.execute(p,"2");
            case "mf_work"->MetroFoundryService.execute(p,"work");
            case "mf_cancel"->MetroFoundryService.execute(p,"cancel");
            case "mf_export_pickup"->MetroExport.execute(p,"pickup");
            case "mf_export_return"->MetroExport.execute(p,"return");
            case "mf_pump_pickup"->MetroKitFreight.execute(p,"pickup");
            case "mf_pump_return"->MetroKitFreight.execute(p,"return");
            case "mf_ch","mf_el"->{
                boolean ok=MetroFoundryService.accessible(p)&&l.sellLocalFoundryInput(id,p.getInventory(),36,p.getInventory().selected,action.equals("mf_ch")?MetroFoundry.Input.CH:MetroFoundry.Input.EL);
                p.sendSystemMessage(net.minecraft.network.chat.Component.literal(ok?"Bram · Material recibido.":"Bram · Demanda, material o caja cambiaron."));
            }
            default->{}
        }
    }
}
