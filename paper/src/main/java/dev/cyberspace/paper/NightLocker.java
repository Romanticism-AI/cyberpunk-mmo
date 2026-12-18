package dev.cyberspace.paper;
import java.io.IOException;
import java.util.*;

/** Overnight vending of real player-owned packed rations. FIFO consignments
 * remain in the ledger, including offline sellers. The buyer pays the owner
 * and one maintenance credit in a single durable two-account transaction. */
final class NightLocker {
    static final int[] TERMINAL={36,65,74},APPROACH={37,65,74};
    static final int CAP=8,LOT=2,PRICE=7,SELLER_PAY=6,MAINTENANCE=PRICE-SELLER_PAY;
    private final ResidentStore s;private final ResidentEconomy e;
    NightLocker(ResidentStore s,ResidentEconomy e){this.s=s;this.e=e;}
    record Deposit(UUID player,int day,int held,int stock,int serial){}
    record Return(UUID player,int day,int held,int lot,int stock,int serial){}
    record Sale(UUID buyer,UUID seller,int day,int serial,int lot,int stock,int balance,int sellerBalance,int held,int cash){}
    static boolean salesShift(int tick){return tick>=0&&(tick%24000>=23000||tick%24000<6000);}
    static boolean loadShift(int tick){return tick>=0&&tick%24000>=6000&&tick%24000<18000;}
    int stock(){return s.global("night_locker_stock");}
    int lot(UUID p){return s.get(p,"night_locker_lot");}
    private int serial(){return s.global("night_locker_serial");}
    private int held(UUID p){return s.get(p,Canteen.PACKED_KEY);}
    private boolean validStock(){
        int total=0;Set<Integer> serials=new HashSet<>();
        for(UUID seller:s.accountsWith("night_locker_lot")){
            int n=lot(seller),serial=s.get(seller,"night_locker_id");
            if(n>LOT||serial==0||serial>serial()||!serials.add(serial))return false;
            total+=n;if(total>CAP)return false;
        }
        return total==stock();
    }
    Deposit deposit(UUID p,int tick){
        synchronized(s){
            if(!loadShift(tick)||!validStock()||e.intro(p)!=ResidentEconomy.CLAIMED||e.career(p)!=ResidentEconomy.Career.TRADER||
                held(p)<LOT||lot(p)!=0||stock()>CAP-LOT||serial()==Integer.MAX_VALUE||s.get(p,"night_locker_day")>tick/24000)return null;
            return new Deposit(p,tick/24000,held(p),stock(),serial());
        }
    }
    boolean load(UUID p,Deposit q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(deposit(p,tick)))return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(Canteen.PACKED_KEY,-LOT),before,after))return false;
            before.put("night_locker_lot",0);
            after.putAll(Map.of("night_locker_lot",LOT,"night_locker_day",q.day+1,"night_locker_id",q.serial+1));
            return s.transact(p,before,after,Map.of("night_locker_stock",q.stock,"night_locker_serial",q.serial),
                Map.of("night_locker_stock",q.stock+LOT,"night_locker_serial",q.serial+1));
        }
    }
    Return reclaim(UUID p,int tick){
        synchronized(s){
            int n=lot(p);
            if(!loadShift(tick)||!validStock()||n==0||e.intro(p)!=ResidentEconomy.CLAIMED||!e.fitsExtra(p,Canteen.PACKED_KEY,n))return null;
            return new Return(p,tick/24000,held(p),n,stock(),s.get(p,"night_locker_id"));
        }
    }
    boolean withdraw(UUID p,Return q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(reclaim(p,tick)))return false;
            Map<String,Integer> before=new HashMap<>(),after=new HashMap<>();
            if(!e.extraExchange(p,Map.of(Canteen.PACKED_KEY,q.lot),before,after))return false;
            before.putAll(Map.of("night_locker_lot",q.lot,"night_locker_id",q.serial));
            after.putAll(Map.of("night_locker_lot",0,"night_locker_id",0));
            return s.transact(p,before,after,Map.of("night_locker_stock",q.stock),Map.of("night_locker_stock",q.stock-q.lot));
        }
    }
    Sale quote(UUID p,int tick){
        synchronized(s){
            int cash=s.global("food_cash");
            if(!salesShift(tick)||!validStock()||stock()==0||e.intro(p)!=ResidentEconomy.CLAIMED||e.credits(p)<PRICE||
                held(p)>=Canteen.PACKED_LIMIT||!e.fitsExtra(p,Canteen.PACKED_KEY,1)||cash>Integer.MAX_VALUE-MAINTENANCE-PizzaKitchen.cashHeadroom(s))return null;
            UUID seller=s.accountsWith("night_locker_lot").stream().filter(id->!id.equals(p)&&e.credits(id)<=Integer.MAX_VALUE-SELLER_PAY)
                .min(Comparator.comparingInt(id->s.get(id,"night_locker_id"))).orElse(null);
            if(seller==null)return null;
            return new Sale(p,seller,tick/24000,s.get(seller,"night_locker_id"),lot(seller),stock(),e.credits(p),e.credits(seller),held(p),cash);
        }
    }
    boolean buy(UUID p,Sale q,int tick)throws IOException{
        synchronized(s){
            if(q==null||!q.equals(quote(p,tick)))return false;
            Map<String,Integer> before=new HashMap<>(Map.of("credits",q.balance)),after=new HashMap<>(Map.of("credits",q.balance-PRICE));
            if(!e.extraExchange(p,Map.of(Canteen.PACKED_KEY,1),before,after))return false;
            return s.transactPair(p,before,after,q.seller,
                Map.of("credits",q.sellerBalance,"night_locker_lot",q.lot,"night_locker_id",q.serial),
                Map.of("credits",q.sellerBalance+SELLER_PAY,"night_locker_lot",q.lot-1,"night_locker_id",q.lot==1?0:q.serial),
                Map.of("night_locker_stock",q.stock,"food_cash",q.cash),Map.of("night_locker_stock",q.stock-1,"food_cash",q.cash+MAINTENANCE));
        }
    }
    String status(int tick){return stock()+"/"+CAP+" raciones reales · "+(salesShift(tick)?"Venta nocturna 23–06":loadShift(tick)?"Carga y retirada 06–18":"Cerrado hasta las 23");}
}
