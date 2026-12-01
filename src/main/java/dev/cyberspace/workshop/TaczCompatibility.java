package dev.cyberspace.workshop;

import java.lang.reflect.Method;
import java.util.Optional;
import dev.cyberspace.core.CombatRules.Weapon;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.server.level.ServerPlayer;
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
 * Optional TaCZ 1.21.1 presentation bridge. Cyberspace remains the action authority.
 * No TaCZ class in the public signatures, no dependency when absent.
 * Preview equipment is inert. Managed equipment uses only native district action resolution.
 */
public final class TaczCompatibility {
    static final String PREVIEW="nd_preview", MANAGED="nd_arsenal";
    private static final String API="com.tacz.guns.api.";
    private static final String EVENTS=API+"event.common.";
    private static Bridge bridge;
    private static Builder builder;
    private record Builder(Method create,Method id,Method mode,Method ammo,Method build,Object semi,Method mirror,Method lock){}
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
            var b=type(API+"item.builder.GunItemBuilder");var mode=type(API+"item.gun.FireMode");
            Builder factory=new Builder(b.getMethod("create"),b.getMethod("setId",ResourceLocation.class),b.getMethod("setFireMode",mode),
                b.getMethod("setAmmoCount",int.class),b.getMethod("build"),mode.getField("SEMI").get(null),gun.getMethod("setCurrentAmmoCount",ItemStack.class,int.class),gun.getMethod("setAttachmentLock",ItemStack.class,boolean.class));
            var hooks=new java.util.ArrayList<Hook>();
            for(String name:java.util.List.of("GunShootEvent","GunFireEvent","GunMeleeEvent","GunReloadEvent")){
                var c=type(EVENTS+name).asSubclass(Event.class);
                requireCancelable(c);
                var actor=c.getMethod(name.equals("GunReloadEvent")?"getEntity":"getShooter");
                var stack=c.getMethod("getGunItemStack");var side=c.getMethod("getLogicalSide");
                hooks.add(new Hook(c,e->{
                    var entity=(Entity)invoke(actor,e);var item=(ItemStack)invoke(stack,e);
                    if(invoke(side,e)!=LogicalSide.SERVER){
                        if(externalDistrictItem(item)&&dev.cyberspace.client.TaczPresentationClient.relay(entity,item,name))((ICancellableEvent)e).setCanceled(true);
                        return;
                    }
                    if(protectedEntity(entity)||externalDistrictItem(item)){
                        ((ICancellableEvent)e).setCanceled(true);
                        if(entity instanceof ServerPlayer p&&p.serverLevel().getServer().isSameThread()&&item==p.getMainHandItem()&&managedWeapon(item)!=null&&enabled()){
                            if(name.equals("GunShootEvent")&&DistrictCombat.inStreet(p))DistrictCombat.fire(p);
                            else if(name.equals("GunReloadEvent")&&DistrictCombat.eligible(p))DistrictCombat.reload(p);
                        }
                    }
                }));
            }
            var hit=type(EVENTS+"EntityHurtByGunEvent$Pre").asSubclass(Event.class);requireCancelable(hit);
            var victim=hit.getMethod("getHurtEntity");var attacker=hit.getMethod("getAttacker");var side=hit.getMethod("getLogicalSide");var id=hit.getMethod("getGunId");
            hooks.add(new Hook(hit,e->{
                if(invoke(side,e)!=LogicalSide.SERVER)return;
                if(protectedEntity((Entity)invoke(victim,e))||protectedEntity((Entity)invoke(attacker,e))||districtId((ResourceLocation)invoke(id,e))||(invoke(attacker,e) instanceof LivingEntity living&&externalDistrictItem(living.getMainHandItem())))((ICancellableEvent)e).setCanceled(true);
            }));
            // Resolve every required interface before registering any listener.
            bridge=checked;builder=factory;
            for(var hook:hooks)subscribe(hook.type(),hook.callback());
            com.mojang.logging.LogUtils.getLogger().info("NEON DISTRICT: TaCZ compatibility guard installed (native authority, optional presentation)");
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
    static boolean enabled(){return installed()&&Boolean.getBoolean("cyberspace.tacz.presentation");}
    static boolean districtId(ResourceLocation id){return previewId(id)||id!=null&&MANAGED.equals(id.getNamespace());}
    static boolean externalDistrictItem(ItemStack stack){return gunId(stack).map(id->districtId(id)||taggedAsset(stack,id)).orElse(false);}
    private static boolean taggedAsset(ItemStack stack,ResourceLocation id){var data=stack.get(DataComponents.CUSTOM_DATA);if(data==null)return false;var t=data.copyTag();return t.getBoolean("NdManaged")&&id.toString().equals(t.getString("NdPresentationId"));}
    static ResourceLocation managedId(Weapon w){return ResourceLocation.fromNamespaceAndPath(MANAGED,w.id);}
    static boolean lab(){return Boolean.getBoolean("cyberspace.arsenal.lab");}
    static boolean playable(ItemStack stack,Weapon w){if(w==null||stack.isEmpty())return false;if(lab())return true;var id=selectedId(w);return id!=null&&!districtId(id)&&managedWeapon(stack)==w&&gunId(stack).filter(id::equals).isPresent();}
    static ResourceLocation selectedId(Weapon w){
        String selected=System.getProperty("cyberspace.tacz.asset."+w.id,"");
        if(selected.isBlank())selected=lab()?managedId(w).toString():dev.cyberspace.core.WeaponProgression.stockAsset(w);
        if(selected==null)return null;
        var id=ResourceLocation.tryParse(selected);if(id==null||previewId(id)||!lab()&&districtId(id))return null;return id;
    }
    static Weapon managedWeapon(ItemStack stack){
        if(!enabled())return null;
        var id=gunId(stack).orElse(null);if(id==null||previewId(id))return null;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if(data==null||!data.copyTag().getBoolean("NdManaged"))return null;
        var tag=data.copyTag();
        if(tag.contains("NdWeapon")){
            var w=Weapon.parse(tag.getString("NdWeapon"));
            return w!=null&&!w.melee()&&taggedAsset(stack,id)?w:null;
        }
        var w=MANAGED.equals(id.getNamespace())?Weapon.parse(id.getPath()):null;return w!=null&&!w.melee()?w:null;
    }
    public static boolean matchesManaged(ItemStack stack,String weaponId){var w=managedWeapon(stack);return w!=null&&(weaponId==null||w.id.equals(weaponId));}
    public static boolean isPresentationItem(ItemStack stack){return externalDistrictItem(stack);}
    public static ItemStack createManaged(Weapon w){
        return createManaged(w,selectedId(w));
    }
    /** Server-controlled asset selection. Never exposed as an arbitrary client input. */
    static ItemStack createManaged(Weapon w,ResourceLocation asset){
        if(!enabled()||w.melee()||asset==null||previewId(asset)||!hasIndex(asset))return ItemStack.EMPTY;
        Object b=invoke(builder.create(),null);invoke(builder.id(),b,asset);invoke(builder.mode(),b,builder.semi());invoke(builder.ammo(),b,0);
        var stack=(ItemStack)invoke(builder.build(),b);if(stack.isEmpty())return stack;
        var old=stack.get(DataComponents.CUSTOM_DATA);var tag=old==null?new CompoundTag():old.copyTag();
        tag.putBoolean("NdManaged",true);tag.putString("NdWeapon",w.id);tag.putString("NdPresentationId",asset.toString());tag.putInt("NdMagazine",0);stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        invoke(builder.lock(),stack.getItem(),stack,true);
        return stack;
    }
    static void mirror(ItemStack stack,Weapon w,int count){
        if(managedWeapon(stack)==w)invoke(builder.mirror(),stack.getItem(),stack,Math.clamp(count,0,w.capacity));
    }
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
