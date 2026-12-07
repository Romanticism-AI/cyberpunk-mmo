package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;

/** Private authored narrative over real work and physical desks. No second economy or global world mutation. */
final class DistrictStory {
    static final String OBJECTIVE="story:case";
    enum Stage { NEW, NELA, TARO, FILTER, IVO, PROOF, DECISION, VERA, NELA_PRIVATE, FIRST_DONE, WITNESS, SECOND_PROOF, FINAL, DONE }
    enum Route { NONE, PUBLIC, PRIVATE }
    enum Action {
        START(WorkerNpc.Role.MARA,Stage.NEW), MARKET(WorkerNpc.Role.NELA,Stage.NELA),
        WORKSHOP(WorkerNpc.Role.TARO,Stage.TARO), FOOD(WorkerNpc.Role.IVO,Stage.IVO),
        PUBLIC(WorkerNpc.Role.MARA,Stage.DECISION), PRIVATE(WorkerNpc.Role.MARA,Stage.DECISION),
        REGISTER(WorkerNpc.Role.VERA,Stage.VERA), SEAL(WorkerNpc.Role.NELA,Stage.NELA_PRIVATE),
        NEXT(WorkerNpc.Role.MARA,Stage.FIRST_DONE), WITNESS_VERA(WorkerNpc.Role.VERA,Stage.WITNESS),
        WITNESS_NELA(WorkerNpc.Role.NELA,Stage.WITNESS), CLOSE(WorkerNpc.Role.MARA,Stage.FINAL);
        final WorkerNpc.Role role;final Stage from;
        Action(WorkerNpc.Role role,Stage from){this.role=role;this.from=from;}
        String id(){return "story_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    private record Case(Stage stage,Route route){}
    private final Map<UUID,Case> accounts=new HashMap<>();
    private Case state(UUID id){return accounts.getOrDefault(id,new Case(Stage.NEW,Route.NONE));}
    Stage stage(UUID id){return state(id).stage();}
    Route route(UUID id){return state(id).route();}
    static Action action(String id){if(id==null||!id.startsWith("story_"))return null;try{return Action.valueOf(id.substring(6).toUpperCase(java.util.Locale.ROOT));}catch(IllegalArgumentException ex){return null;}}
    static boolean eligible(WorkshopLedger l,UUID id){return l.welcomeEnabled(id)&&l.welcome.stage(id)==WelcomeContract.Stage.CLAIMED&&l.welcome.focus(id)!=null;}
    static boolean nextEligible(WorkshopLedger l,UUID id){var skill=l.welcome.focus(id);return skill!=null&&(DistrictTalents.level(l,id)>=6||l.profession(id,skill).level()>=2);}
    static boolean canBegin(WorkshopLedger l,UUID id){return eligible(l,id)&&(l.story.stage(id)==Stage.NEW||l.story.stage(id)==Stage.FIRST_DONE&&nextEligible(l,id));}
    private boolean allowed(WorkshopLedger l,UUID id,Action a){
        if(a==null||!eligible(l,id)||!l.workHours()||stage(id)!=a.from)return false;
        return switch(a){case NEXT->nextEligible(l,id);case WITNESS_VERA->route(id)==Route.PUBLIC;case WITNESS_NELA->route(id)==Route.PRIVATE;default->true;};
    }
    boolean advance(WorkshopLedger l,UUID id,Action a){
        if(!allowed(l,id,a))return false;
        var route=route(id);
        Stage next=switch(a){
            case START->Stage.NELA;case MARKET->Stage.TARO;case WORKSHOP->Stage.FILTER;case FOOD->Stage.PROOF;
            case PUBLIC->Stage.VERA;case PRIVATE->Stage.NELA_PRIVATE;case REGISTER,SEAL->Stage.FIRST_DONE;
            case NEXT->Stage.WITNESS;case WITNESS_VERA,WITNESS_NELA->Stage.SECOND_PROOF;case CLOSE->Stage.DONE;
        };
        if(a==Action.PUBLIC)route=Route.PUBLIC;if(a==Action.PRIVATE)route=Route.PRIVATE;
        accounts.put(id,new Case(next,route));return true;
    }
    boolean inspectFilter(WorkshopLedger l,UUID id){
        if(!eligible(l,id)||!l.agriculture.enabled()||stage(id)!=Stage.FILTER)return false;
        accounts.put(id,new Case(Stage.IVO,Route.NONE));return true;
    }
    void practice(UUID id){if(stage(id)==Stage.PROOF)accounts.put(id,new Case(Stage.DECISION,Route.NONE));}
    void work(UUID id){
        practice(id);
        // The second case requires a fully settled ordinary job, not a conversation or practice tick.
        if(stage(id)==Stage.SECOND_PROOF)accounts.put(id,new Case(Stage.FINAL,route(id)));
    }
    static String result(WorkshopLedger l,UUID id,Action a){return switch(a){
        case START->"Mara · Folio 17. No busques a un culpable todavía. Habla con Nela.";
        case MARKET->"Nela · La factura llevaba la dirección antigua de un bloque residencial. Taro conservó el anexo.";
        case WORKSHOP->"Taro · El anexo corresponde a un filtro de agua. Inspecciona la purificadora de U02 y después habla con Ivo.";
        case FOOD->"Ivo · Había residentes que nadie contaba. Haz algo que ayude de verdad; luego decide con Mara.";
        case PUBLIC->"Mara · Lleva el informe a Vera. Sin nombres de los informantes.";
        case PRIVATE->"Mara · Nela custodiará la copia privada. No prometas que todo se arreglará hoy.";
        case REGISTER->"Vera · Registro recibido. No modifica las unidades ni las cuentas de otros residentes.";
        case SEAL->"Nela · La copia queda bajo resguardo. Tu expediente conserva esta decisión.";
        case NEXT->"Mara · Los que no figuran. Tu decisión anterior determina a quién debes consultar.";
        case WITNESS_VERA->"Vera · Un nombre en un registro no asegura comida ni trabajo. Completa un encargo real y regresa a Mara.";
        case WITNESS_NELA->"Nela · Las cajas selladas no alimentan a nadie. Completa un encargo real y regresa a Mara.";
        case CLOSE->"Mara · Expediente cerrado. Recuerda quién sostiene esta calle. El distrito sigue teniendo trabajo.";
    };}
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role){
        if(!eligible(l,id))return List.of();
        var story=l.story;var stage=story.stage(id);var rows=new ArrayList<FixerNet.Row>();
        for(var a:Action.values()){
            if(a.role!=role||a.from!=stage)continue;
            if(a==Action.WITNESS_NELA&&story.route(id)!=Route.PRIVATE||a==Action.WITNESS_VERA&&story.route(id)!=Route.PUBLIC)continue;
            String title=switch(a){
                case START->"01 · Folio 17: La factura invisible";
                case MARKET->"Folio 17 · Manifiesto comercial";
                case WORKSHOP->"Folio 17 · Anexo del taller";
                case FOOD->"Folio 17 · Testimonio del comedor";
                case PUBLIC->"Folio 17 · Informar a Vera";
                case PRIVATE->"Folio 17 · Proteger el testimonio";
                case REGISTER->"Folio 17 · Registro de recepción";
                case SEAL->"Folio 17 · Copia bajo resguardo";
                case NEXT->"02 · Los que no figuran";
                case WITNESS_VERA,WITNESS_NELA->"Los que no figuran · Testigo";
                case CLOSE->"Los que no figuran · Cierre";
            };
            String detail=switch(a){
                case START->"Mara: antes de la apertura hubo un corte de agua. Un antiguo folio de suministros dejó fuera a varios residentes. Nela guardó una copia. Investiga sin acusar a nadie.";
                case MARKET->"Nela: la factura llegó con una dirección residencial obsoleta. No era mercancía robada; era una entrega que nadie sabía registrar. Hoy tenemos "+l.merchantScrap()+" CH y "+l.merchantElectronics()+" componentes. Taro tiene el anexo.";
                case WORKSHOP->"Taro: el papel menciona un filtro, no un arma. Cuando falla el suministro, alguien acaba pagando la reparación. Hoy el taller registra "+l.scrap()+" CH y "+l.electronics()+" componentes. Inspecciona la purificadora de U02 (agáchate y haz clic derecho con la mano vacía).";
                case FOOD->"Ivo: durante el corte hubo gente sin agua ni cena. No eran números. Hoy quedan "+l.rations()+" raciones. Realiza una acción que aporte a tu oficio o completa un encargo ordinario. Después habla con Mara.";
                case PUBLIC->"Entrega el resumen sin nombres a Vera para dejar constancia en recepción. La ruta se conserva en tu historia personal.";
                case PRIVATE->"Resguarda las declaraciones en el comercio de Nela; prioriza la confianza de los testigos. La ruta se conserva en tu historia personal.";
                case REGISTER->"Vera: puedo guardar un registro sin exponer a quienes hablaron. No prometo nuevas viviendas ni fondos. Confirma la entrega.";
                case SEAL->"Nela: custodiaré las declaraciones. No voy a venderlas ni a divulgar los nombres. Confirma la entrega.";
                case NEXT->"Mara: el corte terminó, pero no todos encontraron un lugar. Requiere N6 o R2 de tu especialización. Vuelve al contacto elegido en el primer expediente.";
                case WITNESS_VERA->"Vera: las unidades son limitadas. No puedo inventar otra habitación. Ayuda a sostener el barrio con un encargo ordinario completo; después vuelve a Mara.";
                case WITNESS_NELA->"Nela: conservar un secreto no resuelve la falta de suministros. Completa un encargo ordinario real para el distrito y vuelve a Mara.";
                case CLOSE->"Mara: has hecho algo más que hablar. El distrito no se salva de una vez. Cierra el expediente y continúa trabajando con sus habitantes.";
            };
            rows.add(FixerDesk.row(a.id(),"case:"+stage.name()+":"+story.route(id).name(),title,detail,a==Action.START||a==Action.NEXT?"Aceptar":a==Action.PUBLIC||a==Action.PRIVATE?"Elegir":"Confirmar",story.allowed(l,id,a)));
        }
        if(role==WorkerNpc.Role.MARA&&(stage==Stage.PROOF||stage==Stage.SECOND_PROOF||stage==Stage.DONE)){
            String detail=stage==Stage.PROOF?"Realiza una acción que otorgue XP de tu único oficio o liquida un encargo ordinario. No sirven cancelaciones ni repetir conversaciones.":stage==Stage.SECOND_PROOF?"Liquida un encargo ordinario real después de consultar al testigo. No sirve una entrega parcial.":"Dos expedientes cerrados. Tu decisión: "+(story.route(id)==Route.PUBLIC?"registro reservado con Vera":"testimonios bajo resguardo de Nela")+". No hay otra recompensa ni reinicio.";
            rows.add(FixerDesk.row("story_info","case:"+stage.name(),"Expedientes del distrito",detail,"Consultar",false));
        }
        return List.copyOf(rows);
    }
    private static LinkMissionGuide.Objective goal(String title,String detail,BlockPos target){return new LinkMissionGuide.Objective(OBJECTIVE,title,detail,target,-1,"");}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id,Container inv,int slots){
        if(!eligible(l,id))return null;
        var g=WorkerCycle.Layout.district();var s=l.story;var stage=s.stage(id);
        return switch(stage){
            case NEW,FIRST_DONE,DONE->null;
            case NELA->goal("Folio 17 · Manifiesto","Consulta el expediente en el comercio de Nela.",g.merchant());
            case TARO->goal("Folio 17 · Anexo","Consulta el expediente en el taller.",g.mechanic());
            case FILTER->goal("Folio 17 · Inspección U02","Baja por la escalera U01. En la purificadora de U02, agáchate y pulsa clic derecho con la mano vacía. No hace falta pagar ni consumir agua.",AgricultureService.FILTER);
            case IVO->goal("Folio 17 · Testimonio","Consulta a Ivo en el comedor.",g.food());
            case PROOF,SECOND_PROOF->{
                var offers=StarterGuide.ordinary(l,id,inv,slots);
                var chosen=offers.stream().filter(o->o.skill()==l.welcome.focus(id)).findFirst().orElse(offers.isEmpty()?null:offers.getFirst());
                if(chosen!=null)yield goal(stage==Stage.PROOF?"Folio 17 · Contribución":"Los que no figuran · Contribución",chosen.action()+" Liquida el trabajo para avanzar el expediente.",chosen.target());
                if(stage==Stage.PROOF){
                    var practice=CareerFocus.practice(l,id,inv,slots,l.welcome.focus(id));
                    if(practice!=null)yield goal("Folio 17 · Contribución",practice.action()+" Una acción profesional real con XP acredita esta etapa.",practice.target());
                }
                yield goal(stage==Stage.PROOF?"Folio 17 · Contribución":"Los que no figuran · Contribución","No hay encargo ordinario libre confirmado. Recupera materiales y consulta ofertas cuando cambie la demanda. "+l.jobBlockReason(id,false),LinkMissionGuide.starterScrap(g));
            }
            case DECISION->goal("Folio 17 · Decisión","Vuelve a Mara: registro con Vera o resguardo en Nela.",g.fixer());
            case VERA->goal("Folio 17 · Registrar","Entrega el resumen sin nombres a Vera.",g.reception());
            case NELA_PRIVATE->goal("Folio 17 · Resguardar","Confirma la entrega confidencial con Nela.",g.merchant());
            case WITNESS->goal("Los que no figuran · Testigo","Consulta al contacto de tu decisión anterior.",s.route(id)==Route.PUBLIC?g.reception():g.merchant());
            case FINAL->goal("Los que no figuran · Cierre","Regresa con Mara después de liquidar tu encargo.",g.fixer());
        };
    }
    static LinkInboxData.Notice notice(WorkshopLedger l,UUID id){
        if(!eligible(l,id))return null;
        var s=l.story;var stage=s.stage(id);
        String body=switch(stage){
            case NEW->"Tengo un expediente para ti: Folio 17. Ven a mi oficina.";
            case NELA->"Nela conserva un manifiesto. Consulta Encargos para seguir el expediente.";
            case TARO->"El manifiesto señala a Taro. Habla con él.";
            case FILTER->"El anexo señala la purificadora U02. Inspección física: agáchate y pulsa clic derecho con la mano vacía.";
            case IVO->"Consulta a Ivo sobre el corte de agua.";
            case PROOF->"Ayuda con una acción profesional válida o un encargo ordinario. Después vuelve conmigo.";
            case DECISION->"Ya tienes el testimonio y la contribución. Decide conmigo quién conservará el informe.";
            case VERA->"Lleva el informe a Vera, sin nombres.";
            case NELA_PRIVATE->"Nela guardará tu copia. Confirma la entrega.";
            case FIRST_DONE->nextEligible(l,id)?"Tengo un segundo expediente: Los que no figuran. Ven a mi oficina.":"Folio 17 cerrado. El siguiente expediente se abre en N6 o rango profesional R2.";
            case WITNESS->"Tu decisión anterior indica el contacto. Consulta Encargos.";
            case SECOND_PROOF->"Completa un encargo ordinario para el distrito antes de cerrar el expediente.";
            case FINAL->"El trabajo quedó registrado. Vuelve a mi oficina.";
            case DONE->"Ambos expedientes cerrados. Tu decisión quedó registrada.";
        };
        return new LinkInboxData.Notice(LinkInboxData.Channel.STORY,"case:"+stage.name()+":"+s.route(id).name()+(stage==Stage.FIRST_DONE&&nextEligible(l,id)?":next":""),"Mara",body);
    }
    CompoundTag save(){
        var tag=new CompoundTag();accounts.forEach((id,c)->{var row=new CompoundTag();row.putString("Stage",c.stage().name());row.putString("Route",c.route().name());tag.put(id.toString(),row);});return tag;
    }
    void load(CompoundTag tag){
        accounts.clear();for(String key:tag.getAllKeys()){
            var row=tag.getCompound(key);
            try{var id=UUID.fromString(key);var stage=Stage.valueOf(row.getString("Stage"));var route=Route.valueOf(row.getString("Route"));
                if(stage==Stage.NEW||((stage.ordinal()<Stage.VERA.ordinal())!=(route==Route.NONE))||stage==Stage.VERA&&route!=Route.PUBLIC||stage==Stage.NELA_PRIVATE&&route!=Route.PRIVATE)throw new IllegalStateException("Invalid story stage");
                accounts.put(id,new Case(stage,route));
            }catch(IllegalArgumentException ex){throw new IllegalStateException("Invalid private story account",ex);}
        }
    }
}
