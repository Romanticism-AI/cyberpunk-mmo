package dev.cyberspace.workshop;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Militech is a distinct protected municipal-contract actor, not a gang or a worker. */
public final class MilitechGuard extends PathfinderMob {
    private int post;
    BlockPos destination;
    private String activity="";
    public MilitechGuard(EntityType<? extends PathfinderMob> type,Level level){super(type,level);setPersistenceRequired();}
    public static AttributeSupplier.Builder attributes(){return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH,24).add(Attributes.MOVEMENT_SPEED,.28).add(Attributes.FOLLOW_RANGE,48);}
    @Override protected void registerGoals(){}
    void assign(int n){n=Math.max(0,Math.min(MilitechSecurity.POSTS.size()-1,n));post=n<MilitechSecurity.LEGACY_POSTS?n:n+1;activity="";activity(n>=6?"Control de tránsito":"Patrulla");setCustomNameVisible(true);}
    void assignGate(){post=MilitechSecurity.LEGACY_POSTS;activity="";activity("Control S03");setCustomNameVisible(true);}
    void activity(String text){if(!text.equals(activity)){activity=text;setCustomName(Component.literal("Militech · M0"+(post+1)+" · "+text));}}
    @Override public boolean hurt(DamageSource s,float amount){return false;}
    @Override protected InteractionResult mobInteract(Player p,InteractionHand h){
        if(h!=InteractionHand.MAIN_HAND)return InteractionResult.PASS;
        if(level().isClientSide)return InteractionResult.SUCCESS;
        if(p instanceof ServerPlayer sp){var w=WorkshopLedger.get(sp.serverLevel());if(post==MilitechSecurity.LEGACY_POSTS){sp.sendSystemMessage(Component.literal(DangerZones.permitted(sp,DangerZones.Zone.YARD)?"Militech · Adelante. El sitio no está bajo nuestra protección.":"Militech · Aliado de Chatarreros, permiso S03 vigente o N15 y 12 encargos de Mara. No puedes pasar."));return InteractionResult.CONSUME;}if(post>=MilitechSecurity.LEGACY_POSTS+5){
            int slot=post-1;
            if(slot<MilitechSecurity.POSTS.size())for(var site:MetroCrime.Site.values())for(boolean bonded:new boolean[]{false,true}){
                if(bonded&&site!=MetroCrime.Site.PUERTO||!MilitechSecurity.POSTS.get(slot).equals(MetroCustody.guardPost(site,bonded))||!w.security.assigned(getUUID(),MetroCustody.guardPost(site,bonded)))continue;
                if(!FixerNet.openCustody(sp,site,bonded))sp.sendSystemMessage(Component.literal("Militech · "+w.custodyStatus(site)+". Las calles permanecen abiertas."));
                return InteractionResult.CONSUME;
            }
        }
        if(post>=6&&post<MilitechSecurity.LEGACY_POSTS+5){sp.sendSystemMessage(Component.literal("Militech · El tránsito exterior está suspendido por orden de control de infraestructura. El distrito permanece abierto. Cruzar el perímetro sin autorización registra una infracción."));return InteractionResult.CONSUME;}sp.sendSystemMessage(Component.literal("Militech · civiles y comercios protegidos. Caza U01 y encargos autorizados de Mara permitidos. "+(w.security.flagged(sp.getUUID(),w.activeTicks())?"Estás bajo vigilancia temporal.":"Sin alerta activa.")));}
        return InteractionResult.CONSUME;
    }
    @Override public void tick(){super.tick();if(level() instanceof ServerLevel l&&tickCount%20==0&&!WorkshopLedger.get(l).security.owns(getUUID())&&!WorkshopLedger.get(l).danger.ownsGate(getUUID()))discard();}
    @Override public void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);t.putInt("Post",post);}
    @Override public void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);int saved=t.getInt("Post");if(saved==MilitechSecurity.LEGACY_POSTS)assignGate();else assign(saved>MilitechSecurity.LEGACY_POSTS?saved-1:saved);}
}
