package dev.cyberspace.workshop;

import com.google.gson.Gson;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Physical desk, private session and server-authoritative revalidation. */
public final class FixerNet {
    private FixerNet(){}
    private static final Gson GSON=new Gson();
    private record Session(String token,long seen,WorkerNpc.Role role){}
    private static final WeakHashMap<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> last=new WeakHashMap<>(),lastPoll=new WeakHashMap<>();
    public record Row(String id,String key,String title,String detail,String button,boolean enabled){
        boolean valid(){return FixerDesk.action(id)&&key!=null&&key.length()<=96&&title!=null&&title.length()<=96&&detail!=null&&detail.length()<=300&&button!=null&&button.length()<=32;}
    }
    public record View(boolean accessible,int credits,List<Row> rows,String desk){
        View(boolean accessible,int credits,List<Row> rows){this(accessible,credits,rows,"MARA");}
        public static View decode(String json){
            if(json==null||json.length()>15000)throw new IllegalArgumentException("Fixer view size");
            var v=GSON.fromJson(json,View.class);
            if(v==null||v.desk==null||!java.util.Set.of("MARA","NELA","TARO","IVO","VERA","S02").contains(v.desk)||v.credits<0||v.rows==null||v.rows.size()>24||v.rows.stream().anyMatch(r->r==null||!r.valid())||v.rows.stream().map(Row::id).distinct().count()!=v.rows.size())throw new IllegalArgumentException("Invalid fixer view");
            return v;
        }
    }
    private static ResourceLocation key(String id){return ResourceLocation.fromNamespaceAndPath("cyberspace",id);}
    public record Request(String id,String key,String token) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(FixerNet.key("fixer_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::id,ByteBufCodecs.STRING_UTF8,Request::key,ByteBufCodecs.STRING_UTF8,Request::token,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
        boolean valid(){return id!=null&&key!=null&&token!=null&&key.length()<=96&&token.length()<=36&&id.length()<=32&&(id.equals("refresh")||id.equals("close")?key.isEmpty():FixerDesk.action(id));}
    }
    public record Snapshot(String json,String token,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(FixerNet.key("fixer_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::json,ByteBufCodecs.STRING_UTF8,Snapshot::token,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private static boolean accessible(ServerPlayer p,WorkerNpc.Role role){
        if(role==null)return SalvageService.accessible(p);
        if(role==WorkerNpc.Role.TARO)return MechanicService.accessible(p,WorkshopLedger.get(p.serverLevel()));
        if(role!=WorkerNpc.Role.MARA&&role!=WorkerNpc.Role.NELA&&role!=WorkerNpc.Role.IVO&&role!=WorkerNpc.Role.VERA)return false;
        var level=p.serverLevel();var l=WorkshopLedger.get(level);
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator()||!l.mapBound()||!WorkerCycle.serviceOpen(level,l,role))return false;
        var worker=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(role);
        var g=WorkerCycle.Layout.district();var station=switch(role){case MARA->g.fixer();case NELA->g.merchant();case IVO->g.food();case VERA->g.reception();default->g.origin();};
        return worker!=null&&p.distanceToSqr(worker)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(station))<=16&&p.hasLineOfSight(worker);
    }
    private static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    static boolean openSalvage(ServerPlayer p){return open(p,null);}
    static boolean open(ServerPlayer p){return open(p,WorkerNpc.Role.MARA);}
    static boolean open(ServerPlayer p,WorkerNpc.Role role){
        if(!accessible(p,role))return false;
        sessions.put(p,new Session(UUID.randomUUID().toString(),now(p),role));last.remove(p);lastPoll.remove(p);send(p,true);return true;
    }
    private static void send(ServerPlayer p,boolean open){
        var s=sessions.get(p);boolean live=s!=null&&accessible(p,s.role());
        var view=live?new View(true,WorkshopLedger.get(p.serverLevel()).credits(p.getUUID()),deskRows(p,s.role()),s.role()==null?"S02":s.role().name()):new View(false,0,List.of());
        PacketDistributor.sendToPlayer(p,new Snapshot(GSON.toJson(view),live?s.token():"",open));
    }
    private static List<Row> deskRows(ServerPlayer p,WorkerNpc.Role role){return role==null?SalvageService.rows(WorkshopLedger.get(p.serverLevel()),p.getUUID(),p.getInventory(),36):FixerDesk.rows(p,role);}
    public static void register(RegisterPayloadHandlersEvent event){
        var reg=event.registrar("1");
        reg.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.FixerScreen.receive(packet));
        reg.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            var s=sessions.get(p);long now=now(p);
            if(packet.id().equals("close")){if(s!=null&&s.token().equals(packet.token())){sessions.remove(p);last.remove(p);lastPoll.remove(p);}return;}
            var limit=packet.id().equals("refresh")?lastPoll:last;
            Long prior=limit.get(p);if(prior!=null&&now>=prior&&now-prior<5)return;limit.put(p,now);
            if(s==null||now<s.seen()||now-s.seen()>120||!accessible(p,s.role())){sessions.remove(p);send(p,false);return;}
            if(!s.token().equals(packet.token())){send(p,false);return;}
            if(packet.id().equals("refresh"))sessions.put(p,new Session(s.token(),now,s.role()));
            else{
                // Quote identity must still describe an enabled server-owned row.
                var row=FixerDesk.resolve(deskRows(p,s.role()),packet.id(),packet.key());
                sessions.put(p,new Session(UUID.randomUUID().toString(),now,s.role()));
                if(row!=null&&row.id().equals("open_equipment")){
                    // Close the local desk before the equipment screen is opened.
                    sessions.remove(p);send(p,false);EquipmentNet.open(p);return;
                }
                if(row!=null){if(s.role()==null)SalvageService.execute(p,row.id());else FixerDesk.execute(p,row.id());}
            }
            send(p,false);
        });
    }
}
