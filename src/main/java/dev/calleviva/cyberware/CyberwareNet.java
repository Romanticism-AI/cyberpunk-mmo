package dev.calleviva.cyberware;

import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Read-only inspection and ability requests; no installation packet. */
public final class CyberwareNet {
    private CyberwareNet(){}
    private static ResourceLocation key(String name){return ResourceLocation.fromNamespaceAndPath("calleviva",name);}
    public record Request(String action) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(key("cyberware_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Snapshot(String ids,long remaining,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(key("cyberware_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::ids,ByteBufCodecs.VAR_LONG,Snapshot::remaining,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Appearance(String uuid,String ids) implements CustomPacketPayload{
        public static final Type<Appearance> TYPE=new Type<>(key("cyberware_appearance"));
        public static final StreamCodec<ByteBuf,Appearance> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Appearance::uuid,ByteBufCodecs.STRING_UTF8,Appearance::ids,Appearance::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("1");
        registrar.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&packet.action().length()<=64){
                if(packet.action().equals("open"))open(p);
                else if(packet.action().equals("activate_default")){CyberwareRuntime.activatePart(p,null);send(p,false);}
                else if(packet.action().startsWith("activate:")){
                    CyberwareRuntime.activatePart(p,packet.action().substring(9));send(p,false);
                }
            }
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.calleviva.client.CyberwareClient.receive(packet));
        registrar.playToClient(Appearance.TYPE,Appearance.CODEC,(packet,ctx)->dev.calleviva.client.CyberwareClient.appearance(packet));
    }
    public static String encode(Collection<String> ids){return String.join(",",ids.stream().sorted().toList());}
    public static Map<Cyberware.Slot,String> decode(String text){
        if(text.length()>512)throw new IllegalArgumentException("oversized profile");
        var out=new EnumMap<Cyberware.Slot,String>(Cyberware.Slot.class);
        if(!text.isEmpty())for(String id:text.split(",",-1)){
            var part=Cyberware.find(id).orElseThrow();
            if(out.putIfAbsent(part.slot(),id)!=null)throw new IllegalArgumentException("duplicate slot");
        }
        return Map.copyOf(out);
    }
    public static void open(ServerPlayer p){send(p,true);}
    public static void refresh(ServerPlayer p){send(p,false);}
    private static void send(ServerPlayer p,boolean open){
        var profile=CyberwareRuntime.profile(p);long now=p.serverLevel().getServer().overworld().getGameTime();
        PacketDistributor.sendToPlayer(p,new Snapshot(encode(profile.installed().values()),Math.max(0,profile.readyAt()-now),open));
    }
    private static Appearance visual(ServerPlayer p){return new Appearance(p.getUUID().toString(),encode(CyberwareRuntime.profile(p).appearance().values()));}
    public static void publishAppearance(ServerPlayer p){PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,visual(p));}
    public static void tracking(PlayerEvent.StartTracking e){
        if(e.getEntity() instanceof ServerPlayer observer&&e.getTarget() instanceof ServerPlayer target)PacketDistributor.sendToPlayer(observer,visual(target));
    }
    public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)publishAppearance(p);}
    public static void respawn(PlayerEvent.PlayerRespawnEvent e){if(e.getEntity() instanceof ServerPlayer p)publishAppearance(p);}
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)publishAppearance(p);}
}
