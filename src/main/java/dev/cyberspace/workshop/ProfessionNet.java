package dev.cyberspace.workshop;
import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class ProfessionNet{
    private ProfessionNet(){}
    private static final Map<UUID,Long> LAST=new HashMap<>();
    public record Request(String action) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","profession_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Snapshot(String data,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","profession_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::data,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("2");
        r.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||packet.action().length()>48)return;
            long now=p.serverLevel().getServer().overworld().getGameTime();
            if(now-LAST.getOrDefault(p.getUUID(),-100L)<5)return;LAST.put(p.getUUID(),now);
            if(packet.action().equals("open"))open(p);
            else if(packet.action().equals("refresh"))send(p,false);
            else if(packet.action().startsWith("claim:")){
                try{ProfessionProfileService.claim(p,ProfessionCatalog.Job.valueOf(packet.action().substring(6)));}catch(IllegalArgumentException invalid){/* Reject unknown job. */}
                send(p,false);
            }
        });
        r.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.ProfessionClient.receive(packet));
    }
    public static void open(ServerPlayer p){send(p,true);}
    private static void send(ServerPlayer p,boolean open){PacketDistributor.sendToPlayer(p,new Snapshot(ProfessionProfileService.view(p).encode(),open));}
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e){LAST.remove(e.getEntity().getUUID());}
    public static void stopped(ServerStoppedEvent e){LAST.clear();}
}
