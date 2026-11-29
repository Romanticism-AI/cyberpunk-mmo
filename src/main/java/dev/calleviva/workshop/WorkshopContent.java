package dev.calleviva.workshop;

import dev.calleviva.CalleViva;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WorkshopContent {
    private WorkshopContent() {}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,CalleViva.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,CalleViva.ID);
    public static final DeferredHolder<Item,Item> SCRAP=ITEMS.register("scrap",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> ELECTRONICS=ITEMS.register("electronics",()->new Item(new Item.Properties()));
    // Administrative fixture blocks only, intentionally no BlockItem or loot.
    private static BlockBehaviour.Properties fixture(){return BlockBehaviour.Properties.of().strength(-1,3600000).noLootTable();}
    public static final DeferredHolder<Block,RecoveryNodeBlock> SCRAP_NODE=BLOCKS.register("scrap_node",()->new RecoveryNodeBlock(fixture(),false));
    public static final DeferredHolder<Block,RecoveryNodeBlock> ELECTRONICS_NODE=BLOCKS.register("electronics_node",()->new RecoveryNodeBlock(fixture(),true));
    public static final DeferredHolder<Block,WorkshopTerminalBlock> TERMINAL=BLOCKS.register("workshop_terminal",()->new WorkshopTerminalBlock(fixture()));
    public static void register(IEventBus bus){ITEMS.register(bus);BLOCKS.register(bus);}
}
