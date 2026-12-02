package dev.cyberspace.workshop;
import java.util.UUID;
/** Paid U01 procurement; quoted wage persists for legacy accepted jobs. */
record HuntOrder(UUID id,UUID owner,long deadline,int pay){
    static final int QUANTITY=2,PAY=32,XP=8,RANK=1;
    HuntOrder(UUID id,UUID owner,long deadline){this(id,owner,deadline,PAY);}
    HuntOrder{if(id==null||owner==null||deadline<0||pay<=0||pay>PAY)throw new IllegalArgumentException("Invalid hunt order");}
}
