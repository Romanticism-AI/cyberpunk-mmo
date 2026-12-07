package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;

/** One campaign per district, not one campaign per resident. All transitions occur on the server thread.
 * The fixed quorum is deliberately small for the initial private alpha, never reduced by inactivity.
 */
final class DistrictStory {
    static final String OBJECTIVE="story:case";
    static final int QUORUM=3;
    enum Stage { SURVEY, NETWORK, RELAY, PACT, OPEN }
    enum Route { NONE, CIVIC, COMMERCIAL }
    enum Evidence { MARKET, WORKSHOP, FILTER }
    enum Action {
        MARKET(WorkerNpc.Role.NELA), WORKSHOP(WorkerNpc.Role.TARO),
        DEPOSIT(WorkerNpc.Role.NELA), PICKUP(WorkerNpc.Role.NELA), DELIVER(WorkerNpc.Role.TARO),
        CIVIC(WorkerNpc.Role.MARA), COMMERCIAL(WorkerNpc.Role.MARA);
        final WorkerNpc.Role role;
        Action(WorkerNpc.Role role){this.role=role;}
        String id(){return "story_"+name().toLowerCase(java.util.Locale.ROOT);}
    }
    enum Work {
        RECOVER(WorkshopLedger.Profession.RECOVERY), DELIVER(WorkshopLedger.Profession.LOGISTICS),
        FABRICATE(WorkshopLedger.Profession.MECHANIC), COOK(WorkshopLedger.Profession.COOK),
        CHEMISTRY(WorkshopLedger.Profession.CHEMIST), CLINIC(WorkshopLedger.Profession.RIPPERDOC),
        TRADE(WorkshopLedger.Profession.TRADER);
        final WorkshopLedger.Profession skill;
        Work(WorkshopLedger.Profession skill){this.skill=skill;}
    }
    private record Witness(UUID id,WorkshopLedger.Profession skill){}
    private record Ballot(Witness witness,Route route){}
    // One material lot, never an item duplicated in the courier inventory.
    private Witness supplier,courier,installer;
    private boolean delivered;private long deadline;
    private Stage stage=Stage.SURVEY;
    private Route route=Route.NONE;
    private final EnumMap<Evidence,Witness> evidence=new EnumMap<>(Evidence.class);
    private final EnumMap<Work,Witness> work=new EnumMap<>(Work.class);
    private final EnumMap<WorkshopLedger.Profession,Ballot> votes=new EnumMap<>(WorkshopLedger.Profession.class);
    Stage stage(){return stage;}
    Route route(){return route;}
    int evidenceCount(){return evidence.size();}
    int workCount(){return work.size();}
    int voteCount(){return votes.size();}
    boolean frontierOpen(){return stage==Stage.OPEN;}
    static Action action(String id){if(id==null||!id.startsWith("story_"))return null;try{return Action.valueOf(id.substring(6).toUpperCase(java.util.Locale.ROOT));}catch(IllegalArgumentException ex){return null;}}
    static boolean eligible(WorkshopLedger l,UUID id){return l.welcomeEnabled(id)&&l.welcome.stage(id)==WelcomeContract.Stage.CLAIMED&&l.welcome.focus(id)!=null;}
    private static boolean unique(java.util.Collection<Witness> existing,Witness candidate){
        return existing.stream().noneMatch(w->w.id().equals(candidate.id())||w.skill()==candidate.skill());
    }
    private static Witness witness(WorkshopLedger l,UUID id){return eligible(l,id)?new Witness(id,l.welcome.focus(id)):null;}
    private boolean canEvidence(WorkshopLedger l,UUID id,Evidence site){
        var w=witness(l,id);return stage==Stage.SURVEY&&w!=null&&!evidence.containsKey(site)&&unique(evidence.values(),w);
    }
    private boolean report(WorkshopLedger l,UUID id,Evidence site){
        if(!canEvidence(l,id,site))return false;
        evidence.put(site,witness(l,id));
        if(evidence.size()==QUORUM)stage=Stage.NETWORK;
        l.setDirty();return true;
    }
    boolean inspectFilter(WorkshopLedger l,UUID id){
        if(!l.agriculture.enabled())return false;
        if(stage==Stage.SURVEY)return report(l,id,Evidence.FILTER);
        var w=witness(l,id);
        if(stage!=Stage.RELAY||!delivered||w==null||!unique(List.of(supplier,courier),w)||!l.agriculture.installDistrictCalibration())return false;
        installer=w;stage=Stage.PACT;l.setDirty();return true;
    }
    boolean contribute(WorkshopLedger l,UUID id,Work kind){
        var w=witness(l,id);
        if(stage!=Stage.NETWORK||kind==null||w==null||w.skill()!=kind.skill||!unique(work.values(),w)||work.containsKey(kind))return false;
        work.put(kind,w);
        if(work.size()==QUORUM)stage=Stage.RELAY;
        l.setDirty();return true;
    }
    private boolean canVote(WorkshopLedger l,UUID id){
        var w=witness(l,id);
        return stage==Stage.PACT&&w!=null&&unique(votes.values().stream().map(Ballot::witness).toList(),w);
    }
    private boolean vote(WorkshopLedger l,UUID id,Route choice){
        if(!canVote(l,id)||choice==Route.NONE)return false;
        var w=witness(l,id);votes.put(w.skill(),new Ballot(w,choice));
        if(votes.size()==QUORUM){
            long civic=votes.values().stream().filter(v->v.route()==Route.CIVIC).count();
            route=civic>=2?Route.CIVIC:Route.COMMERCIAL;stage=Stage.OPEN;
        }
        l.setDirty();return true;
    }
    private static net.minecraft.world.item.ItemStack[] materialPlan(Container inv,int slots){
        if(inv==null||slots<1||slots>inv.getContainerSize())return null;
        var copy=IndustrialInventory.copy(inv,slots);if(copy==null)return null;
        for(var item:new net.minecraft.world.item.Item[]{WorkshopContent.SCRAP.get(),WorkshopContent.ELECTRONICS.get()}){
            int left=item==WorkshopContent.SCRAP.get()?2:1;
            for(int i=0;i<copy.getContainerSize()&&left>0;i++){
                var stack=copy.getItem(i);
                if(!stack.is(item)||!ResourceQuality.harvested(stack)||ResourceQuality.tier(stack)!=1||ResourceQuality.grade(stack)!=ResourceQuality.STANDARD)continue;
                int n=Math.min(left,stack.getCount());left-=n;var rest=stack.copy();rest.shrink(n);copy.setItem(i,rest.isEmpty()?net.minecraft.world.item.ItemStack.EMPTY:rest);
            }
            if(left>0)return null;
        }
        return IndustrialInventory.snapshot(copy);
    }
    void expire(WorkshopLedger l){
        if(stage==Stage.RELAY&&courier!=null&&!delivered&&l.activeTicks()>=deadline){courier=null;deadline=0;l.setDirty();}
    }
    private boolean allowed(WorkshopLedger l,UUID id,Action a,Container inv,int slots){
        if(a==null||!l.workHours())return false;
        return switch(a){
            case MARKET->canEvidence(l,id,Evidence.MARKET);
            case WORKSHOP->canEvidence(l,id,Evidence.WORKSHOP);
            case DEPOSIT->stage==Stage.RELAY&&supplier==null&&eligible(l,id)&&materialPlan(inv,slots)!=null;
            case PICKUP->stage==Stage.RELAY&&supplier!=null&&courier==null&&eligible(l,id)&&unique(List.of(supplier),witness(l,id));
            case DELIVER->stage==Stage.RELAY&&courier!=null&&!delivered&&courier.id().equals(id)&&l.activeTicks()<deadline;
            case CIVIC,COMMERCIAL->canVote(l,id);
        };
    }
    boolean advance(WorkshopLedger l,UUID id,Action a){
        return advance(l,id,a,null,0);
    }
    boolean advance(WorkshopLedger l,UUID id,Action a,Container inv,int slots){
        if(!allowed(l,id,a,inv,slots))return false;
        return switch(a){
            case MARKET->report(l,id,Evidence.MARKET);
            case WORKSHOP->report(l,id,Evidence.WORKSHOP);
            case DEPOSIT->{var plan=materialPlan(inv,slots);if(plan==null)yield false;InventoryOps.apply(inv,plan);supplier=witness(l,id);l.setDirty();yield true;}
            case PICKUP->{courier=witness(l,id);deadline=l.activeTicks()+2L*WorkshopLedger.DAY;l.setDirty();yield true;}
            case DELIVER->{delivered=true;deadline=0;l.setDirty();yield true;}
            case CIVIC->vote(l,id,Route.CIVIC);
            case COMMERCIAL->vote(l,id,Route.COMMERCIAL);
        };
    }
    static String result(WorkshopLedger l,UUID id,Action a){
        return switch(a){
            case MARKET->"Nela · Manifiesto registrado para todos. La factura señalaba una dirección que ya no existía.";
            case WORKSHOP->"Taro · Anexo registrado para todos. Los repuestos nunca llegaron a la red vecinal.";
            case DEPOSIT->"Nela · Material reservado para calibración: 2 CH y 1 EL. Otra especialización debe transportarlo.";
            case PICKUP->"Nela · Custodia de la carga registrada. Llévala a Taro antes de dos días activos.";
            case DELIVER->"Taro · Repuesto preparado. Una tercera especialización debe verificarlo en U02.";
            case CIVIC,COMMERCIAL->"Mara · Postura registrada para tu oficio. El pacto necesita tres especializaciones. "+l.story.progress();
        };
    }
    String title(){return switch(stage){case SURVEY->"01 · Folio 17: la factura invisible";case NETWORK->"02 · La red de los invisibles";case RELAY->"03 · Turno de calibración";case PACT->"04 · Un pacto bajo el neón";case OPEN->"05 · La frontera abierta";};}
    String progress(){return switch(stage){
        case SURVEY->evidence.size()+"/3 informes de oficios distintos";
        case NETWORK->work.size()+"/3 servicios de oficios distintos";
        case RELAY->(supplier==null?"0":courier==null||!delivered?"1":"2")+"/3 relevos · "+(supplier==null?"material pendiente":courier==null?"carga en Nela":delivered?"calibración pendiente":"carga en tránsito");
        case PACT->votes.size()+"/3 posturas de oficios distintos";
        case OPEN->"Pacto vigente · "+(route==Route.CIVIC?"registro vecinal":"custodia comercial");
    };}
    String description(){return switch(stage){
        case SURVEY->"Un corte anterior a la apertura dejó residentes fuera del registro. Faltan: "+missingEvidence()+". Cada informe requiere una persona y un oficio diferentes. Nadie cobra por leer un documento.";
        case NETWORK->"Los informes coinciden. Antes de negociar el acceso territorial, la calle debe demostrar que su red de servicios funciona. Contribuciones: "+work.keySet().stream().map(k->ProfessionCatalog.Job.valueOf(k.skill.name()).label).collect(java.util.stream.Collectors.joining(", "))+". Tres oficios distintos; solo cuentan operaciones válidas.";
        case RELAY->"Calibración de reserva U02: entrega 2 CH y 1 EL T1 estándar de origen recuperado a Nela; otro oficio recoge y entrega la carga a Taro; un tercero activa la reserva en la purificadora. No hay salario adicional. La custodia caducada vuelve a Nela.";
        case PACT->"Mara ofrece dos vías de representación ante las organizaciones: registro vecinal con Vera o custodia comercial de Nela. Tres oficios distintos emiten una postura definitiva; decide la mayoría. No se exige estar conectados juntos.";
        case OPEN->"El distrito ha reunido pruebas, servicios y un pacto "+(route==Route.CIVIC?"vecinal; Vera conserva el registro":"comercial; Nela conserva los testimonios")+". S03/Q03 quedan disponibles para quienes cumplan sus permisos personales. La campaña de alfa no se repite.";
    };}
    private String missingEvidence(){
        return java.util.Arrays.stream(Evidence.values()).filter(e->!evidence.containsKey(e)).map(e->switch(e){case MARKET->"manifiesto Nela";case WORKSHOP->"anexo Taro";case FILTER->"inspección U02";}).collect(java.util.stream.Collectors.joining(", "));
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role){
        return rows(l,id,role,null,0);
    }
    static List<FixerNet.Row> rows(WorkshopLedger l,UUID id,WorkerNpc.Role role,Container inv,int slots){
        if(!l.alphaInstalled())return List.of();
        var s=l.story;var rows=new ArrayList<FixerNet.Row>();
        if(role==WorkerNpc.Role.MARA||s.stage==Stage.OPEN&&(role==WorkerNpc.Role.VERA&&s.route==Route.CIVIC||role==WorkerNpc.Role.NELA&&s.route==Route.COMMERCIAL))
            rows.add(FixerDesk.row("story_info","world:"+s.stage,s.title(),s.progress()+". "+s.description(),"Consultar",false));
        for(var a:Action.values()){
            if(a.role!=role||s.stage!=(switch(a){case MARKET,WORKSHOP->Stage.SURVEY;case DEPOSIT,PICKUP,DELIVER->Stage.RELAY;case CIVIC,COMMERCIAL->Stage.PACT;}))continue;
            if(a==Action.DEPOSIT&&s.supplier!=null||a==Action.PICKUP&&(s.supplier==null||s.courier!=null)||a==Action.DELIVER&&(s.courier==null||s.delivered))continue;
            String title=switch(a){case MARKET->"Folio 17 · Manifiesto";case WORKSHOP->"Folio 17 · Anexo";case DEPOSIT->"Calibración · aportar material";case PICKUP->"Calibración · recoger carga";case DELIVER->"Calibración · entregar carga";case CIVIC->"Pacto · Registro vecinal";case COMMERCIAL->"Pacto · Custodia comercial";};
            String detail=switch(a){
                case MARKET->"Nela: una dirección antigua dejó una entrega sin destinatario. Registra esta prueba para toda la comunidad.";
                case WORKSHOP->"Taro: este anexo acredita que faltaban repuestos del filtro. Registra esta prueba para toda la comunidad.";
                case DEPOSIT->"Aporta 2 CH y 1 EL T1 estándar recuperados, sin reventas. Se retiran de tu inventario para este único proyecto.";
                case PICKUP->"Recoge la carga del proyecto. Debes ser de otro oficio que quien aportó. Custodia lógica; dos días activos de plazo, sin objeto duplicado.";
                case DELIVER->"Entrega a Taro el repuesto en custodia para el montaje supervisado. Solo el transportista actual puede hacerlo.";
                case CIVIC->"Vera conserva el registro sin nombres. La mayoría de tres oficios decide; una postura por oficio, irreversible.";
                case COMMERCIAL->"Nela conserva las declaraciones bajo resguardo. La mayoría de tres oficios decide; una postura por oficio, irreversible.";
            };
            rows.add(FixerDesk.row(a.id(),"world:"+s.stage+":"+a.name()+":"+s.deadline,title,detail+" "+s.progress(),a==Action.CIVIC||a==Action.COMMERCIAL?"Votar":"Registrar",s.allowed(l,id,a,inv,slots)));
        }
        return List.copyOf(rows);
    }
    private static LinkMissionGuide.Objective goal(String title,String detail,BlockPos target){return new LinkMissionGuide.Objective(OBJECTIVE,title,detail,target,-1,"");}
    private static String workHint(WorkshopLedger.Profession p){return switch(p){
        case RECOVERY->"Cuenta extracción limpia o limpieza completa.";case LOGISTICS->"Cuenta transporte, suministro o abastecimiento comunitario liquidado.";case MECHANIC->"Cuenta un pedido de fabricación liquidado.";case COOK->"Cuenta un pedido de cocina o cosecha propia válida.";case CHEMIST->"Cuenta suero fabricado o pedido Q01 liquidado.";case RIPPERDOC->"Cuenta pieza donada, acreditación completa o tratamiento consentido.";case TRADER->"Cuenta venta original de materiales o pedido de Nela.";};}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id,Container inv,int slots){
        if(!eligible(l,id))return null;
        var g=WorkerCycle.Layout.district();var s=l.story;var skill=l.welcome.focus(id);
        if(s.stage==Stage.SURVEY){
            if(s.canEvidence(l,id,Evidence.MARKET))return goal(s.title(),"Registra el manifiesto de Nela para todos.",g.merchant());
            if(s.canEvidence(l,id,Evidence.WORKSHOP))return goal(s.title(),"Registra el anexo de Taro para todos.",g.mechanic());
            if(s.canEvidence(l,id,Evidence.FILTER))return goal(s.title(),"Baja por U01; inspecciona la purificadora U02 agachado y con la mano vacía. No consume recursos.",AgricultureService.FILTER);
        }else if(s.stage==Stage.NETWORK&&s.work.values().stream().noneMatch(w->w.id().equals(id)||w.skill()==skill)){
            var offers=StarterGuide.ordinary(l,id,inv,slots);
            var chosen=offers.stream().filter(o->o.skill()==skill).findFirst().orElse(null);
            if(chosen!=null)return goal(s.title(),chosen.action()+" "+workHint(skill),chosen.target());
            var practice=CareerFocus.practice(l,id,inv,slots,skill);
            if(practice!=null)return goal(s.title(),practice.action()+" "+workHint(skill),practice.target());
        }else if(s.stage==Stage.RELAY){
            var w=witness(l,id);
            if(s.supplier==null&&materialPlan(inv,slots)!=null)return goal(s.title(),"Aporta 2 CH y 1 EL T1 estándar originales en Nela.",g.merchant());
            if(s.supplier==null)return null; // No march to Nela with a guaranteed rejected contribution.
            if(s.courier==null&&unique(List.of(s.supplier),w))return goal(s.title(),"Recoge la carga de calibración en Nela y llévala a Taro.",g.merchant());
            if(s.courier!=null&&!s.delivered&&s.courier.id().equals(id))return goal(s.title(),"Entrega la carga de calibración a Taro antes del vencimiento.",g.mechanic());
            if(s.delivered&&unique(List.of(s.supplier,s.courier),w))return goal(s.title(),"Activa la reserva de calibración en U02: agáchate, mano vacía, clic derecho.",AgricultureService.FILTER);
        }else if(s.stage==Stage.PACT&&s.canVote(l,id))return goal(s.title(),"Consulta las dos vías del pacto en Mara; la mayoría decide.",g.fixer());
        return null; // Waiting for others never hijacks personal guidance.
    }
    void validateParticipants(WorkshopLedger l){
        var people=new ArrayList<Witness>();people.addAll(evidence.values());people.addAll(work.values());votes.values().forEach(b->people.add(b.witness()));
        if(supplier!=null)people.add(supplier);if(courier!=null)people.add(courier);if(installer!=null)people.add(installer);
        if(people.stream().anyMatch(w->!eligible(l,w.id())||l.welcome.focus(w.id())!=w.skill()))throw new IllegalStateException("Campaign participant lacks matching persistent specialization");
    }
    static LinkInboxData.Notice notice(WorkshopLedger l,UUID id){
        if(!l.welcomeEnabled(id))return null;
        var s=l.story;
        return new LinkInboxData.Notice(LinkInboxData.Channel.STORY,"world:"+s.stage+":"+s.route,"Mara",s.title()+". "+s.description());
    }
    static LinkPhoneView.Row publicRow(WorkshopLedger l){
        var s=l.story;
        return new LinkPhoneView.Row("world_story","world",s.title(),s.progress(),s.description(),false,false,"");
    }
    private static CompoundTag write(Witness w){var t=new CompoundTag();t.putUUID("Player",w.id());t.putString("Skill",w.skill().name());return t;}
    private static Witness read(CompoundTag t){return new Witness(t.getUUID("Player"),WorkshopLedger.Profession.valueOf(t.getString("Skill")));}
    CompoundTag save(){
        var t=new CompoundTag();t.putInt("Schema",3);t.putString("Stage",stage.name());t.putString("Route",route.name());
        var e=new CompoundTag();evidence.forEach((k,w)->e.put(k.name(),write(w)));t.put("Evidence",e);
        var w=new CompoundTag();work.forEach((k,v)->w.put(k.name(),write(v)));t.put("Work",w);
        var v=new CompoundTag();votes.forEach((k,b)->{var row=write(b.witness());row.putString("Route",b.route().name());v.put(k.name(),row);});t.put("Votes",v);if(supplier!=null)t.put("Supplier",write(supplier));if(courier!=null)t.put("Courier",write(courier));if(installer!=null)t.put("Installer",write(installer));t.putBoolean("Delivered",delivered);t.putLong("Deadline",deadline);return t;
    }
    void load(CompoundTag t){
        // V1 private prototypes were never player worlds. Never turn their per-player decisions into world votes.
        if(!t.contains("Schema"))return;
        if(t.getInt("Schema")!=3)throw new IllegalStateException("Unknown district campaign schema");
        evidence.clear();work.clear();votes.clear();
        stage=Stage.valueOf(t.getString("Stage"));route=Route.valueOf(t.getString("Route"));
        var e=t.getCompound("Evidence");for(String k:e.getAllKeys()){var w=read(e.getCompound(k));if(!unique(evidence.values(),w))throw new IllegalStateException("Duplicate witness");evidence.put(Evidence.valueOf(k),w);}
        var w=t.getCompound("Work");for(String k:w.getAllKeys()){var kind=Work.valueOf(k);var who=read(w.getCompound(k));if(who.skill()!=kind.skill||!unique(work.values(),who))throw new IllegalStateException("Invalid work proof");work.put(kind,who);}
        var v=t.getCompound("Votes");for(String k:v.getAllKeys()){var skill=WorkshopLedger.Profession.valueOf(k);var row=v.getCompound(k);var who=read(row);var choice=Route.valueOf(row.getString("Route"));if(who.skill()!=skill||choice==Route.NONE||!unique(votes.values().stream().map(Ballot::witness).toList(),who))throw new IllegalStateException("Invalid ballot");votes.put(skill,new Ballot(who,choice));}
        supplier=t.contains("Supplier")?read(t.getCompound("Supplier")):null;courier=t.contains("Courier")?read(t.getCompound("Courier")):null;installer=t.contains("Installer")?read(t.getCompound("Installer")):null;delivered=t.getBoolean("Delivered");deadline=t.getLong("Deadline");
        if(courier!=null&&(supplier==null||!unique(List.of(supplier),courier))||delivered&&courier==null||installer!=null&&(!delivered||!unique(List.of(supplier,courier),installer))||deadline<0||((courier!=null&&!delivered)!=(deadline>0)))throw new IllegalStateException("Invalid calibration custody");
        long civic=votes.values().stream().filter(x->x.route()==Route.CIVIC).count();
        boolean valid=switch(stage){
            case SURVEY->evidence.size()<QUORUM&&work.isEmpty()&&votes.isEmpty()&&route==Route.NONE&&supplier==null;
            case NETWORK->evidence.size()==QUORUM&&work.size()<QUORUM&&votes.isEmpty()&&route==Route.NONE&&supplier==null;
            case RELAY->evidence.size()==QUORUM&&work.size()==QUORUM&&votes.isEmpty()&&route==Route.NONE&&installer==null;
            case PACT->evidence.size()==QUORUM&&work.size()==QUORUM&&installer!=null&&votes.size()<QUORUM&&route==Route.NONE;
            case OPEN->evidence.size()==QUORUM&&work.size()==QUORUM&&installer!=null&&votes.size()==QUORUM&&route==(civic>=2?Route.CIVIC:Route.COMMERCIAL);
        };
        if(!valid)throw new IllegalStateException("Invalid district campaign phase");
    }
}
