package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

/** The patient implant interface remains separate from the worker's production quotes. */
final class ClinicProductionRows {
    static final String DESK="CLINIC_PRODUCTION";
    static boolean action(String id){return "cp_info".equals(id)||"cp_cancel".equals(id)||id!=null&&id.startsWith("cp_make_")&&ClinicRecipe.find(id.substring(8))!=null;}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,Container inv,int slots,boolean busy,boolean own){
        var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("cp_info","info","Iris · producción C01","Caja C01 "+l.clinicFunds()+" cr · reserva "+WorkshopLedger.CLINIC_RESERVE+" cr. Las piezas entran en el stock compartido, no en el inventario del trabajador. Consulta el banco para instalar implantes.","Consultar",false));
        for(var recipe:ClinicRecipe.ALL){
            String part=recipe.part();
            var result=l.clinicalProductionCheck(id,part,inv,slots);
            String detail=switch(result){
                case OK->"Pedido financiado.";
                case NO_MATERIALS->"Faltan materiales del tier y calidad indicados.";
                case NO_FUNDS->"Caja clínica insuficiente.";
                case FULL->"Estante completo.";
                case PROFESSION_LOCKED->"Requiere acreditación, cupo y autorización del emisor cuando corresponda.";
                default->"Servicio cerrado.";
            };
            rows.add(FixerDesk.row("cp_make_"+part,part+":"+l.clinicStock(part)+":"+l.clinicFunds(),dev.cyberspace.cyberware.Cyberware.find(part).orElseThrow().label()+" · "+recipe.pay()+" cr",
                "Stock "+l.clinicStock(part)+"/2 · "+recipe.materials()+" · "+recipe.ticks()/20+" s. "+(recipe.advanced()?"R4 + especialización clínica. ":"")+(recipe.issuer()!=null?"Afiliación "+recipe.issuer().label+". ":"")+detail,"Fabricar",!busy&&result==WorkshopLedger.Clinic.OK));
        }
        if(own)rows.add(FixerDesk.row("cp_cancel","cancel","Cancelar fabricación","Se interrumpe sin pago ni consumo de materiales.","Cancelar",true));
        return List.copyOf(rows);
    }
    static List<FixerNet.Row> rows(ServerPlayer p){return rows(WorkshopLedger.get(p.serverLevel()),p.getUUID(),p.getInventory(),36,ClinicService.busy(p.serverLevel()),ClinicService.ownProduction(p));}
    static void execute(ServerPlayer p,String id){
        if(!ClinicService.productionAccessible(p)||!action(id))return;
        if("cp_cancel".equals(id))ClinicService.cancelProduction(p);
        else if(id.startsWith("cp_make_"))ClinicService.produce(p,id.substring(8));
    }
}
