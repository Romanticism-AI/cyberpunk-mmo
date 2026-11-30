package dev.calleviva.workshop;

/** Neutral, server-owned professional experience; no class lock or material rewards. */
record ProfessionalProgress(int xp,int earnedToday,long day) {
    static final int DAILY_LIMIT=60, MAX_XP=1500;
    static final ProfessionalProgress EMPTY=new ProfessionalProgress(0,0,0);
    ProfessionalProgress {
        if(xp<0||xp>MAX_XP||earnedToday<0||earnedToday>DAILY_LIMIT||day<0)throw new IllegalArgumentException("Invalid skill progress");
    }
    ProfessionalProgress earn(int amount,long today){
        if(amount<=0||today<day)return this;
        int prior=today==day?earnedToday:0;
        int granted=Math.min(amount,Math.min(DAILY_LIMIT-prior,MAX_XP-xp));
        return granted==0?this:new ProfessionalProgress(xp+granted,prior+granted,today);
    }
    int level(){return xp>=300?5:xp>=180?4:xp>=90?3:xp>=30?2:1;}
    int nextThreshold(){return switch(level()){case 1->30;case 2->90;case 3->180;case 4->300;default->300;};}
    int remainingToday(long today){return today==day?DAILY_LIMIT-earnedToday:DAILY_LIMIT;}
    /** Practice improves extraction by at most four ticks, with same 20-tick hard floor. */
    int recoveryDuration(int base){return Math.max(20,base-(level()-1));}
}
