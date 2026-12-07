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

/** Owner-only phone snapshots, bounded requests and rate limiting on the server thread. */
public final class LinkPhoneNet {
    private LinkPhoneNet(){}
    private static final WeakHashMap<ServerPlayer,Long> last=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> lastPoll=new WeakHashMap<>();
    private static ResourceLocation key(String path){return ResourceLocation.fromNamespaceAndPath("cyberspace",path);}
    public record Request(String action,String channel,String key,String choice) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(LinkPhoneNet.key("link_phone_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,Request::action,ByteBufCodecs.STRING_UTF8,Request::channel,
            ByteBufCodecs.STRING_UTF8,Request::key,ByteBufCodecs.STRING_UTF8,Request::choice,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
        public static Request open(){return new Request("open","","","");}
        public static Request refresh(){return new Request("refresh","","","");}
        boolean valid(){return action.length()<=16&&channel.length()<=64&&key.length()<=96&&choice.length()<=16;}
    }
    public record Snapshot(String view,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(key("link_phone_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(
            ByteBufCodecs.stringUtf8(LinkPhoneView.WIRE_LIMIT),Snapshot::view,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Hud(String kind,String title,String body) implements CustomPacketPayload {
        public static final Type<Hud> TYPE=new Type<>(key("link_phone_hud"));
        public static final StreamCodec<ByteBuf,Hud> CODEC=StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8,Hud::kind,ByteBufCodecs.STRING_UTF8,Hud::title,ByteBufCodecs.STRING_UTF8,Hud::body,Hud::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("5");
        registrar.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            long now=p.serverLevel().getServer().overworld().getGameTime();
            var limit=packet.action().equals("refresh")?lastPoll:last;
            Long previous=limit.get(p);
            if(previous!=null&&now>=previous&&now-previous<5)return;
            limit.put(p,now);
            switch(packet.action()){
                case "open"->send(p,true);
                case "refresh"->send(p,false);
                case "read","reply","mute","unmute","track","untrack","ask","visit","directory","prof_unlock"->{
                    DistrictInboxService.phoneAction(p,packet);
                    send(p,false);
                }
                default->{}
            }
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.LinkPhoneClient.receive(packet));
        registrar.playToClient(Hud.TYPE,Hud.CODEC,(packet,ctx)->dev.cyberspace.client.LinkPhoneClient.hud(packet));
    }
    static void hud(ServerPlayer p,String kind,String title,String body){PacketDistributor.sendToPlayer(p,new Hud(kind,title,body));}
    public static void send(ServerPlayer p,boolean open){
        String encoded;
        try{encoded=DistrictInboxService.phoneView(p).encode();}
        catch(IllegalArgumentException invalid){
            com.mojang.logging.LogUtils.getLogger().warn("Invalid District Link snapshot: {}",invalid.getMessage());
            encoded=LinkPhoneView.offline().encode();
        }
        PacketDistributor.sendToPlayer(p,new Snapshot(encoded,open));
    }
}
