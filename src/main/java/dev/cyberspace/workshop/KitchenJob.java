package dev.cyberspace.workshop;
import java.util.UUID;
record KitchenJob(UUID id,UUID owner,int quantity,long deadline){
    static final int PAY=2,XP=6;
    KitchenJob{if(id==null||owner==null||(quantity!=2&&quantity!=4)||deadline<1)throw new IllegalArgumentException("Invalid kitchen job");}
    int pay(){return quantity*PAY;}
    int workTicks(){return quantity*50;}
}
