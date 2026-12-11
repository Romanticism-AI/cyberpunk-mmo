package dev.cyberspace.workshop;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** A voluntary local cooperative puzzle; the receiver never receives the hidden answer. */
final class MetroPulseGame {
    enum Side {
        WEST("PULSE_WEST",MetroDistrict.p(-212,-55)),EAST("PULSE_EAST",MetroDistrict.p(-200,-54));
        final String desk;final BlockPos terminal;
        Side(String desk,BlockPos terminal){this.desk=desk;this.terminal=terminal;}
        Side other(){return this==WEST?EAST:WEST;}
        static Side parse(String desk){for(var s:values())if(s.desk.equals(desk))return s;return null;}
    }
    enum Signal { CYAN("Cian"),MAGENTA("Magenta"),AMBER("Ámbar"); final String label;Signal(String label){this.label=label;} }
    static final int ROUNDS=6,MAX_ERRORS=3,WAIT=600,LIMIT=1800;
    private record Waiting(UUID owner,Side side,long until){}
    private Waiting waiting;
    private UUID west,east,key;
    private long deadline,day=-1;
    private int round,errors,phase,completed,previous;
    private Signal signal;
    static boolean registration(long now){return MetroSocialRun.hours(now)&&now%WorkshopLedger.DAY<=MetroSocialRun.CLOSE-LIMIT;}
    boolean beginDay(long next){if(next==day)return false;if(next<day)throw new IllegalStateException("Invalid pulse day");previous=completed;completed=0;day=next;return true;}
    int completed(){return completed;}
    boolean active(){return key!=null;}
    boolean hasSessions(){return waiting!=null||active();}
    UUID member(Side s){return s==Side.WEST?west:east;}
    Side side(UUID id){if(id==null)return null;if(id.equals(west))return Side.WEST;if(id.equals(east))return Side.EAST;return null;}
    boolean participating(UUID id){return side(id)!=null||waiting!=null&&waiting.owner().equals(id);}
    Set<UUID> participants(){if(active())return Set.of(west,east);return waiting==null?Set.of():Set.of(waiting.owner());}
    boolean at(Side s,Map<UUID,Vec3> positions,UUID id){return s!=null&&MetroSocialRun.near(positions.get(id),s.terminal.south());}
    boolean canJoin(UUID id,Side side,long now){return id!=null&&side!=null&&day==now/WorkshopLedger.DAY&&registration(now)&&!active()&&!participating(id)&&(waiting==null||waiting.side()!=side);}
    private void chooseSignal(){var values=Signal.values();var rng=java.util.concurrent.ThreadLocalRandom.current();signal=values[rng.nextInt(values.length)];phase=round<2?0:rng.nextInt(1,values.length);}
    boolean join(UUID id,Side side,long now,Map<UUID,Vec3> positions){
        if(waiting!=null&&(now>=waiting.until()||!at(waiting.side(),positions,waiting.owner())))waiting=null;
        if(!canJoin(id,side,now)||!at(side,positions,id))return false;
        if(waiting==null){waiting=new Waiting(id,side,Math.min(now+WAIT,now/WorkshopLedger.DAY*WorkshopLedger.DAY+MetroSocialRun.CLOSE-LIMIT+1));return true;}
        west=side==Side.WEST?id:waiting.owner();east=side==Side.EAST?id:waiting.owner();waiting=null;
        key=UUID.randomUUID();deadline=now+LIMIT;round=errors=0;chooseSignal();return true;
    }
    Side sender(){return round%2==0?Side.WEST:Side.EAST;}
    Signal clue(UUID id){return active()&&side(id)==sender()?signal:null;}
    boolean receiver(UUID id){return active()&&side(id)==sender().other();}
    private Signal translate(Signal input){return Signal.values()[(input.ordinal()+phase)%Signal.values().length];}
    Signal decoded(UUID id,Signal input){return receiver(id)&&input!=null?translate(input):null;}
    String mapping(UUID id){if(!receiver(id))return "";return (phase==0?"Canal directo. ":"Interferencia activa. ")+java.util.Arrays.stream(Signal.values()).map(s->s.label+" → "+translate(s).label).collect(java.util.stream.Collectors.joining(" · "));}
    String quote(){return active()?key+":"+round+":"+errors:"closed";}
    String status(UUID id,long now){
        if(waiting!=null&&waiting.owner().equals(id))return "Esperando a otra persona en la consola opuesta.";
        if(!active())return "Mesa libre. Se necesitan dos participantes.";
        if(side(id)==null)return "Mesa ocupada por otra pareja.";
        return "Ronda "+(round+1)+"/"+ROUNDS+" · errores "+errors+"/"+MAX_ERRORS+" · "+Math.max(0,(deadline-now+19)/20)+" s activos · "+(receiver(id)?"receptor: elige la señal que te comunica tu pareja.":"emisor: comunica tu señal privada a tu pareja.");
    }
    enum Result { REJECTED,CORRECT,WRONG,FAILED,COMPLETE }
    Result submit(UUID id,Side station,Signal choice,String quote,long now,Map<UUID,Vec3> positions){
        if(!active()||!MetroSocialRun.hours(now)||now>=deadline||side(id)!=station||!receiver(id)||choice==null||!quote().equals(quote)||!at(Side.WEST,positions,west)||!at(Side.EAST,positions,east))return Result.REJECTED;
        if(choice!=translate(signal)){if(++errors>=MAX_ERRORS){clear();return Result.FAILED;}return Result.WRONG;}
        if(++round>=ROUNDS){if(completed<Integer.MAX_VALUE)completed++;clear();return Result.COMPLETE;}
        chooseSignal();return Result.CORRECT;
    }
    private void clear(){waiting=null;west=east=key=null;signal=null;deadline=0;round=errors=phase=0;}
    Set<UUID> cancel(UUID id){if(!participating(id))return Set.of();var ids=participants();clear();return ids;}
    Set<UUID> sample(long now,Map<UUID,Vec3> positions){
        if(waiting!=null&&(!registration(now)||now>=waiting.until()||!at(waiting.side(),positions,waiting.owner())))return cancel(waiting.owner());
        if(active()&&(!MetroSocialRun.hours(now)||now>=deadline||!at(Side.WEST,positions,west)||!at(Side.EAST,positions,east)))return cancel(west);
        return Set.of();
    }
    Set<UUID> pause(){var ids=participants();clear();return ids;}
    String publicStatus(long now){return "Sincronía · "+(MetroSocialRun.hours(now)?active()?"mesa ocupada":"mesa disponible":"fuera de horario")+" · completadas hoy "+completed+" · ayer "+previous+".";}
    CompoundTag save(){var t=new CompoundTag();t.putLong("Day",day);t.putInt("Completed",completed);t.putInt("Previous",previous);return t;}
    void load(CompoundTag t,long now){day=t.getLong("Day");completed=t.getInt("Completed");previous=t.getInt("Previous");if(day< -1||day>now/WorkshopLedger.DAY||completed<0||previous<0||day<0&&(completed!=0||previous!=0))throw new IllegalStateException("Invalid pulse history");clear();}
}
