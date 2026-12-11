package dev.cyberspace.workshop;

import java.util.UUID;

/** Runtime-only waiting ticket. It is neither treatment consent nor a financial reservation. */
final class MetroTriageWaiting {
    static final long WAIT_TICKS=6000;
    static final String PREFIX="triage_wait:";
    record Ticket(UUID key,UUID patient,long expires){
        boolean valid(long now){return now>=expires-WAIT_TICKS&&now<expires;}
    }
    private Ticket ticket;
    private boolean serving;
    Ticket current(long now){return ticket!=null&&ticket.valid(now)?ticket:null;}
    boolean serving(){return serving;}
    boolean join(UUID patient,long now){
        if(patient==null||now<0||now>Long.MAX_VALUE-WAIT_TICKS)return false;
        expire(now);if(ticket!=null)return false;
        ticket=new Ticket(UUID.randomUUID(),patient,now+WAIT_TICKS);serving=false;return true;
    }
    boolean leave(UUID patient){if(ticket==null||!ticket.patient().equals(patient))return false;clear();return true;}
    void expire(long now){if(ticket!=null&&!ticket.valid(now))clear();}
    void clear(){ticket=null;serving=false;}
    void serving(UUID patient,boolean value){if(ticket!=null&&ticket.patient().equals(patient))serving=value;}
    static LinkMissionGuide.Objective objective(WorkshopLedger l,UUID id){
        var q=l.triageWaiting.current(l.activeTicks());
        if(q==null||!l.triagePatientEligible(q.patient()))return null;
        boolean own=q.patient().equals(id);
        if(!own&&(l.triageWaiting.serving()||!l.triageTreatable(id,q.patient())))return null;
        return new LinkMissionGuide.Objective(PREFIX+q.key(),own?"Triaje · tu solicitud":"Triaje · paciente en espera",
            own?"Permanece en la sala; autoriza el tratamiento solo cuando esté presente un matasanos. Puedes retirar tu solicitud.":"Un paciente herido solicita asistencia en Bajo Puente. "+MetroTriage.MEDIC_PAY+" cr al completar; requiere consentimiento presencial independiente.",
            MetroTriage.BENCH,Math.max(0,(q.expires()-l.activeTicks())/20),"s activos");
    }
}
