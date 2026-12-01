package dev.cyberspace.workshop;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import dev.cyberspace.workshop.ProfessionCatalog.Job;

/** The command and GUI share this physical claim gate; view is not authority. */
final class ProfessionProfileService{
    private ProfessionProfileService(){}
    static ProfessionProfile build(WorkshopLedger ledger,UUID id,boolean reception){
        if(!ledger.mapBound())return ProfessionProfile.absent();
        var rows=new ArrayList<ProfessionProfile.Entry>();
        long day=ledger.activeTicks()/WorkshopLedger.DAY;
        for(var job:Job.values())if(job.live()){
            var skill=WorkshopLedger.Profession.valueOf(job.name());
            var p=ledger.profession(id,skill);
            rows.add(new ProfessionProfile.Entry(job,p.xp(),ProfessionalProgress.DAILY_LIMIT-p.remainingToday(day),ledger.uniformClaimed(id,skill)));
        }
        var contacts=new ArrayList<ProfessionProfile.ContactView>();
        for(var who:ContactStanding.Contact.values()){var s=ledger.contact(id,who);contacts.add(new ProfessionProfile.ContactView(who,s.points(),s.completed(),s.day()==day?s.today():0));}
        return new ProfessionProfile(true,day+1,reception,rows,contacts,ledger.priorityProcurement(id)&&ledger.deliveryOffer(id)>0);
    }
    private static boolean valid(ServerPlayer p){return p.serverLevel()==p.serverLevel().getServer().overworld()&&p.isAlive()&&!p.isCreative()&&!p.isSpectator();}
    static boolean accessible(ServerPlayer p,WorkshopLedger ledger){
        if(!valid(p)||!ledger.mapBound()||!ledger.workHours())return false;
        var level=p.serverLevel();var station=WorkerCycle.Layout.district().fixer();
        if(!level.hasChunkAt(station))return false;
        var mara=WorkerCycle.unique(WorkerCycle.inhabitants(level,ledger)).get(WorkerNpc.Role.MARA);
        return WorkerCycle.at(mara,station)&&!mara.panicked(ledger.activeTicks())&&p.distanceToSqr(mara)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(station))<=16&&p.hasLineOfSight(mara);
    }
    static ProfessionProfile view(ServerPlayer p){
        if(!valid(p))return ProfessionProfile.absent();
        var ledger=WorkshopLedger.get(p.serverLevel());
        return build(ledger,p.getUUID(),accessible(p,ledger));
    }
    static int claim(ServerPlayer p,Job job){
        if(!valid(p)||job==null||!job.live())return message(p,"Profesión no disponible.",false);
        var ledger=WorkshopLedger.get(p.serverLevel());
        if(!accessible(p,ledger))return message(p,"Visita a Mara en su oficina durante atención.",false);
        var result=ledger.claimUniform(p.getUUID(),WorkshopLedger.Profession.valueOf(job.name()),p.getInventory(),36);
        String text=switch(result){case OK->"Uniforme entregado.";case FULL->"Inventario lleno: conserva tu recompensa.";case CLAIMED->"Ya reclamaste este uniforme.";case LOCKED->"Requiere rango Operario.";case NOT_BOUND->"Distrito no vinculado.";};
        return message(p,text,result==WorkshopLedger.UniformResult.OK);
    }
    private static int message(ServerPlayer p,String s,boolean ok){p.sendSystemMessage(Component.literal(s));return ok?1:0;}
}
