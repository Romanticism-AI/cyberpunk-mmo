package dev.cyberspace;

import dev.cyberspace.game.StreetNpc;
import dev.cyberspace.game.StreetRuntime;
import dev.cyberspace.workshop.WorkshopContent;
import dev.cyberspace.workshop.WorkshopCommands;
import dev.cyberspace.workshop.WorkshopClock;
import dev.cyberspace.workshop.WorkerNpc;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

@Mod(Cyberspace.ID)
public final class Cyberspace {
    public static final String ID="cyberspace";
    public static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    public static final DeferredHolder<EntityType<?>,EntityType<StreetNpc>> NPC=TYPES.register("npc",()->EntityType.Builder.<StreetNpc>of(StreetNpc::new,MobCategory.MISC).sized(.6f,1.8f).noSummon().clientTrackingRange(8).updateInterval(2).build(ID+":npc"));
    public static final DeferredHolder<EntityType<?>,EntityType<WorkerNpc>> WORKER=TYPES.register("worker",()->EntityType.Builder.<WorkerNpc>of(WorkerNpc::new,MobCategory.MISC).sized(.6f,1.8f).noSummon().clientTrackingRange(8).updateInterval(2).build(ID+":worker"));
    public Cyberspace(IEventBus bus){TYPES.register(bus);bus.addListener(dev.cyberspace.workshop.TaczCompatibility::setup);bus.addListener(dev.cyberspace.cyberware.CyberwareNet::register);bus.addListener(dev.cyberspace.workshop.LinkPhoneNet::register);bus.addListener(dev.cyberspace.workshop.RpgNet::register);bus.addListener(dev.cyberspace.workshop.CombatNet::register);bus.addListener(dev.cyberspace.workshop.EquipmentNet::register);NeoForge.EVENT_BUS.addListener(dev.cyberspace.cyberware.CyberwareNet::tracking);NeoForge.EVENT_BUS.addListener(dev.cyberspace.cyberware.CyberwareNet::login);NeoForge.EVENT_BUS.addListener(dev.cyberspace.cyberware.CyberwareNet::respawn);NeoForge.EVENT_BUS.addListener(dev.cyberspace.cyberware.CyberwareNet::dimension);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.RecoveryWork::tick);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.RecoveryWork::stopped);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::breaking);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::placing);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::explosion);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::piston);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::fluid);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::tool);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::trampling);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictProtection::mobDestroy);NeoForge.EVENT_BUS.addListener(dev.cyberspace.cyberware.CyberwareRuntime::register);NeoForge.EVENT_BUS.addListener(dev.cyberspace.cyberware.CyberwareRuntime::tick);WorkshopContent.register(bus);dev.cyberspace.workshop.CombatArsenal.register(bus);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictCombat::register);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictCombat::attack);NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,dev.cyberspace.workshop.CombatDefense::damage);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictCombat::tick);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictCombat::stopped);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.HousingService::interact);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.HousingService::breaking);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.HousingService::placing);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.ClinicService::interact);dev.cyberspace.gear.DistrictGear.register(bus);NeoForge.EVENT_BUS.addListener(WorkshopCommands::register);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictTalentRuntime::register);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictTalentRuntime::tick);NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,dev.cyberspace.workshop.RpgComposure::damage);NeoForge.EVENT_BUS.addListener(WorkshopClock::tick);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictInboxService::register);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictInboxService::tick);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.MechanicService::stopped);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.CleanupService::interact);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictFactions::protect);NeoForge.EVENT_BUS.addListener(dev.cyberspace.workshop.DistrictFactions::stopped);bus.addListener(this::attributes);NeoForge.EVENT_BUS.addListener(StreetRuntime::commands);NeoForge.EVENT_BUS.addListener(StreetRuntime::tick);NeoForge.EVENT_BUS.addListener(StreetRuntime::stopped);}
    private void attributes(EntityAttributeCreationEvent e){e.put(NPC.get(),StreetNpc.attributes().build());e.put(WORKER.get(),WorkerNpc.attributes().build());}
}
