package dev.cyberspace.workshop;
import java.util.*;
import dev.cyberspace.workshop.ProfessionCatalog.Job;

/** Read-only owner profile. Planned jobs have no progress rows or reward claims. */
public record ProfessionProfile(boolean bound,long day,boolean reception,List<Entry> entries){
    public static final int DAILY_LIMIT=60,MAX_XP=300;
    public record Entry(Job job,int xp,int daily,boolean uniform){
        public Entry{if(job==null||!job.live()||xp<0||xp>MAX_XP||daily<0||daily>DAILY_LIMIT||daily>xp||uniform&&levelFor(xp)<2)throw new IllegalArgumentException("Invalid profession row");}
        public int level(){return levelFor(xp);}
        public int lower(){return switch(level()){case 1->0;case 2->30;case 3->90;case 4->180;default->300;};}
        public int upper(){return switch(level()){case 1->30;case 2->90;case 3->180;default->300;};}
        public int availableXp(){return Math.min(DAILY_LIMIT-daily,MAX_XP-xp);}
        public boolean canClaim(){return level()>=2&&!uniform;}
        public boolean licensed(){return level()>=4;}
        public float progress(){return level()==5?1f:(float)(xp-lower())/(upper()-lower());}
    }
    public static int levelFor(int xp){return xp>=300?5:xp>=180?4:xp>=90?3:xp>=30?2:1;}
    public ProfessionProfile{
        entries=List.copyOf(entries);
        if(day<0||bound&&(day==0||entries.size()!=Arrays.stream(Job.values()).filter(Job::live).count())||!bound&&(day!=0||reception||!entries.isEmpty())||entries.stream().map(Entry::job).distinct().count()!=entries.size())throw new IllegalArgumentException("Invalid profile");
    }
    public Optional<Entry> find(Job job){return entries.stream().filter(e->e.job()==job).findFirst();}
    public static ProfessionProfile absent(){return new ProfessionProfile(false,0,false,List.of());}
    public String encode(){
        var out=new StringJoiner(";");out.add((bound?"1":"0")+","+day+","+(reception?"1":"0"));
        for(var e:entries)out.add(e.job().name()+","+e.xp()+","+e.daily()+","+(e.uniform()?"1":"0"));
        return out.toString();
    }
    private static boolean bit(String s){if(s.equals("1"))return true;if(s.equals("0"))return false;throw new IllegalArgumentException("Invalid bit");}
    public static ProfessionProfile decode(String text){
        if(text.length()>1024)throw new IllegalArgumentException("Oversized profile");
        var fields=text.split(";",-1);if(fields.length>Job.values().length+1)throw new IllegalArgumentException("Too many rows");
        var head=fields[0].split(",",-1);if(head.length!=3)throw new IllegalArgumentException("Invalid header");
        var rows=new ArrayList<Entry>();
        for(int i=1;i<fields.length;i++){var a=fields[i].split(",",-1);if(a.length!=4)throw new IllegalArgumentException("Invalid row");rows.add(new Entry(Job.valueOf(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),bit(a[3])));}
        return new ProfessionProfile(bit(head[0]),Long.parseLong(head[1]),bit(head[2]),rows);
    }
}
