package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Shared, irreversible alpha campaign. One witness per distinct resident AND career.
 * The relay is a single deposited lot; no inventory clone for its courier. */
public final class DistrictCampaign {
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
            if(c==0||stage()!=Stage.RELAY||supplier==0||supplier==c||s.global("story_courier")!=0||s.global("story_delivered")!=0||tick<0||tick>Integer.MAX_VALUE-48000||serial==Integer.MAX_VALUE)return false;
            return s.transact(p,Map.of(),Map.of("story_custody",serial+1),Map.of("story_courier",0,"story_relay_serial",serial),
                Map.of("story_courier",c,"story_relay_serial",serial+1,"story_deadline",tick+48000));
        }
    }
    public boolean deliver(UUID p,int tick)throws IOException{
        synchronized(s){
            int c=career(p),serial=s.global("story_relay_serial");
            if(c==0||stage()!=Stage.RELAY||s.global("story_delivered")!=0||c!=s.global("story_courier")||serial==0||s.get(p,"story_custody")!=serial||tick<0||tick>=s.global("story_deadline"))return false;
            return s.transact(p,Map.of("story_custody",serial),Map.of("story_custody",0),Map.of("story_delivered",0),Map.of("story_delivered",1,"story_deadline",0));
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
