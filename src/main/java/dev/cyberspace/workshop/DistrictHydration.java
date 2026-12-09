package dev.cyberspace.workshop;
import java.util.WeakHashMap;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class DistrictHydration {
    private static final WeakHashMap<ServerPlayer,Integer> last=new WeakHashMap<>();
    private DistrictHydration(){}
    static boolean eligible(ServerPlayer p){
        var level=p.serverLevel();
        if(level!=level.getServer().overworld()||!p.isAlive()||p.isCreative()||p.isSpectator())return false;
        var l=WorkshopLedger.get(level);return available(l,UrbanDistrict.signal(level,l),p.position());
    }
    static boolean available(WorkshopLedger l,boolean signal,net.minecraft.world.phys.Vec3 pos){return signal&&l.mapBound()&&!l.alphaProvisioning()&&!l.metroProvisioning()&&l.agriculture.enabled()&&SewerZone.playerArea(l,pos);}
    public record Snapshot(int water) implements CustomPacketPayload{
        public static final Type<Snapshot> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("cyberspace","hydration"));
        public static final StreamCodec<ByteBuf,Snapshot> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Snapshot::water,Snapshot::new);
        public Type<? extends CustomPacketPayload> type(){return TYPE;}
    }
    public static void register(RegisterPayloadHandlersEvent e){
        e.registrar("1").playToClient(Snapshot.TYPE,Snapshot.CODEC,(packet,ctx)->dev.cyberspace.client.HydrationClient.receive(packet));
    }
    static void update(ServerPlayer p){
        int w=eligible(p)?WorkshopLedger.get(p.serverLevel()).hydration.water(p.getUUID()):-1;
        if(!java.util.Objects.equals(last.put(p,w),w))PacketDistributor.sendToPlayer(p,new Snapshot(w));
    }
    public static void tick(ServerTickEvent.Post e){
        boolean second=e.getServer().getTickCount()%20==0;
        for(var p:e.getServer().getPlayerList().getPlayers()){
            if(eligible(p)){
                var l=WorkshopLedger.get(p.serverLevel());var id=p.getUUID();
                if(second){l.hydration.tick(id,p.isSprinting());l.setDirty();}
                if(l.hydration.water(id)==0&&p.isSprinting())p.setSprinting(false);
            }
            if(second)update(p);
        }
    }
    public static void eaten(LivingEntityUseItemEvent.Finish e){
        if(e.getEntity() instanceof ServerPlayer p&&eligible(p)&&e.getItem().is(WorkshopContent.TAINTED_BEET.get())){p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER,300,0));if(p.getRandom().nextInt(100)<35)p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON,100,0));}
        if(e.getEntity() instanceof ServerPlayer p&&eligible(p)&&e.getItem().is(Items.BEETROOT)){
            var l=WorkshopLedger.get(p.serverLevel());if(l.hydration.drink(p.getUUID(),1)){l.setDirty();update(p);}
        }
    }
}
