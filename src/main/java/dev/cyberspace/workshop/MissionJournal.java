package dev.cyberspace.workshop;

import java.util.*;

/** Bounded private journal protocol. A snapshot is a quote, never authority to grant goods or pay. */
public record MissionJournal(boolean bound,long day,int credits,List<Entry> entries) {
    public enum Kind { MARKET, INCIDENT, DELIVERY, MECHANIC }
    public enum State { AVAILABLE, LOCKED, CLOSED, BUSY, NO_DEMAND, COLLECTING, RESERVED, IN_TRANSIT, READY, WORKING }
    public enum Action { NONE, ACCEPT, PICKUP, DELIVER, WORK, FINISH, CANCEL, RETURN }
    public enum Target { NELA, MARA, TARO, MARKET_BIN, INCIDENT_BIN }
    public record Entry(Kind kind,State state,String token,int remaining,int total,int minRank,int rank,int pay,int xp,long ticks,Target target,int x,int y,int z){
        public Entry{
            if(kind==null||state==null||target==null||token==null||!token.matches("[a-zA-Z0-9_-]{1,80}")||remaining<0||total<remaining||total>6||minRank<1||minRank>5||rank<1||rank>5||pay<0||pay>100||xp<0||xp>60||ticks< -1||ticks>24000||x<0||x>95||y<64||y>87||z<64||z>127)throw new IllegalArgumentException("Invalid mission entry");
        }
        public Action primary(){
            return switch(state){
                case AVAILABLE->Action.ACCEPT;
                case RESERVED->kind==Kind.DELIVERY?Action.PICKUP:Action.WORK;
                case IN_TRANSIT->Action.DELIVER;
                case READY->Action.FINISH;
                default->Action.NONE;
            };
        }
        public Action secondary(){
            return switch(state){
                case RESERVED,COLLECTING,READY,WORKING->Action.CANCEL;
                case IN_TRANSIT->Action.RETURN;
                default->Action.NONE;
            };
        }
        public int acceptMax(){return state!=State.AVAILABLE?0:kind==Kind.MARKET||kind==Kind.INCIDENT?1:total;}
        public boolean allows(Action action,int quantity,String expected){
            if(action==null||action==Action.NONE||!token.equals(expected)||action!=primary()&&action!=secondary())return false;
            return action==Action.ACCEPT?quantity>=1&&quantity<=acceptMax():quantity==0;
        }
        public boolean owned(){return switch(state){case COLLECTING,RESERVED,IN_TRANSIT,READY,WORKING->true;default->false;};}
        private String encode(){
            return String.join(",",kind.name(),state.name(),token,""+remaining,""+total,""+minRank,""+rank,""+pay,""+xp,""+ticks,target.name(),""+x,""+y,""+z);
        }
        private static Entry decode(String text){
            var a=text.split(",",-1);if(a.length!=14)throw new IllegalArgumentException("Invalid entry");
            return new Entry(Kind.valueOf(a[0]),State.valueOf(a[1]),a[2],Integer.parseInt(a[3]),Integer.parseInt(a[4]),Integer.parseInt(a[5]),Integer.parseInt(a[6]),Integer.parseInt(a[7]),Integer.parseInt(a[8]),Long.parseLong(a[9]),Target.valueOf(a[10]),Integer.parseInt(a[11]),Integer.parseInt(a[12]),Integer.parseInt(a[13]));
        }
    }
    public MissionJournal{
        entries=List.copyOf(entries);
        if(day<0||credits<0||entries.size()>Kind.values().length||!bound&&!entries.isEmpty()||entries.stream().map(Entry::kind).distinct().count()!=entries.size())throw new IllegalArgumentException("Invalid journal");
    }
    public Optional<Entry> find(Kind kind){return entries.stream().filter(e->e.kind()==kind).findFirst();}
    public String encode(){
        var out=new StringJoiner(";");out.add((bound?"1":"0")+","+day+","+credits);entries.forEach(e->out.add(e.encode()));return out.toString();
    }
    public static MissionJournal decode(String text){
        if(text.length()>2048)throw new IllegalArgumentException("Oversized journal");
        String[] a=text.split(";",-1),h=a[0].split(",",-1);
        if(h.length!=3||!Set.of("0","1").contains(h[0])||a.length>5)throw new IllegalArgumentException("Invalid header");
        var rows=new ArrayList<Entry>();for(int i=1;i<a.length;i++)rows.add(Entry.decode(a[i]));
        return new MissionJournal(h[0].equals("1"),Long.parseLong(h[1]),Integer.parseInt(h[2]),rows);
    }
    public static MissionJournal absent(){return new MissionJournal(false,0,0,List.of());}
}
