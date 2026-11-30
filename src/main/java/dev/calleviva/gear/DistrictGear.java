package dev.calleviva.gear;
import dev.calleviva.CalleViva;
import dev.calleviva.workshop.WorkshopContent;
import java.util.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;

public final class DistrictGear {
    private DistrictGear(){}
    private static final DeferredRegister<ArmorMaterial> MATERIALS=DeferredRegister.create(Registries.ARMOR_MATERIAL,CalleViva.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,CalleViva.ID);
    private static DeferredHolder<ArmorMaterial,ArmorMaterial> material(String id,int defense,float toughness){
        return MATERIALS.register(id,()->new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET,0,ArmorItem.Type.CHESTPLATE,defense,ArmorItem.Type.LEGGINGS,0,ArmorItem.Type.BOOTS,0,ArmorItem.Type.BODY,0),
            0,SoundEvents.ARMOR_EQUIP_IRON,()->Ingredient.of(WorkshopContent.SCRAP.get()),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(CalleViva.ID,id))),toughness,0));
    }
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> SCRAP=material("scrapper",3,0);
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MIL=material("militech",5,1);
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> CIVIL=material("courier",1,0);
    public static final DeferredHolder<Item,ArmorItem> SCRAPPER_VEST=ITEMS.register("scrapper_vest",()->new ArmorItem(SCRAP,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(8))));
    public static final DeferredHolder<Item,ArmorItem> MILITECH_VEST=ITEMS.register("militech_vest",()->new ArmorItem(MIL,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(15))));
    public static final DeferredHolder<Item,ArmorItem> COURIER_COAT=ITEMS.register("courier_coat",()->new ArmorItem(CIVIL,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(5))));
    public static boolean openForearm(ItemStack s){return s.is(SCRAPPER_VEST.get())||s.is(MILITECH_VEST.get())||s.is(COURIER_COAT.get());}
    public static void register(IEventBus bus){MATERIALS.register(bus);ITEMS.register(bus);}
}
