package dev.cyberspace.workshop;

import java.util.UUID;

/** One reserved production order. Material and payment amounts are derived, never client supplied. */
record MechanicJob(UUID id,UUID owner,int quantity,long deadline){
    static final int PAY=14,XP=15;
    MechanicJob{
        if(id==null||owner==null||quantity<1||quantity>2||deadline<1)throw new IllegalArgumentException("Invalid mechanic order");
    }
    int scrap(){return quantity*2;}
    int electronics(){return quantity;}
    int pay(){return quantity*PAY;}
    int workTicks(){return quantity*80;}
}
