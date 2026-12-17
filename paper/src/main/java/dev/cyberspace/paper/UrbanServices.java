package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Timed, finite public procurement, settled against the same stock and ordinary job quota. */
public final class UrbanServices{
    public enum Kind{
        WATER("Turno de agua","Las Agujas · Blue Line Water Office",50,65,26,6000,10000,10,"2 aguas tratadas"),
        INDUSTRY("Repuestos del turno","Drenaje Sur · Foundry Dispatch",85,65,159,12000,17000,36,"2 CH + 1 EL originales T1"),
        FOOD("Abastecimiento nocturno","La Fosa · The Night Kitchen",-12,65,73,18000,23000,12,"2 cuerpos de rata originales");
        public final String label,area,input;public final int x,y,z,start,end,pay;
        Kind(String label,String area,int x,int y,int z,int start,int end,int pay,String input){this.label=label;this.area=area;this.x=x;this.y=y;this.z=z;this.start=start;this.end=end;this.pay=pay;this.input=input;}
        public int[] pos(){return new int[]{x,y,z};}
        boolean regular(int tick){int t=tick%24000;return t>=start&&t<end;}
    }
    private final ResidentStore s;private final ResidentEconomy e;
    public UrbanServices(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    private String marker(Kind k){return "urban_event_"+k.name();}
    private String budget(Kind k){return k==Kind.INDUSTRY?"workshop_budget":"food_cash";}
    private boolean demand(Kind k){
        int ch=s.global("workshop_scrap"),el=s.global("workshop_component"),cargo=s.global("cargo_reserved"),mechanic=s.global("mechanic_reserved");
        return s.global(budget(k))>=k.pay&&switch(k){
            case WATER -> s.global("drinking")<=8;
            case INDUSTRY -> (ch<=6||el<=2)&&ch+cargo+2*mechanic+2<=12&&el+mechanic+1<=6;
            case FOOD -> s.global("night_rations")<=8&&s.global("night_protein")<=8&&s.global("night_rat_pantry")+s.global("night_raw_meat")+2<=6;
        };
    }
    public boolean emergency(Kind k){return k==Kind.WATER&&s.global("drinking")<=2;}
    public String status(Kind k,int tick){
        if(tick<0)return "Reloj no disponible";
        if(s.global(marker(k))>tick/24000)return "Liquidado hoy";
        if(s.global(PriorityContracts.Kind.valueOf(k.name()).prefix()+"reserved")!=0)return "Prioridad de Mara reservada";
        if(!k.regular(tick)&&!emergency(k))return "Fuera de turno";
        return !demand(k)?"Sin demanda o presupuesto":emergency(k)?"Alerta de escasez":"Turno activo";
    }
    public record Offer(UUID resident,Kind kind,int districtDay,int pay){}
    public Offer quote(UUID p,Kind k,int tick,int today){
        synchronized(s){
            if(tick<0||today<0||s.global(PriorityContracts.Kind.valueOf(k.name()).prefix()+"reserved")!=0||s.global(marker(k))>tick/24000||!k.regular(tick)&&!emergency(k)||!demand(k)||
                e.intro(p)==ResidentEconomy.NEW||!e.ordinaryAvailable(p,today)||e.credits(p)>Integer.MAX_VALUE-k.pay)return null;
            boolean inputs=switch(k){
                case WATER->s.get(p,"clean_water")>=2;
                case INDUSTRY->s.get(p,"scrap")>=2&&s.get(p,"component")>=1;
                case FOOD->s.get(p,"rat_body")>=2;
            };
            return inputs?new Offer(p,k,tick/24000,k.pay):null;
        }
    }
    public boolean settle(UUID p,Offer q,int tick,int today)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,q.kind,tick,today)))return false;
            Kind k=q.kind;
            int balance=e.credits(p),old=s.get(p,"quota_day"),used=s.get(p,"ordinary"),xp=e.xp(p),cash=s.global(budget(k));
            Map<String,Integer> prev=new HashMap<>(Map.of("credits",balance,"quota_day",old,"ordinary",used,"xp",xp));
            Map<String,Integer> next=new HashMap<>(Map.of("credits",balance+k.pay,"quota_day",Math.max(old,today),"ordinary",(today>old?0:used)+1,"xp",PaperDomainAccess.jobXp(xp,65,1)));
            if(e.intro(p)==ResidentEconomy.ACTIVE){prev.put("intro",s.get(p,"intro"));next.put("intro",ResidentEconomy.READY);}
            Map<String,Integer> worldBefore=new HashMap<>(Map.of(marker(k),s.global(marker(k)),budget(k),cash));
            Map<String,Integer> worldAfter=new HashMap<>(Map.of(marker(k),q.districtDay+1,budget(k),cash-k.pay));
            switch(k){
                case WATER->{consume(p,"clean_water",2,prev,next);stock("drinking",2,worldBefore,worldAfter);}
                case INDUSTRY->{consume(p,"scrap",2,prev,next);consume(p,"component",1,prev,next);stock("workshop_scrap",2,worldBefore,worldAfter);stock("workshop_component",1,worldBefore,worldAfter);}
                case FOOD->{consume(p,"rat_body",2,prev,next);stock("night_rat_pantry",2,worldBefore,worldAfter);}
            }
            if(k==Kind.FOOD&&e.career(p)==ResidentEconomy.Career.COOK||k!=Kind.FOOD&&e.career(p)==ResidentEconomy.Career.LOGISTICS)
                e.addProfession(p,today,k==Kind.INDUSTRY?48:32,prev,next);
            DistrictCampaign.proof(s,e,p,k==Kind.FOOD?ResidentEconomy.Career.COOK:ResidentEconomy.Career.LOGISTICS,prev,next);
            e.recordJob(p,prev,next);
            Factions.award(s,p,Factions.Side.MILITECH,3,q.districtDay,prev,next);
            return s.transact(p,prev,next,worldBefore,worldAfter);
        }
    }
    private void consume(UUID p,String key,int n,Map<String,Integer> prev,Map<String,Integer> next){int held=s.get(p,key);prev.put(key,held);next.put(key,held-n);}
    private void stock(String key,int n,Map<String,Integer> prev,Map<String,Integer> next){int held=s.global(key);prev.put(key,held);next.put(key,held+n);}
}
