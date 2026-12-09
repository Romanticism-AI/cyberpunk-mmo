package dev.cyberspace.workshop;

import java.util.List;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Regional T2 stock is imported into a finite warehouse, transported and only then made extractable. */
final class MetroRecovery {
    static final int CAPACITY=12,INITIAL=8,COMMERCIAL_RESERVE=200,DAILY_MAX=12,DAILY_COST=120;
    static final long CUSTODY=2L*WorkshopLedger.DAY;
    record Node(BlockPos pos,boolean electronic,int importPrice,int cooldown){}
    static final List<Node> NODES=List.of(
        new Node(new BlockPos(38,65,422),false,4,1800),new Node(new BlockPos(102,65,422),false,4,1800),
        new Node(new BlockPos(-218,65,346),false,4,1800),
        new Node(new BlockPos(294,65,-154),true,8,3600),new Node(new BlockPos(358,65,-154),true,8,3600),
        new Node(new BlockPos(486,65,38),true,8,3600));
    static BlockPos p(int x,int z){return new BlockPos(x,65,z);}
    static final BlockPos ORIGIN=p(480,104),WEST_SCALE=p(-160,168),EAST_SCALE=p(416,232);
    enum Route {
        SUMP("sumidero","Sumidero",2,-1,4,36,p(-288,340),WEST_SCALE),
        WASTE("escorias","Vertedero",0,1,3,28,p(32,424),EAST_SCALE),
        CORP("corporativo","Cordón Corporativo",3,4,3,30,p(352,-100),EAST_SCALE),
        DOCK("puerto","Puerto Seco",5,-1,4,12,p(480,48),null);
        final String key,label;final int a,b,max,base;final BlockPos dest,scale;
        Route(String key,String label,int a,int b,int max,int base,BlockPos dest,BlockPos scale){this.key=key;this.label=label;this.a=a;this.b=b;this.max=max;this.base=base;this.dest=dest;this.scale=scale;}
        int wage(int quantity){return base+2*quantity;}
        int cost(int a,int b){return NODES.get(this.a).importPrice*a+(this.b<0?0:NODES.get(this.b).importPrice*b)+wage(a+b);}
    }
    record Shipment(int a,int b,UUID owner,boolean checked,long deadline){int quantity(){return a+b;}}
    private final int[] stock=new int[NODES.size()];
    private final long[] ready=new long[NODES.size()];
    private final Shipment[] shipments=new Shipment[Route.values().length];
    private int cursor;
    MetroRecovery(){Arrays.fill(stock,INITIAL);}
    private static int index(BlockPos pos){for(int i=0;i<NODES.size();i++)if(NODES.get(i).pos.equals(pos))return i;return -1;}
    static boolean isNode(BlockPos pos,boolean electronic){int i=index(pos);return i>=0&&NODES.get(i).electronic==electronic;}
    int stock(BlockPos pos){int i=index(pos);return i<0?0:stock[i];}
    int available(BlockPos pos,long now){int i=index(pos);return i<0||now<ready[i]?0:stock[i];}
    boolean take(BlockPos pos,int quantity,long now){
        int i=index(pos);if(i<0||quantity<1||quantity>3||available(pos,now)<quantity)return false;
        stock[i]-=quantity;ready[i]=now+NODES.get(i).cooldown;return true;
    }
    Shipment shipment(Route r){return shipments[r.ordinal()];}
    Route custody(UUID id){if(id!=null)for(var r:Route.values()){var s=shipment(r);if(s!=null&&id.equals(s.owner))return r;}return null;}
    boolean carrying(UUID id){return custody(id)!=null;}
    int escrow(){int n=0;for(var r:Route.values()){var s=shipment(r);if(s!=null)n+=r.wage(s.quantity());}return n;}
    int pending(){return Arrays.stream(shipments).filter(s->s!=null).mapToInt(Shipment::quantity).sum();}
    /** Cost includes the entire wage escrow. At most one shipment per destination; no invisible restock. */
    int replenish(int treasury){
        int room=Math.min(DAILY_COST,Math.max(0,treasury-COMMERCIAL_RESERVE)),cost=0,units=0;
        var routes=Route.values();int start=cursor;
        for(int offset=0;offset<routes.length;offset++){
            var r=routes[(start+offset)%routes.length];if(shipment(r)!=null)continue;
            // Only order a meaningful lot when stock is genuinely missing.
            int a=Math.min(r.max,CAPACITY-stock[r.a]),b=r.b<0?0:Math.min(r.max,CAPACITY-stock[r.b]);
            while(a+b>4||a+b>DAILY_MAX-units||a+b>=2&&r.cost(a,b)>room-cost){if(a+b==0)break;if(a>=b&&a>0)a--;else b--;}
            if(a+b<2||r.cost(a,b)>room-cost)continue;
            shipments[r.ordinal()]=new Shipment(a,b,null,false,0);units+=a+b;cost+=r.cost(a,b);
        }
        cursor=(start+1)%routes.length;return cost;
    }
    boolean pickup(Route r,UUID id,long now){
        if(r==null||id==null||carrying(id))return false;var s=shipment(r);
        if(s==null||s.owner!=null)return false;
        shipments[r.ordinal()]=new Shipment(s.a,s.b,id,r.scale==null,now+CUSTODY);return true;
    }
    boolean inspect(Route r,UUID id,long now){
        if(r==null||r.scale==null||custody(id)!=r)return false;var s=shipment(r);
        if(s.checked||now>=s.deadline)return false;
        shipments[r.ordinal()]=new Shipment(s.a,s.b,id,true,s.deadline);return true;
    }
    int deliveryPay(Route r,UUID id,long now){
        if(r==null||custody(id)!=r)return 0;var s=shipment(r);
        if(!s.checked||now>=s.deadline||stock[r.a]+s.a>CAPACITY||r.b>=0&&stock[r.b]+s.b>CAPACITY)return 0;
        return r.wage(s.quantity());
    }
    boolean deliver(Route r,UUID id,long now){
        if(deliveryPay(r,id,now)==0)return false;var s=shipment(r);
        stock[r.a]+=s.a;if(r.b>=0)stock[r.b]+=s.b;shipments[r.ordinal()]=null;return true;
    }
    /** A stolen unit is removed from the same paid, unclaimed bonded consignment. */
    int restitutionRoom(){var s=shipment(Route.DOCK);return Math.max(0,CAPACITY-stock[Route.DOCK.a]-(s==null?0:s.a));}
    boolean restitute(int n){if(n<1||n>restitutionRoom())return false;stock[Route.DOCK.a]+=n;return true;}
    boolean raidBonded(){
        var r=Route.DOCK;var s=shipment(r);if(s==null||s.owner!=null||s.a<=2)return false;
        shipments[r.ordinal()]=new Shipment(s.a-1,0,null,false,0);return true;
    }
    boolean release(UUID id){
        var r=custody(id);if(r==null)return false;var s=shipment(r);
        shipments[r.ordinal()]=new Shipment(s.a,s.b,null,false,0);return true;
    }
    boolean expire(long now){
        boolean changed=false;for(var r:Route.values()){var s=shipment(r);if(s!=null&&s.owner!=null&&now>=s.deadline)changed|=release(s.owner);}return changed;
    }
    String state(BlockPos pos,long now){
        int i=index(pos);if(i<0)return "";
        if(stock[i]==0)return "sin mercancía; depende del reparto de Puerto Seco";
        return now<ready[i]?"clasificación pendiente "+((ready[i]-now+19)/20)+" s":"disponible";
    }
    void step(ServerLevel level,long now){
        for(int i=0;i<NODES.size();i++){
            var n=NODES.get(i);if(!level.hasChunkAt(n.pos))continue;var state=level.getBlockState(n.pos);
            var block=n.electronic?WorkshopContent.ELECTRONICS_NODE.get():WorkshopContent.SCRAP_NODE.get();
            if(!state.is(block))continue;
            boolean depleted=stock[i]==0||now<ready[i];
            if(state.getValue(RecoveryNodeBlock.DEPLETED)!=depleted)level.setBlockAndUpdate(n.pos,state.setValue(RecoveryNodeBlock.DEPLETED,depleted));
        }
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putIntArray("Stock",stock);t.putLongArray("Ready",ready);t.putInt("Cursor",cursor);
        var list=new CompoundTag();for(var r:Route.values()){var s=shipment(r);if(s==null)continue;var row=new CompoundTag();row.putInt("A",s.a);row.putInt("B",s.b);if(s.owner!=null)row.putUUID("Owner",s.owner);row.putBoolean("Checked",s.checked);row.putLong("Deadline",s.deadline);list.put(r.name(),row);}
        t.put("Shipments",list);return t;
    }
    void load(CompoundTag t,long now){
        var s=t.getIntArray("Stock");var readyTimes=t.getLongArray("Ready");int c=t.getInt("Cursor");
        if(s.length!=stock.length||readyTimes.length!=ready.length||c<0||c>=NODES.size())throw new IllegalStateException("Invalid regional recovery registry");
        for(int i=0;i<s.length;i++)if(s[i]<0||s[i]>CAPACITY||readyTimes[i]<0||readyTimes[i]>now+NODES.get(i).cooldown)throw new IllegalStateException("Invalid regional recovery stock");
        System.arraycopy(s,0,stock,0,s.length);System.arraycopy(readyTimes,0,ready,0,ready.length);cursor=c%Route.values().length;Arrays.fill(shipments,null);
        var rows=t.getCompound("Shipments");var owners=new java.util.HashSet<UUID>();
        for(String key:rows.getAllKeys()){
            var r=Route.valueOf(key);var row=rows.getCompound(key);var owner=row.hasUUID("Owner")?row.getUUID("Owner"):null;
            var x=new Shipment(row.getInt("A"),row.getInt("B"),owner,row.getBoolean("Checked"),row.getLong("Deadline"));
            if(x.a<0||x.a>r.max||x.b<0||x.b>r.max||x.quantity()<2||x.quantity()>6||r.b<0&&x.b!=0||stock[r.a]+x.a>CAPACITY||r.b>=0&&stock[r.b]+x.b>CAPACITY||owner==null&&(x.checked||x.deadline!=0)||owner!=null&&(!owners.add(owner)||x.deadline<=0||x.deadline>now+CUSTODY||r.scale==null&&!x.checked))throw new IllegalStateException("Invalid regional freight");
            shipments[r.ordinal()]=x;
        }
        expire(now);
    }
}
