package dev.cyberspace.workshop;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** A recreational circuit: no inventory, wages, skill progression, or wagering. */
final class MetroSocialRun {
    static final String PREFIX="social_run:";
    static final BlockPos DESK=MetroDistrict.p(-205,-54), START=MetroDistrict.p(-205,-53),
        WEST=MetroDistrict.p(-273,-80), WEST_MARKET=MetroDistrict.p(-352,96), EAST=MetroDistrict.p(-96,-32), MEET=MetroDistrict.p(-224,-32);
    static final int OPEN=15000,LAST_START=17500,CLOSE=23500,MAX_TIME=6000,WAIT=1200,MAX_TEAMS=8;
    static final double RADIUS_SQUARED=9,MAX_STEP_SQUARED=9,MAX_SEPARATION_SQUARED=16*16;
    static final int SEPARATION_GRACE=100;
    private record Waiting(UUID id,long until){}
    private static final class Team {
        final UUID key=UUID.randomUUID(),west,east;
        final long start,deadline;
        long last,separatedSince=-1;
        Vec3 wp,ep;
        boolean visitedWest,visitedWestMarket,visitedEast,reunited;
        Team(UUID west,UUID east,long now,Vec3 wp,Vec3 ep){
            this.west=west;this.east=east;start=last=now;deadline=Math.min(now+MAX_TIME,now/WorkshopLedger.DAY*WorkshopLedger.DAY+CLOSE);this.wp=wp;this.ep=ep;
        }
        boolean member(UUID id){return west.equals(id)||east.equals(id);}
        UUID partner(UUID id){return west.equals(id)?east:west;}
        BlockPos target(UUID id){
            if(reunited)return START;
            if(west.equals(id)&&!visitedWest)return WEST;
            if(west.equals(id)&&!visitedWestMarket)return WEST_MARKET;
            if(east.equals(id)&&!visitedEast)return EAST;
            return MEET;
        }
    }
    record Message(UUID player,String text){}
    private Waiting waiting;
    private final Map<UUID,Team> teams=new LinkedHashMap<>();
    private long day=-1;
    private int completed,best,previousCompleted,previousBest;
    static boolean hours(long now){long t=now%WorkshopLedger.DAY;return now>=0&&t>=OPEN&&t<CLOSE;}
    static boolean registration(long now){return hours(now)&&now%WorkshopLedger.DAY<=LAST_START;}
    static boolean near(Vec3 p,BlockPos target){return p!=null&&Math.abs(p.y-target.getY())<=1.0&&p.distanceToSqr(Vec3.atBottomCenterOf(target))<=RADIUS_SQUARED;}
    boolean beginDay(long next){
        if(next==day)return false;if(next<day)throw new IllegalStateException("Invalid social day");
        previousCompleted=completed;previousBest=best;completed=best=0;day=next;return true;
    }
    int completed(){return completed;} int best(){return best;}
    private Team team(UUID id){if(id!=null)for(var t:teams.values())if(t.member(id))return t;return null;}
    boolean active(UUID id){return team(id)!=null;}
    boolean waiting(UUID id){return waiting!=null&&waiting.id().equals(id);}
    UUID partner(UUID id){var t=team(id);return t==null?null:t.partner(id);}
    int teams(){return teams.size();}
    boolean hasSessions(){return waiting!=null||!teams.isEmpty();}
    java.util.Set<UUID> participants(){var ids=new java.util.HashSet<UUID>();if(waiting!=null)ids.add(waiting.id());for(var t:teams.values()){ids.add(t.west);ids.add(t.east);}return ids;}
    boolean canJoin(UUID id,long now){return id!=null&&registration(now)&&day==now/WorkshopLedger.DAY&&team(id)==null&&!waiting(id)&&teams.size()<MAX_TEAMS;}
    boolean join(UUID id,long now,Map<UUID,Vec3> present){
        if(!canJoin(id,now)||!near(present.get(id),START))return false;
        if(waiting!=null&&(now>=waiting.until()||!near(present.get(waiting.id()),START)))waiting=null;
        if(waiting==null){waiting=new Waiting(id,Math.min(now+WAIT,now/WorkshopLedger.DAY*WorkshopLedger.DAY+LAST_START+1));return true;}
        UUID other=waiting.id();if(other.equals(id))return false;
        var t=new Team(other,id,now,present.get(other),present.get(id));teams.put(t.key,t);waiting=null;return true;
    }
    List<Message> cancel(UUID id,String reason){
        if(waiting(id)){waiting=null;return List.of(new Message(id,reason));}
        var t=team(id);if(t==null)return List.of();teams.remove(t.key);
        return List.of(new Message(t.west,reason),new Message(t.east,reason));
    }
    List<Message> pause(){
        var messages=new ArrayList<Message>();if(waiting!=null)messages.add(new Message(waiting.id(),"Frecuencia Cero · inscripción cancelada."));
        waiting=null;for(var t:teams.values())add(messages,t,"Frecuencia Cero · circuito interrumpido.");teams.clear();return List.copyOf(messages);
    }
    private static void add(List<Message> out,Team t,String detail){out.add(new Message(t.west,detail));out.add(new Message(t.east,detail));}
    private static boolean continuous(Vec3 before,Vec3 next){return before!=null&&next!=null&&before.distanceToSqr(next)<=MAX_STEP_SQUARED;}
    List<Message> sample(long now,Map<UUID,Vec3> positions){
        var out=new ArrayList<Message>();
        if(waiting!=null&&(!registration(now)||now>=waiting.until()||!near(positions.get(waiting.id()),START))){out.add(new Message(waiting.id(),"Frecuencia Cero · inscripción vencida o abandonada."));waiting=null;}
        var it=teams.values().iterator();
        while(it.hasNext()){
            var t=it.next();Vec3 w=positions.get(t.west),e=positions.get(t.east);
            if(!hours(now)||now>=t.deadline||w==null||e==null||now<t.last||now-t.last>1||!continuous(t.wp,w)||!continuous(t.ep,e)){
                it.remove();add(out,t,"Frecuencia Cero · circuito cancelado por tiempo, ausencia o desplazamiento no continuo.");continue;
            }
            if(now==t.last)continue;
            t.last=now;t.wp=w;t.ep=e;
            if(!t.visitedWest&&near(w,WEST)){t.visitedWest=true;out.add(new Message(t.west,"Marca de Bajo Puente registrada. Continúa hacia Calderas."));}
            if(t.visitedWest&&!t.visitedWestMarket&&near(w,WEST_MARKET)){t.visitedWestMarket=true;out.add(new Message(t.west,"Marca de Calderas registrada. Reúnete en el Pasaje del Humo."));}
            if(!t.visitedEast&&near(e,EAST)){t.visitedEast=true;out.add(new Message(t.east,"Marca este registrada. Reúnete en el Pasaje del Humo."));}
            if(!t.reunited&&t.visitedWest&&t.visitedWestMarket&&t.visitedEast&&near(w,MEET)&&near(e,MEET)){t.reunited=true;add(out,t,"Encuentro confirmado. Regresad juntos a Frecuencia Cero.");}
            if(t.reunited&&w.distanceToSqr(e)>MAX_SEPARATION_SQUARED){
                if(t.separatedSince<0){t.separatedSince=now;add(out,t,"Frecuencia Cero · estáis separados; acercaos antes de cinco segundos.");}
                else if(now-t.separatedSince>=SEPARATION_GRACE){it.remove();add(out,t,"Frecuencia Cero · circuito cancelado: el regreso requiere permanecer juntos.");continue;}
            }else t.separatedSince=-1;
            if(t.reunited&&near(w,START)&&near(e,START)){
                int elapsed=(int)(now-t.start);if(day==now/WorkshopLedger.DAY&&elapsed>0&&elapsed<MAX_TIME){
                    if(completed<Integer.MAX_VALUE)completed++;
                    if(best==0||elapsed<best)best=elapsed;
                    add(out,t,"Circuito completado en "+((elapsed+19)/20)+" s activos. Marca recreativa registrada; sin pago ni XP.");
                }
                it.remove();
            }
        }
        return List.copyOf(out);
    }
    String status(long now){
        return "Frecuencia Cero · "+(registration(now)?"inscripciones abiertas":hours(now)?"circuitos en curso / inscripciones cerradas":"fuera de horario")+" · parejas activas "+teams.size()+"/"+MAX_TEAMS+" · circuitos hoy "+completed+" · mejor marca "+(best==0?"—":((best+19)/20)+" s")+" · ayer "+previousCompleted+" circuitos"+(previousBest==0?"":" / "+((previousBest+19)/20)+" s")+". Sin apuestas ni recompensas económicas.";
    }
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var m=l.metroSocialRun;var t=m.team(id);
        if(!l.metroEnabled()||!l.welcomeEnabled(id)||t==null)return null;
        var target=t.target(id);String label=target.equals(WEST)?"Marca oeste · Bajo Puente":target.equals(WEST_MARKET)?"Marca oeste · Calderas":target.equals(EAST)?"Marca este · Patios de Turno":target.equals(MEET)?"Reunión de pareja · Pasaje del Humo":"Regreso a Frecuencia Cero";
        return new LinkMissionGuide.Objective(PREFIX+t.key,"Circuito · "+label,target.equals(MEET)?"Ambos deben completar su marca y coincidir aquí.":target.equals(START)?"Regresad juntos al local; no os separéis más de 16 bloques.":"Llega a tu propia marca a pie.",target,Math.max(0,(t.deadline-l.activeTicks()+19)/20),"s activos");
    }
    CompoundTag save(){var t=new CompoundTag();t.putLong("Day",day);t.putInt("Completed",completed);t.putInt("Best",best);t.putInt("PreviousCompleted",previousCompleted);t.putInt("PreviousBest",previousBest);return t;}
    void load(CompoundTag t,long now){
        day=t.getLong("Day");completed=t.getInt("Completed");best=t.getInt("Best");previousCompleted=t.getInt("PreviousCompleted");previousBest=t.getInt("PreviousBest");
        if(day< -1||day>now/WorkshopLedger.DAY||completed<0||previousCompleted<0||best<0||best>=MAX_TIME||previousBest<0||previousBest>=MAX_TIME||(completed==0)!=(best==0)||(previousCompleted==0)!=(previousBest==0)||day<0&&(completed!=0||previousCompleted!=0))throw new IllegalStateException("Invalid social records");
        waiting=null;teams.clear();
    }
}
