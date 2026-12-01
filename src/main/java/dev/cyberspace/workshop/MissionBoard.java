package dev.cyberspace.workshop;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import static dev.cyberspace.workshop.MissionJournal.*;

/** Read model over existing authorities. No new balances, quest inventory or parallel settlement. */
final class MissionBoard{
    private MissionBoard(){}
    static MissionJournal view(ServerPlayer p){
        var level=p.serverLevel();
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator())return MissionJournal.absent();
        return build(WorkshopLedger.get(level),p.getUUID());
    }
    static MissionJournal build(WorkshopLedger l,UUID player){
        if(!l.mapBound())return MissionJournal.absent();
        var rows=new ArrayList<Entry>();long day=l.activeTicks()/WorkshopLedger.DAY;
        var g=WorkerCycle.Layout.district();
        boolean open=l.workHours();
        for(var k:CleanupJob.Kind.values()){
            var job=l.cleanup(k);var kind=k==CleanupJob.Kind.MARKET?Kind.MARKET:Kind.INCIDENT;
            var issuer=k==CleanupJob.Kind.MARKET?Target.NELA:Target.MARA;
            var bin=k==CleanupJob.Kind.MARKET?Target.MARKET_BIN:Target.INCIDENT_BIN;
            var origin=k==CleanupJob.Kind.MARKET?g.merchant():g.fixer();
            int rank=l.profession(player,WorkshopLedger.Profession.RECOVERY).level();
            if(job==null){rows.add(row(kind,State.NO_DEMAND,"none",0,0,k.rank,rank,0,0,-1,issuer,origin));continue;}
            boolean mine=player.equals(job.owner());
            // No other player's UUID or order token leaves the server.
            if(job.owner()!=null&&!mine){rows.add(row(kind,State.BUSY,"busy",0,0,k.rank,rank,0,0,-1,issuer,origin));continue;}
            var state=mine?(job.remaining()==0?State.READY:State.COLLECTING):rank<k.rank?State.LOCKED:!open?State.CLOSED:State.AVAILABLE;
            int total=mine?job.assigned():job.remaining();
            long ticks=mine&&job.remaining()>0?Math.max(0,job.deadline()-l.activeTicks()):-1;
            boolean collect=state==State.COLLECTING;
            rows.add(row(kind,state,"c"+job.source()+"-"+job.remaining()+"-"+job.assigned()+"-"+job.deadline(),job.remaining(),total,k.rank,rank,total*k.price,job.remaining()*2+k.bonus,ticks,collect?bin:issuer,collect?CleanupService.bin(k):origin));
        }
        int rank=l.profession(player,WorkshopLedger.Profession.LOGISTICS).level();
        var lot=l.activeDelivery(player);
        if(lot==null){
            int qty=l.deliveryOffer(player);rows.add(row(Kind.DELIVERY,!open?State.CLOSED:qty>0?State.AVAILABLE:State.NO_DEMAND,"d"+day+"-"+qty,qty,qty,1,rank,2*qty,4*qty,-1,Target.MARA,g.fixer()));
        }else{
            boolean reserved=lot.state()==DeliveryLot.State.RESERVED;
            rows.add(row(Kind.DELIVERY,reserved?State.RESERVED:State.IN_TRANSIT,lot.id()+"-"+lot.state().name(),lot.quantity(),lot.quantity(),1,rank,2*lot.quantity(),4*lot.quantity(),reserved?l.deliveryRemaining(lot.id()):-1,reserved?Target.NELA:Target.TARO,reserved?g.merchant():g.mechanic()));
        }
        rank=l.profession(player,WorkshopLedger.Profession.MECHANIC).level();
        var order=l.mechanicJob();
        if(order==null){
            int qty=l.mechanicOffer(player);rows.add(row(Kind.MECHANIC,!open?State.CLOSED:qty>0?State.AVAILABLE:State.NO_DEMAND,"m"+day+"-"+qty,qty,qty,1,rank,qty*MechanicJob.PAY,qty*MechanicJob.XP,-1,Target.TARO,g.mechanic()));
        }else if(player.equals(order.owner())){
            rows.add(row(Kind.MECHANIC,State.RESERVED,order.id().toString(),order.quantity(),order.quantity(),order.quantity()==2?3:1,rank,order.pay(),order.quantity()*MechanicJob.XP,Math.max(0,order.deadline()-l.activeTicks()),Target.TARO,g.mechanic()));
        }else rows.add(row(Kind.MECHANIC,State.BUSY,"busy",0,0,1,rank,0,0,-1,Target.TARO,g.mechanic()));
        // Only the attainable part of a mission's future XP is displayed.
        var capped=new ArrayList<Entry>();
        for(var e:rows){
            var job=e.kind()==Kind.DELIVERY?WorkshopLedger.Profession.LOGISTICS:e.kind()==Kind.MECHANIC?WorkshopLedger.Profession.MECHANIC:WorkshopLedger.Profession.RECOVERY;
            var progress=l.profession(player,job);
            int xp=Math.min(e.xp(),Math.min(progress.remainingToday(day),ProfessionalProgress.MAX_XP-progress.xp()));
            capped.add(new Entry(e.kind(),e.state(),e.token(),e.remaining(),e.total(),e.minRank(),e.rank(),e.pay(),xp,e.ticks(),e.target(),e.x(),e.y(),e.z()));
        }
        return new MissionJournal(true,day+1,l.credits(player),capped);
    }
    private static Entry row(Kind kind,State state,String token,int remaining,int total,int minRank,int rank,int pay,int xp,long ticks,Target target,BlockPos pos){
        return new Entry(kind,state,token,remaining,total,minRank,rank,pay,xp,ticks,target,pos.getX(),pos.getY(),pos.getZ());
    }
    static void execute(ServerPlayer p,String request){
        try{
            var a=request.split(":",-1);if(a.length!=4)throw new IllegalArgumentException("Request");
            var kind=Kind.valueOf(a[0]);var action=Action.valueOf(a[1]);int qty=Integer.parseInt(a[2]);
            var e=view(p).find(kind).orElseThrow(IllegalArgumentException::new);
            if(!e.allows(action,qty,a[3]))throw new IllegalArgumentException("Stale quote");
            switch(kind){
                case MARKET,INCIDENT -> CleanupService.execute(p,action.name().toLowerCase(Locale.ROOT),kind.name());
                case DELIVERY -> DeliveryService.execute(p,DeliveryService.Action.valueOf(action.name()),qty);
                case MECHANIC -> MechanicService.execute(p,action.name().toLowerCase(Locale.ROOT),qty);
            }
        }catch(IllegalArgumentException ex){p.sendSystemMessage(Component.literal("Encargo actualizado o acción no válida. Revisa el diario."));}
    }
}
