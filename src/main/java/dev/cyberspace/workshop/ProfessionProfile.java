package dev.cyberspace.workshop;
import java.util.*;
import dev.cyberspace.workshop.ProfessionCatalog.Job;

/** Read-only owner profile. Planned jobs have no progress rows or reward claims. */
public record ProfessionProfile(boolean bound,long day,boolean reception,List<Entry> entries,List<ContactView> contacts,boolean priority){
    public static final int DAILY_LIMIT=60,MAX_XP=300;
    public record ContactView(ContactStanding.Contact who,int points,int completed,int daily){
        public ContactView{if(who==null||points<0||points>ContactStanding.MAX||completed<0||completed>ContactStanding.MAX_COMPLETED||daily<0||daily>ContactStanding.DAILY_LIMIT||daily>points)throw new IllegalArgumentException("Invalid contact");}
        public String rank(){return ContactStanding.rank(points);}
    }
    public boolean preferredSupplier(){
        int logistics=find(Job.LOGISTICS).map(Entry::level).orElse(1);
        return ContactStanding.qualified(logistics,contact(ContactStanding.Contact.MARA).map(ContactView::points).orElse(0),contact(ContactStanding.Contact.TARO).map(ContactView::points).orElse(0));
    }
    public Optional<ContactView> contact(ContactStanding.Contact who){return contacts.stream().filter(c->c.who()==who).findFirst();}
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
        entries=List.copyOf(entries);contacts=List.copyOf(contacts);
        if(day<0||bound&&(day==0||entries.size()!=Arrays.stream(Job.values()).filter(Job::live).count())||!bound&&(day!=0||reception||!entries.isEmpty())||entries.stream().map(Entry::job).distinct().count()!=entries.size())throw new IllegalArgumentException("Invalid profile");
        if(bound&&contacts.size()!=ContactStanding.Contact.values().length||!bound&&(!contacts.isEmpty()||priority)||contacts.stream().map(ContactView::who).distinct().count()!=contacts.size())throw new IllegalArgumentException("Invalid contacts");
    }
    public Optional<Entry> find(Job job){return entries.stream().filter(e->e.job()==job).findFirst();}
    public static ProfessionProfile absent(){return new ProfessionProfile(false,0,false,List.of(),List.of(),false);}
    public String encode(){
        var out=new StringJoiner(";");out.add((bound?"1":"0")+","+day+","+(reception?"1":"0")+","+(priority?"1":"0"));
        for(var e:entries)out.add(e.job().name()+","+e.xp()+","+e.daily()+","+(e.uniform()?"1":"0"));
        for(var c:contacts)out.add("C,"+c.who().name()+","+c.points()+","+c.completed()+","+c.daily());
        return out.toString();
    }
    private static boolean bit(String s){if(s.equals("1"))return true;if(s.equals("0"))return false;throw new IllegalArgumentException("Invalid bit");}
    public static ProfessionProfile decode(String text){
        if(text.length()>1024)throw new IllegalArgumentException("Oversized profile");
        var fields=text.split(";",-1);if(fields.length>Job.values().length+ContactStanding.Contact.values().length+1)throw new IllegalArgumentException("Too many rows");
        var head=fields[0].split(",",-1);if(head.length!=4)throw new IllegalArgumentException("Invalid header");
        var rows=new ArrayList<Entry>();var contacts=new ArrayList<ContactView>();
        for(int i=1;i<fields.length;i++){
            var a=fields[i].split(",",-1);
            if(a.length==5&&a[0].equals("C"))contacts.add(new ContactView(ContactStanding.Contact.valueOf(a[1]),Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4])));
            else if(a.length==4)rows.add(new Entry(Job.valueOf(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]),bit(a[3])));
            else throw new IllegalArgumentException("Invalid row");
        }
        return new ProfessionProfile(bit(head[0]),Long.parseLong(head[1]),bit(head[2]),rows,contacts,bit(head[3]));
    }
}
