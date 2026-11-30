package dev.cyberspace.gear;
import dev.cyberspace.Cyberspace;
import dev.cyberspace.workshop.WorkshopContent;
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
    private static final DeferredRegister<ArmorMaterial> MATERIALS=DeferredRegister.create(Registries.ARMOR_MATERIAL,Cyberspace.ID);
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,Cyberspace.ID);
    private static DeferredHolder<ArmorMaterial,ArmorMaterial> material(String id,int defense,float toughness){
        return MATERIALS.register(id,()->new ArmorMaterial(
            Map.of(ArmorItem.Type.HELMET,0,ArmorItem.Type.CHESTPLATE,defense,ArmorItem.Type.LEGGINGS,0,ArmorItem.Type.BOOTS,0,ArmorItem.Type.BODY,0),
            0,SoundEvents.ARMOR_EQUIP_IRON,()->Ingredient.of(WorkshopContent.SCRAP.get()),
            List.of(new ArmorMaterial.Layer(ResourceLocation.fromNamespaceAndPath(Cyberspace.ID,id))),toughness,0));
    }
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> SCRAP=material("scrapper",3,0);
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MIL=material("militech",5,1);
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> CIVIL=material("courier",1,0);
    public static final DeferredHolder<Item,ArmorItem> SCRAPPER_VEST=ITEMS.register("scrapper_vest",()->new ArmorItem(SCRAP,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(8))));
    public static final DeferredHolder<Item,ArmorItem> MILITECH_VEST=ITEMS.register("militech_vest",()->new ArmorItem(MIL,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(15))));
    public static final DeferredHolder<Item,ArmorItem> COURIER_COAT=ITEMS.register("courier_coat",()->new ArmorItem(CIVIL,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(5))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_RECLAIMER=material("reclaimer",1,0);
    public static final DeferredHolder<Item,ArmorItem> RECLAIMER=ITEMS.register("reclaimer_rig",()->new ArmorItem(MAT_RECLAIMER,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(6))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_MECHANIC=material("mechanic",2,0);
    public static final DeferredHolder<Item,ArmorItem> MECHANIC=ITEMS.register("mechanic_apron",()->new ArmorItem(MAT_MECHANIC,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(8))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_VENDOR=material("vendor",0,0);
    public static final DeferredHolder<Item,ArmorItem> VENDOR=ITEMS.register("market_vest",()->new ArmorItem(MAT_VENDOR,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(5))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_COOK=material("cook",0,0);
    public static final DeferredHolder<Item,ArmorItem> COOK=ITEMS.register("canteen_apron",()->new ArmorItem(MAT_COOK,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(4))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_FIXER=material("fixer",1,0);
    public static final DeferredHolder<Item,ArmorItem> FIXER=ITEMS.register("fixer_coat",()->new ArmorItem(MAT_FIXER,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(6))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_CARETAKER=material("caretaker",1,0);
    public static final DeferredHolder<Item,ArmorItem> CARETAKER=ITEMS.register("caretaker_jacket",()->new ArmorItem(MAT_CARETAKER,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(6))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_TRAUMA=material("trauma",4,1);
    public static final DeferredHolder<Item,ArmorItem> TRAUMA=ITEMS.register("trauma_response",()->new ArmorItem(MAT_TRAUMA,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(12))));
    private static final DeferredHolder<ArmorMaterial,ArmorMaterial> MAT_CHEM=material("chem",2,0);
    public static final DeferredHolder<Item,ArmorItem> CHEM=ITEMS.register("chem_lab_coat",()->new ArmorItem(MAT_CHEM,ArmorItem.Type.CHESTPLATE,new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(8))));
    /** Visual roles independent of affiliation and gameplay armor. */
    public static String outfitForRole(String role){return switch(role){
        case "SIMA","LIO"->"reclaimer";case "ROOK"->"courier";case "TARO","ADA"->"mechanic";
        case "NELA"->"vendor";case "IVO"->"cook";case "MARA"->"fixer";case "VERA"->"caretaker";default->"courier";
    };}
    public static boolean openForearm(ItemStack s){return s.is(SCRAPPER_VEST.get())||s.is(MILITECH_VEST.get())||s.is(COURIER_COAT.get())||s.is(RECLAIMER.get())||s.is(MECHANIC.get())||s.is(VENDOR.get())||s.is(COOK.get())||s.is(FIXER.get())||s.is(CARETAKER.get())||s.is(TRAUMA.get())||s.is(CHEM.get());}
    public static void register(IEventBus bus){MATERIALS.register(bus);ITEMS.register(bus);}
}
