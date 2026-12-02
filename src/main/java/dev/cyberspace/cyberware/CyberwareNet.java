package dev.cyberspace.cyberware;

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

/** Private owner snapshots and validated clinical requests; public appearance stays separate. */
public final class CyberwareNet {
    private CyberwareNet(){}
    private static final Map<ServerPlayer,Long> LAST_ACTION=new WeakHashMap<>(),LAST_POLL=new WeakHashMap<>();
    private static boolean rateAllowed(ServerPlayer p,boolean poll){long now=p.serverLevel().getServer().overworld().getGameTime();var map=poll?LAST_POLL:LAST_ACTION;Long before=map.get(p);if(before!=null&&now>=before&&now-before<(poll?10:4))return false;map.put(p,now);return true;}
    private static ResourceLocation key(String name){return ResourceLocation.fromNamespaceAndPath("cyberspace",name);}
    public record Request(String action) implements CustomPacketPayload {
        public static final Type<Request> TYPE=new Type<>(key("cyberware_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Snapshot(String ids,long remaining,boolean open,long revision,String clinic) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(key("cyberware_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::ids,ByteBufCodecs.VAR_LONG,Snapshot::remaining,ByteBufCodecs.BOOL,Snapshot::open,ByteBufCodecs.VAR_LONG,Snapshot::revision,ByteBufCodecs.STRING_UTF8,Snapshot::clinic,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Appearance(String uuid,String ids) implements CustomPacketPayload{
        public static final Type<Appearance> TYPE=new Type<>(key("cyberware_appearance"));
        public static final StreamCodec<ByteBuf,Appearance> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Appearance::uuid,ByteBufCodecs.STRING_UTF8,Appearance::ids,Appearance::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("2");
        registrar.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(ctx.player() instanceof ServerPlayer p&&packet.action()!=null&&packet.action().length()<=64&&rateAllowed(p,packet.action().equals("clinic_refresh"))){
                if(packet.action().equals("open"))open(p);
                else if(packet.action().equals("clinic_refresh"))send(p,false);
                else if(packet.action().startsWith("install:")||packet.action().startsWith("remove:")){
                    String[] fields=packet.action().split(":",-1);
                    try{
                        if(fields.length!=3)throw new IllegalArgumentException("Invalid request");
                        long revision=Long.parseLong(fields[2]);if(revision<0)throw new IllegalArgumentException("Invalid revision");
                        if(fields[0].equals("install"))dev.cyberspace.workshop.ClinicService.operate(p,fields[1],null,revision);
                        else dev.cyberspace.workshop.ClinicService.operate(p,null,Cyberware.Slot.valueOf(fields[1]),revision);
                    }catch(IllegalArgumentException invalid){p.displayClientMessage(net.minecraft.network.chat.Component.literal("Solicitud clínica inválida."),true);}
                    send(p,false);
                }
                else if(packet.action().startsWith("practice:")){dev.cyberspace.workshop.ClinicService.practice(p,packet.action().substring(9));send(p,false);}
                else if(packet.action().equals("activate_default")){CyberwareRuntime.activatePart(p,null);send(p,false);}
                else if(packet.action().startsWith("activate:")){
                    CyberwareRuntime.activatePart(p,packet.action().substring(9));send(p,false);
                }
            }
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.CyberwareClient.receive(packet));
        registrar.playToClient(Appearance.TYPE,Appearance.CODEC,(packet,ctx)->dev.cyberspace.client.CyberwareClient.appearance(packet));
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
        PacketDistributor.sendToPlayer(p,new Snapshot(encode(profile.installed().values()),Math.max(0,profile.readyAt()-now),open,profile.revision(),dev.cyberspace.workshop.ClinicService.view(p).encode()));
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
