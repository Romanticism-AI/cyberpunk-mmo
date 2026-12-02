package dev.cyberspace.workshop;
/** Independent professional XP, real-day cap and increasing rank requirements. */
record ProfessionalProgress(int xp,int earnedToday,long day) {
    static final int DAILY_LIMIT=18000,MAX_XP=18000;
    static final ProfessionalProgress EMPTY=new ProfessionalProgress(0,0,0);
    ProfessionalProgress{if(xp<0||xp>MAX_XP||earnedToday<0||earnedToday>DAILY_LIMIT||day<0)throw new IllegalArgumentException("Invalid skill progress");}
    ProfessionalProgress earn(int amount,long today){
        if(amount<=0||today<day)return this;
        int prior=today==day?earnedToday:0;
        int full=Math.min(amount,Math.max(0,DistrictBalance.professionDaily(level())-prior));
        int granted=Math.min(MAX_XP-xp,full+(amount-full)/4);
        return granted<=0?this:new ProfessionalProgress(xp+granted,prior+granted,today);
    }
    int level(){return DistrictBalance.professionRank(xp);}
    int nextThreshold(){return DistrictBalance.professionThreshold(Math.min(5,level()+1));}
    int remainingToday(long ignored){return Math.max(0,DistrictBalance.professionDaily(level())-(DistrictBalance.day()<=day?earnedToday:0));}
    int recoveryDuration(int base){return Math.max(20,base-(level()-1));}
    static int migrate(int legacy){
        int[] old={0,30,90,180,300};int n=0;while(n<4&&legacy>=old[n+1])n++;
        if(n==4)return MAX_XP;
        int lo=DistrictBalance.professionThreshold(n+1),hi=DistrictBalance.professionThreshold(n+2);
        return lo+(legacy-old[n])*(hi-lo)/(old[n+1]-old[n]);
    }
}
