package dev.cyberspace.workshop;
import java.util.Arrays;

public final class ResourceEconomyTest {
    private static int checks;
    private static void check(boolean ok,String name){checks++;if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        for(var family:ResourceYield.Family.values())for(int tier=1;tier<=3;tier++)for(int rank=1;rank<=5;rank++)for(int tool=0;tool<=3;tool++)for(boolean precise:new boolean[]{false,true})for(int roll=0;roll<100;roll++){
            int n=ResourceYield.roll(family,tier,rank,tool,precise,roll);
            check(n>=1&&n<=ResourceYield.max(family,tier),"bounded yield");
            if(rank<5)check(ResourceYield.roll(family,tier,rank+1,tool,precise,roll)>=n,"expertise cannot reduce yield");
            if(tool<3)check(ResourceYield.roll(family,tier,rank,tool+1,precise,roll)>=n,"tool cannot reduce yield");
            if(!precise)check(ResourceYield.roll(family,tier,rank,tool,true,roll)>=n,"precision cannot reduce yield");
            for(int stock=0;stock<=4;stock++)check(ResourceYield.limit(n,stock)<=stock&&ResourceYield.limit(n,stock)<=n,"finite stock");
        }
        for(var f:ResourceYield.Family.values())for(int tier=1;tier<=3;tier++){
            int t=tier,tool=f==ResourceYield.Family.SCRAP&&t==1?0:t;
            int[] histogram=new int[4];for(int roll=0;roll<100;roll++)histogram[ResourceYield.roll(f,t,t,tool,false,roll)]++;
            double mean=(histogram[1]+2*histogram[2]+3*histogram[3])/100.0;
            int price=DistrictBalance.resourceValue(f.ordinal(),t,1);
            System.out.printf(java.util.Locale.ROOT,"%s T%d 1/2/3=%s mean=%.2f gross=%.2f cr%n",f,t,Arrays.toString(Arrays.copyOfRange(histogram,1,4)),mean,mean*price);
        }
        var q=new BatArrivals();
        check(q.canArrive(0,0)&&!q.canArrive(6,0),"initial colony");
        q.lost(100);q.lost(300);
        check(!q.canArrive(4,899)&&q.canArrive(4,900),"first death independently matures");
        q.arrived(4,900);check(!q.canArrive(5,1099)&&q.canArrive(5,1100),"second vacancy independently matures");
        var restored=new BatArrivals();restored.load(q.save(),5,900);
        check(!restored.canArrive(5,1099)&&restored.canArrive(5,1100),"vacancy persistence");restored.arrived(5,1100);
        check(restored.save().length==0&&!restored.canArrive(6,10000),"no extra population");
        for(int tier=1;tier<=2;tier++){
            check(!FaunaCycle.canDrop(tier,0,10,false),"no living animal no production");
            check(!FaunaCycle.canDrop(tier,FaunaCycle.cap(tier),10,true),"environment cap");
            check(FaunaCycle.canDrop(tier,FaunaCycle.cap(tier)-1,1,true),"one free cell permits one pile");
            check(FaunaCycle.delay(tier,0)==FaunaCycle.minDelay(tier)&&FaunaCycle.delay(tier,FaunaCycle.spread(tier))==FaunaCycle.minDelay(tier)+FaunaCycle.spread(tier),"per-animal delay range");
        }
        check(!FaunaCycle.canDrop(1,0,0,true)&&FaunaCycle.canDrop(2,0,0,true),"rat substrate uses actual waste; bat independent");
        for(int i=0;i<=3;i++)check(FertilizerBalance.growth(2400,4800,i)>=2400,"growth floor");
        check(FertilizerBalance.extraYield(2)==2&&FertilizerBalance.extraYield(3)==4,"fertilizer utility");
        check(FertilizerBalance.growth(4800,4800,2)==4080&&FertilizerBalance.growth(4800,4800,3)==3360,"fertilizer speed");
        for(int tier=0;tier<=3;tier++)for(int grade=0;grade<=3;grade++){int effective=FertilizerBalance.effectiveTier(tier,grade);check(effective==(grade==0?Math.min(1,tier):tier),"fertilizer grade affects utility");if(grade==0)check(FertilizerBalance.extraYield(effective)==0,"dirty fertilizer cannot grant advanced yield");}
        System.out.println("PASS "+checks+" assertions");
    }
}
