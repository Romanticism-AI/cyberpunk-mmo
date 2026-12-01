package dev.cyberspace.workshop;
import java.util.*;
import static dev.cyberspace.workshop.DialogueView.*;
public final class DialogueViewTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    public static void main(String[] args){
        var token=UUID.randomUUID();var action=Action.BUY_SCRAP;
        var q=new DialogueView(token,Speaker.NELA,true,20,10,List.of(new Option(action,10,3,Reason.AVAILABLE)));
        check(DialogueView.decode(q.encode()).equals(q),"Round trip");
        check(q.allows(action,token)&&!q.allows(action,UUID.randomUUID()),"Only current quote");
        check(!q.allows(Action.RENT_05,token),"No cross-NPC action");
        check(purchase(false,1,10,10)==Reason.CLOSED&&purchase(true,0,20,10)==Reason.NO_STOCK&&purchase(true,1,5,10)==Reason.NO_FUNDS,"Purchase gates");
        check(!new DialogueView(token,Speaker.NELA,true,0,0,List.of(new Option(action,10,1,Reason.NO_FUNDS))).allows(action,token),"Disabled action");
        try{new DialogueView(token,Speaker.IVO,true,0,0,List.of(new Option(Action.RENT_05,45,0,Reason.AVAILABLE)));throw new AssertionError("Wrong speaker");}catch(IllegalArgumentException expected){}
        System.out.println("Dialogue policy: 6 checks passed");
    }
}
