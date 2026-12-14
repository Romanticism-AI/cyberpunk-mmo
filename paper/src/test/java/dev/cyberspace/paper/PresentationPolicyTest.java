package dev.cyberspace.paper;
import static dev.cyberspace.paper.PresentationPolicy.*;
public final class PresentationPolicyTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("Presentation policy");}
    public static void main(String[] args){
        check(valid(WEAPON,721001)&&valid(WEAPON,721013)&&!valid(WEAPON,721014));
        check(valid(BASIC,721014)&&!valid(BASIC,721015)&&valid(ADVANCED,721020));
        check(!valid(3,721020)&&!valid(ADVANCED,720001));
        check(reconcile(WEAPON,true,false,false,721001)==Action.PLACE);
        check(reconcile(WEAPON,false,false,false,721001)==Action.KEEP);
        check(reconcile(WEAPON,false,true,true,721001)==Action.KEEP);
        check(reconcile(WEAPON,false,true,false,721002)==Action.REPLACE);
        check(reconcile(WEAPON,false,true,true,0)==Action.REMOVE);
        check(reconcile(8,false,true,true,721001)==Action.REMOVE);
        check(reconcile(BASIC,false,false,false,0)==Action.KEEP);
        System.out.println("ND_PAPER_PRESENTATION_POLICY_PASS");
    }
}
