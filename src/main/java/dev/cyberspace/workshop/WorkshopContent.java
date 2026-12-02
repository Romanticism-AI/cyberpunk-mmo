package dev.cyberspace.workshop;

import dev.cyberspace.Cyberspace;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WorkshopContent {
    private WorkshopContent() {}
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,Cyberspace.ID);
    private static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(Registries.BLOCK,Cyberspace.ID);
    public static final DeferredHolder<Item,Item> BACKPACK=ITEMS.register("backpack",DistrictBackpackItem::new);
    public static final DeferredHolder<Item,Item> SCRAP=ITEMS.register("scrap",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> ELECTRONICS=ITEMS.register("electronics",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> FIRMWARE=ITEMS.register("firmware",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> REPAIR_KIT=ITEMS.register("repair_kit",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,EffortCellItem> EFFORT_CELL=ITEMS.register("effort_cell",EffortCellItem::new);
    public static final DeferredHolder<Item,Item> RECOVERY_WRENCH=ITEMS.register("recovery_wrench",()->new RecoveryToolItem(RecoveryTiers.Tool.WRENCH));
    public static final DeferredHolder<Item,Item> RECOVERY_CUTTER=ITEMS.register("recovery_cutter",()->new RecoveryToolItem(RecoveryTiers.Tool.CUTTER));
    public static final DeferredHolder<Item,Item> RECOVERY_DRILL=ITEMS.register("recovery_drill",()->new RecoveryToolItem(RecoveryTiers.Tool.DRILL));
    public static final DeferredHolder<Item,Item> RAT_DUNG=ITEMS.register("rat_dung",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> BAT_GUANO=ITEMS.register("bat_guano",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> BAT_CARCASS=ITEMS.register("bat_carcass",()->new Item(new Item.Properties().stacksTo(8)));
    public static final DeferredHolder<Item,Item> BAT_SKEWER=ITEMS.register("bat_skewer",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(6).saturationModifier(.55f).build())));
    public static final DeferredHolder<Item,Item> BAT_MEAT=ITEMS.register("bat_meat",()->new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<Item,Item> RECOVERY_CIRCUIT=ITEMS.register("recovery_circuit",()->new RecoveryToolItem(RecoveryTiers.Tool.CIRCUIT));
    public static final DeferredHolder<Item,Item> RECOVERY_CORER=ITEMS.register("recovery_corer",()->new RecoveryToolItem(RecoveryTiers.Tool.CORER));
    public static final DeferredHolder<Item,Item> RECOVERY_SAMPLER=ITEMS.register("recovery_sampler",()->new RecoveryToolItem(RecoveryTiers.Tool.SAMPLER));
    public static final DeferredHolder<Block,FaunaCarcassBlock> BAT_BODY_NODE=BLOCKS.register("bat_body_node",()->new FaunaCarcassBlock(fixture().noOcclusion().noCollission()));
    public static final DeferredHolder<Block,FaunaCarcassBlock> MUTANT_BODY_NODE=BLOCKS.register("mutant_body_node",()->new FaunaCarcassBlock(fixture().noOcclusion().noCollission()));
    public static final DeferredHolder<Item,Item> RECOVERY_SCOOP=ITEMS.register("recovery_scoop",()->new RecoveryToolItem(RecoveryTiers.Tool.SCOOP));
    public static final DeferredHolder<Item,Item> SUBSTRATE=ITEMS.register("nutrient_substrate",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> TAINTED_WHEAT=ITEMS.register("tainted_wheat",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> TAINTED_BEET=ITEMS.register("tainted_beet",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(1).saturationModifier(.1f).build())));
    public static final DeferredHolder<Item,Item> RAW_WATER=ITEMS.register("raw_water",()->new FilteredWaterItem(true));
    public static final DeferredHolder<Item,Item> FILTERED_WATER=ITEMS.register("filtered_water",()->new FilteredWaterItem());
    public static final DeferredHolder<Item,Item> GROWTH_SERUM=ITEMS.register("growth_serum",()->new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<Item,Item> MUTANT_GRAIN=ITEMS.register("mutant_grain",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> FORTIFIED_GRAIN=ITEMS.register("fortified_grain",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> FLOUR=ITEMS.register("flour",()->new Item(new Item.Properties()));
    public static final DeferredHolder<Item,Item> RAT_CARCASS=ITEMS.register("rat_carcass",()->new Item(new Item.Properties().stacksTo(8)));
    public static final DeferredHolder<Item,Item> BUTCHER_KNIFE=ITEMS.register("butcher_knife",()->new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item,Item> RAT_SKEWER=ITEMS.register("rat_skewer",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(4).saturationModifier(.45f).build())));
    public static final DeferredHolder<Item,Item> MUTANT_MEAT=ITEMS.register("mutant_meat",()->new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<Item,Item> SEWER_MEAT=ITEMS.register("sewer_meat",()->new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<Item,Item> BIOPROTEIN=ITEMS.register("bioprotein",()->new Item(new Item.Properties().stacksTo(32)));
    public static final DeferredHolder<Item,Item> BIO_PIZZA=ITEMS.register("bio_pizza",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationModifier(.4f).build())));
    public static final DeferredHolder<Item,Item> FRESH_MEAL=ITEMS.register("fresh_meal",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(8).saturationModifier(.8f).build())));
    public static final DeferredHolder<Item,Item> AID_RATION=ITEMS.register("aid_ration",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(.2f).build())));
    public static final DeferredHolder<Item,Item> RATION=ITEMS.register("ration",()->new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(.2f).build())));
    // Administrative fixture blocks only, intentionally no BlockItem or loot.
    private static BlockBehaviour.Properties fixture(){return BlockBehaviour.Properties.of().strength(-1,3600000).noLootTable();}
    public static final DeferredHolder<Block,CropDisplayBlock> WHEAT_DISPLAY=BLOCKS.register("wheat_display",()->new CropDisplayBlock(fixture().noCollission().noOcclusion()));
    public static final DeferredHolder<Block,CropDisplayBlock> BEET_DISPLAY=BLOCKS.register("beet_display",()->new CropDisplayBlock(fixture().noCollission().noOcclusion()));
    public static final DeferredHolder<Block,Block> PURIFIER_CONTROL=BLOCKS.register("purifier_control",()->new Block(fixture()));
    public static final DeferredHolder<Block,Block> PURIFIER_DISPLAY=BLOCKS.register("purifier_display",()->new Block(fixture()));
    public static final DeferredHolder<Block,Block> PURIFIER_TANK=BLOCKS.register("purifier_tank",()->new Block(fixture().noOcclusion()));
    public static final DeferredHolder<Block,RecoveryNodeBlock> DUNG_NODE=BLOCKS.register("dung_node",()->new RecoveryNodeBlock(fixture().noOcclusion().noCollission(),false,1));
    public static final DeferredHolder<Block,RecoveryNodeBlock> GUANO_NODE=BLOCKS.register("guano_node",()->new RecoveryNodeBlock(fixture().noOcclusion().noCollission(),false,3));
    public static final DeferredHolder<Block,RecoveryNodeBlock> CONDENSED_NODE=BLOCKS.register("condensed_node",()->new RecoveryNodeBlock(fixture(),false,4));
    public static final DeferredHolder<Block,RecoveryNodeBlock> SUBSTRATE_NODE=BLOCKS.register("substrate_node",()->new RecoveryNodeBlock(fixture(),false,2));
    public static final DeferredHolder<Block,RecoveryNodeBlock> SCRAP_NODE=BLOCKS.register("scrap_node",()->new RecoveryNodeBlock(fixture(),false));
    public static final DeferredHolder<Block,RecoveryNodeBlock> ELECTRONICS_NODE=BLOCKS.register("electronics_node",()->new RecoveryNodeBlock(fixture(),true));
    public static final DeferredHolder<Block,WorkshopTerminalBlock> TERMINAL=BLOCKS.register("workshop_terminal",()->new WorkshopTerminalBlock(fixture()));
    public static final DeferredHolder<Block,MarketTerminalBlock> MARKET=BLOCKS.register("market_terminal",()->new MarketTerminalBlock(fixture(),false));
    public static final DeferredHolder<Block,MarketTerminalBlock> FOOD_STALL=BLOCKS.register("food_stall",()->new MarketTerminalBlock(fixture(),true));
    public static void register(IEventBus bus){ITEMS.register(bus);BLOCKS.register(bus);}
}
