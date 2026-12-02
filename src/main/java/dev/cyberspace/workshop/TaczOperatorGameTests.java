package dev.cyberspace.workshop;

import com.mojang.logging.LogUtils;
import dev.cyberspace.Cyberspace;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Optional API contract probe only. It neither executes weapon actions nor registers a second backend. */
@GameTestHolder(Cyberspace.ID)
@PrefixGameTestTemplate(false)
public final class TaczOperatorGameTests {
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void taczOperatorProbe(GameTestHelper h) {
        if(!ModList.get().isLoaded("tacz")) {h.succeed();return;}
        var npc=Cyberspace.NPC.get().create(h.getLevel());
        h.assertTrue(npc!=null,"Native NPC created in TaCZ profile");
        try {
            Class<?> operator=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Class<?> item=Class.forName("com.tacz.guns.api.item.IGun");
            h.assertTrue(operator.isInterface()&&item.isInterface(),"Both published API interfaces resolve");
            var factory=operator.getMethod("fromLivingEntity",LivingEntity.class);
            Object handle=factory.invoke(null,npc);
            h.assertTrue(operator.isInstance(handle),"Operator available on NEON DISTRICT NPC");
            // Discover methods without calling mutators or exposing foreign weapons in the district.
            var names=java.util.Arrays.stream(operator.getMethods()).map(java.lang.reflect.Method::getName).collect(java.util.stream.Collectors.toSet());
            h.assertTrue(names.contains("shoot")&&names.contains("reload")&&names.contains("aim"),"Expected operator operations");
            LogUtils.getLogger().info("CV_GT_PASS tacz_operator_probe");
            h.succeed();
        } catch(ReflectiveOperationException | LinkageError ex) {
            h.fail("TaCZ API is incompatible: "+ex);
        } finally {if(npc!=null)npc.discard();}
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void taczPreviewEquipment(GameTestHelper h){
        if(!ModList.get().isLoaded("tacz")){h.succeed();return;}
        var npc=Cyberspace.NPC.get().create(h.getLevel());
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        h.assertTrue(npc!=null&&TaczCompatibility.installed(),"TaCZ guard installed");
        try{
            var builder=Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            var mode=Class.forName("com.tacz.guns.api.item.gun.FireMode");
            var semimode=mode.getField("SEMI").get(null);
            var operator=Class.forName("com.tacz.guns.api.entity.IGunOperator");
            var factory=operator.getMethod("fromLivingEntity",LivingEntity.class);
            var hand=net.minecraft.world.entity.EquipmentSlot.MAINHAND;
            var idType=net.minecraft.resources.ResourceLocation.class;
            for(String key:java.util.List.of("vector_c3","inductor_t4")){
                var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(TaczCompatibility.PREVIEW,key);
                h.assertTrue(TaczCompatibility.hasIndex(id),"Custom pack index "+key);
                Object b=builder.getMethod("create").invoke(null);
                builder.getMethod("setId",idType).invoke(b,id);
                builder.getMethod("setFireMode",mode).invoke(b,semimode);
                builder.getMethod("setAmmoCount",int.class).invoke(b,0);
                var item=(net.minecraft.world.item.ItemStack)builder.getMethod("build").invoke(b);
                h.assertTrue(!item.isEmpty()&&TaczCompatibility.preview(item),"Real TaCZ custom item "+key);
                npc.setItemSlot(hand,item.copy());player.setItemSlot(hand,item.copy());
                h.assertTrue(operator.isInstance(factory.invoke(null,npc))&&operator.isInstance(factory.invoke(null,player)),"Shared entity operator");
                h.assertTrue(TaczCompatibility.snapshot(npc).orElseThrow().id().equals(id)&&TaczCompatibility.snapshot(player).orElseThrow().id().equals(id),"Same item identity for both actors");
                h.assertTrue(TaczCompatibility.snapshot(npc).orElseThrow().magazine()==0&&TaczCompatibility.snapshot(player).orElseThrow().magazine()==0,"Preview empty");
                // Exercise actual registered event hooks, not firing or mutation.
                for(String name:java.util.List.of("GunShootEvent","GunFireEvent","GunMeleeEvent","GunReloadEvent")){
                    var event=Class.forName("com.tacz.guns.api.event.common."+name);
                    for(var actor:java.util.List.<LivingEntity>of(npc,player)){
                        var instance=(net.neoforged.bus.api.Event)event.getConstructor(LivingEntity.class,net.minecraft.world.item.ItemStack.class,net.neoforged.fml.LogicalSide.class)
                            .newInstance(actor,actor.getMainHandItem(),net.neoforged.fml.LogicalSide.SERVER);
                        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(instance);
                        h.assertTrue(((net.neoforged.bus.api.ICancellableEvent)instance).isCanceled(),"Preview denied before external resource consumption: "+name);
                    }
                }
                var hit=Class.forName("com.tacz.guns.api.event.common.EntityHurtByGunEvent$Pre");
                var constructor=hit.getConstructor(net.minecraft.world.entity.Entity.class,net.minecraft.world.entity.Entity.class,LivingEntity.class,idType,idType,
                    float.class,org.apache.commons.lang3.tuple.Pair.class,boolean.class,float.class,net.neoforged.fml.LogicalSide.class);
                var event=(net.neoforged.bus.api.Event)constructor.newInstance(npc,player,npc,id,id,0f,null,false,1f,net.neoforged.fml.LogicalSide.SERVER);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
                h.assertTrue(((net.neoforged.bus.api.ICancellableEvent)event).isCanceled(),"No external preview impact settles district combat");
                h.assertTrue(TaczCompatibility.snapshot(npc).orElseThrow().magazine()==0&&TaczCompatibility.snapshot(player).orElseThrow().magazine()==0,"No ammo mutation after guard");
            }
            h.assertTrue(TaczCompatibility.protectedEntity(npc)&&!TaczCompatibility.preview(net.minecraft.world.item.ItemStack.EMPTY),"Managed NPC protected; empty hand not external equipment");
            LogUtils.getLogger().info("CV_GT_PASS tacz_preview_equipment");h.succeed();
        }catch(ReflectiveOperationException|LinkageError ex){h.fail("TaCZ custom preview API mismatch: "+ex);}
        finally{if(npc!=null)npc.discard();player.discard();}
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void taczManagedArsenal(GameTestHelper h){
        if(!ModList.get().isLoaded("tacz")){h.succeed();return;}
        h.assertTrue(TaczCompatibility.enabled(),"Managed presentation enabled in isolated profile");
        var npc=Cyberspace.NPC.get().create(h.getLevel());
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        try{
            int count=0;
            for(var w:dev.cyberspace.core.CombatRules.Weapon.values()){
                var item=CombatArsenal.preferred(w);
                if(w.melee()){h.assertTrue(item.is(CombatArsenal.item(w)),"Melee remains native");continue;}
                count++;
                h.assertTrue(TaczCompatibility.hasIndex(TaczCompatibility.managedId(w))&&TaczCompatibility.managedWeapon(item)==w,"All ranged catalog indices and real items: "+w.id);
                h.assertTrue(CombatArsenal.weapon(item)==w&&CombatArsenal.magazine(item,w)==0,"New managed item empty");
                var bag=new net.minecraft.world.SimpleContainer(4);
                bag.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),w.scrap));
                bag.setItem(1,new net.minecraft.world.item.ItemStack(WorkshopContent.ELECTRONICS.get(),w.electronics));
                h.assertTrue(CombatArsenal.craft(bag,4,item,1,w.scrap,w.electronics),"Material transaction with component-bearing item");
                var gun=bag.getItem(0);
                h.assertTrue(TaczCompatibility.managedWeapon(gun)==w&&InventoryOps.count(bag,4,WorkshopContent.SCRAP.get())==0&&InventoryOps.count(bag,4,WorkshopContent.ELECTRONICS.get())==0,"Managed identity retained after craft");
                bag.setItem(1,new net.minecraft.world.item.ItemStack(CombatArsenal.ammo(w),w.capacity+2));
                h.assertTrue(CombatArsenal.reload(bag,4,gun,w)==w.capacity&&InventoryOps.count(bag,4,CombatArsenal.ammo(w))==2,"One native reload");
                npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,gun.copy());
                player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,gun);
                h.assertTrue(TaczCompatibility.snapshot(npc).orElseThrow().magazine()==w.capacity&&TaczCompatibility.snapshot(player).orElseThrow().magazine()==w.capacity,"Mirrored count for player and NPC");
                int cost=dev.cyberspace.core.CombatRules.ammoCost(w,false);
                h.assertTrue(CombatArsenal.consume(gun,w,cost)&&CombatArsenal.magazine(gun,w)==w.capacity-cost&&TaczCompatibility.snapshot(player).orElseThrow().magazine()==w.capacity-cost,"Same authoritative resource action");
                h.assertTrue(CombatArsenal.magazine(npc.getMainHandItem(),w)==w.capacity,"Independent actor equipment");
                h.assertTrue(!CombatArsenal.consume(gun,w,w.capacity+1)&&CombatArsenal.magazine(gun,w)==w.capacity-cost,"No over-consumption");
                var nativeItem=CombatArsenal.convert(gun,false);var restored=CombatArsenal.convert(nativeItem,true);
                h.assertTrue(nativeItem.is(CombatArsenal.item(w))&&TaczCompatibility.managedWeapon(restored)==w&&CombatArsenal.magazine(restored,w)==w.capacity-cost,"Reversible presentation without ammo gain");
                var packed=new net.minecraft.world.SimpleContainer(3);
                packed.setItem(0,new net.minecraft.world.item.ItemStack(WorkshopContent.SCRAP.get(),w.scrap+1));
                packed.setItem(1,new net.minecraft.world.item.ItemStack(WorkshopContent.ELECTRONICS.get(),w.electronics+1));
                packed.setItem(2,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE,64));
                h.assertTrue(!CombatArsenal.craft(packed,3,item,1,w.scrap,w.electronics)&&InventoryOps.count(packed,3,WorkshopContent.SCRAP.get())==w.scrap+1,"Full inventory preserves materials");
                // External gun state cannot award native resources.
                var iGun=Class.forName("com.tacz.guns.api.item.IGun");
                iGun.getMethod("setCurrentAmmoCount",net.minecraft.world.item.ItemStack.class,int.class).invoke(gun.getItem(),gun,w.capacity);
                h.assertTrue(CombatArsenal.magazine(gun,w)==w.capacity-cost,"External mirror never becomes authoritative");
                var eventClass=Class.forName("com.tacz.guns.api.event.common.GunFireEvent");
                var event=(net.neoforged.bus.api.Event)eventClass.getConstructor(LivingEntity.class,net.minecraft.world.item.ItemStack.class,net.neoforged.fml.LogicalSide.class)
                    .newInstance(npc,npc.getMainHandItem(),net.neoforged.fml.LogicalSide.SERVER);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
                h.assertTrue(((net.neoforged.bus.api.ICancellableEvent)event).isCanceled(),"No duplicate external execution on NPC");
            }
            h.assertTrue(count==8,"All eight ranged weapons represented");
            // Built-in third-party model: verify presentation can be reused without copying or editing assets.
            var w=dev.cyberspace.core.CombatRules.Weapon.SIDEARM;
            var existing=net.minecraft.resources.ResourceLocation.parse("tacz:glock_17");
            h.assertTrue(TaczCompatibility.hasIndex(existing),"Bundled TaCZ test asset present");
            var external=TaczCompatibility.createManaged(w,existing);
            h.assertTrue(TaczCompatibility.managedWeapon(external)==w&&TaczCompatibility.gunId(external).orElseThrow().equals(existing),"Existing asset mapped to separate district identity");
            var lockApi=Class.forName("com.tacz.guns.api.item.IGun");
            h.assertTrue((Boolean)lockApi.getMethod("hasAttachmentLock",net.minecraft.world.item.ItemStack.class).invoke(external.getItem(),external),"External refit locked until native economy adapter exists");
            CombatArsenal.magazine(external,w,3);WeaponQuality.write(external,w,2);WeaponFirmware.write(external,WeaponFirmware.Module.RECOVERY);npc.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND,external.copy());
            h.assertTrue(TaczCompatibility.snapshot(npc).orElseThrow().magazine()==3,"Original bundled asset equipment");
            var nativeForm=CombatArsenal.convert(external,false);
            h.assertTrue(nativeForm.is(CombatArsenal.item(w))&&CombatArsenal.magazine(nativeForm,w)==3&&WeaponQuality.tier(nativeForm,w)==2&&WeaponFirmware.installed(nativeForm,w)==WeaponFirmware.Module.RECOVERY,"Unchanged native RPG identity and module");
            var raw=Class.forName("com.tacz.guns.api.item.builder.GunItemBuilder");
            var rb=raw.getMethod("create").invoke(null);raw.getMethod("setId",net.minecraft.resources.ResourceLocation.class).invoke(rb,existing);
            var unmanaged=(net.minecraft.world.item.ItemStack)raw.getMethod("build").invoke(rb);
            h.assertTrue(TaczCompatibility.managedWeapon(unmanaged)==null&&!TaczCompatibility.externalDistrictItem(unmanaged),"Unmanaged upstream asset is not silently a district item");
            LogUtils.getLogger().info("CV_GT_PASS tacz_external_asset_mapping");
            h.assertTrue(new CombatNet.Visual("sidearm","shoot").valid()&&new CombatNet.Visual("tech_lance","reload").valid()&&!new CombatNet.Visual("sidearm","external_attack").valid()&&!new CombatNet.Visual("unknown","shoot").valid(),"Visual protocol accepts only catalog actions");
            LogUtils.getLogger().info("CV_GT_PASS tacz_managed_arsenal count={}",count);h.succeed();
        }catch(ReflectiveOperationException|LinkageError ex){h.fail("TaCZ managed API mismatch: "+ex);}
        finally{if(npc!=null)npc.discard();player.discard();}
    }
    @GameTest(template="lab_flat",timeoutTicks=100)
    public static void taczInstallationConfig(GameTestHelper h){
        var settings=ArsenalSettings.parse("{\"schema\":1,\"enabled\":true,\"assets\":{\"sidearm\":\"tacz:glock_17\"}}");
        h.assertTrue(settings.enabled()&&settings.assets().size()==1&&settings.assets().containsKey(dev.cyberspace.core.CombatRules.Weapon.SIDEARM),"Explicit external asset");
        for(String bad:java.util.List.of(
            "{\"schema\":1,\"enabled\":true,\"assets\":{\"sidearm\":\"nd_preview:vector_c3\"}}",
            "{\"schema\":1,\"enabled\":true,\"assets\":{\"sidearm\":\"nd_arsenal:sidearm\"}}",
            "{\"schema\":1,\"enabled\":true,\"assets\":{\"sidearm\":\"tacz:glock_17\",\"compact\":\"tacz:glock_17\"}}",
            "{\"schema\":1,\"enabled\":true,\"assets\":{\"baton\":\"tacz:glock_17\"}}")){
            boolean rejected=false;try{ArsenalSettings.parse(bad);}catch(IllegalArgumentException ex){rejected=true;}
            h.assertTrue(rejected,"Rejected nonapproved or duplicate binding");
        }
        LogUtils.getLogger().info("CV_GT_PASS tacz_installation_config");h.succeed();
    }
}
