package dev.calleviva.workshop;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Physical shared node, replenished by Minecraft scheduled block ticks. */
final class RecoveryNodeBlock extends Block {
    static final BooleanProperty DEPLETED=BooleanProperty.create("depleted");
    private final boolean electronic;
    RecoveryNodeBlock(Properties p,boolean electronic){
        super(p);this.electronic=electronic;
        registerDefaultState(stateDefinition.any().setValue(DEPLETED,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(DEPLETED);}
    enum Result { EXTRACTED, DEPLETED, FULL, INVALID }
    int cooldown(){return electronic?3600:1800;}
    Result extract(ServerLevel level,BlockPos pos,Container inv,int slots){
        BlockState state=level.getBlockState(pos);
        if(!state.is(this))return Result.INVALID;
        if(state.getValue(DEPLETED))return Result.DEPLETED;
        var plan=InventoryOps.planAdd(inv,slots,electronic?WorkshopContent.ELECTRONICS.get():WorkshopContent.SCRAP.get(),electronic?1:2);
        if(plan==null)return Result.FULL;
        if(!level.setBlock(pos,state.setValue(DEPLETED,true),Block.UPDATE_ALL))return Result.INVALID;
        InventoryOps.apply(inv,plan);
        level.scheduleTick(pos,this,cooldown());return Result.EXTRACTED;
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(state.getValue(DEPLETED))level.setBlock(pos,state.setValue(DEPLETED,false),Block.UPDATE_ALL);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isSpectator()||p.isCreative())return InteractionResult.PASS;
        Result result=extract((ServerLevel)level,pos,p.getInventory(),36);
        p.displayClientMessage(Component.translatable("workshop.calleviva.node."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
        return InteractionResult.CONSUME;
    }
}
