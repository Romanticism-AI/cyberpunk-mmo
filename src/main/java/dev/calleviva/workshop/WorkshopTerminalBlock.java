package dev.calleviva.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

final class WorkshopTerminalBlock extends Block {
    WorkshopTerminalBlock(Properties p){super(p);}
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isCreative()||p.isSpectator())return InteractionResult.PASS;
        WorkshopLedger ledger=WorkshopLedger.get((ServerLevel)level);
        var id=p.getUUID();
        WorkshopLedger.Result result=p.isShiftKeyDown()?ledger.cancel(id):
                id.equals(ledger.owner())?ledger.deliver(id,p.getInventory(),36):ledger.accept(id);
        p.sendSystemMessage(Component.translatable("workshop.calleviva.contract."+result.name().toLowerCase(java.util.Locale.ROOT)));
        p.sendSystemMessage(Component.translatable("workshop.calleviva.status",ledger.credits(id),ledger.scrap(),ledger.electronics(),ledger.budget()));
        return InteractionResult.CONSUME;
    }
}
