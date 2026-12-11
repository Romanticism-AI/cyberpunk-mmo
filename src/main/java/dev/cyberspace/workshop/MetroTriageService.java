package dev.cyberspace.workshop;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** One supervised treatment at a time; explicit revocable patient consent, no remote healing. */
final class MetroTriageService {
    static final int CONSENT_TICKS=600,TREAT_TICKS=100,INSTALL_TICKS=500;
    record Request(UUID patient,long expires,UUID key){
        Request(UUID patient,long expires){this(patient,expires,UUID.randomUUID());}
        boolean valid(UUID id,long now){return id!=null&&id.equals(patient)&&now>=expires-CONSENT_TICKS&&now<expires;}
    }
    private record Work(UUID operator,UUID patient,long last,int elapsed,float operatorHealth,float patientHealth){}
    private static final Map<ServerLevel,Request> requests=new IdentityHashMap<>();
    private static final Map<ServerLevel,Work> work=new IdentityHashMap<>();
    static boolean present(ServerPlayer p){return p!=null&&MetroLife.staffed(p,MetroTriage.BENCH);}
    static boolean injured(ServerPlayer p){return p!=null&&MetroTriage.injured(p.getHealth(),p.getMaxHealth());}
    static boolean together(ServerPlayer operator,ServerPlayer patient){return operator!=null&&patient!=null&&operator.serverLevel()==patient.serverLevel()&&present(operator)&&present(patient)&&operator.distanceToSqr(patient)<=16&&operator.hasLineOfSight(patient);}
    static int execute(ServerPlayer p,String action){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();var m=l.metroTriage;long now=level.getGameTime();
        if(!l.metroEnabled()||!DistrictTalentRuntime.eligible(p))return msg(p,"Red cerrada.",false);
        var request=requests.get(level);
        if(request!=null&&!request.valid(request.patient(),now)){requests.remove(level);request=null;}
        l.triageWaiting.expire(l.activeTicks());var ticket=l.triageWaiting.current(l.activeTicks());
        if(action==null||action.isBlank()||action.equals("status"))return msg(p,m.status()+" · /district metro triage inspect|install|pickup|weigh|deliver|return|wait|leave|request|treat|cancel",true);
        if(action.equals("wait")){
            if(request!=null||work.containsKey(level)||!present(p)||!injured(p)||!l.triagePatientEligible(id)||!l.triageWaiting.join(id,l.activeTicks()))return msg(p,"No puedes abrir la espera: puesto ocupado o faltan lesión, saldo, insumos o turno.",false);
            return msg(p,"Solicitud visible para matasanos acreditados durante hasta cinco minutos activos. No autoriza tratamiento ni reserva créditos. Permanece en Triaje.",true);
        }
        if(action.equals("leave")){
            if(!l.triageWaiting.leave(id))return msg(p,"No tienes solicitud de espera propia.",false);
            if(request!=null&&request.patient().equals(id)){requests.remove(level);var w=work.get(level);if(w!=null&&id.equals(w.patient))work.remove(level);}
            return msg(p,"Solicitud retirada y consentimiento revocado. Sin cobro.",true);
        }
        if(action.equals("cancel")){
            if(request==null||!request.patient().equals(id))return msg(p,"No tienes una solicitud propia.",false);
            requests.remove(level);var w=work.get(level);if(w!=null&&id.equals(w.patient))work.remove(level);l.triageWaiting.serving(id,false);return msg(p,"Consentimiento revocado. Sin cobro.",true);
        }
        if(action.equals("install")){
            if(work.containsKey(level)||!MetroLife.staffed(p,MetroTriage.DESK)||!l.triageInstallable(id,p.getInventory(),36))return msg(p,"Faltan etapa, turno, rango, kits, caja o cupo.",false);
            work.put(level,new Work(id,null,now,0,p.getHealth(),0));return msg(p,"Rehabilitación iniciada; permanece con Amal 25 segundos.",true);
        }
        if(action.equals("request")){
            if(request!=null||work.containsKey(level)||ticket!=null&&!ticket.patient().equals(id)||!present(p)||!injured(p)||!l.triagePatientEligible(id))return msg(p,"Puesto ocupado o faltan lesión, suministros, saldo y turno.",false);
            requests.put(level,new Request(id,now+CONSENT_TICKS));return msg(p,"Autorizas atención por un matasanos acreditado por "+MetroTriage.PRICE+" cr durante 30 s. Puedes revocar con /district metro triage cancel. No hay cobro hasta completar.",true);
        }
        if(action.equals("treat")){
            var patient=request==null?null:level.getServer().getPlayerList().getPlayer(request.patient());
            if(work.containsKey(level)||patient==null||!together(p,patient)||!injured(patient)||!l.triageTreatable(id,patient.getUUID()))return msg(p,"No hay paciente autorizado y herido al alcance, o faltan acreditación, cupo y suministros.",false);
            work.put(level,new Work(id,patient.getUUID(),now,0,p.getHealth(),patient.getHealth()));l.triageWaiting.serving(patient.getUUID(),true);msg(patient,"Atención iniciada. Permanece junto al matasanos; puedes revocar la solicitud.",true);return msg(p,"Atiende al paciente durante cinco segundos.",true);
        }
        boolean ok=switch(action){
            case "inspect"->MetroLife.staffed(p,MetroTriage.DESK)&&l.inspectTriage(id);
            case "pickup"->MetroLife.staffed(p,MetroTriage.ORIGIN)&&l.pickupTriage(id);
            case "weigh"->MetroLife.at(p,MetroTriage.SCALE)&&l.inspectTriageFreight(id);
            case "deliver"->m.open()&&present(p)&&l.deliverTriage(id);
            case "return"->MetroLife.staffed(p,MetroTriage.ORIGIN)&&l.returnTriage(id);
            default->false;
        };
        return msg(p,ok?m.status():"Operación rechazada: verifica puesto, oficio, turno, fondos, capacidad y custodia.",ok);
    }
    static final String DESK="TRIAGE_BENCH";
    static boolean action(String id){return id!=null&&switch(id){case "mt_info","mt_wait","mt_leave","mt_request","mt_cancel","mt_treat","mt_deliver"->true;default->false;};}
    static java.util.List<FixerNet.Row> rows(ServerPlayer p){
        var level=p.serverLevel();var l=WorkshopLedger.get(level);var id=p.getUUID();long now=level.getGameTime();
        var ticket=l.triageWaiting.current(l.activeTicks());var req=requests.get(level);if(req!=null&&!req.valid(req.patient(),now))req=null;
        boolean busy=work.containsKey(level),own=ticket!=null&&ticket.patient().equals(id),ownConsent=req!=null&&req.patient().equals(id);
        boolean patient=present(p)&&injured(p)&&l.triagePatientEligible(id);
        String key=ticket==null?"none":ticket.key().toString(),auth=req==null?"none":req.key().toString();
        var rows=new java.util.ArrayList<FixerNet.Row>();
        rows.add(FixerDesk.row("mt_info","info","Amal · Sala de Triaje",l.metroTriage.status()+" "+(ticket==null?"Sin solicitud de espera.":"Paciente en espera; no equivale a consentimiento."),"Consultar",false));
        rows.add(FixerDesk.row("mt_wait","wait:"+key+":"+auth,"Solicitar matasanos","Aviso anónimo a profesionales acreditados, hasta cinco minutos activos. Permanece en la sala. No autoriza ni cobra.","Solicitar",patient&&!busy&&ticket==null&&req==null));
        if(own)rows.add(FixerDesk.row("mt_leave","leave:"+key,"Retirar solicitud","También revoca cualquier autorización propia. Sin cobro.","Retirar",true));
        rows.add(FixerDesk.row("mt_request","request:"+key+":"+auth,"Autorizar tratamiento · "+MetroTriage.PRICE+" cr","Consentimiento independiente durante 30 segundos. Se cobra solo al completar la atención presencial.","Autorizar",patient&&!busy&&req==null&&(ticket==null||own)));
        if(ownConsent)rows.add(FixerDesk.row("mt_cancel","cancel:"+auth,"Revocar consentimiento","Interrumpe atención sin coste. Conserva la solicitud de espera si existe.","Revocar",true));
        var target=req==null?null:level.getServer().getPlayerList().getPlayer(req.patient());
        rows.add(FixerDesk.row("mt_treat","treat:"+key+":"+auth,"Atender paciente autorizado","Cinco segundos junto al paciente. "+MetroTriage.MEDIC_PAY+" cr y cupo ordinario. No se puede tratar sin autorización vigente.","Atender",!busy&&target!=null&&together(p,target)&&injured(target)&&l.triageTreatable(id,target.getUUID())));
        if(l.metroTriage.carrying(id))rows.add(FixerDesk.row("mt_deliver","freight:"+l.metroTriage.deadline(),"Entregar suministros","Confirma entrega del lote estéril previamente pesado.","Entregar",l.metroTriage.checked()&&l.workHours()&&l.metroTriage.open()&&present(p)&&l.activeTicks()<l.metroTriage.deadline()&&l.daily(id).can(false)&&l.canPayWorks(id,MetroTriage.FREIGHT_PAY)));
        return java.util.List.copyOf(rows);
    }
    static void executeRow(ServerPlayer p,String id){
        String action=switch(id){case "mt_wait"->"wait";case "mt_leave"->"leave";case "mt_request"->"request";case "mt_cancel"->"cancel";case "mt_treat"->"treat";case "mt_deliver"->"deliver";default->"status";};
        execute(p,action);
    }
    static void interact(ServerPlayer p,boolean desk,boolean confirm){
        var l=WorkshopLedger.get(p.serverLevel());var m=l.metroTriage;var id=p.getUUID();
        if(!confirm){if(desk||!FixerNet.openTriage(p))execute(p,"status");return;}
        if(desk){execute(p,!m.inspected()?"inspect":!m.open()?"install":"status");return;}
        if(m.carrying(id)){execute(p,"deliver");return;}
        var req=requests.get(p.serverLevel());execute(p,req!=null&&req.patient().equals(id)?"cancel":req!=null&&l.clinicalQualified(id,"arm_r1")?"treat":"request");
    }
    static void tick(ServerLevel level,WorkshopLedger l){
        l.triageWaiting.expire(l.activeTicks());var ticket=l.triageWaiting.current(l.activeTicks());
        if(ticket!=null){var waiting=level.getServer().getPlayerList().getPlayer(ticket.patient());if(waiting==null||waiting.serverLevel()!=level||!present(waiting)||!injured(waiting)||!l.triagePatientEligible(ticket.patient()))l.triageWaiting.clear();}
        long now=level.getGameTime();var req=requests.get(level);if(req!=null&&!req.valid(req.patient(),now)){requests.remove(level);req=null;}
        if(req!=null){var p=level.getServer().getPlayerList().getPlayer(req.patient());if(p==null||p.serverLevel()!=level||!present(p)||!injured(p)||!l.triagePatientEligible(req.patient())){requests.remove(level);req=null;}}
        var w=work.get(level);if(w==null)return;
        var operator=level.getServer().getPlayerList().getPlayer(w.operator);var patient=w.patient==null?null:level.getServer().getPlayerList().getPlayer(w.patient);
        boolean installing=w.patient==null;
        boolean ok=operator!=null&&operator.serverLevel()==level&&now-w.last<=1&&operator.getHealth()>=w.operatorHealth&&(installing?MetroLife.staffed(operator,MetroTriage.DESK)&&l.triageInstallable(w.operator,operator.getInventory(),36):req!=null&&req.valid(w.patient,now)&&together(operator,patient)&&injured(patient)&&patient.getHealth()>=w.patientHealth&&l.triageTreatable(w.operator,w.patient));
        if(!ok){work.remove(level);if(w.patient!=null)l.triageWaiting.serving(w.patient,false);if(operator!=null)msg(operator,"Atención o montaje interrumpido sin cobro ni consumo.",false);return;}
        if(now<=w.last)return;int elapsed=w.elapsed+1,required=installing?INSTALL_TICKS:TREAT_TICKS;
        if(elapsed>=required){
            work.remove(level);
            if(installing){boolean done=l.installTriage(w.operator,operator.getInventory(),36);if(done)MetroTriage.reconcile(level,true);msg(operator,done?l.metroTriage.status():"Montaje rechazado.",done);}
            else if(l.treatTriage(w.operator,w.patient)){requests.remove(level);l.triageWaiting.leave(w.patient);patient.heal(MetroTriage.HEAL);msg(patient,"Atención completada · "+MetroTriage.PRICE+" cr.",true);msg(operator,"Atención completada · "+MetroTriage.MEDIC_PAY+" cr.",true);}
            else{l.triageWaiting.serving(w.patient,false);msg(operator,"Atención rechazada sin cobro.",false);}
        }else{work.put(level,new Work(w.operator,w.patient,now,elapsed,w.operatorHealth,w.patientHealth));if(elapsed%20==0)operator.displayClientMessage(Component.literal("Triaje · "+elapsed*100/required+"%"),true);}
    }
    static void pause(ServerLevel level){work.remove(level);requests.remove(level);WorkshopLedger.get(level).triageWaiting.clear();}
    private static int msg(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
