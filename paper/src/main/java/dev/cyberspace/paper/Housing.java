package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;
import dev.cyberspace.workshop.PaperDomainAccess;

/** Lease time is real epoch minutes, not district ticks. Private stash stays with
 * the account, never with a barrel or the next tenant. */
public final class Housing {
    public static final int FIRST=5,LAST=20,PERIOD=15*1440,GRACE=3*1440,STASH_CAP=27;
    private final ResidentStore s;private final ResidentEconomy e;
    public Housing(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    public record Pos(int x,int y,int z){public int[] coords(){return new int[]{x,y,z};}}
    public record Unit(int id,Pos bed,Pos storage,Pos entrance){
        public String label(){return id<=8?String.format(Locale.ROOT,"H01-%02d",id):String.format(Locale.ROOT,"H%02d-%02d",id<=14?2:3,(id-9)%6+1);}
    }
    public static Unit unit(int id){
        if(id<FIRST||id>LAST)throw new IllegalArgumentException("unit");
        if(id>8){int index=id-9,x=index<6?4:34,local=index%6,y=75+5*(local/2);boolean west=local%2==0;
            return new Unit(id,new Pos(x+(west?4:19),y,49),new Pos(x+(west?6:17),y,48),new Pos(x+(west?10:13),y,56));}
        int y=id<=6?75:80,x=id%2==1?7:19;
        return new Unit(id,new Pos(x,y,69),new Pos(x+2,y,68),new Pos(x==7?10:20,y,77));
    }
    /** Only authored private rooms; corridors and public floors remain public. */
    public static int roomAt(double x,double y,double z){
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))return 0;
        for(int id=FIRST;id<=LAST;id++){
            Unit u=unit(id);int floor=u.bed.y();if(y<floor||y>=floor+4)continue;
            if(id<=8){boolean west=id%2==1;if(z>=67&&z<77&&x>=(west?5:16)&&x<(west?15:29))return id;}
            else{int index=id-9,base=index<6?4:34;boolean west=index%2==0;
                if(z>=44&&z<60&&x>=base+(west?1:15)&&x<base+(west?9:23))return id;
            }
        }return 0;
    }
    public static int now(){return Math.toIntExact(Math.floorDiv(System.currentTimeMillis(),60_000L));}
    public int home(UUID p){return s.get(p,"home");}
    public int due(UUID p){return s.get(p,"rent_due_minute");}
    public int debt(UUID p){return s.get(p,"housing_debt");}
    public int funds(){return s.global("housing_funds");}
    public UUID occupant(int unit){
        if(unit<FIRST||unit>LAST)return null;
        UUID occupant=null;
        for(UUID p:s.accountsWith("home"))if(home(p)==unit){
            if(occupant!=null)throw new IllegalStateException("Duplicate apartment allocation");
            occupant=p;
        }
        return occupant;
    }
    public boolean subsidy(UUID p){return home(p)==0&&s.get(p,"housing_used")==0&&PaperDomainAccess.level(e.xp(p))<=5;}
    public boolean overdue(UUID p,int now){int due=due(p);return due>0&&(long)now>=due+(long)GRACE;}
    public boolean access(UUID p,int unit,int now){return unit>=FIRST&&unit<=LAST&&home(p)==unit&&!overdue(p,now);}
    public int entry(UUID p){return PaperDomainAccess.housingEntry(debt(p));}
    public int renewal(){return PaperDomainAccess.housingRenewal();}
    public record Offer(UUID resident,int unit,int price,int balance,int funds){}
    public Offer quote(UUID p,int unit){
        synchronized(s){
            if(unit<FIRST||unit>LAST||home(p)!=0||occupant(unit)!=null)return null;
            int price=subsidy(p)?0:entry(p),balance=e.credits(p),funds=funds();
            if(balance<price||funds>Integer.MAX_VALUE-price)return null;
            return new Offer(p,unit,price,balance,funds);
        }
    }
    public boolean rent(UUID p,Offer q,int now)throws IOException{
        synchronized(s){
            if(q==null||now<=0||now>Integer.MAX_VALUE-PERIOD-GRACE||!q.equals(quote(p,q.unit)))return false;
            return s.transact(p,Map.of("home",0,"credits",q.balance,"housing_used",s.get(p,"housing_used"),"housing_debt",debt(p),"rent_due_minute",due(p)),
                Map.of("home",q.unit,"credits",q.balance-q.price,"housing_used",1,"housing_debt",0,"rent_due_minute",q.price==0?0:now+PERIOD),
                Map.of("housing_funds",q.funds),Map.of("housing_funds",q.funds+q.price));
        }
    }
    public boolean update(UUID p,int now)throws IOException{
        synchronized(s){
            if(now<=0||home(p)==0||due(p)!=0||PaperDomainAccess.level(e.xp(p))<=5)return false;
            return s.transact(p,Map.of("home",home(p),"rent_due_minute",0),Map.of("rent_due_minute",now),Map.of(),Map.of());
        }
    }
    public boolean canRenew(UUID p,int now){
        int due=due(p),fee=renewal();
        return now>0&&now<=Integer.MAX_VALUE-PERIOD-GRACE&&home(p)!=0&&due>0&&!overdue(p,now)&&(long)due-now<=GRACE&&e.credits(p)>=fee&&funds()<=Integer.MAX_VALUE-fee;
    }
    public boolean renew(UUID p,int expectedDue,int now)throws IOException{
        synchronized(s){
            if(due(p)!=expectedDue||!canRenew(p,now))return false;
            int balance=e.credits(p),funds=funds(),fee=renewal();
            return s.transact(p,Map.of("home",home(p),"rent_due_minute",expectedDue,"credits",balance),Map.of("rent_due_minute",Math.max(now,expectedDue)+PERIOD,"credits",balance-fee),
                Map.of("housing_funds",funds),Map.of("housing_funds",funds+fee));
        }
    }
    public boolean evict(UUID p,int now)throws IOException{
        synchronized(s){
            int h=home(p),d=due(p);
            if(h==0||!overdue(p,now))return false;
            return s.transact(p,Map.of("home",h,"rent_due_minute",d),Map.of("home",0,"rent_due_minute",0,"housing_debt",renewal(),"housing_used",1),Map.of(),Map.of());
        }
    }
    public Set<UUID> tenants(){return s.accountsWith("home");}
    public static List<String> resources(){
        List<String> keys=new ArrayList<>();
        for(var m:ResidentEconomy.Material.values()){keys.add(m.key);keys.add(m.bought());}
        keys.addAll(ResidentEconomy.EXTRA);return List.copyOf(keys);
    }
    public int carried(UUID p,String k){return s.get(p,k);}
    public int stored(UUID p,String k){return s.get(p,"stash_"+k);}
    public int used(UUID p){int total=0;for(String k:resources())total+=e.slots(stored(p,k));return total;}
    public record Transfer(UUID resident,int unit,String key,boolean deposit,int amount,int carried,int stored){}
    public Transfer transferQuote(UUID p,int unit,String k,boolean deposit,int now){
        synchronized(s){
            if(!access(p,unit,now)||!resources().contains(k))return null;
            int a=carried(p,k),b=stored(p,k),n=Math.min(64,deposit?a:b);
            if(n==0)return null;
            if(deposit){
                if(b>Integer.MAX_VALUE-n||used(p)-e.slots(b)+e.slots(b+n)>STASH_CAP)return null;
            }else{
                if(a>Integer.MAX_VALUE-n||e.used(p)-e.slots(a)+e.slots(a+n)>e.capacity(p))return null;
            }
            return new Transfer(p,unit,k,deposit,n,a,b);
        }
    }
    public boolean transfer(UUID p,Transfer q,int now)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(transferQuote(p,q.unit,q.key,q.deposit,now)))return false;
            int n=q.deposit?q.amount:-q.amount;String stash="stash_"+q.key;
            return s.transact(p,Map.of("home",q.unit,q.key,q.carried,stash,q.stored),Map.of(q.key,q.carried-n,stash,q.stored+n),Map.of(),Map.of());
        }
    }
}
