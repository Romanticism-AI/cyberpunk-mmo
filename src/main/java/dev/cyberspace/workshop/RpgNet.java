package dev.cyberspace.workshop;

import io.netty.buffer.ByteBuf;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class RpgNet {
    private RpgNet(){}
    private static final WeakHashMap<ServerPlayer,Long> last=new WeakHashMap<>(),poll=new WeakHashMap<>();
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("cyberspace",path);}
    public record Request(String action,String value) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(id("rpg_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,ByteBufCodecs.STRING_UTF8,Request::value,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
        boolean valid(){return action.length()<=16&&value.length()<=64;}
    }
    public record Snapshot(String json,boolean open) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE=new Type<>(id("rpg_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::json,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("1");
        registrar.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            long now=p.serverLevel().getServer().overworld().getGameTime();
            var limit=packet.action().equals("refresh")?poll:last;Long old=limit.get(p);
            if(old!=null&&now>=old&&now-old<4)return;limit.put(p,now);
            switch(packet.action()){
                case "open"->send(p,true);
                case "refresh"->send(p,false);
                case "raise"->{DistrictTalentRuntime.raise(p,DistrictTalents.Attribute.parse(packet.value()));send(p,false);}
                case "unlock"->{DistrictTalentRuntime.unlock(p,DistrictTalents.Talent.parse(packet.value()));send(p,false);}
                case "refund"->{DistrictTalentRuntime.refund(p,DistrictTalents.Talent.parse(packet.value()));send(p,false);}
                case "cast"->{DistrictRpgActions.cast(p,packet.value());send(p,false);}
                default->{}
            }
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.RpgClient.receive(packet));
    }
    private static void send(ServerPlayer p,boolean open){
        var l=p.serverLevel();var view=DistrictTalentRuntime.eligible(p)?RpgView.of(WorkshopLedger.get(l),DistrictTalents.get(l),p.getUUID()):RpgView.offline();
        PacketDistributor.sendToPlayer(p,new Snapshot(view.encode(),open));
    }
}
