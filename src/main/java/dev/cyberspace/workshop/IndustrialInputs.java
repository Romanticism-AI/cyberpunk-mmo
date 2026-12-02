package dev.cyberspace.workshop;

import java.util.Arrays;
import java.util.Comparator;

/** Reserve the most restrictive slots first; consume cheap eligible material before rare stock. */
final class IndustrialInputs {
    private IndustrialInputs(){}
    record Need(int total,int advanced,int selected){
        Need{if(total<0||advanced<0||selected<0||selected>advanced||advanced>total)throw new IllegalArgumentException("Material requirement");}
    }
    static int[] plan(int[] tier,int[] grade,int[] stock,Need need){
        if(tier.length!=grade.length||tier.length!=stock.length)throw new IllegalArgumentException("Slot mismatch");
        Integer[] order=new Integer[tier.length];for(int i=0;i<order.length;i++)order[i]=i;
        Arrays.sort(order,Comparator.comparingInt((Integer i)->tier[i]).thenComparingInt(i->grade[i]).thenComparingInt(i->i));
        int[] taken=new int[stock.length];
        if(!take(order,tier,grade,stock,taken,need.selected(),2,2))return null;
        if(!take(order,tier,grade,stock,taken,need.advanced()-need.selected(),2,1))return null;
        if(!take(order,tier,grade,stock,taken,need.total()-need.advanced(),1,1))return null;
        return taken;
    }
    private static boolean take(Integer[] order,int[] tier,int[] grade,int[] stock,int[] taken,int remaining,int minTier,int minGrade){
        for(int i:order){if(remaining==0)break;if(tier[i]<minTier||tier[i]>3||grade[i]<minGrade||grade[i]>3)continue;
            int n=Math.min(remaining,Math.max(0,stock[i]-taken[i]));taken[i]+=n;remaining-=n;}
        return remaining==0;
    }
}
