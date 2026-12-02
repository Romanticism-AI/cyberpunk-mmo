package dev.cyberspace.workshop;
import java.util.UUID;
record ChemicalJob(UUID id,UUID owner,int quantity,long deadline){
    static final int PAY=3,XP=10;
    ChemicalJob{if(id==null||owner==null||quantity<1||quantity>2||deadline<1)throw new IllegalArgumentException("Invalid chemical job");}
    int pay(){return quantity*PAY;}
    int workTicks(){return quantity*120;}
}
