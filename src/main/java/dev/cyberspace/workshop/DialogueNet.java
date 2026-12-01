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

public final class DialogueNet{
    private DialogueNet(){}
    private record Session(UUID npc,UUID token,long expires,long last){}
    private static final Map<UUID,Session> SESSIONS=new HashMap<>();
    public record Request(String action) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","dialogue_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Snapshot(String data,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","dialogue_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::data,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    static boolean open(ServerPlayer p,WorkerNpc npc){
        var l=WorkshopLedger.get(p.serverLevel());
        if(!DialogueService.nearby(p,npc,l))return false;
        long now=p.serverLevel().getGameTime();var session=new Session(npc.getUUID(),UUID.randomUUID(),now+600,now-5);
        SESSIONS.put(p.getUUID(),session);send(p,DialogueService.view(p,npc,l,session.token()),true);return true;
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var r=e.registrar("2");
        r.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||packet.action().length()>96)return;
            var id=p.getUUID();var session=SESSIONS.get(id);if(session==null)return;
            long now=p.serverLevel().getGameTime();if(now-session.last()<5)return;
            var l=WorkshopLedger.get(p.serverLevel());var entity=p.serverLevel().getEntity(session.npc());
            if(now>=session.expires()||!(entity instanceof WorkerNpc npc)||!DialogueService.nearby(p,npc,l)){close(p);return;}
            var quote=DialogueService.view(p,npc,l,session.token());
            if(packet.action().equals("refresh")){
                SESSIONS.put(id,new Session(session.npc(),session.token(),now+600,now));send(p,quote,false);return;
            }
            var a=packet.action().split(":",-1);
            if(a.length!=2)return;
            try{
                var action=DialogueView.Action.valueOf(a[0]);var presented=UUID.fromString(a[1]);
                if(!quote.allows(action,presented)){SESSIONS.put(id,new Session(session.npc(),session.token(),now+600,now));send(p,quote,false);return;}
                // Consume before transfer, even if the inventory operation is rejected.
                var next=new Session(session.npc(),UUID.randomUUID(),now+600,now);SESSIONS.put(id,next);
                if(action==DialogueView.Action.MISSIONS||action==DialogueView.Action.PROFILE)SESSIONS.remove(id);
                DialogueService.execute(p,l,action);
                if(SESSIONS.containsKey(id))send(p,DialogueService.view(p,npc,l,next.token()),false);
            }catch(IllegalArgumentException invalid){SESSIONS.put(id,new Session(session.npc(),session.token(),now+600,now));send(p,quote,false);}
        });
        r.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.DialogueClient.receive(packet));
    }
    private static void send(ServerPlayer p,DialogueView view,boolean open){PacketDistributor.sendToPlayer(p,new Snapshot(view.encode(),open));}
    private static void close(ServerPlayer p){SESSIONS.remove(p.getUUID());PacketDistributor.sendToPlayer(p,new Snapshot("",false));}
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e){SESSIONS.remove(e.getEntity().getUUID());}
    public static void stopped(ServerStoppedEvent e){SESSIONS.clear();}
}
