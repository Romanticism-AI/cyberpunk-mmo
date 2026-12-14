package dev.cyberspace.paper;
import static dev.cyberspace.paper.ResidentRoutine.*;
/** Territorial patrol plans are independent of the protected merchants. */
final class FactionPatrols {
    static final int STANDOFF=100;
    static boolean mobilized(TerritorialContracts.Incident i,int tick){
        return i!=null&&i.reserved()==0&&tick>=i.ends()-6000&&tick<i.ends();
    }
    static Role defender(TerritorialContracts.Incident i){return i.sponsor()==TerritorialContracts.Sponsor.SALVAGE?Role.DRAZIC:Role.MORROW;}
    static Role challenger(TerritorialContracts.Incident i){return defender(i)==Role.DRAZIC?Role.MORROW:Role.DRAZIC;}
    static Point position(TerritorialContracts.Incident i,boolean defender){return new Point(i.sponsor().x,65,defender?95:97);}
    static Plan plan(Role r,int tick,TerritorialContracts.Incident i){
        if(mobilized(i,tick)){
            if(r==defender(i))return new Plan(position(i,true),"Custodia de cargamento",false);
            if(r==challenger(i))return new Plan(position(i,false),"Interceptar cargamento",false);
        }
        int t=tick%24000;
        if(t<6000||t>=18000)return null;
        boolean second=t%4000>=2000;
        return switch(r){
            case DRAZIC->new Plan(second?Role.COBRE.work:r.work,"Patrulla S02",false);
            case MORROW->new Plan(second?Role.AGUJA.work:r.work,"Patrulla Q01",false);
            case COBRE,AGUJA->new Plan(r.work,"Vigilar cruce industrial",false);
            case TIZA,VELO->new Plan(r.work,"Reserva territorial",false);
            default->null;
        };
    }
}
