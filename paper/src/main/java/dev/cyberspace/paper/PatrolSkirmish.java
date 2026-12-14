package dev.cyberspace.paper;

import java.util.*;

/** Fictional NPC combat simulation. Each observed actor has finite health,
 * charge magazine and reserve. All hits in a sample resolve simultaneously.
 * Visual adapter and settlement are deliberately separate. */
final class PatrolSkirmish {
    static final int REST=2400;
    private static final int[] MAX_HP={30,24,20},POWER={3,4,2},CAP={4,3,6},INTERVAL={40,60,40};
    record Action(int from,int target) {boolean reload(){return target<0;}}
    record Frame(Boolean lost,List<Action> actions,int injuredMask){}
    private final int[] hp=new int[6],mag=new int[6],reserve=new int[6],ready=new int[6];
    private int serial,since=-1,last=-1,escort,intercept;
    PatrolSkirmish(){reset();}
    void reset(){
        serial=0;since=last=-1;escort=intercept=0;
        for(int i=0;i<6;i++){hp[i]=MAX_HP[i%3];mag[i]=CAP[i%3];reserve[i]=2*CAP[i%3];ready[i]=0;}
    }
    int health(int actor){return hp[actor];}
    int reserve(int actor){return reserve[actor];}
    int magazine(int actor){return mag[actor];}
    int injured(){
        int mask=0;for(int i=0;i<6;i++)if(hp[i]==0)mask|=1<<i;return mask;
    }
    private Frame empty(){return new Frame(null,List.of(),injured());}
    private boolean linked(int from,int to,int links){
        int d=from<3?from:to,c=from<3?to-3:from-3;
        return (links&(1<<(d*3+c)))!=0;
    }
    private int target(int from,int mask,int links){
        int start=from<3?3:0;
        for(int offset=0;offset<3;offset++){
            int to=start+(from%3+offset)%3;
            if(hp[to]>0&&(mask&(1<<to))!=0&&linked(from,to,links))return to;
        }
        return -1;
    }
    private int score(int mask,int start){
        int n=0;for(int i=start;i<start+3;i++)if((mask&(1<<i))!=0&&hp[i]>0)n+=1000+hp[i];return n;
    }
    Frame observe(int id,int tick,int defenders,int challengers,int links){
        if(id<=0||tick<0||defenders<1||defenders>7||challengers<1||challengers>7||(defenders&1)==0||(challengers&1)==0||links<1||links>511||(links&1)==0){reset();return empty();}
        if(serial!=id||last<0||tick<last||tick-last>20){reset();serial=id;since=last=tick;return empty();}
        int dt=tick-last;last=tick;
        int elapsed=tick-since;
        if(elapsed<FactionPatrols.STANDOFF)return empty();
        int mask=defenders|(challengers<<3),fightTime=Math.min(FactionPatrols.ENGAGEMENT,elapsed-FactionPatrols.STANDOFF);
        int observed=Math.max(0,fightTime-Math.max(0,Math.min(FactionPatrols.ENGAGEMENT,elapsed-dt-FactionPatrols.STANDOFF)));
        escort+=Integer.bitCount(mask&7&~injured())*observed;
        intercept+=Integer.bitCount(mask&56&~injured())*observed;
        List<Action> actions=new ArrayList<>();int[] damage=new int[6];
        for(int from=0;from<6;from++){
            if(hp[from]==0||(mask&(1<<from))==0||tick<ready[from]||tick>Integer.MAX_VALUE-60)continue;
            int to=target(from,mask,links);
            if(to<0)continue;
            int rank=from%3;
            if(mag[from]==0){
                int n=Math.min(CAP[rank],reserve[from]);if(n==0)continue;
                reserve[from]-=n;mag[from]=n;ready[from]=tick+40;actions.add(new Action(from,-1));continue;
            }
            mag[from]--;ready[from]=tick+INTERVAL[rank];damage[to]+=POWER[rank];actions.add(new Action(from,to));
        }
        for(int i=0;i<6;i++)hp[i]=Math.max(0,hp[i]-damage[i]);
        Boolean lost=null;
        if(elapsed>=FactionPatrols.STANDOFF+FactionPatrols.ENGAGEMENT){
            int a=score(mask,0),b=score(mask,3);
            lost=b>a||b==a&&intercept>escort;
        }
        return new Frame(lost,List.copyOf(actions),injured());
    }
}
