package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Shared, irreversible alpha campaign. One witness per distinct resident AND career.
 * The relay is a single deposited lot; no inventory clone for its courier. */
public final class DistrictCampaign {
    public static final int RELAY_CUSTODY=3600;
    public enum Stage { SURVEY,NETWORK,RELAY,PACT,OPEN }
    public enum Site { MARKET,WORKSHOP,FILTER }
    public enum Route { CIVIC,COMMERCIAL }
    public enum Zone {
        YARD(Factions.Side.CHATARREROS,102,65,97),DEEP(Factions.Side.QUIMIOBARONES,89,58,120);
        public final Factions.Side side;public final int x,y,z;
        Zone(Factions.Side side,int x,int y,int z){this.side=side;this.x=x;this.y=y;this.z=z;}
        public int[] exit(){return new int[]{x,y,z};}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public DistrictCampaign(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public Stage stage(){return Stage.values()[s.global("story_stage")];}
    public static boolean civicPolicy(ResidentStore s){return s.global("story_stage")==Stage.OPEN.ordinal()&&s.global("story_route")==1;}
    public static boolean commercialPolicy(ResidentStore s){return s.global("story_stage")==Stage.OPEN.ordinal()&&s.global("story_route")==2;}
    public Route route(){int n=s.global("story_route");return n==0?null:Route.values()[n-1];}
    private int career(UUID p){return e.intro(p)==ResidentEconomy.CLAIMED&&e.career(p)!=null?e.career(p).ordinal()+1:0;}
    private int mask(String name){return s.global("story_"+name+"_mask");}
    private int bit(int career){return 1<<(career-1);}
    public String progress(){
        return switch(stage()){
            case SURVEY->Integer.bitCount(mask("survey"))+"/3 informes";
            case NETWORK->Integer.bitCount(mask("work"))+"/3 servicios";
            case RELAY->s.global("story_supplier")==0?"Falta lote de Nela":s.global("story_courier")==0?"Falta transportista":s.global("story_delivered")==0?"Lote en tránsito":"Falta calibración U02";
            case PACT->Integer.bitCount(mask("vote"))+"/3 votos";
            case OPEN->"Pacto "+(route()==Route.CIVIC?"vecinal":"comercial");
        };
    }
    public record Objective(String label,String detail, DistrictWayfinding.Destination destination,boolean available){}
    public List<Objective> guide(UUID p,int tick){
        int c=career(p);if(c==0)return List.of(new Objective("Identidad y oficio","Completa el favor inicial y elige un oficio ante Mara.",DistrictWayfinding.Destination.MARA,true));
        List<Objective> out=new ArrayList<>();
        switch(stage()){
            case SURVEY->{for(Site site:Site.values()){
                int assigned=s.global("story_site_"+site.name());boolean available=assigned==0&&(mask("survey")&bit(c))==0;
                var dest=switch(site){case MARKET->DistrictWayfinding.Destination.NELA;case WORKSHOP->DistrictWayfinding.Destination.TARO;case FILTER->DistrictWayfinding.Destination.FILTER;};
                out.add(new Objective("Informe · "+dest.label,assigned!=0?"Registrado por "+ResidentEconomy.Career.values()[assigned-1].label:available?"Visita y registra el informe.":"Debe contribuir otro oficio.",dest,available));
            }}
            case NETWORK->{boolean registered=(mask("work")&bit(c))!=0,proof=s.get(p,"story_work_proof")==c;
                var career=e.career(p);var dest=switch(career){case RECOVERY->DistrictWayfinding.Destination.SALVAGE;case LOGISTICS,TRADER->DistrictWayfinding.Destination.NELA;case COOK->DistrictWayfinding.Destination.IVO;case MECHANIC->DistrictWayfinding.Destination.TARO;case CHEMIST->DistrictWayfinding.Destination.LAB;case RIPPERDOC->DistrictWayfinding.Destination.CLINIC;};
                String detail=switch(career){case RECOVERY->"Extrae un depósito real de chatarra o electrónica.";case LOGISTICS->"Completa una entrega de carga o abastecimiento.";case TRADER->"Vende material original al mercado.";case COOK->"Liquida un encargo de cocina.";case MECHANIC->"Completa un kit real o fabrica equipo propio.";case CHEMIST->"Formula suero con materiales reales.";case RIPPERDOC->"Abastece stock clínico o realiza una operación cooperativa." ;};
                out.add(new Objective("Servicio profesional",registered?"Tu oficio ya ha contribuido.":proof?"Prueba registrada.":detail,dest,!registered&&!proof));
                out.add(new Objective("Registrar servicio ante Mara",registered?"Ya registrado por tu oficio.":proof?"Presenta la prueba de trabajo.":"Primero realiza el servicio.",DistrictWayfinding.Destination.MARA,!registered&&proof));
            }
            case RELAY->{int supplier=s.global("story_supplier"),courier=s.global("story_courier"),delivered=s.global("story_delivered"),due=s.global("story_deadline");
                out.add(new Objective("Aportar lote",supplier==0?"2 CH + 1 EL originales en Nela.":"Lote ya depositado.",DistrictWayfinding.Destination.NELA,supplier==0));
                out.add(new Objective("Recoger custodia",supplier==0?"Falta lote.":courier!=0?"Custodia asignada.":supplier==c?"Debe recoger otro oficio.":"Recoge el único lote en Nela.",DistrictWayfinding.Destination.NELA,supplier!=0&&supplier!=c&&courier==0&&delivered==0));
                out.add(new Objective("Entregar a Taro",delivered==1?"Lote entregado.":custody(p)>0?"Restan "+Math.max(0,(due-tick+19)/20)+" s activos.":"Solo el portador puede entregar.",DistrictWayfinding.Destination.TARO,custody(p)>0&&tick<due));
                out.add(new Objective("Calibrar U02",delivered==0?"Falta entrega.":c==supplier||c==courier?"Se necesita un tercer oficio.":"Instala el lote en el biofiltro.",DistrictWayfinding.Destination.FILTER,delivered==1&&c!=supplier&&c!=courier));
            }
            case PACT->{boolean voted=(mask("vote")&bit(c))!=0;out.add(new Objective("Votar pacto",voted?"Tu oficio ya votó.":"Visita a Mara y elige pacto vecinal o comercial.",DistrictWayfinding.Destination.MARA,!voted));}
            case OPEN->{for(Zone zone:Zone.values()){String reason=denial(p,zone);out.add(new Objective(zone==Zone.YARD?"S03 · Patio industrial":"Q03 · Blackwater Works",reason==null?"Autorizado · nuevas oportunidades.":reason,zone==Zone.YARD?DistrictWayfinding.Destination.SALVAGE:DistrictWayfinding.Destination.BLACKWATER,reason==null));}}
        }
        return List.copyOf(out);
    }
    public String title(){return switch(stage()){case SURVEY->"Folio 17: la factura invisible";case NETWORK->"La red de los invisibles";case RELAY->"Turno de calibración";case PACT->"Un pacto bajo el neón";case OPEN->"La frontera abierta";};}
    private boolean contribute(UUID p,String type,int c,Map<String,Integer> worldBefore,Map<String,Integer> worldAfter,Stage next)throws IOException{
        int old=mask(type),newMask=old|bit(c);
        if((old&bit(c))!=0)return false;
        worldBefore.put("story_"+type+"_mask",old);worldAfter.put("story_"+type+"_mask",newMask);
        if(Integer.bitCount(newMask)==3){worldBefore.put("story_stage",stage().ordinal());worldAfter.put("story_stage",next.ordinal());}
        return s.transact(p,Map.of(),Map.of(),worldBefore,worldAfter);
    }
    public boolean report(UUID p,Site site)throws IOException{
        synchronized(s){
            int c=career(p);String key="story_site_"+site.name();
            if(c==0||stage()!=Stage.SURVEY||s.global(key)!=0)return false;
            return contribute(p,"survey",c,new HashMap<>(Map.of(key,0)),new HashMap<>(Map.of(key,c)),Stage.NETWORK);
        }
    }
    /** Called INSIDE a genuine work settlement, not as a separately forgeable UI action. */
    static void proof(ResidentStore s,ResidentEconomy e,UUID p,ResidentEconomy.Career career,Map<String,Integer> prev,Map<String,Integer> next){
        if(s.global("story_stage")!=Stage.NETWORK.ordinal()||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=career||s.get(p,"story_work_proof")!=0)return;
        prev.put("story_work_proof",0);next.put("story_work_proof",career.ordinal()+1);
    }
    public boolean registerWork(UUID p)throws IOException{
        synchronized(s){
            int c=career(p);if(c==0||stage()!=Stage.NETWORK||s.get(p,"story_work_proof")!=c)return false;
            return contribute(p,"work",c,new HashMap<>(),new HashMap<>(),Stage.RELAY);
        }
    }
    public boolean deposit(UUID p)throws IOException{
        synchronized(s){
            int c=career(p),ch=s.get(p,"scrap"),el=s.get(p,"component");
            if(c==0||stage()!=Stage.RELAY||s.global("story_supplier")!=0||ch<2||el<1)return false;
            return s.transact(p,Map.of("scrap",ch,"component",el),Map.of("scrap",ch-2,"component",el-1),
                Map.of("story_supplier",0),Map.of("story_supplier",c));
        }
    }
    public boolean pickup(UUID p,int tick)throws IOException{
        synchronized(s){
            int c=career(p),supplier=s.global("story_supplier"),serial=s.global("story_relay_serial");
            if(c==0||stage()!=Stage.RELAY||supplier==0||supplier==c||s.global("story_courier")!=0||s.global("story_delivered")!=0||tick<0||tick>Integer.MAX_VALUE-RELAY_CUSTODY||serial==Integer.MAX_VALUE)return false;
            return s.transact(p,Map.of(),Map.of("story_custody",serial+1),Map.of("story_courier",0,"story_relay_serial",serial),
                Map.of("story_courier",c,"story_relay_serial",serial+1,"story_deadline",tick+RELAY_CUSTODY));
        }
    }
    public boolean deliver(UUID p,int tick)throws IOException{
        synchronized(s){
            int c=career(p),serial=s.global("story_relay_serial");
            if(c==0||stage()!=Stage.RELAY||s.global("story_delivered")!=0||c!=s.global("story_courier")||serial==0||s.get(p,"story_custody")!=serial||tick<0||tick>=s.global("story_deadline"))return false;
            return s.transact(p,Map.of("story_custody",serial),Map.of("story_custody",0),Map.of("story_delivered",0),Map.of("story_delivered",1,"story_deadline",0));
        }
    }
    public int custody(UUID p){
        int serial=s.global("story_relay_serial");
        return stage()==Stage.RELAY&&serial>0&&s.global("story_courier")==career(p)&&career(p)>0&&s.global("story_delivered")==0&&s.get(p,"story_custody")==serial?serial:0;
    }
    public boolean surrender(UUID p,int expected)throws IOException{
        synchronized(s){
            if(expected<=0||custody(p)!=expected)return false;
            return s.transact(p,Map.of("story_custody",expected),Map.of("story_custody",0),
                Map.of("story_courier",career(p),"story_relay_serial",expected,"story_deadline",s.global("story_deadline")),
                Map.of("story_courier",0,"story_deadline",0));
        }
    }
    public boolean expire(int tick)throws IOException{
        synchronized(s){
            int courier=s.global("story_courier"),due=s.global("story_deadline");
            if(stage()!=Stage.RELAY||courier==0||s.global("story_delivered")!=0||tick<due)return false;
            return s.transact(new UUID(0,0),Map.of(),Map.of(),Map.of("story_courier",courier,"story_deadline",due),Map.of("story_courier",0,"story_deadline",0));
        }
    }
    public boolean calibrate(UUID p)throws IOException{
        synchronized(s){
            int c=career(p);
            if(c==0||stage()!=Stage.RELAY||s.global("story_delivered")!=1||c==s.global("story_supplier")||c==s.global("story_courier")||s.global("filter_charges")!=0)return false;
            return s.transact(p,Map.of(),Map.of(),Map.of("story_stage",Stage.RELAY.ordinal(),"filter_charges",0),
                Map.of("story_stage",Stage.PACT.ordinal(),"story_installer",c,"filter_charges",4,"filter_demand",0));
        }
    }
    public boolean vote(UUID p,Route route)throws IOException{
        synchronized(s){
            int c=career(p),old=mask("vote"),civic=s.global("story_civic_votes");
            if(c==0||route==null||stage()!=Stage.PACT||(old&bit(c))!=0)return false;
            int next=old|bit(c),n=civic+(route==Route.CIVIC?1:0);
            Map<String,Integer> before=new HashMap<>(Map.of("story_vote_mask",old,"story_civic_votes",civic)),after=new HashMap<>(Map.of("story_vote_mask",next,"story_civic_votes",n));
            if(Integer.bitCount(next)==3){before.put("story_stage",Stage.PACT.ordinal());after.put("story_stage",Stage.OPEN.ordinal());after.put("story_route",n>=2?1:2);}
            return s.transact(p,Map.of(),Map.of(),before,after);
        }
    }
    public static Zone zone(double x,double y,double z){
        if(x>=105&&x<128&&y>=64&&y<80&&z>=87&&z<112)return Zone.YARD;
        if(x>=70&&x<124&&y>=48&&y<57&&z>=110&&z<125)return Zone.DEEP;
        return null;
    }
    public String denial(UUID p,Zone zone){
        if(stage()!=Stage.OPEN||zone==null)return "Falta pacto colectivo";
        int side=Factions.score(s,p,zone.side),intervention=s.get(p,"intervention_side");
        if(intervention>0&&intervention<=TerritorialContracts.Sponsor.values().length&&TerritorialContracts.Sponsor.values()[intervention-1].side!=zone.side)
            return "Intervención vigente contra la organización local";
        if(side<=-12)return "Hostilidad local · consulta mediación con Mara";
        if(side>=30)return null;
        int last=s.get(p,"militech_last");
        if(zone==Zone.YARD&&(Factions.score(s,p,Factions.Side.MILITECH)<=-12||last>0&&(long)s.global("active_tick")-(last-1L)<1200))return "Control de Militech · acceso independiente suspendido";
        return RulesBridge.level(e.xp(p))>=15&&s.get(p,"mara_merits")>=12?null:"Requiere N15/12 méritos o alianza local";
    }
    public boolean permitted(UUID p,Zone zone){return denial(p,zone)==null;}
}
