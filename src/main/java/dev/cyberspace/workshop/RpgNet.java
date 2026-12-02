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
    private static final WeakHashMap<ServerPlayer,String> previousBar=new WeakHashMap<>();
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
    public record Quickbar(String json) implements CustomPacketPayload {
        public static final Type<Quickbar> TYPE=new Type<>(id("rpg_quickbar"));
        public static final StreamCodec<ByteBuf,Quickbar> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Quickbar::json,Quickbar::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Slot(String name,long remaining,String requirement){}
    public record Bar(Slot[] slots,int ram,int capacity){}
    public record CircuitView(boolean open,int[] cells,int[] target,int[] chosen,int progress,long seconds,String message){}
    public record CircuitPacket(String json) implements CustomPacketPayload {
        public static final Type<CircuitPacket> TYPE=new Type<>(id("rpg_circuit"));
        public static final StreamCodec<ByteBuf,CircuitPacket> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,CircuitPacket::json,CircuitPacket::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    static void breach(ServerPlayer p,CircuitView view){PacketDistributor.sendToPlayer(p,new CircuitPacket(new com.google.gson.Gson().toJson(view)));}
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("5");
        registrar.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            long now=p.serverLevel().getServer().overworld().getGameTime();
            var limit=packet.action().equals("refresh")?poll:last;Long old=limit.get(p);
            if(old!=null&&now>=old&&now-old<4)return;limit.put(p,now);
            switch(packet.action()){
                case "open"->send(p,true);
                case "breach_pick"->{try{RpgBreach.pick(p,Integer.parseInt(packet.value()));}catch(NumberFormatException ignored){}}
                case "breach_cancel"->RpgBreach.cancel(p);
                case "refresh"->send(p,false);
                case "raise"->{DistrictTalentRuntime.raise(p,DistrictTalents.Attribute.parse(packet.value()));send(p,false);}
                case "unlock"->{DistrictTalentRuntime.unlock(p,DistrictTalents.Talent.parse(packet.value()));send(p,false);}
                case "refund"->{DistrictTalentRuntime.refund(p,DistrictTalents.Talent.parse(packet.value()));send(p,false);}
                case "cast"->{DistrictRpgActions.cast(p,packet.value());send(p,false);quickbar(p);}
                case "bind"->{
                    if(DistrictTalentRuntime.eligible(p)){
                        var pieces=packet.value().split(":",2);
                        if(pieces.length==2)try{
                            DistrictTalents.get(p.serverLevel()).bind(WorkshopLedger.get(p.serverLevel()),p.getUUID(),Integer.parseInt(pieces[0]),pieces[1]);
                        }catch(NumberFormatException invalid){}
                    }
                    send(p,false);quickbar(p);
                }
                case "slot"->{
                    if(DistrictTalentRuntime.eligible(p))try{
                        String ability=DistrictTalents.get(p.serverLevel()).binding(p.getUUID(),Integer.parseInt(packet.value()));
                        if(!ability.isEmpty())DistrictRpgActions.cast(p,ability);
                    }catch(NumberFormatException invalid){}
                    quickbar(p);
                }
                default->{}
            }
        });
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.RpgClient.receive(packet));
        registrar.playToClient(Quickbar.TYPE,Quickbar.CODEC,(packet,ctx)->dev.cyberspace.client.RpgClient.quickbar(packet));
        registrar.playToClient(CircuitPacket.TYPE,CircuitPacket.CODEC,(packet,ctx)->dev.cyberspace.client.RpgClient.circuit(packet));
    }
    static void quickbar(ServerPlayer p){
        var slots=new Slot[]{new Slot("",0,""),new Slot("",0,""),new Slot("",0,"")};int ram=0,capacity=0;
        if(DistrictTalentRuntime.eligible(p)){
            var l=WorkshopLedger.get(p.serverLevel());var t=DistrictTalents.get(p.serverLevel());var active=t.active(l,p.getUUID());
            if(RpgNeuralInterface.installed(dev.cyberspace.cyberware.CyberwareRuntime.profile(p))){ram=t.ram(l,p.getUUID());capacity=t.ramMax(l,p.getUUID());}
            for(int i=0;i<3;i++)try{
                var ability=DistrictRpgActions.Ability.valueOf(t.binding(p.getUUID(),i));
                if(active.contains(ability.required))slots[i]=new Slot(ability.label,(t.remaining(l,p.getUUID(),ability.required)+19)/20,DistrictRpgActions.requirement(p,l,t,ability,active));
            }catch(IllegalArgumentException ignored){}
        }
        String json=new com.google.gson.Gson().toJson(new Bar(slots,ram,capacity));
        if(!json.equals(previousBar.put(p,json)))PacketDistributor.sendToPlayer(p,new Quickbar(json));
    }
    private static void send(ServerPlayer p,boolean open){
        var l=p.serverLevel();var view=DistrictTalentRuntime.eligible(p)?RpgView.of(WorkshopLedger.get(l),DistrictTalents.get(l),p.getUUID()):RpgView.offline();
        PacketDistributor.sendToPlayer(p,new Snapshot(view.encode(),open));
    }
}
