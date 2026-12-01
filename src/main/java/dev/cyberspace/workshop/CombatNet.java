package dev.cyberspace.workshop;

import com.google.gson.Gson;
import io.netty.buffer.ByteBuf;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Private HUD snapshot and reload input only; never accepts hit position or weapon stats. */
public final class CombatNet {
    private CombatNet(){}
    private static final Gson GSON=new Gson();
    private static final WeakHashMap<ServerPlayer,View> last=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> lastReload=new WeakHashMap<>();
    public record View(boolean visible,String weapon,int ammo,int capacity,int stamina,String sponsor,String target,long seconds,String state,boolean street){
        static View offline(){return new View(false,"",0,0,100,"","",0,"",false);}
        public boolean valid(){return weapon!=null&&weapon.length()<=80&&sponsor!=null&&sponsor.length()<=80&&target!=null&&target.length()<=16&&state!=null&&state.length()<=40&&ammo>=0&&ammo<=capacity&&capacity<=20&&stamina>=0&&stamina<=100&&seconds>=0&&seconds<=600;}
        public static View decode(String text){if(text==null||text.length()>1024)throw new IllegalArgumentException("Oversize combat view");var view=GSON.fromJson(text,View.class);if(view==null||!view.valid())throw new IllegalArgumentException("Invalid combat view");return view;}
    }
    public record Snapshot(String json) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","combat_view"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.STRING_UTF8,Snapshot::json,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Reload(boolean request) implements CustomPacketPayload{
        public static final Type<Reload> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","combat_reload"));
        public static final StreamCodec<ByteBuf,Reload> CODEC=StreamCodec.composite(ByteBufCodecs.BOOL,Reload::request,Reload::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public record Use(boolean request) implements CustomPacketPayload{
        public static final Type<Use> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","combat_use"));
        public static final StreamCodec<ByteBuf,Use> CODEC=StreamCodec.composite(ByteBufCodecs.BOOL,Use::request,Use::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    private static final WeakHashMap<ServerPlayer,Long> lastUse=new WeakHashMap<>();
    public static void register(RegisterPayloadHandlersEvent e){
        var registrar=e.registrar("2");
        registrar.playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.CombatClient.receive(packet));
        registrar.playToServer(Use.TYPE,Use.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.request()||TaczCompatibility.managedWeapon(p.getMainHandItem())==null)return;
            long now=p.serverLevel().getGameTime();Long old=lastUse.get(p);if(old!=null&&now>=old&&now-old<5)return;
            lastUse.put(p,now);DistrictCombat.fire(p);update(p);
        });
        registrar.playToServer(Reload.TYPE,Reload.CODEC,(packet,ctx)->{
            if(!(ctx.player() instanceof ServerPlayer p)||!packet.request())return;
            long now=p.serverLevel().getGameTime();Long old=lastReload.get(p);if(old!=null&&now>=old&&now-old<5)return;
            lastReload.put(p,now);DistrictCombat.reload(p);update(p);
        });
    }
    static void update(ServerPlayer p){
        var view=DistrictCombat.view(p);if(!view.equals(last.put(p,view)))PacketDistributor.sendToPlayer(p,new Snapshot(GSON.toJson(view)));
    }
    static void clear(){last.clear();lastReload.clear();lastUse.clear();}
}
