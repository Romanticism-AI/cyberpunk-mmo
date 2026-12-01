package dev.cyberspace.workshop;

/** Personal relationship, not faction membership or professional XP. No points for accepting/cancelling work. */
public record ContactStanding(int points,int completed,int today,long day){
    public static final int MAX=100,DAILY_LIMIT=12,MAX_COMPLETED=10000;
    public static final ContactStanding EMPTY=new ContactStanding(0,0,0,0);
    public enum Contact{
        MARA("Mara","Fixer"), NELA("Nela","Comerciante"), TARO("Taro","Mecánico");
        private final String label,role;
        Contact(String label,String role){this.label=label;this.role=role;}
        public String label(){return label;}public String role(){return role;}
    }
    public ContactStanding{
        if(points<0||points>MAX||completed<0||completed>MAX_COMPLETED||today<0||today>DAILY_LIMIT||today>points||day<0)throw new IllegalArgumentException("Invalid contact standing");
    }
    public ContactStanding complete(int reward,long activeDay){
        if(reward<=0||activeDay<day)return this;
        int prior=day==activeDay?today:0;
        int delta=Math.min(reward,Math.min(DAILY_LIMIT-prior,MAX-points));
        return new ContactStanding(points+delta,Math.min(MAX_COMPLETED,completed+1),prior+delta,activeDay);
    }
    public static ContactStanding legacy(int trust){return new ContactStanding(Math.max(0,Math.min(MAX,trust)),0,0,0);}
    public static String rank(int points){return points>=50?"Contacto de confianza":points>=25?"Profesional reconocido":points>=10?"Conocido":"Desconocido";}
    public static boolean qualified(int logisticsRank,int mara,int taro){return logisticsRank>=3&&mara>=10&&taro>=25;}
}
