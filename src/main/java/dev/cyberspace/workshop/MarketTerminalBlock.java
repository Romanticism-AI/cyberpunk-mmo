package dev.cyberspace.workshop;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Temporary merchant fixtures. Actual transfers occur only on the server thread. */
final class MarketTerminalBlock extends Block {
    private final boolean food;
    MarketTerminalBlock(Properties p,boolean food){super(p);this.food=food;}
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(food&&!stack.is(WorkshopContent.RATION.get()))return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(hand!=InteractionHand.MAIN_HAND)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(level.isClientSide)return ItemInteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return ItemInteractionResult.FAIL;
        WorkshopLedger ledger=WorkshopLedger.get((ServerLevel)level);
        if(!WorkerCycle.serviceOpen((ServerLevel)level,ledger,food?WorkerNpc.Role.IVO:WorkerNpc.Role.NELA)){closed(p);return ItemInteractionResult.CONSUME;}
        var result=food?ledger.sellRation(p.getUUID(),p.getInventory(),36):ledger.sell(p.getUUID(),p.getInventory(),36,stack.getItem(),DistrictTalentRuntime.active(p));
        report(p,ledger,result);return ItemInteractionResult.CONSUME;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return InteractionResult.PASS;
        WorkshopLedger ledger=WorkshopLedger.get((ServerLevel)level);
        // Night food terminal remains a basic emergency service, as in the GDD.
        if(food){
            if(ledger.workHours()&&!WorkerCycle.serviceOpen((ServerLevel)level,ledger,WorkerNpc.Role.IVO)){closed(p);return InteractionResult.CONSUME;}
            report(p,ledger,ledger.buyRation(p.getUUID(),p.getInventory(),36,DistrictTalentRuntime.active(p)));
        }
        else if(!WorkerCycle.serviceOpen((ServerLevel)level,ledger,WorkerNpc.Role.NELA))closed(p);
        else menu(p,ledger);
        return InteractionResult.CONSUME;
    }
    static void interactWorker(ServerPlayer p,WorkerNpc.Role role){
        ServerLevel level=(ServerLevel)p.level();WorkshopLedger ledger=WorkshopLedger.get(level);
        if(!WorkerCycle.serviceOpen(level,ledger,role)){closed(p);return;}
        if(role==WorkerNpc.Role.IVO){
            var result=p.getMainHandItem().is(WorkshopContent.RATION.get())&&!p.isShiftKeyDown()?ledger.sellRation(p.getUUID(),p.getInventory(),36):ledger.buyRation(p.getUUID(),p.getInventory(),36,DistrictTalentRuntime.active(p));
            report(p,ledger,result);return;
        }
        var stack=p.getMainHandItem();
        if(stack.isEmpty()||p.isShiftKeyDown())menu(p,ledger);
        else report(p,ledger,ledger.sell(p.getUUID(),p.getInventory(),36,stack.getItem(),DistrictTalentRuntime.active(p)));
    }
    static void menu(ServerPlayer p,WorkshopLedger ledger){
        p.sendSystemMessage(Component.translatable("workshop.cyberspace.market.offer",ledger.merchantBudget(),ledger.merchantScrap(),ledger.merchantElectronics(),ledger.merchantKits()));
        for(String item:new String[]{"scrap","electronics","repair_kit"}){
            int price=DistrictRpgEconomy.buy(switch(item){case "scrap"->10;case "electronics"->28;default->55;},item.equals("repair_kit"),DistrictTalentRuntime.active(p));
            p.sendSystemMessage(Component.translatable("workshop.cyberspace.buy",Component.translatable("item.cyberspace."+item),price)
                .withStyle(style->style.withColor(net.minecraft.ChatFormatting.AQUA).withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/district buy "+item))));
        }
    }
    static int buyMaterial(ServerPlayer p,String item){
        ServerLevel level=(ServerLevel)p.level();WorkshopLedger ledger=WorkshopLedger.get(level);
        var station=WorkerCycle.layout(ledger).merchant();
        if(!WorkerCycle.serviceOpen(level,ledger,WorkerNpc.Role.NELA)||p.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(station))>16||p.isCreative()||p.isSpectator()){
            closed(p);return 0;
        }
        var selected=switch(item){case "scrap"->WorkshopContent.SCRAP.get();case "electronics"->WorkshopContent.ELECTRONICS.get();case "repair_kit"->WorkshopContent.REPAIR_KIT.get();default->null;};
        if(selected==null)return 0;
        var result=ledger.buyMaterial(p.getUUID(),p.getInventory(),36,selected,DistrictTalentRuntime.active(p));
        report(p,ledger,result);return result==WorkshopLedger.Trade.BOUGHT?1:0;
    }
    private static void closed(ServerPlayer p){p.sendSystemMessage(Component.translatable("workshop.cyberspace.market.closed"));}
    private static void report(ServerPlayer p,WorkshopLedger ledger,WorkshopLedger.Trade result){
        p.sendSystemMessage(Component.translatable("workshop.cyberspace.trade."+result.name().toLowerCase(Locale.ROOT)));
        p.sendSystemMessage(Component.translatable("workshop.cyberspace.market.balance",ledger.credits(p.getUUID()),ledger.rations()));
    }
}
