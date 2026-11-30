package dev.cyberspace.workshop;

import java.util.UUID;

/** Server-owned bounded world job. Remaining rubbish survives cancellation and restart. */
record CleanupJob(Kind kind,long source,int remaining,UUID owner,int assigned,long deadline) {
    enum Kind {
        MARKET("Limpieza comercial",1,3,4,6), INCIDENT("Retirada de residuos tras incidente",3,4,6,12);
        final String label;final int rank,units,price,bonus;
        Kind(String label,int rank,int units,int price,int bonus){this.label=label;this.rank=rank;this.units=units;this.price=price;this.bonus=bonus;}
    }
    CleanupJob {
        if(kind==null||source<0||remaining<0||remaining>kind.units||assigned<0||assigned>kind.units||deadline<0
            ||owner==null&&(assigned!=0||deadline!=0)||owner!=null&&(assigned<remaining||assigned==0||deadline==0))
            throw new IllegalArgumentException("Invalid cleanup job");
    }
    static CleanupJob offer(Kind kind,long source){return new CleanupJob(kind,source,kind.units,null,0,0);}
    CleanupJob accept(UUID player,long now){if(owner!=null||remaining==0||player==null)throw new IllegalStateException("Not offered");return new CleanupJob(kind,source,remaining,player,remaining,Math.addExact(now,24000));}
    CleanupJob collect(){if(owner==null||remaining==0)throw new IllegalStateException("No waste");return new CleanupJob(kind,source,remaining-1,owner,assigned,deadline);}
    CleanupJob release(){return new CleanupJob(kind,source,remaining,null,0,0);}
    int escrow(){return assigned*kind.price;}
    int wage(){return (assigned-remaining)*kind.price;}
}
