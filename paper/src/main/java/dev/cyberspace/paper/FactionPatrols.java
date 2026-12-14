package dev.cyberspace.paper;
import static dev.cyberspace.paper.ResidentRoutine.*;
/** Physical patrol assignments and bounded, observed NPC engagement. No player rewards. */
final class FactionPatrols {
    static final int STANDOFF=100, ENGAGEMENT=600;
    static boolean mobilized(TerritorialContracts.Incident i,int tick){
        return i!=null&&i.reserved()==0&&tick>=i.ends()-6000&&tick<i.ends();
    }
    static Role defender(TerritorialContracts.Incident i){return i.sponsor()==TerritorialContracts.Sponsor.SALVAGE?Role.DRAZIC:Role.MORROW;}
    static Role challenger(TerritorialContracts.Incident i){return defender(i)==Role.DRAZIC?Role.MORROW:Role.DRAZIC;}
    static Role[] team(TerritorialContracts.Incident i,boolean defend){
        boolean salvage=(i.sponsor()==TerritorialContracts.Sponsor.SALVAGE)==defend;
        return salvage?new Role[]{Role.DRAZIC,Role.COBRE,Role.TIZA}:new Role[]{Role.MORROW,Role.AGUJA,Role.VELO};
    }
    static Point position(TerritorialContracts.Incident i,boolean defender){return position(i,defender,0);}
    static Point position(TerritorialContracts.Incident i,boolean defender,int rank){
        if(rank<0||rank>2)throw new IllegalArgumentException("rank");
        return new Point(i.sponsor().x+(rank==1?-2:rank==2?2:0),65,defender?95:97);
    }
    static Plan plan(Role r,int tick,TerritorialContracts.Incident i){
        if(mobilized(i,tick)){
            int elapsed=tick-(i.ends()-6000);
            for(boolean defend:new boolean[]{true,false}){
                Role[] team=team(i,defend);
                for(int rank=0;rank<team.length;rank++)if(r==team[rank]&&elapsed>=rank*200)
                    return new Plan(position(i,defend,rank),rank==0?(defend?"Custodia de cargamento":"Interceptar cargamento"):"Refuerzo territorial",false);
            }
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
    /** Samples only continuous witnessed time; interruption or a new incident resets it.
     * Each present reinforcement contributes equally. Ties favor the escort.
     * Pure simulation: no vanilla damage, no player involvement or loot. */
    static final class Engagement {
        private int serial, since=-1,last=-1,escort,intercept;
        void reset(){serial=0;since=last=-1;escort=intercept=0;}
        Boolean observe(int id,int tick,int defenders,int challengers){
            if(defenders<1||challengers<1||defenders>3||challengers>3||id<=0||tick<0){reset();return null;}
            if(serial!=id||last<0||tick<last||tick-last>20){reset();serial=id;since=last=tick;return null;}
            int dt=tick-last;last=tick;
            int elapsed=tick-since;
            int fighting=Math.max(0,Math.min(ENGAGEMENT,elapsed-STANDOFF)-Math.max(0,Math.min(ENGAGEMENT,elapsed-dt-STANDOFF)));
            escort+=defenders*fighting;intercept+=challengers*fighting;
            return elapsed>=STANDOFF+ENGAGEMENT?Boolean.valueOf(intercept>escort):null;
        }
    }
}
