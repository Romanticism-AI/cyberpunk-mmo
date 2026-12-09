package dev.cyberspace.workshop;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** Finite T1 deposits. Unlike the historic starter nodes, these have explicit material sources. */
final class MetroResidues {
    static final int CAP=6, INITIAL=4, DAILY_COST=24, DAILY_UNITS=8, RESERVE=240;
    enum Source { CONTRACTOR, FOUNDRY, PUMP }
    record Node(BlockPos pos, boolean electronic, Source source) {
        int cooldown(){return electronic?3600:1800;}
        int price(){return electronic?4:2;}
    }
    private static Node n(int x,int z,boolean e,Source source){return new Node(MetroDistrict.p(x,z),e,source);}
    static final List<Node> NODES=List.of(
        n(-282,358,false,Source.CONTRACTOR),n(-346,102,false,Source.CONTRACTOR),
        n(-350,90,false,Source.CONTRACTOR),n(-346,90,false,Source.CONTRACTOR),
        n(-282,346,false,Source.CONTRACTOR),n(38,410,false,Source.CONTRACTOR),
        n(486,26,true,Source.CONTRACTOR),n(422,38,true,Source.CONTRACTOR),
        n(422,26,true,Source.CONTRACTOR),n(-218,358,true,Source.CONTRACTOR),
        n(294,-166,true,Source.CONTRACTOR),n(358,-166,true,Source.CONTRACTOR),
        n(358,282,false,Source.FOUNDRY),n(294,282,false,Source.FOUNDRY),
        n(358,294,true,Source.FOUNDRY),n(350,282,true,Source.FOUNDRY),
        n(38,-154,false,Source.PUMP),n(38,-166,true,Source.PUMP));
    private final int[] stock=new int[NODES.size()];
    private final long[] ready=new long[NODES.size()];
    private int cursor,foundryScrapRemainder,foundryElectronicsRemainder,pumpRemainder;
    MetroResidues(){Arrays.fill(stock,INITIAL);}
    private static int index(BlockPos p){for(int i=0;i<NODES.size();i++)if(NODES.get(i).pos.equals(p))return i;return -1;}
    static boolean isNode(BlockPos p,boolean electronic){int i=index(p);return i>=0&&NODES.get(i).electronic==electronic;}
    int stock(BlockPos p){int i=index(p);return i<0?0:stock[i];}
    int available(BlockPos p,long now){int i=index(p);return i<0||now<ready[i]?0:stock[i];}
    boolean take(BlockPos p,int q,long now){
        int i=index(p);if(i<0||q<1||q>3||available(p,now)<q)return false;
        stock[i]-=q;ready[i]=now+NODES.get(i).cooldown();return true;
    }
    /** Purchased low-grade demolition consignments, abstract external supply, not a simulated truck. */
    int procure(int treasury){
        int room=Math.min(DAILY_COST,Math.max(0,treasury-RESERVE)),spent=0,units=0;
        int start=cursor;
        for(int k=0;k<NODES.size()&&units<DAILY_UNITS;k++){
            int i=(start+k)%NODES.size();var n=NODES.get(i);
            if(n.source!=Source.CONTRACTOR||stock[i]>=INITIAL||n.price()>room-spent)continue;
            stock[i]++;spent+=n.price();units++;
        }
        cursor=(start+1)%NODES.size();return spent;
    }
    private void deposit(Source source,boolean electronic){
        int target=-1;
        for(int i=0;i<NODES.size();i++)if(NODES.get(i).source==source&&NODES.get(i).electronic==electronic&&stock[i]<CAP&&(target<0||stock[i]<stock[target]))target=i;
        if(target>=0)stock[target]++;
        // When full, unusable residue is discarded. It never accumulates as hidden credit.
    }
    /** Offcuts arise only after a kit was successfully manufactured, not on job acceptance. */
    void manufactured(int kits){
        if(kits<1||kits>2)throw new IllegalArgumentException("Invalid foundry output");
        foundryScrapRemainder+=kits;foundryElectronicsRemainder+=kits;
        while(foundryScrapRemainder>=2){foundryScrapRemainder-=2;deposit(Source.FOUNDRY,false);}
        while(foundryElectronicsRemainder>=4){foundryElectronicsRemainder-=4;deposit(Source.FOUNDRY,true);}
    }
    /** A consumed pump repair kit leaves damaged metal; every fourth repair also leaves a circuit. */
    void repaired(){deposit(Source.PUMP,false);if(++pumpRemainder==4){pumpRemainder=0;deposit(Source.PUMP,true);}}
    int raidStock(MetroCrime.Site site){
        var pos=raidNode(site);return pos==null?0:stock(pos);
    }
    private static BlockPos raidNode(MetroCrime.Site site){
        return switch(site){case SUMIDERO->MetroDistrict.p(-282,358);case PUERTO->MetroDistrict.p(486,26);case CALDERAS->null;};
    }
    int restitutionRoom(MetroCrime.Site site){var p=raidNode(site);return p==null?0:CAP-stock(p);}
    boolean restitute(MetroCrime.Site site,int n){if(n<1||n>restitutionRoom(site))return false;stock[index(raidNode(site))]+=n;return true;}
    boolean raid(MetroCrime.Site site,int quantity){
        var pos=raidNode(site);int i=pos==null?-1:index(pos);
        if(i<0||quantity<1||stock[i]<quantity)return false;
        stock[i]-=quantity;return true;
    }
    void step(ServerLevel level,long now){
        for(int i=0;i<NODES.size();i++){
            var n=NODES.get(i);if(!level.hasChunkAt(n.pos))continue;
            var state=level.getBlockState(n.pos);
            var block=n.electronic?WorkshopContent.ELECTRONICS_NODE.get():WorkshopContent.SCRAP_NODE.get();
            if(!state.is(block))continue;
            boolean depleted=stock[i]==0||now<ready[i];
            if(state.getValue(RecoveryNodeBlock.DEPLETED)!=depleted)level.setBlockAndUpdate(n.pos,state.setValue(RecoveryNodeBlock.DEPLETED,depleted));
        }
    }
    String status(BlockPos p,long now){
        int i=index(p);if(i<0)return "";
        var source=switch(NODES.get(i).source){case CONTRACTOR->"lotes de demolición comprados";case FOUNDRY->"residuos de fabricación";case PUMP->"residuos de mantenimiento";};
        return stock[i]+"/"+CAP+" u. · "+source+(now<ready[i]?" · clasificación pendiente":"");
    }
    CompoundTag save(){
        var t=new CompoundTag();t.putIntArray("Stock",stock);t.putLongArray("Ready",ready);t.putInt("Cursor",cursor);
        t.putInt("FoundryCH",foundryScrapRemainder);t.putInt("FoundryEL",foundryElectronicsRemainder);t.putInt("Pump",pumpRemainder);return t;
    }
    void load(CompoundTag t,long now){
        var s=t.getIntArray("Stock");var times=t.getLongArray("Ready");
        int c=t.getInt("Cursor"),ch=t.getInt("FoundryCH"),el=t.getInt("FoundryEL"),pump=t.getInt("Pump");
        if(s.length!=stock.length||times.length!=ready.length||c<0||c>=NODES.size()||ch<0||ch>=2||el<0||el>=4||pump<0||pump>=4)throw new IllegalStateException("Invalid metropolitan T1 registry");
        for(int i=0;i<s.length;i++)if(s[i]<0||s[i]>CAP||times[i]<0||times[i]>now+NODES.get(i).cooldown())throw new IllegalStateException("Invalid metropolitan T1 stock");
        System.arraycopy(s,0,stock,0,s.length);System.arraycopy(times,0,ready,0,times.length);
        cursor=c;foundryScrapRemainder=ch;foundryElectronicsRemainder=el;pumpRemainder=pump;
    }
}
