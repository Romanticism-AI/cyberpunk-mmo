package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import dev.cyberspace.core.CombatRules;
import dev.cyberspace.core.CombatRules.Weapon;
import java.util.EnumMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All ammunition, magazines and personal fabrication use physical inventory stacks. */
public final class CombatArsenal {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,Cyberspace.ID);
    static final DeferredHolder<Item,Item> KINETIC=ITEMS.register("kinetic_charge",()->new Item(new Item.Properties()));
    static final DeferredHolder<Item,Item> CELL=ITEMS.register("pulse_cell",()->new Item(new Item.Properties()));
    private static final EnumMap<Weapon,DeferredHolder<Item,CombatWeaponItem>> GEAR=new EnumMap<>(Weapon.class);
    static{for(var w:Weapon.values())GEAR.put(w,ITEMS.register(w.id,()->new CombatWeaponItem(w)));}
    static final DeferredHolder<Item,Item> FIELD_GUARD=ITEMS.register("field_guard",()->new Item(new Item.Properties().stacksTo(1).durability(80)));
    private CombatArsenal(){}
    public static void register(IEventBus bus){ITEMS.register(bus);}
    public static ItemStack npcStack(Weapon w,int count){var s=new ItemStack(item(w));magazine(s,w,count);return s;}
    static Weapon weapon(ItemStack stack){return stack.getItem() instanceof CombatWeaponItem nativeItem?nativeItem.weapon:TaczCompatibility.managedWeapon(stack);}
    static ItemStack preferred(Weapon w){var external=TaczCompatibility.createManaged(w);return external.isEmpty()?(TaczCompatibility.lab()?new ItemStack(item(w)):ItemStack.EMPTY):external;}
    static ItemStack convert(ItemStack original,boolean external){
        var w=weapon(original);if(w==null||w.melee()||original.getCount()!=1)return ItemStack.EMPTY;
        if(!external&&(!TaczCompatibility.lab()||TaczCompatibility.managedWeapon(original)==null))return ItemStack.EMPTY;
        if(external&&TaczCompatibility.managedWeapon(original)!=null){
            var chosen=TaczCompatibility.selectedId(w);
            if(chosen==null||TaczCompatibility.gunId(original).filter(chosen::equals).isPresent())return ItemStack.EMPTY;
        }
        var result=external?TaczCompatibility.createManaged(w):new ItemStack(item(w));if(result.isEmpty())return result;
        magazine(result,w,magazine(original,w));WeaponQuality.write(result,w,WeaponQuality.tier(original,w));WeaponFirmware.write(result,WeaponFirmware.installed(original,w));return result;
    }
    static ItemStack equippedStack(Weapon w,int count){var stack=preferred(w);if(!stack.isEmpty())magazine(stack,w,count);return stack;}
    static Item item(Weapon w){return GEAR.get(w).get();}
    static Item ammo(Weapon w){return w.energy==CombatRules.Energy.KINETIC?KINETIC.get():CELL.get();}
    static int magazine(ItemStack s,Weapon w){
        if(w.melee())return 0;var data=s.get(DataComponents.CUSTOM_DATA);
        return data==null?0:Math.clamp(data.copyTag().getInt("NdMagazine"),0,w.capacity);
    }
    static void magazine(ItemStack s,Weapon w,int n){
        var data=s.get(DataComponents.CUSTOM_DATA);var tag=data==null?new CompoundTag():data.copyTag();
        tag.putInt("NdMagazine",Math.clamp(n,0,w.capacity));s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));TaczCompatibility.mirror(s,w,n);
    }
    static boolean craft(Container inventory,int slots,Item output,int count,int scrap,int el){
        return craft(inventory,slots,new ItemStack(output),count,scrap,el);
    }
    static boolean craft(Container inventory,int slots,ItemStack output,int count,int scrap,int el){
        var plan=planCraft(inventory,slots,output,count,scrap,el);if(plan==null)return false;
        InventoryOps.apply(inventory,plan);return true;
    }
    static ItemStack[] planCraft(Container inventory,int slots,ItemStack output,int count,int scrap,int el){
        if(output.isEmpty()||count<1||scrap<0||el<0||InventoryOps.count(inventory,slots,WorkshopContent.SCRAP.get())<scrap||InventoryOps.count(inventory,slots,WorkshopContent.ELECTRONICS.get())<el)return null;
        var copy=new SimpleContainer(slots);for(int i=0;i<slots;i++)copy.setItem(i,inventory.getItem(i).copy());
        InventoryOps.take(copy,slots,WorkshopContent.SCRAP.get(),scrap);InventoryOps.take(copy,slots,WorkshopContent.ELECTRONICS.get(),el);
        return InventoryOps.planAdd(copy,slots,output,count);
    }
    static boolean consume(ItemStack stack,Weapon w,int count){
        if(weapon(stack)!=w||count<0)return false;
        int loaded=magazine(stack,w);if(loaded<count)return false;
        if(count>0)magazine(stack,w,loaded-count);return true;
    }
    static int reload(Container inv,int slots,ItemStack stack,Weapon w){
        if(w.melee())return 0;
        int current=magazine(stack,w),amount=CombatRules.loaded(current,InventoryOps.count(inv,slots,ammo(w)),w.capacity);
        if(amount<=0)return 0;
        InventoryOps.take(inv,slots,ammo(w),amount);magazine(stack,w,current+amount);inv.setChanged();return amount;
    }
}
