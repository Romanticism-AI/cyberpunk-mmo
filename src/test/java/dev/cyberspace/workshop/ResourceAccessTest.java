package dev.cyberspace.workshop;
public final class ResourceAccessTest {
    private static int checks;
    private static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        int[] levels={0,1,6,15};
        for(int level=1;level<=30;level++)for(int tier=1;tier<=3;tier++){
            check(ResourceAccess.recover(level,tier)==(level>=levels[tier]),"sample recovery gate");
            check(ResourceAccess.collectCarcass(level,tier)==(tier==2||level>=levels[tier]),"whole carcass versus qualified sample");
            if(tier==2)check(ResourceAccess.carcassXp(level,tier)==(level<6?2:5),"early carcass XP is not T2 progression");
            for(int rank=1;rank<=5;rank++){
                boolean allowed=level>=levels[tier]&&rank>=tier;
                check(ResourceAccess.extract(level,rank,tier)==allowed,"extraction gate");
                check(ResourceAccess.butcher(level,rank,tier)==(allowed&&tier<=2),"butchery gate");
            }
        }
        for(int tier=1;tier<=3;tier++){
            check(DistrictBalance.resourceValue(3,tier,1)==ResourceAccess.meatValue(tier),"meat market agrees");
            check(DistrictBalance.resourceValue(2,tier,1)==new int[]{3,20,40}[tier-1],"substrate market agrees");
            if(tier<=2)check(ResourceAccess.carcassValue(tier)<ResourceAccess.meatValue(tier),"processing adds value");
        }
        check(DistrictBalance.qualityValue(16,3)==22,"premium bat body");
        check(DistrictBalance.qualityValue(24,2)==28,"selected bat meat");
        check(!FaunaCycle.canDrop(2,0,0,false)&&FaunaCycle.canDrop(2,0,0,true),"no bat no production");
        check(DistrictBalance.threshold(6)==1210&&DistrictBalance.threshold(15)==15043,"level gates");
        var p=ProfessionalProgress.EMPTY.earn(240,1).earn(40,1);
        check(p.xp()==250&&p.earn(40,2).xp()==290,"independent professional soft cap");
        System.out.println("PASS "+checks+" assertions");
    }
}
