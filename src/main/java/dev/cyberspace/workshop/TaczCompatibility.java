package dev.cyberspace.workshop;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import dev.cyberspace.game.StreetNpc;

/**
 * Optional TaCZ 1.21.1 bridge. Read-only operator and protected boundary.
 * No TaCZ class in the public signatures, no dependency when absent.
 * Preview equipment cannot execute attacks, even outside the district.
 */
public final class TaczCompatibility {
    static final String PREVIEW="nd_preview";
    private static final String API="com.tacz.guns.api.";
    private static final String EVENTS=API+"event.common.";
    private static Bridge bridge;
    private TaczCompatibility(){}
    public static void setup(FMLCommonSetupEvent event){
        if(ModList.get().isLoaded("tacz"))event.enqueueWork(TaczCompatibility::install);
    }
    static boolean installed(){return bridge!=null;}
    private static Class<?> type(String name)throws ClassNotFoundException{return Class.forName(name,false,TaczCompatibility.class.getClassLoader());}
    private record Bridge(Class<?> gun,Method gunId,Method magazine,Method operator,Method aiming,Method reloadState,Method reloadType,Method reloadCountdown,Method cooldown,Method index){}
    private record Hook(Class<? extends Event> type,Consumer<Event> callback){}
    private static void install(){
        if(bridge!=null)return;
        try{
            Class<?> gun=type(API+"item.IGun"),operator=type(API+"entity.IGunOperator");
            Bridge checked=new Bridge(gun,gun.getMethod("getGunId",ItemStack.class),gun.getMethod("getCurrentAmmoCount",ItemStack.class),
                operator.getMethod("fromLivingEntity",LivingEntity.class),operator.getMethod("getSynIsAiming"),operator.getMethod("getSynReloadState"),type(API+"entity.ReloadState").getMethod("getStateType"),type(API+"entity.ReloadState").getMethod("getCountDown"),operator.getMethod("getSynShootCoolDown"),
                type(API+"TimelessAPI").getMethod("getCommonGunIndex",ResourceLocation.class));
            var hooks=new java.util.ArrayList<Hook>();
            for(String name:java.util.List.of("GunShootEvent","GunFireEvent","GunMeleeEvent","GunReloadEvent")){
                var c=type(EVENTS+name).asSubclass(Event.class);
                requireCancelable(c);
                var actor=c.getMethod(name.equals("GunReloadEvent")?"getEntity":"getShooter");
                var stack=c.getMethod("getGunItemStack");var side=c.getMethod("getLogicalSide");
                hooks.add(new Hook(c,e->{
                    if(invoke(side,e)!=LogicalSide.SERVER)return;
                    var entity=(Entity)invoke(actor,e);var item=(ItemStack)invoke(stack,e);
                    if(protectedEntity(entity)||preview(item))((ICancellableEvent)e).setCanceled(true);
                }));
            }
            var hit=type(EVENTS+"EntityHurtByGunEvent$Pre").asSubclass(Event.class);requireCancelable(hit);
            var victim=hit.getMethod("getHurtEntity");var attacker=hit.getMethod("getAttacker");var side=hit.getMethod("getLogicalSide");var id=hit.getMethod("getGunId");
            hooks.add(new Hook(hit,e->{
                if(invoke(side,e)!=LogicalSide.SERVER)return;
                if(protectedEntity((Entity)invoke(victim,e))||protectedEntity((Entity)invoke(attacker,e))||previewId((ResourceLocation)invoke(id,e)))((ICancellableEvent)e).setCanceled(true);
            }));
            // Resolve every required interface before registering any listener.
            bridge=checked;
            for(var hook:hooks)subscribe(hook.type(),hook.callback());
            com.mojang.logging.LogUtils.getLogger().info("NEON DISTRICT: TaCZ compatibility guard installed (preview only)");
        }catch(ReflectiveOperationException|LinkageError e){throw new IllegalStateException("Unsupported TaCZ API; refuse a second combat backend",e);}
    }
    private static void requireCancelable(Class<?> type){if(!ICancellableEvent.class.isAssignableFrom(type))throw new IllegalStateException("Expected cancellable TaCZ event "+type.getName());}
    private static <E extends Event> void subscribe(Class<E> event,Consumer<Event> callback){
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST,false,event,callback::accept);
    }
    private static Object invoke(Method method,Object target,Object... args){
        try{return method.invoke(target,args);}catch(ReflectiveOperationException e){throw new IllegalStateException("TaCZ API call failed: "+method.getName(),e);}
    }
    static boolean protectedEntity(Entity e){
        if(e==null||!(e.level() instanceof ServerLevel l))return false;
        if(e instanceof StreetNpc||e instanceof WorkerNpc)return true;
        return l==l.getServer().overworld()&&DistrictFactions.inside(e.position())&&WorkshopLedger.get(l).mapBound();
    }
    static boolean previewId(ResourceLocation id){return id!=null&&PREVIEW.equals(id.getNamespace());}
    static boolean preview(ItemStack stack){return gunId(stack).map(TaczCompatibility::previewId).orElse(false);}
    static Optional<ResourceLocation> gunId(ItemStack stack){
        if(bridge==null||stack==null||stack.isEmpty()||!bridge.gun().isInstance(stack.getItem()))return Optional.empty();
        return Optional.ofNullable((ResourceLocation)invoke(bridge.gunId(),stack.getItem(),stack));
    }
    record Snapshot(ResourceLocation id,int magazine,boolean aiming,String reload,long reloadMillis,long cooldown){}
    static Optional<Snapshot> snapshot(LivingEntity entity){
        if(bridge==null||entity==null||entity.level().isClientSide())return Optional.empty();
        var stack=entity.getMainHandItem();var id=gunId(stack);if(id.isEmpty())return Optional.empty();
        Object operator=invoke(bridge.operator(),null,entity);Object state=invoke(bridge.reloadState(),operator);
        int magazine=(Integer)invoke(bridge.magazine(),stack.getItem(),stack);
        long cooldown=(Long)invoke(bridge.cooldown(),operator);
        return Optional.of(new Snapshot(id.get(),magazine,(Boolean)invoke(bridge.aiming(),operator),state==null?"NOT_RELOADING":((Enum<?>)invoke(bridge.reloadType(),state)).name(),state==null?0:Math.max(0,(Long)invoke(bridge.reloadCountdown(),state)),Math.max(0,cooldown)));
    }
    static boolean hasIndex(ResourceLocation id){return bridge!=null&&((Optional<?>)invoke(bridge.index(),null,id)).isPresent();}
}
