package dev.cyberspace.workshop;

import com.google.gson.Gson;
import dev.cyberspace.cyberware.Cyberware;
import dev.cyberspace.cyberware.CyberwareRuntime;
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

/** Local clinical authorizations, never a remote surgery or player profile browser. */
public final class ClinicalCollaborationNet {
    private ClinicalCollaborationNet(){}
    private static final Gson GSON=new Gson();
    private static final WeakHashMap<ServerPlayer,Long> actions=new WeakHashMap<>(),polls=new WeakHashMap<>();
    public record Row(String action,String peer,String name,String part,String label,int price,String key,long seconds,boolean enabled,String status){
        boolean valid(){
            try{UUID.fromString(peer);}catch(RuntimeException ex){return false;}
            return Set.of("grant","treat").contains(action)&&name!=null&&name.length()<=32&&Cyberware.find(part).isPresent()&&label!=null&&label.length()<=96&&price>=0&&key!=null&&key.length()<=36&&seconds>=0&&seconds<=30&&status!=null&&status.length()<=96;
        }
    }
    public record View(boolean present,boolean open,String selected,String label,int credits,String consent,String revokeKey,List<Row> rows){
        public View {
            rows=List.copyOf(rows);
            if(selected==null||label==null||label.length()>96||credits<0||consent==null||consent.length()>160||revokeKey==null||revokeKey.length()>36||rows.size()>48||rows.stream().anyMatch(r->!r.valid()))throw new IllegalArgumentException("Invalid clinical team view");
        }
        public String encode(){return GSON.toJson(this);}
        public static View decode(String json){if(json==null||json.length()>24000)throw new IllegalArgumentException("Oversized clinical team view");var v=GSON.fromJson(json,View.class);if(v==null)throw new IllegalArgumentException("Missing view");return v;}
    }
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("cyberspace",path);}
    public record Request(String action,String peer,String part,String key) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(id("clinical_team_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::action,ByteBufCodecs.STRING_UTF8,Request::peer,ByteBufCodecs.STRING_UTF8,Request::part,ByteBufCodecs.STRING_UTF8,Request::key,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
        boolean valid(){return action!=null&&Set.of("open","refresh","grant","revoke","treat").contains(action)&&peer!=null&&peer.length()<=36&&part!=null&&part.length()<=40&&key!=null&&key.length()<=36;}
    }
    public record Snapshot(String json,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(id("clinical_team_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::json,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    static View view(ServerPlayer p,String selected){
        var l=WorkshopLedger.get(p.serverLevel().getServer().overworld());
        if(!ClinicService.eligible(p,l))return new View(false,false,"","",0,"","",List.of());
        long now=p.serverLevel().getGameTime();var profile=CyberwareRuntime.profile(p);var part=Cyberware.find(selected).orElse(null);
        if(part==null){selected="";}String label=part==null?"Selecciona implante en Body Link":part.label();
        var quote=ClinicService.view(p);var rows=new ArrayList<Row>();String consent="",revoke="";
        var own=l.clinicalConsent(p.getUUID(),now);
        if(own!=null){
            var operator=p.serverLevel().getServer().getPlayerList().getPlayer(own.operator());
            consent=Cyberware.find(own.part()).orElseThrow().label()+" · "+(operator==null?"Operador ausente":operator.getGameProfile().getName())+" · "+((own.expires()-now+19)/20)+" s";
            revoke=own.token();
        }
        // Clinic volume is bounded, and only participants currently within it are considered.
        var local=p.serverLevel().players().stream().filter(q->q!=p&&q.distanceToSqr(p)<=64&&ClinicService.eligible(q,l)).sorted(Comparator.comparing(q->q.getGameProfile().getName())).limit(24).toList();
        if(part!=null)for(var q:local)if(ClinicService.operatorAuthorized(q,l,part.id())){
            boolean allowed=quote.allowed(profile,part)&&!part.id().equals(profile.installed().get(part.slot()))&&now>=profile.readyAt();
            rows.add(new Row("grant",q.getUUID().toString(),q.getGameProfile().getName(),part.id(),part.label(),quote.price(profile,part),Long.toString(profile.revision()),30,allowed,allowed?"Autorizar durante 30 s":"Instalación no disponible"));
        }
        for(var q:local){
            var c=l.clinicalConsent(q.getUUID(),now);if(c==null||!c.operator().equals(p.getUUID())||!ClinicService.operatorAuthorized(p,l,c.part()))continue;
            var implant=Cyberware.find(c.part()).orElseThrow();var patient=CyberwareRuntime.profile(q);var patientQuote=ClinicService.view(q);
            boolean allowed=patient.revision()==c.revision()&&patientQuote.allowed(patient,implant)&&!implant.id().equals(patient.installed().get(implant.slot()))&&now>=patient.readyAt();
            rows.add(new Row("treat",q.getUUID().toString(),q.getGameProfile().getName(),c.part(),implant.label(),patientQuote.price(patient,implant),c.token(),(c.expires()-now+19)/20,allowed,allowed?"Consentimiento vigente":"Cotización o estado no válido"));
        }
        return new View(true,l.workHours(),selected,label,l.credits(p.getUUID()),consent,revoke,rows);
    }
    private static void send(ServerPlayer p,String part,boolean open){PacketDistributor.sendToPlayer(p,new Snapshot(view(p,part).encode(),open));}
    public static void register(RegisterPayloadHandlersEvent e){
        var reg=e.registrar("1");
        reg.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.ClinicCollaborationScreen.receive(packet));
        reg.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            long now=p.serverLevel().getServer().overworld().getGameTime();var limit=packet.action().equals("refresh")?polls:actions;Long previous=limit.get(p);
            if(previous!=null&&now>=previous&&now-previous<5)return;limit.put(p,now);
            if(packet.action().equals("open")||packet.action().equals("refresh")){send(p,packet.part(),packet.action().equals("open"));return;}
            var l=WorkshopLedger.get(p.serverLevel().getServer().overworld());
            if(packet.action().equals("revoke")){
                var own=l.clinicalConsent(p.getUUID(),now);if(own!=null&&own.token().equals(packet.key()))ClinicService.revoke(p);
            }else if(ClinicService.eligible(p,l)){
                var current=view(p,packet.part());
                // Grant/treat must match a currently enabled row and its exact authority key.
                var row=current.rows().stream().filter(r->r.enabled()&&r.action().equals(packet.action())&&r.peer().equals(packet.peer())&&r.part().equals(packet.part())&&r.key().equals(packet.key())).findFirst().orElse(null);
                if(row!=null)try{
                    var peer=p.serverLevel().getServer().getPlayerList().getPlayer(UUID.fromString(row.peer()));
                    if(peer!=null){if(row.action().equals("grant"))ClinicService.consent(p,peer,row.part(),Long.parseLong(row.key()));else ClinicService.treat(p,peer,row.part(),row.key());}
                }catch(IllegalArgumentException ignored){}
            }
            send(p,packet.part(),false);
        });
    }
    public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(e.getEntity() instanceof ServerPlayer p){WorkshopLedger.get(p.serverLevel().getServer().overworld()).revokeParticipant(p.getUUID());actions.remove(p);polls.remove(p);}
    }
}
