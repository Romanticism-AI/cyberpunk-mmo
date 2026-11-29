package dev.calleviva.workshop;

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
        if(food||stack.isEmpty())return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(hand!=InteractionHand.MAIN_HAND)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(level.isClientSide)return ItemInteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return ItemInteractionResult.FAIL;
        WorkshopLedger ledger=WorkshopLedger.get((ServerLevel)level);
        if(!WorkerCycle.serviceOpen((ServerLevel)level,ledger,WorkerNpc.Role.NELA)){closed(p);return ItemInteractionResult.CONSUME;}
        var result=ledger.sell(p.getUUID(),p.getInventory(),36,stack.getItem());
        report(p,ledger,result);return ItemInteractionResult.CONSUME;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return InteractionResult.PASS;
        WorkshopLedger ledger=WorkshopLedger.get((ServerLevel)level);
        // Night food terminal remains a basic emergency service, as in the GDD.
        if(food){
            if(ledger.workHours()&&!WorkerCycle.serviceOpen((ServerLevel)level,ledger,WorkerNpc.Role.IVO)){closed(p);return InteractionResult.CONSUME;}
            report(p,ledger,ledger.buyRation(p.getUUID(),p.getInventory(),36));
        }
        else if(!WorkerCycle.serviceOpen((ServerLevel)level,ledger,WorkerNpc.Role.NELA))closed(p);
        else p.sendSystemMessage(Component.translatable("workshop.calleviva.market.offer",ledger.merchantBudget(),ledger.merchantScrap(),ledger.merchantElectronics(),ledger.merchantKits()));
        return InteractionResult.CONSUME;
    }
    static void interactWorker(ServerPlayer p,WorkerNpc.Role role){
        ServerLevel level=(ServerLevel)p.level();WorkshopLedger ledger=WorkshopLedger.get(level);
        if(!WorkerCycle.serviceOpen(level,ledger,role)){closed(p);return;}
        if(role==WorkerNpc.Role.IVO){report(p,ledger,ledger.buyRation(p.getUUID(),p.getInventory(),36));return;}
        var stack=p.getMainHandItem();
        if(stack.isEmpty())p.sendSystemMessage(Component.translatable("workshop.calleviva.market.offer",ledger.merchantBudget(),ledger.merchantScrap(),ledger.merchantElectronics(),ledger.merchantKits()));
        else report(p,ledger,ledger.sell(p.getUUID(),p.getInventory(),36,stack.getItem()));
    }
    private static void closed(ServerPlayer p){p.sendSystemMessage(Component.translatable("workshop.calleviva.market.closed"));}
    private static void report(ServerPlayer p,WorkshopLedger ledger,WorkshopLedger.Trade result){
        p.sendSystemMessage(Component.translatable("workshop.calleviva.trade."+result.name().toLowerCase(Locale.ROOT)));
        p.sendSystemMessage(Component.translatable("workshop.calleviva.market.balance",ledger.credits(p.getUUID()),ledger.rations()));
    }
}
