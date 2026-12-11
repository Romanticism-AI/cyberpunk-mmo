package dev.cyberspace.workshop;

import com.google.gson.Gson;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Physical desk, private session and server-authoritative revalidation. */
public final class FixerNet {
    private FixerNet(){}
    private static final Gson GSON=new Gson();
    private record Session(String token,long seen,WorkerNpc.Role role,String desk){}
    private static final WeakHashMap<ServerPlayer,Session> sessions=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> last=new WeakHashMap<>(),lastPoll=new WeakHashMap<>();
    public record Row(String id,String key,String title,String detail,String button,boolean enabled){
        boolean valid(){return FixerDesk.action(id)&&key!=null&&key.length()<=96&&title!=null&&title.length()<=96&&detail!=null&&detail.length()<=640&&button!=null&&button.length()<=32;}
    }
    public record View(boolean accessible,int credits,List<Row> rows,String desk){
        View(boolean accessible,int credits,List<Row> rows){this(accessible,credits,rows,"MARA");}
        public String encode(){
            validate(this);
            String json=GSON.toJson(this);
            if(json.length()>30000)throw new IllegalArgumentException("Fixer view size");
            return json;
        }
        public static View decode(String json){
            if(json==null||json.length()>30000)throw new IllegalArgumentException("Fixer view size");
            var v=GSON.fromJson(json,View.class);
            validate(v);return v;
        }
        private static void validate(View v){
            if(v==null||v.desk==null||!java.util.Set.of("MARA","NELA","TARO","IVO","VERA","S02","Q01","LONJA_DEPOSIT","LONJA_PICKUP","INCIDENT_SUMIDERO","INCIDENT_PUERTO","INCIDENT_CALDERAS","CANTEEN_FOUNDRY","CANTEEN_DOCK","CANTEEN_CALDERAS","FOUNDRY","TRIAGE_BENCH","CUSTODY_SUMIDERO","CUSTODY_PUERTO","CUSTODY_PUERTO_BONDED","CUSTODY_CALDERAS","NIGHT_EXCHANGE","TRAUMA_DESK","TRAUMA_BENCH","TRAUMA_DISPATCH","CLINIC_PRODUCTION","WATER_DISPATCH","WATER_BRIDGE","WATER_COURT","SOCIAL_RUN","PULSE_WEST","PULSE_EAST").contains(v.desk)||v.credits<0||v.rows==null||v.rows.size()>64)throw new IllegalArgumentException("Invalid fixer view header");
            var ids=new java.util.HashSet<String>();
            for(var row:v.rows){
                if(row==null||!row.valid())throw new IllegalArgumentException("Invalid fixer row in "+v.desk+": "+(row==null?"null":row.id()));
                if(!ids.add(row.id()))throw new IllegalArgumentException("Duplicate fixer row in "+v.desk+": "+row.id());
            }
        }
    }
    private static ResourceLocation key(String id){return ResourceLocation.fromNamespaceAndPath("cyberspace",id);}
    public record Request(String id,String key,String token) implements CustomPacketPayload{
        public static final Type<Request> TYPE=new Type<>(FixerNet.key("fixer_request"));
        public static final StreamCodec<ByteBuf,Request> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Request::id,ByteBufCodecs.STRING_UTF8,Request::key,ByteBufCodecs.STRING_UTF8,Request::token,Request::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
        boolean valid(){return id!=null&&key!=null&&token!=null&&key.length()<=96&&token.length()<=36&&id.length()<=32&&(id.equals("refresh")||id.equals("close")?key.isEmpty():FixerDesk.action(id));}
    }
    public record Snapshot(String json,String token,boolean open) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(FixerNet.key("fixer_snapshot"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::json,ByteBufCodecs.STRING_UTF8,Snapshot::token,ByteBufCodecs.BOOL,Snapshot::open,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private static boolean accessible(ServerPlayer p,WorkerNpc.Role role,String desk){
        if(role==null&&MetroPulseGame.Side.parse(desk)!=null)return MetroPulseService.accessible(p,desk);
        if(role==null&&MetroSocialService.DESK.equals(desk))return MetroSocialService.accessible(p);
        if(role==null&&MetroNeighborhoodRows.terminal(desk)!=null)return MetroNeighborhoodRows.accessible(p,desk);
        if(role==null&&ClinicProductionRows.DESK.equals(desk))return ClinicService.productionAccessible(p);
        if(role==null&&MetroTraumaService.terminal(desk)!=null)return MetroTraumaService.accessible(p,desk);
        if(role==null&&MetroNightRows.DESK.equals(desk))return MetroNightRows.accessible(p);
        if(role==null&&MetroCustodyRows.parse(desk)!=null)return MetroCustodyRows.accessible(p,MetroCustodyRows.parse(desk));
        if(role==null&&MetroTriageService.DESK.equals(desk))return MetroTriageService.present(p)&&WorkshopLedger.get(p.serverLevel()).welcomeEnabled(p.getUUID());
        if(role==null&&MetroFoundryRows.DESK.equals(desk))return MetroFoundryService.accessible(p)&&WorkshopLedger.get(p.serverLevel()).welcomeEnabled(p.getUUID());
        if(role==null&&MetroCanteenRows.route(desk)!=null)return MetroLife.staffed(p,MetroCanteenRows.route(desk).terminal)&&WorkshopLedger.get(p.serverLevel()).welcomeEnabled(p.getUUID());
        if(role==null&&MetroIncidentRows.site(desk)!=null){var site=MetroIncidentRows.site(desk);var l=WorkshopLedger.get(p.serverLevel());return MetroLife.at(p,MetroIncidents.control(site,l.metroIncidents.get(site)));}
        if(role==null)return switch(desk){case "S02"->SalvageService.accessible(p);case "Q01"->ChemicalService.accessible(p);case "LONJA_DEPOSIT"->MetroLife.staffed(p,MetroPlayerMarket.DESK)&&WorkshopLedger.get(p.serverLevel()).playerMarketEligible(p.getUUID());case "LONJA_PICKUP"->MetroLife.staffed(p,MetroPlayerMarket.PICKUP)&&WorkshopLedger.get(p.serverLevel()).playerMarketEligible(p.getUUID());default->false;};
        if(role==WorkerNpc.Role.TARO)return MechanicService.accessible(p,WorkshopLedger.get(p.serverLevel()));
        if(role!=WorkerNpc.Role.MARA&&role!=WorkerNpc.Role.NELA&&role!=WorkerNpc.Role.IVO&&role!=WorkerNpc.Role.VERA)return false;
        var level=p.serverLevel();var l=WorkshopLedger.get(level);
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator()||!l.mapBound()||!WorkerCycle.serviceOpen(level,l,role))return false;
        var worker=WorkerCycle.unique(WorkerCycle.inhabitants(level,l)).get(role);
        var g=WorkerCycle.Layout.district();var station=switch(role){case MARA->g.fixer();case NELA->g.merchant();case IVO->g.food();case VERA->g.reception();default->g.origin();};
        return worker!=null&&p.distanceToSqr(worker)<=16&&p.position().distanceToSqr(Vec3.atBottomCenterOf(station))<=16&&p.hasLineOfSight(worker);
    }
    private static long now(ServerPlayer p){return p.serverLevel().getServer().overworld().getGameTime();}
    static boolean openPulse(ServerPlayer p,MetroPulseGame.Side side){return open(p,null,side.desk);}
    static boolean openSocial(ServerPlayer p){return open(p,null,MetroSocialService.DESK);}
    static boolean openNeighborhood(ServerPlayer p,String desk){return open(p,null,desk);}
    static boolean openClinicProduction(ServerPlayer p){return open(p,null,ClinicProductionRows.DESK);}
    static boolean openTrauma(ServerPlayer p,String desk){return open(p,null,desk);}
    static boolean openNight(ServerPlayer p){return open(p,null,MetroNightRows.DESK);}
    static boolean openCustody(ServerPlayer p,MetroCrime.Site site,boolean bonded){return open(p,null,MetroCustodyRows.desk(site,bonded));}
    static boolean openTriage(ServerPlayer p){return open(p,null,MetroTriageService.DESK);}
    static boolean openFoundry(ServerPlayer p){return open(p,null,MetroFoundryRows.DESK);}
    static boolean openCanteen(ServerPlayer p,MetroMeals.Route route){return open(p,null,MetroCanteenRows.desk(route));}
    static boolean openIncident(ServerPlayer p,MetroCrime.Site site){return open(p,null,MetroIncidentRows.desk(site));}
    static boolean openPlayerMarket(ServerPlayer p,boolean deposit){return open(p,null,deposit?"LONJA_DEPOSIT":"LONJA_PICKUP");}
    static boolean openSalvage(ServerPlayer p){return open(p,null,"S02");}
    static boolean openChemical(ServerPlayer p){return open(p,null,"Q01");}
    static boolean open(ServerPlayer p){return open(p,WorkerNpc.Role.MARA);}
    static boolean open(ServerPlayer p,WorkerNpc.Role role){return role!=null&&open(p,role,role.name());}
    private static boolean open(ServerPlayer p,WorkerNpc.Role role,String desk){
        if(!accessible(p,role,desk))return false;
        sessions.put(p,new Session(UUID.randomUUID().toString(),now(p),role,desk));last.remove(p);lastPoll.remove(p);send(p,true);return true;
    }
    private static void send(ServerPlayer p,boolean open){
        var s=sessions.get(p);boolean live=s!=null&&accessible(p,s.role(),s.desk());
        var view=live?new View(true,WorkshopLedger.get(p.serverLevel()).credits(p.getUUID()),deskRows(p,s),s.desk()):new View(false,0,List.of());
        String json;
        try{json=view.encode();}
        catch(IllegalArgumentException invalid){
            // Never send a malformed or oversized packet into the player's client.
            com.mojang.logging.LogUtils.getLogger().warn("Invalid native desk snapshot: {}",invalid.getMessage());
            sessions.remove(p);last.remove(p);lastPoll.remove(p);
            p.sendSystemMessage(net.minecraft.network.chat.Component.literal("El puesto no pudo actualizar sus servicios. Vuelve a consultar."));
            json=new View(false,0,List.of()).encode();live=false;
        }
        PacketDistributor.sendToPlayer(p,new Snapshot(json,live?s.token():"",open));
    }
    private static List<Row> deskRows(ServerPlayer p,Session s){
        if(s.role()!=null)return FixerDesk.rows(p,s.role());
        var l=WorkshopLedger.get(p.serverLevel());
        if(MetroPulseGame.Side.parse(s.desk())!=null)return MetroPulseService.rows(p,s.desk());
        if(MetroSocialService.DESK.equals(s.desk()))return MetroSocialService.rows(p);
        if(MetroNeighborhoodRows.terminal(s.desk())!=null)return MetroNeighborhoodRows.rows(p,s.desk());
        if(ClinicProductionRows.DESK.equals(s.desk()))return ClinicProductionRows.rows(p);
        if(MetroTraumaService.terminal(s.desk())!=null)return MetroTraumaService.rows(p,s.desk());
        if(MetroNightRows.DESK.equals(s.desk()))return MetroNightRows.rows(l,p.getUUID(),p.getInventory(),36);
        var custody=MetroCustodyRows.parse(s.desk());if(custody!=null)return MetroCustodyRows.rows(l,p.getUUID(),p.getInventory(),36,custody);
        if(MetroTriageService.DESK.equals(s.desk()))return MetroTriageService.rows(p);
        if(MetroFoundryRows.DESK.equals(s.desk()))return MetroFoundryRows.rows(l,p.getUUID(),p.getInventory(),36,p.getInventory().selected,MetroFoundryService.busy(p.serverLevel()));
        var canteen=MetroCanteenRows.route(s.desk());if(canteen!=null)return MetroCanteenRows.rows(l,p.getUUID(),p.getInventory(),36,p.getInventory().selected,canteen);
        var site=MetroIncidentRows.site(s.desk());if(site!=null)return MetroIncidentRows.rows(l,p.getUUID(),p.getInventory(),36,p.getInventory().selected,site);
        return switch(s.desk()){case "S02"->SalvageService.rows(l,p.getUUID(),p.getInventory(),36);case "Q01"->ChemicalService.rows(l,p.getUUID(),p.getInventory(),36);case "LONJA_DEPOSIT","LONJA_PICKUP"->MetroMarketRows.rows(l,p.getUUID(),p.getInventory(),36,p.getInventory().selected,s.desk().equals("LONJA_DEPOSIT"));default->List.of();};
    }
    public static void register(RegisterPayloadHandlersEvent event){
        var reg=event.registrar("1");
        reg.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.FixerScreen.receive(packet));
        reg.playToServer(Request.TYPE,Request.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.valid())return;
            var s=sessions.get(p);long now=now(p);
            if(packet.id().equals("close")){if(s!=null&&s.token().equals(packet.token())){sessions.remove(p);last.remove(p);lastPoll.remove(p);}return;}
            var limit=packet.id().equals("refresh")?lastPoll:last;
            Long prior=limit.get(p);if(prior!=null&&now>=prior&&now-prior<5)return;limit.put(p,now);
            if(s==null||now<s.seen()||now-s.seen()>120||!accessible(p,s.role(),s.desk())){sessions.remove(p);send(p,false);return;}
            if(!s.token().equals(packet.token())){send(p,false);return;}
            if(packet.id().equals("refresh"))sessions.put(p,new Session(s.token(),now,s.role(),s.desk()));
            else{
                // Quote identity must still describe an enabled server-owned row.
                var row=FixerDesk.resolve(deskRows(p,s),packet.id(),packet.key());
                sessions.put(p,new Session(UUID.randomUUID().toString(),now,s.role(),s.desk()));
                if(row!=null&&row.id().equals("open_equipment")){
                    // Close the local desk before the equipment screen is opened.
                    sessions.remove(p);send(p,false);EquipmentNet.open(p);return;
                }
                if(row!=null){if(MetroPulseGame.Side.parse(s.desk())!=null)MetroPulseService.execute(p,row.id(),s.desk());else if(MetroSocialService.DESK.equals(s.desk()))MetroSocialService.execute(p,row.id());else if(MetroNeighborhoodRows.terminal(s.desk())!=null)MetroNeighborhoodRows.execute(p,row.id(),s.desk());else if(ClinicProductionRows.DESK.equals(s.desk()))ClinicProductionRows.execute(p,row.id());else if(MetroTraumaService.terminal(s.desk())!=null)MetroTraumaService.executeRow(p,row.id(),s.desk());else if(MetroNightRows.DESK.equals(s.desk()))MetroNightRows.execute(p,row.id());else if(MetroCustodyRows.parse(s.desk())!=null)MetroCustodyRows.execute(p,row.id(),MetroCustodyRows.parse(s.desk()));else if(MetroTriageService.DESK.equals(s.desk()))MetroTriageService.executeRow(p,row.id());else if(MetroFoundryRows.DESK.equals(s.desk()))MetroFoundryRows.execute(p,row.id());else if(MetroCanteenRows.route(s.desk())!=null)MetroCanteenRows.execute(p,row.id(),MetroCanteenRows.route(s.desk()));else if(MetroIncidentRows.site(s.desk())!=null)MetroIncidentRows.execute(p,row.id(),MetroIncidentRows.site(s.desk()));else if(s.role()!=null)FixerDesk.execute(p,row.id());else if(s.desk().equals("S02"))SalvageService.execute(p,row.id());else if(s.desk().equals("Q01"))ChemicalService.execute(p,row.id());else if(s.desk().equals("LONJA_DEPOSIT")||s.desk().equals("LONJA_PICKUP"))MetroMarketRows.execute(p,row.id(),s.desk().equals("LONJA_DEPOSIT"));}
            }
            send(p,false);
        });
    }
}
