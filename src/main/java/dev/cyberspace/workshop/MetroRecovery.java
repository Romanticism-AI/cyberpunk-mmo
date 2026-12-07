package dev.cyberspace.workshop;

import java.util.List;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Regional T2 resources have real finite stock and paid outside lots; no automatic timer refill. */
final class MetroRecovery {
    static final int CAPACITY=12,INITIAL=8,COMMERCIAL_RESERVE=200,DAILY_MAX=12;
    record Node(BlockPos pos,boolean electronic,int importPrice,int cooldown){}
    static final List<Node> NODES=List.of(
        new Node(new BlockPos(38,65,422),false,4,1800),new Node(new BlockPos(102,65,422),false,4,1800),
        new Node(new BlockPos(-218,65,346),false,4,1800),
        new Node(new BlockPos(294,65,-154),true,8,3600),new Node(new BlockPos(358,65,-154),true,8,3600),
        new Node(new BlockPos(486,65,38),true,8,3600));
    private final int[] stock=new int[NODES.size()];
    private final long[] ready=new long[NODES.size()];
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
    // Up to two units per node and active day, starting from rotating next priority.
    int replenish(int treasury){
        int room=Math.max(0,treasury-COMMERCIAL_RESERVE),cost=0,units=0;int[] per=new int[stock.length];
        int start=cursor;
        for(int pass=0;pass<2;pass++)for(int off=0;off<stock.length;off++){
            int i=(start+off)%stock.length;var n=NODES.get(i);
            if(units>=DAILY_MAX||stock[i]>=CAPACITY||per[i]>=2||room-cost<n.importPrice)continue;
            stock[i]++;per[i]++;units++;cost+=n.importPrice;
        }
        cursor=(start+1)%stock.length;return cost;
    }
    String state(BlockPos pos,long now){
        int i=index(pos);if(i<0)return "";
        if(stock[i]==0)return "sin mercancía; espera entrega pagada";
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
        var t=new CompoundTag();t.putIntArray("Stock",stock);t.putLongArray("Ready",ready);t.putInt("Cursor",cursor);return t;
    }
    void load(CompoundTag t,long now){
        var s=t.getIntArray("Stock");var r=t.getLongArray("Ready");int c=t.getInt("Cursor");
        if(s.length!=stock.length||r.length!=ready.length||c<0||c>=stock.length)throw new IllegalStateException("Invalid regional recovery registry");
        for(int i=0;i<s.length;i++)if(s[i]<0||s[i]>CAPACITY||r[i]<0||r[i]>now+NODES.get(i).cooldown)throw new IllegalStateException("Invalid regional recovery stock");
        System.arraycopy(s,0,stock,0,s.length);System.arraycopy(r,0,ready,0,r.length);cursor=c;
    }
}
