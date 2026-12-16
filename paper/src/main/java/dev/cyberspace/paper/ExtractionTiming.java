package dev.cyberspace.paper;
/** Three independent timed work windows. At most one attempt per window;
 * no bonus to quantity or bypass of professional requirements. */
final class ExtractionTiming {
    private final long start;
    private final int duration,window;
    private final int[] centers=new int[3];
    private int tried,hits;
    ExtractionTiming(long start,int duration,int seed,int tier){
        if(start<0||duration<40||tier<2||tier>3)throw new IllegalArgumentException();
        this.start=start;this.duration=duration;window=tier==2?7:5;
        for(int i=0;i<3;i++)centers[i]=(i+1)*duration/4+Math.floorMod(seed>>(i*5),5)-2;
    }
    int phase(long now){long elapsed=now-start;for(int i=0;i<3;i++)if(Math.abs(elapsed-centers[i])<=window)return i;return -1;}
    boolean strike(long now){
        int i=phase(now);if(i<0||(tried&(1<<i))!=0)return false;
        tried|=1<<i;hits++;return true;
    }
    int hits(){return hits;}
    int gradeRoll(int roll){if(roll<0||roll>=100)throw new IllegalArgumentException();return Math.min(99,roll+hits*6);}
    String hint(long now){
        int p=phase(now);
        return p>=0&&(tried&(1<<p))==0?"¡AHORA! Clic derecho":"Precisión "+hits+"/3";
    }
}
