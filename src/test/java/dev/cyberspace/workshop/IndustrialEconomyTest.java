package dev.cyberspace.workshop;

public final class IndustrialEconomyTest {
    private static int checks;
    private static void check(boolean ok,String what){checks++;if(!ok)throw new AssertionError(what);}
    private static int cost(int[] tier,int[] grade,int[] take,IndustrialInputs.Need n){
        int count=0,advanced=0,selected=0,price=0;
        for(int i=0;i<take.length;i++)if(take[i]>0){
            if(grade[i]==0||take[i]>1)return Integer.MAX_VALUE;
            count+=take[i];if(tier[i]>=2){advanced+=take[i];if(grade[i]>=2)selected+=take[i];}
            price+=take[i]*DistrictBalance.resourceValue(0,tier[i],grade[i]);
        }
        return count==n.total()&&advanced>=n.advanced()&&selected>=n.selected()?price:Integer.MAX_VALUE;
    }
    public static void main(String[] args){
        for(int a=0;a<12;a++)for(int b=0;b<12;b++)for(int c=0;c<12;c++){
            int[] tier={1+a/4,1+b/4,1+c/4},grade={a%4,b%4,c%4},stock={1,1,1};
            for(int total=0;total<=3;total++)for(int advanced=0;advanced<=total;advanced++)for(int selected=0;selected<=advanced;selected++){
                var need=new IndustrialInputs.Need(total,advanced,selected);
                int min=Integer.MAX_VALUE;
                for(int mask=0;mask<8;mask++)min=Math.min(min,cost(tier,grade,new int[]{mask&1,(mask>>1)&1,(mask>>2)&1},need));
                int[] plan=IndustrialInputs.plan(tier,grade,stock,need);
                check((plan==null?Integer.MAX_VALUE:cost(tier,grade,plan,need))==min,"exact least-cost eligible plan");
                check(stock[0]==1&&stock[1]==1&&stock[2]==1,"no input mutation");
            }
        }
        for(int remaining=0;remaining<=24;remaining++)for(int demand=0;demand<=12;demand++)for(int funds=0;funds<=100;funds++)for(int grade=0;grade<=3;grade++){
            int price=FilterMedia.price(grade);
            check(FilterMedia.mayBuy(remaining,demand,funds,grade)==(remaining==0&&demand==12&&grade>0&&funds>=price+8),"finite filter buyer");
        }
        for(int grade=1;grade<=3;grade++){
            int price=FilterMedia.price(grade),uses=FilterMedia.charges(grade);
            check(uses*FilterMedia.SERVICE_FEE>=price,"service fees recover media outlay");
            check(FilterMedia.fee(uses)==3&&FilterMedia.fee(0)==4,"conditional fee");
            check(FilterMedia.nextDemand(uses,0)==0&&FilterMedia.nextDemand(0,11)==12&&FilterMedia.nextDemand(0,12)==12,"paid demand only");
            for(int tier=2;tier<=3;tier++){
                int doses=SerumBatch.doses(tier,grade);
                check(doses==SerumBatch.water(tier)+SerumBatch.bottles(tier,grade),"bottle conservation");
                check(SerumBatch.opportunityCost(tier,grade,4)<7*doses,"bulk cheaper than basic serum opportunity cost");
                check(SerumBatch.potency(tier,grade)==tier,"preserve tier");
                for(int level=1;level<=30;level++)for(int rank=1;rank<=5;rank++)for(boolean trained:new boolean[]{true,false})
                    check(SerumBatch.qualified(tier,grade,level,rank,trained)==(trained&&level>=ResourceAccess.level(tier)&&rank>=tier),"independent batch gates");
            }
        }
        check(SerumBatch.doses(3,0)==0&&SerumBatch.potency(3,0)==0&&!FilterMedia.mayBuy(0,12,100,0),"dirty substrate never premium");
        System.out.println("PASS "+checks+" assertions");
    }
}
