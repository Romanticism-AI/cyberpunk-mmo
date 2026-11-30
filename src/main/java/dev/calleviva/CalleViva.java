package dev.calleviva;

import dev.calleviva.game.StreetNpc;
import dev.calleviva.game.StreetRuntime;
import dev.calleviva.workshop.WorkshopContent;
import dev.calleviva.workshop.WorkshopCommands;
import dev.calleviva.workshop.WorkshopClock;
import dev.calleviva.workshop.WorkerNpc;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;

@Mod(CalleViva.ID)
public final class CalleViva {
    public static final String ID="calleviva";
    public static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,ID);
    public static final DeferredHolder<EntityType<?>,EntityType<StreetNpc>> NPC=TYPES.register("npc",()->EntityType.Builder.<StreetNpc>of(StreetNpc::new,MobCategory.MISC).sized(.6f,1.8f).noSummon().clientTrackingRange(8).updateInterval(2).build(ID+":npc"));
    public static final DeferredHolder<EntityType<?>,EntityType<WorkerNpc>> WORKER=TYPES.register("worker",()->EntityType.Builder.<WorkerNpc>of(WorkerNpc::new,MobCategory.MISC).sized(.6f,1.8f).noSummon().clientTrackingRange(8).updateInterval(2).build(ID+":worker"));
    public CalleViva(IEventBus bus){TYPES.register(bus);bus.addListener(dev.calleviva.cyberware.CyberwareNet::register);NeoForge.EVENT_BUS.addListener(dev.calleviva.cyberware.CyberwareNet::tracking);NeoForge.EVENT_BUS.addListener(dev.calleviva.cyberware.CyberwareNet::login);NeoForge.EVENT_BUS.addListener(dev.calleviva.cyberware.CyberwareNet::respawn);NeoForge.EVENT_BUS.addListener(dev.calleviva.cyberware.CyberwareNet::dimension);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.RecoveryWork::tick);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.RecoveryWork::stopped);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::breaking);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::placing);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::explosion);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::piston);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::fluid);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::tool);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::trampling);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictProtection::mobDestroy);NeoForge.EVENT_BUS.addListener(dev.calleviva.cyberware.CyberwareRuntime::register);NeoForge.EVENT_BUS.addListener(dev.calleviva.cyberware.CyberwareRuntime::tick);WorkshopContent.register(bus);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.HousingService::interact);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.HousingService::breaking);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.HousingService::placing);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.ClinicService::interact);dev.calleviva.gear.DistrictGear.register(bus);NeoForge.EVENT_BUS.addListener(WorkshopCommands::register);NeoForge.EVENT_BUS.addListener(WorkshopClock::tick);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.CleanupService::interact);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictFactions::protect);NeoForge.EVENT_BUS.addListener(dev.calleviva.workshop.DistrictFactions::stopped);bus.addListener(this::attributes);NeoForge.EVENT_BUS.addListener(StreetRuntime::commands);NeoForge.EVENT_BUS.addListener(StreetRuntime::tick);NeoForge.EVENT_BUS.addListener(StreetRuntime::stopped);}
    private void attributes(EntityAttributeCreationEvent e){e.put(NPC.get(),StreetNpc.attributes().build());e.put(WORKER.get(),WorkerNpc.attributes().build());}
}
