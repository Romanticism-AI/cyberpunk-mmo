package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** One occupied treatment bench, no treatment while absent or injured during the procedure. */
final class MetroTraumaService {
    static final String RECEPTION="TRAUMA_DESK",WARD="TRAUMA_BENCH",DISPATCH="TRAUMA_DISPATCH";
    static final int PREP_TICKS=200,TREAT_TICKS=100;
    private record Work(UUID owner,boolean treatment,long last,int elapsed,float health){}
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static BlockPos terminal(String desk){return RECEPTION.equals(desk)?MetroTrauma.DESK:WARD.equals(desk)?MetroTrauma.BENCH:DISPATCH.equals(desk)?MetroTrauma.ORIGIN:null;}
    static boolean action(String id){return id!=null&&switch(id){case "tt_info","tt_pickup","tt_return","tt_deliver","tt_prepare","tt_treat","tt_cancel"->true;default->false;};}
    static boolean accessible(ServerPlayer p,String desk){
        var pos=terminal(desk);return pos!=null&&DistrictTalentRuntime.eligible(p)&&WorkshopLedger.get(p.serverLevel()).welcomeEnabled(p.getUUID())&&MetroLife.staffed(p,pos);
    }
    static boolean injured(ServerPlayer p){return p!=null&&p.isAlive()&&MetroTriage.injured(p.getHealth(),p.getMaxHealth());}
    static boolean available(ServerPlayer p,WorkshopLedger l,boolean treat){
        return accessible(p,WARD)&&(treat?injured(p)&&l.traumaPatientOffer(p.getUUID()):l.traumaPrepOffer(p.getUUID()));
    }
    static boolean busy(ServerLevel level){return work.containsKey(level);}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,String desk,boolean injured,boolean busy,boolean own){
        var t=l.metroTrauma;var rows=new ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("tt_info","info",DISPATCH.equals(desk)?"Ciro · consignación sanitaria":WARD.equals(desk)?"Keira · estabilización":"Nadia · recepción corporativa",t.status(),"Consultar",false));
        if(DISPATCH.equals(desk)){
            if(t.carrying(id))rows.add(FixerDesk.row("tt_return","return:"+t.deadline(),"Devolver consignación","El mismo lote queda preparado. No hay pago.","Devolver",l.workHours()));
            else rows.add(FixerDesk.row("tt_pickup","pickup:"+t.funds()+":"+t.raw()+":"+t.ready()+":"+t.prepared(),"Transportar suministros corporativos","Cuatro paquetes; báscula este y entrega a Nadia. "+MetroTrauma.FREIGHT_PAY+" cr al entregar.","Recoger",l.traumaFreightOffer(id)));
        }else if(RECEPTION.equals(desk)){
            rows.add(FixerDesk.row("tt_deliver","deliver:"+t.deadline()+":"+t.checked(),"Recepción de suministros","Recibe los cuatro paquetes certificados en báscula. Los paquetes aún deben prepararse.","Entregar",t.carrying(id)&&t.checked()&&l.workHours()&&l.activeTicks()<t.deadline()&&l.daily(id).can(false)&&l.canPayWorks(id,MetroTrauma.FREIGHT_PAY)));
        }else if(WARD.equals(desk)){
            rows.add(FixerDesk.row("tt_prepare","prep:"+t.raw()+":"+t.ready()+":"+t.funds(),"Preparar dos paquetes · 12 cr","Matasanos acreditado C01. Diez segundos de banco, consume cupo ordinario. Sin tratamiento automático.","Preparar",!busy&&l.traumaPrepOffer(id)));
            rows.add(FixerDesk.row("tt_treat","treat:"+t.ready()+":"+l.activeTicks()/WorkshopLedger.DAY,"Estabilización · 65 cr","Cinco segundos, recupera hasta 6 puntos de vida. Una vez por día activo, sin rescate remoto ni instalación de implantes. Se cobra al completar.","Aceptar",!busy&&injured&&l.traumaPatientOffer(id)));
            if(own)rows.add(FixerDesk.row("tt_cancel","cancel","Cancelar procedimiento","Sin cobro, salario ni consumo de paquetes.","Cancelar",true));
        }
        return List.copyOf(rows);
    }
    static List<FixerNet.Row> rows(ServerPlayer p,String desk){
        var w=work.get(p.serverLevel());return rows(WorkshopLedger.get(p.serverLevel()),p.getUUID(),desk,injured(p),w!=null,w!=null&&p.getUUID().equals(w.owner()));
    }
    static void executeRow(ServerPlayer p,String action,String desk){
        if(!accessible(p,desk))return;
        execute(p,switch(action){case "tt_pickup"->"pickup";case "tt_return"->"return";case "tt_deliver"->"deliver";case "tt_prepare"->"prepare";case "tt_treat"->"treat";case "tt_cancel"->"cancel";default->"status";});
    }
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p)||!l.welcomeEnabled(id))return msg(p,"Red cerrada.",false);
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,l.metroTrauma.status(),true);
        if(action.equals("cancel")){
            var w=work.get(level);if(w==null||!id.equals(w.owner()))return msg(p,"No tienes procedimiento activo.",false);
            work.remove(level);return msg(p,"Procedimiento cancelado sin coste.",true);
        }
        if(action.equals("prepare")||action.equals("treat")){
            boolean treat=action.equals("treat");
            if(busy(level)||!available(p,l,treat))return msg(p,"Banco ocupado o faltan turno, acreditación, lesión, existencias o saldo.",false);
            work.put(level,new Work(id,treat,level.getGameTime(),0,p.getHealth()));
            return msg(p,treat?"Estabilización iniciada. Permanece junto a Keira cinco segundos.":"Preparación iniciada. Permanece diez segundos junto al banco.",true);
        }
        boolean ok=switch(action){
            case "pickup"->accessible(p,DISPATCH)&&l.pickupTrauma(id);
            case "return"->accessible(p,DISPATCH)&&l.returnTrauma(id);
            case "weigh"->MetroLife.at(p,MetroTrauma.SCALE)&&l.inspectTrauma(id);
            case "deliver"->accessible(p,RECEPTION)&&l.deliverTrauma(id);
            default->false;
        };
        return msg(p,ok?l.metroTrauma.status():"Comprueba turno, custodia, puesto físico y demanda.",ok);
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        var w=work.get(level);if(w==null)return;
        var p=level.getServer().getPlayerList().getPlayer(w.owner());long now=level.getGameTime();
        if(p==null||p.serverLevel()!=level||now<w.last()||now-w.last()>1||p.getHealth()<w.health()||!available(p,l,w.treatment())){
            pause(level);if(p!=null)msg(p,"Trauma Team · procedimiento interrumpido sin coste.",false);return;
        }
        if(now==w.last())return;
        int elapsed=w.elapsed()+1,required=w.treatment()?TREAT_TICKS:PREP_TICKS;
        if(elapsed>=required){
            pause(level);boolean ok=w.treatment()?l.treatTrauma(w.owner()):l.prepareTrauma(w.owner());
            if(ok&&w.treatment())p.heal(MetroTrauma.HEAL);
            msg(p,ok?(w.treatment()?"Estabilización completada · 65 cr.":"Dos paquetes preparados · 12 cr."):"Procedimiento rechazado; no se liquidó.",ok);
        }else{
            work.put(level,new Work(w.owner(),w.treatment(),now,elapsed,w.health()));
            if(elapsed%20==0)p.displayClientMessage(Component.literal("Trauma Team · "+elapsed*100/required+"%"),true);
        }
    }
    static void pause(ServerLevel level){work.remove(level);}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
