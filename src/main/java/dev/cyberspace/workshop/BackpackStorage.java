package dev.cyberspace.workshop;

import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/** Separate nine-slot inventory persisted directly on the equipped item. */
public final class BackpackStorage extends SimpleContainer {
    public static final int SIZE=9;
    private final WorkshopLedger ledger;
    private final UUID owner;
    private final ItemStack bag;
    private boolean ready;
    BackpackStorage(WorkshopLedger ledger,UUID owner,ItemStack bag){
        super(SIZE);this.ledger=ledger;this.owner=owner;this.bag=bag;
        if(!valid(bag))throw new IllegalArgumentException("Invalid backpack");
        var items=NonNullList.withSize(SIZE,ItemStack.EMPTY);
        bag.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY).copyInto(items);
        for(int i=0;i<SIZE;i++)super.setItem(i,items.get(i).copy());
        ready=true;
    }
    public static boolean accepts(ItemStack item){
        return item.isEmpty()||(!item.is(WorkshopContent.BACKPACK.get())&&item.getItem().canFitInsideContainerItems()&&!item.has(DataComponents.CONTAINER)&&!item.has(DataComponents.BUNDLE_CONTENTS));
    }
    static boolean valid(ItemStack item){
        if(item.isEmpty()||!item.is(WorkshopContent.BACKPACK.get())||item.getCount()!=1)return false;
        var contents=item.getOrDefault(DataComponents.CONTAINER,ItemContainerContents.EMPTY);
        return contents.stream().count()<=SIZE&&contents.nonEmptyStream().allMatch(BackpackStorage::accepts);
    }
    @Override public boolean canPlaceItem(int slot,ItemStack item){return slot>=0&&slot<SIZE&&accepts(item);}
    @Override public boolean stillValid(Player player){return player instanceof ServerPlayer p&&p.isAlive()&&owner.equals(p.getUUID())&&BackpackService.ledger(p)==ledger&&ledger.back(owner)==bag;}
    @Override public void setChanged(){
        super.setChanged();if(!ready||ledger.back(owner)!=bag)return;
        var list=NonNullList.withSize(SIZE,ItemStack.EMPTY);for(int i=0;i<SIZE;i++)list.set(i,getItem(i).copy());
        bag.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(list));ledger.setDirty();
    }
}
