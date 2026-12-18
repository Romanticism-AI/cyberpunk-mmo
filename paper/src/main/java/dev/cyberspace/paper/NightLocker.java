package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Overnight vending of real player-owned packed rations. Traders can sell
 * owned lots, or approve a cook's consignment without paying in advance.
 * Offline participants are paid only on an atomic sale of an actual item. */
final class NightLocker {
    static final int[] TERMINAL={36,65,74},APPROACH={37,65,74};
    static final int CAP=8,LOT=2,PRICE=6,SELLER_PAY=5,COMMISSION=1,MAINTENANCE=PRICE-SELLER_PAY;
    private final ResidentStore s;private final ResidentEconomy e;
    NightLocker(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    record Deposit(UUID player,int day,int held,int stock,int serial,int mode){}
    record Return(UUID player,int day,int held,int lot,int stock,int serial,int mode,UUID broker){}
    record Broker(UUID player,UUID seller,int day,int serial,int lot){}
    record Sale(UUID buyer,UUID seller,UUID broker,int day,int serial,int lot,int stock,int balance,int sellerBalance,int brokerBalance,int held,int cash){}
    static boolean salesShift(int tick){return tick>=0&&(tick%24000>=23000||tick%24000<6000);}
    static boolean loadShift(int tick){return tick>=0&&tick%24000>=6000&&tick%24000<18000;}
    int stock(){return s.global("night_locker_stock");}
    int lot(UUID p){return s.get(p,"night_locker_lot");}
    int mode(UUID p){return s.get(p,"night_locker_mode");}
    private int serial(){return s.global("night_locker_serial");}
    private int held(UUID p){return s.get(p,Canteen.PACKED_KEY);}
    private UUID brokerFor(int serial){
        UUID found=null;
        for(UUID p:s.accountsWith("night_locker_broker_id"))if(s.get(p,"night_locker_broker_id")==serial){if(found!=null)return null;found=p;}
        return found;
    }
    private boolean validStock(){
        int total=0;Set<Integer> serials=new HashSet<>(),brokered=new HashSet<>();
        for(UUID seller:s.accountsWith("night_locker_lot")){
            int n=lot(seller),serial=s.get(seller,"night_locker_id"),mode=mode(seller);
            if(n>LOT||serial==0||serial>serial()||!serials.add(serial)||mode>2)return false;
            if(mode==2){UUID broker=brokerFor(serial);if(broker==null||broker.equals(seller))return false;brokered.add(serial);}
            total+=n;if(total>CAP)return false;
        }
        for(UUID p:s.accountsWith("night_locker_broker_id"))if(!brokered.contains(s.get(p,"night_locker_broker_id")))return false;
        return total==stock();
    }
    Deposit deposit(UUID p,int tick){
        synchronized(s){
            var career=e.career(p);
            if(!loadShift(tick)||!validStock()||e.intro(p)!=ResidentEconomy.CLAIMED||career!=ResidentEconomy.Career.TRADER&&career!=ResidentEconomy.Career.COOK||
                held(p)<LOT||lot(p)!=0||stock()>CAP-LOT||serial()==Integer.MAX_VALUE||s.get(p,"night_locker_day")>tick/24000)return null;
            return new Deposit(p,tick/24000,held(p),stock(),serial(),career==ResidentEconomy.Career.COOK?1:0);
        }
    }
    boolean load(UUID p,Deposit q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(deposit(p,tick)))return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(Canteen.PACKED_KEY,-LOT),before,after))return false;
            before.put("night_locker_lot",0);
            after.putAll(Map.of("night_locker_lot",LOT,"night_locker_day",q.day+1,"night_locker_id",q.serial+1,"night_locker_mode",q.mode));
            return s.transact(p,before,after,Map.of("night_locker_stock",q.stock,"night_locker_serial",q.serial),
                Map.of("night_locker_stock",q.stock+LOT,"night_locker_serial",q.serial+1));
        }
    }
    Broker brokerQuote(UUID p,int tick){
        synchronized(s){
            if(!loadShift(tick)||!validStock()||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.TRADER||
                s.get(p,"night_locker_broker_id")!=0||s.get(p,"night_locker_broker_day")>tick/24000||e.credits(p)>Integer.MAX_VALUE-LOT*COMMISSION)return null;
            UUID seller=s.accountsWith("night_locker_lot").stream().filter(id->!id.equals(p)&&mode(id)==1&&e.credits(id)<=Integer.MAX_VALUE-LOT*SELLER_PAY)
                .min(Comparator.comparingInt(id->s.get(id,"night_locker_id"))).orElse(null);
            return seller==null?null:new Broker(p,seller,tick/24000,s.get(seller,"night_locker_id"),lot(seller));
        }
    }
    boolean broker(UUID p,Broker q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(brokerQuote(p,tick)))return false;
            return s.transactPair(p,Map.of("night_locker_broker_id",0),Map.of("night_locker_broker_id",q.serial,"night_locker_broker_day",q.day+1),
                q.seller,Map.of("night_locker_mode",1,"night_locker_id",q.serial,"night_locker_lot",q.lot),Map.of("night_locker_mode",2),Map.of(),Map.of());
        }
    }
    Return reclaim(UUID p,int tick){
        synchronized(s){
            int n=lot(p);
            if(!loadShift(tick)||!validStock()||n==0||e.intro(p)!=ResidentEconomy.CLAIMED||!e.fitsExtra(p,Canteen.PACKED_KEY,n))return null;
            int serial=s.get(p,"night_locker_id"),mode=mode(p);
            return new Return(p,tick/24000,held(p),n,stock(),serial,mode,mode==2?brokerFor(serial):null);
        }
    }
    boolean withdraw(UUID p,Return q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(reclaim(p,tick)))return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(Canteen.PACKED_KEY,q.lot),before,after))return false;
            before.putAll(Map.of("night_locker_lot",q.lot,"night_locker_id",q.serial,"night_locker_mode",q.mode));
            after.putAll(Map.of("night_locker_lot",0,"night_locker_id",0,"night_locker_mode",0));
            Map<String,Integer> wb=Map.of("night_locker_stock",q.stock),wa=Map.of("night_locker_stock",q.stock-q.lot);
            if(q.broker!=null)return s.transactPair(p,before,after,q.broker,Map.of("night_locker_broker_id",q.serial),Map.of("night_locker_broker_id",0),wb,wa);
            return s.transact(p,before,after,wb,wa);
        }
    }
    private boolean sellable(UUID owner,UUID buyer,int cash){
        if(owner.equals(buyer)||mode(owner)==1||e.credits(owner)>Integer.MAX_VALUE-SELLER_PAY)return false;
        if(mode(owner)==0)return cash<=Integer.MAX_VALUE-MAINTENANCE-PizzaKitchen.cashHeadroom(s);
        UUID broker=brokerFor(s.get(owner,"night_locker_id"));
        return broker!=null&&!broker.equals(buyer)&&e.credits(broker)<=Integer.MAX_VALUE-COMMISSION;
    }
    Sale quote(UUID p,int tick){
        synchronized(s){
            int cash=s.global("food_cash");
            if(!salesShift(tick)||!validStock()||stock()==0||e.intro(p)!=ResidentEconomy.CLAIMED||e.credits(p)<PRICE||
                held(p)>=Canteen.PACKED_LIMIT||!e.fitsExtra(p,Canteen.PACKED_KEY,1))return null;
            UUID seller=s.accountsWith("night_locker_lot").stream().filter(id->sellable(id,p,cash))
                .min(Comparator.comparingInt(id->s.get(id,"night_locker_id"))).orElse(null);
            if(seller==null)return null;
            int serial=s.get(seller,"night_locker_id");UUID broker=mode(seller)==2?brokerFor(serial):null;
            return new Sale(p,seller,broker,tick/24000,serial,lot(seller),stock(),e.credits(p),e.credits(seller),broker==null?0:e.credits(broker),held(p),cash);
        }
    }
    boolean buy(UUID p,Sale q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;
            Map<String,Integer> before=new HashMap<>(Map.of("credits",q.balance)),after=new HashMap<>(Map.of("credits",q.balance-PRICE));
            if(!e.extraExchange(p,Map.of(Canteen.PACKED_KEY,1),before,after))return false;
            int mode=mode(q.seller);
            Map<String,Integer> sb=Map.of("credits",q.sellerBalance,"night_locker_lot",q.lot,"night_locker_id",q.serial,"night_locker_mode",mode);
            Map<String,Integer> sa=Map.of("credits",q.sellerBalance+SELLER_PAY,"night_locker_lot",q.lot-1,"night_locker_id",q.lot==1?0:q.serial,"night_locker_mode",q.lot==1?0:mode);
            Map<String,Integer> wb=Map.of("night_locker_stock",q.stock,"food_cash",q.cash),wa=Map.of("night_locker_stock",q.stock-1,"food_cash",q.cash+(q.broker==null?MAINTENANCE:0));
            if(q.broker==null)return s.transactPair(p,before,after,q.seller,sb,sa,wb,wa);
            return s.transactGroup(Map.of(p,before,q.seller,sb,q.broker,Map.of("credits",q.brokerBalance,"night_locker_broker_id",q.serial)),
                Map.of(p,after,q.seller,sa,q.broker,Map.of("credits",q.brokerBalance+COMMISSION,"night_locker_broker_id",q.lot==1?0:q.serial)),wb,wa);
        }
    }
    int ready(){
        int n=0;for(UUID p:s.accountsWith("night_locker_lot"))if(mode(p)!=1)n+=lot(p);return n;
    }
    String status(int tick){return ready()+" listas · "+stock()+"/"+CAP+" depositadas · "+(salesShift(tick)?"Venta 23–06":loadShift(tick)?"Carga, revisión y retirada 06–18":"Cerrado hasta las 23");}
}
