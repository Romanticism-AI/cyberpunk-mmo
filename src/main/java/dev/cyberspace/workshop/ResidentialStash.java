package dev.cyberspace.workshop;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Owner-bound storage; allocation of a physical address never transfers private items. */
final class ResidentialStash extends SimpleContainer {
    private final WorkshopLedger ledger;
    private final UUID owner;
    ResidentialStash(WorkshopLedger ledger,UUID owner){super(27);this.ledger=ledger;this.owner=owner;}
    @Override public void setChanged(){super.setChanged();ledger.setDirty();}
    @Override public boolean stillValid(Player player){
        if(!(player instanceof ServerPlayer p)||!owner.equals(p.getUUID())||!p.isAlive()||p.isSpectator()||p.isCreative()||ledger.overdue(owner)||WorkshopLedger.get(p.serverLevel())!=ledger)return false;
        var unit=HousingService.unit(ledger.home(owner));return unit!=null&&HousingService.storageReady(p.serverLevel(),unit)&&p.distanceToSqr(Vec3.atCenterOf(unit.storage()))<=64;
    }
    boolean migrate(Container old){
        if(old.isEmpty())return true;
        var copy=new SimpleContainer(27);
        for(int i=0;i<27;i++)copy.setItem(i,getItem(i).copy());
        for(int i=0;i<old.getContainerSize();i++){var item=old.getItem(i);if(item.isEmpty())continue;var plan=InventoryOps.planAdd(copy,27,item,item.getCount());if(plan==null)return false;InventoryOps.apply(copy,plan);}
        for(int i=0;i<27;i++)setItem(i,copy.getItem(i).copy());
        old.clearContent();old.setChanged();setChanged();return true;
    }
    CompoundTag save(HolderLookup.Provider registries){var tag=new CompoundTag();for(int i=0;i<27;i++)if(!getItem(i).isEmpty())tag.put(Integer.toString(i),getItem(i).save(registries));return tag;}
    void load(CompoundTag tag,HolderLookup.Provider registries){for(int i=0;i<27;i++)if(tag.contains(Integer.toString(i)))setItem(i,ItemStack.parseOptional(registries,tag.getCompound(Integer.toString(i))));}
}
