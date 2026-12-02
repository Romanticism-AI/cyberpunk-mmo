package dev.cyberspace.workshop;
public final class DistrictBalanceTest {
    private static int checks;
    static void require(boolean condition,String message){checks++;if(!condition)throw new AssertionError(message);}
    public static void main(String[] args){
        for(int level=1;level<=30;level++){int xp=DistrictBalance.threshold(level);require(DistrictBalance.level(xp)==level,"level boundary");if(level>1)require(DistrictBalance.level(xp-1)==level-1,"prior boundary");if(level>2&&level<30)require(DistrictBalance.nextXp(level)>DistrictBalance.nextXp(level-1),"incremental curve");}
        require(DistrictBalance.threshold(15)==15043,"T3 threshold");
        require(DistrictBalance.tier(14)==2&&DistrictBalance.tier(15)==3,"T3 gate");
        for(boolean priorityFirst:new boolean[]{true,false}){var d=DistrictBalance.Daily.EMPTY.at(100);if(priorityFirst)d=d.settle(true);for(int i=0;i<3;i++){require(d.can(false),"ordinary quota");d=d.settle(false);}require(!d.can(false),"fourth ordinary denied");if(!priorityFirst){require(d.can(true),"late emergency remains available");d=d.settle(true);}require(!d.can(true),"second emergency denied");require(d.at(99).equals(d),"rollback no reset");require(d.at(101).ordinary()==0&&d.at(101).priority()==0,"UTC rollover");}
        require(DistrictBalance.adjusted(100,3,1)==10,"obsolete activity reduction");
        require(DistrictBalance.adjusted(100,2,1)==40,"lower activity reduction");
        for(int rank=1;rank<=5;rank++)require(DistrictBalance.professionRank(DistrictBalance.professionThreshold(rank))==rank,"profession boundary");
        var p=ProfessionalProgress.EMPTY.earn(240,1);require(p.xp()==240,"full XP");p=p.earn(40,1);require(p.xp()==250,"soft cap");p=p.earn(40,2);require(p.xp()==290,"new day");require(p.earn(100,1).equals(p),"rollback");require(ProfessionalProgress.migrate(90)==3000,"legacy rank 3");require(ProfessionalProgress.migrate(300)==18000,"legacy max");
        for(int family=0;family<4;family++)for(int tier=1;tier<=3;tier++){int base=DistrictBalance.resourceValue(family,tier,1);require(DistrictBalance.resourceValue(family,tier,0)<base,"contamination");require(DistrictBalance.resourceValue(family,tier,3)>=DistrictBalance.resourceValue(family,tier,2),"quality hierarchy");if(tier>1)require(base>DistrictBalance.resourceValue(family,tier-1,1),"tier hierarchy");}
        require(DistrictBalance.resourceValue(3,3,1)>DistrictBalance.resourceValue(1,1,3),"mutant vs premium T1 component");require(DistrictBalance.reentry(0)==600&&DistrictBalance.reentry(420)==1020,"housing debt");
        System.out.println("PASS "+checks+" assertions");
    }
}
