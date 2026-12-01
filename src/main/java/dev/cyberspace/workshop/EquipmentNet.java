package dev.cyberspace.workshop;

import com.google.gson.Gson;
import dev.cyberspace.core.CombatRules.Weapon;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Owner-only, short-lived local workshop session. Clients send only catalog IDs and intent. */
public final class EquipmentNet {
    private EquipmentNet(){}
    private static final Gson GSON=new Gson();
    private static final WeakHashMap<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> last=new WeakHashMap<>(), lastPoll=new WeakHashMap<>();
    /** One opaque quote token; changes on a new visit, item change or explicit action.
     * The reference catches swapping identical items; the copy catches mutations. */
    record Session(String token,long seen,ItemStack held,ItemStack expected){
        static Session open(long now,ItemStack held){return new Session(UUID.randomUUID().toString(),now,held,held.copy());}
        boolean matches(String supplied){return token.equals(supplied);}
        boolean sameItem(ItemStack stack){return held==stack&&ItemStack.matches(stack,expected);}
        Session touch(long now,ItemStack stack,boolean rotate){return rotate||!sameItem(stack)?open(now,stack):new Session(token,now,held,expected);}
        boolean live(long now){return now>=seen&&now-seen<=120;}
    }
    public record Offer(String id,String label,String technology,int tier,int level,int rank,int jobs,int fee,int scrap,int electronics,int seconds,boolean asset,String blocked){
        boolean valid(){var w=Weapon.parse(id);return w!=null&&label!=null&&label.length()<=80&&technology!=null&&technology.equals(w.technology().name())
            &&tier>=1&&tier<=5&&level>=1&&level<=30&&rank>=1&&rank<=5&&jobs>=0&&jobs<=12&&fee>=0&&fee<=100&&scrap>=0&&scrap<=100&&electronics>=0&&electronics<=100&&seconds>=0&&seconds<=30&&blocked!=null&&blocked.length()<=120;}
    }
    public record Refit(String id,String label,int tier,int level,int jobs,int fee,int scrap,int electronics,int seconds,String blocked){
        boolean valid(){return EquipmentRefit.validId(id)&&label!=null&&label.length()<=80&&tier>=1&&tier<=5&&level>=1&&level<=30&&jobs>=0&&jobs<=12&&fee>=0&&fee<=100&&scrap>=0&&scrap<=100&&electronics>=0&&electronics<=100&&seconds>=0&&seconds<=30&&blocked!=null&&blocked.length()<=120;}
    }
    public record Supply(String id,String label,int count,int scrap,int electronics,int owned,String blocked){
        boolean valid(){var b=EquipmentSupply.Batch.parse(id);return b!=null&&b.label.equals(label)&&count==b.count()&&scrap==b.scrap()&&electronics==b.electronics()&&owned>=0&&owned<=2304&&blocked!=null&&blocked.length()<=120;}
    }
    public record View(boolean accessible,int credits,int level,int jobs,int scrap,int electronics,String active,int percent,boolean busy,List<Offer> offers,String activeLabel,List<Refit> refits,String heldLabel,List<Supply> supplies){
        View(boolean accessible,int credits,int level,int jobs,int scrap,int electronics,String active,int percent,boolean busy,List<Offer> offers){this(accessible,credits,level,jobs,scrap,electronics,active,percent,busy,offers,"",List.of(),"",List.of());}
        static View closed(){return new View(false,0,0,0,0,0,"",0,false,List.of());}
        boolean valid(){return credits>=0&&level>=0&&level<=30&&jobs>=0&&jobs<=10000&&scrap>=0&&electronics>=0&&active!=null&&(active.isEmpty()||Weapon.parse(active)!=null)&&percent>=0&&percent<=100
            &&heldLabel!=null&&heldLabel.length()<=100&&activeLabel!=null&&activeLabel.length()<=80&&refits!=null&&refits.size()<=7&&refits.stream().allMatch(q->q!=null&&q.valid())&&refits.stream().map(Refit::id).distinct().count()==refits.size()
            &&supplies!=null&&supplies.size()<=6&&supplies.stream().allMatch(q->q!=null&&q.valid())&&supplies.stream().map(Supply::id).distinct().count()==supplies.size()
            &&offers!=null&&offers.size()<=Weapon.values().length&&offers.stream().allMatch(o->o!=null&&o.valid())&&offers.stream().map(Offer::id).distinct().count()==offers.size();}
        public static View decode(String json){if(json==null||json.length()>12000)throw new IllegalArgumentException("Workshop view too large");var v=GSON.fromJson(json,View.class);if(v==null||!v.valid())throw new IllegalArgumentException("Invalid workshop view");return v;}
    }
    private static ResourceLocation key(String name){return ResourceLocation.fromNamespaceAndPath("cyberspace",name);}
    public record Request(String action,String id,String token) implements CustomPacketPayload{
        Request(String action,String id){this(action,id,"");}
        public static final Type<Request> TYPE=new Type<>(key("equipment_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,ByteBufCodecs.STRING_UTF8,Request::id,ByteBufCodecs.STRING_UTF8,Request::token,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
        boolean valid(){return action!=null&&id!=null&&token!=null&&token.length()<=36&&id.length()<=32&&switch(action){case "refresh","cancel","close"->id.isEmpty();case "start"->Weapon.parse(id)!=null;case "refit"->EquipmentRefit.validId(id);case "supply"->EquipmentSupply.Batch.parse(id)!=null;default->false;};}
    }
    public record Snapshot(String json,boolean open,String token) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(key("equipment_view"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::json,ByteBufCodecs.BOOL,Snapshot::open,ByteBufCodecs.STRING_UTF8,Snapshot::token,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    static boolean open(ServerPlayer p){
        var l=WorkshopLedger.get(p.serverLevel());if(!MechanicService.accessible(p,l))return false;
        sessions.put(p,Session.open(p.serverLevel().getServer().overworld().getGameTime(),p.getMainHandItem()));
        last.remove(p);lastPoll.remove(p);send(p,true);return true;
    }
    static void send(ServerPlayer p,boolean open){
        var session=sessions.get(p);if(session==null){sendClosed(p);return;}
        PacketDistributor.sendToPlayer(p,new Snapshot(GSON.toJson(EquipmentCommission.view(p)),open,session.token()));
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var reg=e.registrar("2");
        reg.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.EquipmentScreen.receive(packet));
        reg.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            long now=p.serverLevel().getServer().overworld().getGameTime();var session=sessions.get(p);
            if(packet.action().equals("close")){
                if(session!=null&&session.matches(packet.token())){sessions.remove(p);last.remove(p);lastPoll.remove(p);}return;
            }
            boolean polling=packet.action().equals("refresh");
            var limit=polling?lastPoll:last;
            var prev=limit.get(p);if(prev!=null&&now>=prev&&now-prev<5)return;
            limit.put(p,now);
            if(session==null||!session.live(now)||!MechanicService.accessible(p,WorkshopLedger.get(p.serverLevel()))){
                sessions.remove(p);sendClosed(p);return;
            }
            if(!session.matches(packet.token())){
                // A queued duplicate or old screen cannot mutate another visit.
                send(p,false);return;
            }
            if(!polling&&!session.sameItem(p.getMainHandItem())){
                // Requote instead of applying an old selection to a new object.
                sessions.put(p,session.touch(now,p.getMainHandItem(),true));send(p,false);return;
            }
            if(!polling){
                switch(packet.action()){case "start"->EquipmentCommission.start(p,Weapon.parse(packet.id()));case "cancel"->EquipmentCommission.cancel(p);case "refit"->EquipmentCommission.refit(p,packet.id());case "supply"->EquipmentSupply.produce(p,packet.id());default->{}}
            }
            sessions.put(p,session.touch(now,p.getMainHandItem(),!polling));
            send(p,false);
        });
    }
    private static void sendClosed(ServerPlayer p){PacketDistributor.sendToPlayer(p,new Snapshot(GSON.toJson(View.closed()),false,""));}
    static void clear(){sessions.clear();last.clear();lastPoll.clear();}
}
