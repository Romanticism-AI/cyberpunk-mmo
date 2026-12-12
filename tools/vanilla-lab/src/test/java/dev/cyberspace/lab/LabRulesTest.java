package dev.cyberspace.lab;
public final class LabRulesTest {
    public static void main(String[] args) {
        int checks=0;
        for (int stage=-1;stage<=6;stage++) for (var action:LabRules.Action.values())
            for (int mask=0;mask<8;mask++) {
                int actual=LabRules.next(stage, action,(mask&1)!=0,(mask&2)!=0,(mask&4)!=0);
                int expected=mask==7 && stage==action.ordinal()?stage+1:stage;
                if(actual!=expected)throw new AssertionError(stage+" "+action+" "+mask);
                checks++;
            }
        int stage=0;
        for (var action:LabRules.Action.values()) {
            stage=LabRules.next(stage,action,true,true,true);
            if(LabRules.next(stage,action,true,true,true)!=stage)throw new AssertionError("replay");
            checks++;
        }
        if(stage!=5)throw new AssertionError("finish");
        if(LabRules.next(0,null,true,true,true)!=0)throw new AssertionError("null");
        System.out.println("ND_VANILLA_RULES_PASS checks="+(checks+1));
    }
}
