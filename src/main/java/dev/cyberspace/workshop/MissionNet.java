package dev.cyberspace.workshop;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Owner-only network snapshots; bounded refresh rate, no client-specified coordinates/reward. */
public final class MissionNet {
    private MissionNet(){}
    private static final Map<UUID,Long> LAST=new HashMap<>();
    public record Request(String action) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","mission_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Snapshot(String data,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","mission_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::data,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("2");
        registrar.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||packet.action().length()>160)return;
            long now=p.serverLevel().getServer().overworld().getGameTime(),last=LAST.getOrDefault(p.getUUID(),-100L);
            if(now-last<5)return;LAST.put(p.getUUID(),now);
            if(packet.action().equals("open"))open(p);
            else if(packet.action().equals("refresh"))send(p,false);
            else if(packet.action().startsWith("act:")){MissionBoard.execute(p,packet.action().substring(4));send(p,false);}
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.MissionClient.receive(packet));
    }
    public static void open(ServerPlayer p){send(p,true);}
    private static void send(ServerPlayer p,boolean open){PacketDistributor.sendToPlayer(p,new Snapshot(MissionBoard.view(p).encode(),open));}
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e){LAST.remove(e.getEntity().getUUID());}
    public static void stopped(ServerStoppedEvent e){LAST.clear();}
}
