package dev.cyberspace.paper;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;
import dev.cyberspace.core.WeaponProgression;
/** Read-only progression model, using the same thresholds as all settlements. */
final class ProgressJournal {
    record Bar(int value,int lower,int upper,int rank,boolean capped){
        int current(){return Math.max(0,value-lower);}
        int total(){return Math.max(0,upper-lower);}
        int remaining(){return Math.max(0,upper-value);}
        String text(){return capped?"Máximo · "+value+" XP":current()+" / "+total()+" XP · faltan "+remaining();}
    }
    record Today(int ordinary,int practice,int practiceCap,int professional,int fullRate){
        int practiceRemaining(){return Math.max(0,practiceCap-practice);}
        int fullRemaining(){return Math.max(0,fullRate-professional);}
    }
    record Milestone(int tier,int level,int rank,String label,String requirements){}
    static final List<Milestone> MILESTONES=List.of(
        new Milestone(1,1,1,"Street","Equipo básico · oficio tras el favor de Mara"),
        new Milestone(2,WeaponProgression.Tier.SERVICE.level,2,"Service","Equipo T2 · recuperación U01 N6/R2"),
        new Milestone(3,WeaponProgression.Tier.SPECIALIST.level,3,"Specialist","Equipo T3 N12 · extracción T3 N15/R3 + acceso territorial"),
        new Milestone(4,WeaponProgression.Tier.ELITE.level,4,"Elite","Equipo T4 · fabricación mecánica especializada"),
        new Milestone(5,WeaponProgression.Tier.ICONIC.level,5,"Iconic","Calibración T5 de chasis elegible · familiaridad y plano"));
    static Bar character(int xp){
        int level=PaperDomainAccess.level(xp);
        return new Bar(xp,PaperDomainAccess.levelFloor(xp),PaperDomainAccess.nextLevel(xp),level,level==PaperDomainAccess.maxLevel());
    }
    static Bar profession(int xp){
        int rank=PaperDomainAccess.rank(xp);
        return new Bar(xp,PaperDomainAccess.rankFloor(xp),PaperDomainAccess.nextRank(xp),rank,rank==5);
    }
    static Today today(ResidentStore s,ResidentEconomy e,UUID p,int day){
        int practice=day>s.get(p,"practice_day")?0:s.get(p,"practice");
        int professional=day>s.get(p,"profession_day")?0:s.get(p,"profession_today");
        return new Today(e.remaining(p,day),practice,PaperDomainAccess.practiceCap(e.xp(p)),professional,PaperDomainAccess.professionDaily(e.professionalXp(p)));
    }
}
