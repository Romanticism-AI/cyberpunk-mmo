package dev.cyberspace.workshop;
import java.util.UUID;
/** Single paid U01 procurement order, backed by reserved kitchen funds and raw storage. */
record HuntOrder(UUID id,UUID owner,long deadline){
    static final int QUANTITY=2,PAY=5,XP=8,RANK=1;
    HuntOrder{if(id==null||owner==null||deadline<0)throw new IllegalArgumentException("Invalid hunt order");}
}
