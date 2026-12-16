package dev.cyberspace.paper;
/** Three distinct opportunities; early or late input consumes that opportunity.
 * Lower rolls mean higher grade in the canonical recovery formula. */
final class ExtractionTiming {
    enum Attempt { IGNORED, MISS, HIT }
    private final long start;
    private final int window,lead;
    private final int[] centers=new int[3];
    private int tried,hits;
    ExtractionTiming(long start,int duration,int seed,int tier){
        if(start<0||duration<80||tier<2||tier>3)throw new IllegalArgumentException();
        this.start=start;window=tier==2?7:5;lead=Math.max(window+2,duration/10);
        for(int i=0;i<3;i++)centers[i]=(i+1)*duration/4+Math.floorMod(seed>>(i*5),5)-2;
    }
    int phase(long now){long elapsed=now-start;int best=-1;long distance=Long.MAX_VALUE;
        for(int i=0;i<3;i++){long d=Math.abs(elapsed-centers[i]);if(d<=lead&&d<distance){best=i;distance=d;}}return best;}
    Attempt attempt(long now){
        int i=phase(now);if(i<0||(tried&(1<<i))!=0)return Attempt.IGNORED;
        tried|=1<<i;if(Math.abs(now-start-centers[i])>window)return Attempt.MISS;
        hits++;return Attempt.HIT;
    }
    int hits(){return hits;}
    int gradeRoll(int roll){if(roll<0||roll>=100)throw new IllegalArgumentException();return Math.max(0,roll-hits*6);}
    String hint(long now){
        int p=phase(now);if(p<0||(tried&(1<<p))!=0)return "Precisión "+hits+"/3";
        return Math.abs(now-start-centers[p])<=window?"¡AHORA! Clic derecho":"Espera el momento · "+hits+"/3";
    }
}
