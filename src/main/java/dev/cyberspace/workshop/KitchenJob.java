package dev.cyberspace.workshop;
import java.util.UUID;
record KitchenJob(UUID id,UUID owner,int quantity,long deadline,MenuFood recipe){
    static final int PAY=2,XP=6;
    KitchenJob(UUID id,UUID owner,int quantity,long deadline){this(id,owner,quantity,deadline,MenuFood.HOTDOG);}
    KitchenJob{if(id==null||owner==null||recipe==null||deadline<1||(recipe==MenuFood.HOTDOG?(quantity!=2&&quantity!=4):quantity!=1))throw new IllegalArgumentException("Invalid kitchen job");}
    int pay(){return quantity*recipe.wage;}
    int workTicks(){return quantity*recipe.ticks;}
    String label(){return quantity+" × "+recipe.label;}
}
