package dev.cyberspace.workshop;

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
    private final int organicKind;
    boolean electronic(){return electronic;}int organicKind(){return organicKind;}
    RecoveryNodeBlock(Properties p,boolean electronic){this(p,electronic,0);}
    RecoveryNodeBlock(Properties p,boolean electronic,int organicKind){
        super(p);this.electronic=electronic;this.organicKind=organicKind;
        registerDefaultState(stateDefinition.any().setValue(DEPLETED,false));
    }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,net.minecraft.world.level.BlockGetter level,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext context){return organicKind==1||organicKind==3?Block.box(2,0,2,14,3,14):super.getShape(state,level,pos,context);}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(DEPLETED);}
    enum Result { EXTRACTED, DEPLETED, FULL, INVALID, BUSY }
    int cooldown(){return electronic?3600:1800;}
    Result extract(ServerLevel level,BlockPos pos,Container inv,int slots){
        return extract(level,pos,inv,slots,ResourceQuality.STANDARD);
    }
    Result extract(ServerLevel level,BlockPos pos,Container inv,int slots,int grade){
        return extract(level,pos,inv,slots,grade,DangerZones.deposit(pos)!=null?1:electronic||organicKind!=0?1:2);
    }
    Result extract(ServerLevel level,BlockPos pos,Container inv,int slots,int grade,int desired){
        if(DangerZones.deposit(pos)!=null&&level==level.getServer().overworld())return WorkshopLedger.get(level).danger.extract(WorkshopLedger.get(level),level,pos,this,inv,slots,grade,desired);
        if(organicKind!=0){if(!level.getBlockState(pos).is(this)||RecoveryWork.reserved(level,pos)||!SewerZone.organicNode(level,pos))return Result.INVALID;var l=WorkshopLedger.get(level);return l.wild.extract(level,l,pos,this,inv,slots,grade);}
        return extractProduct(level,pos,inv,slots,electronic?WorkshopContent.ELECTRONICS.get():WorkshopContent.SCRAP.get(),Math.clamp(desired,1,3),grade);}
    Result extractFirmware(ServerLevel level,BlockPos pos,Container inv,int slots){
        if(!electronic||DangerZones.deposit(pos)!=null||SewerZone.wasteNode(level,pos))return Result.INVALID;
        return extractProduct(level,pos,inv,slots,WorkshopContent.FIRMWARE.get(),1,ResourceQuality.STANDARD);
    }
    private Result extractProduct(ServerLevel level,BlockPos pos,Container inv,int slots,net.minecraft.world.item.Item output,int quantity,int grade){
        BlockState state=level.getBlockState(pos);
        if(!state.is(this))return Result.INVALID;
        if(state.getValue(DEPLETED))return Result.DEPLETED;
        if(RecoveryWork.reserved(level,pos))return Result.BUSY;
        var ledger=WorkshopLedger.get(level);
        boolean regional=level==level.getServer().overworld()&&ledger.metroEnabled()&&MetroRecovery.isNode(pos,electronic);
        boolean residue=level==level.getServer().overworld()&&ledger.metroEnabled()&&MetroResidues.isNode(pos,electronic);
        if(regional||residue){quantity=ResourceYield.limit(quantity,regional?ledger.metroRecovery.available(pos,ledger.activeTicks()):ledger.metroResidues.available(pos,ledger.activeTicks()));if(quantity==0)return Result.DEPLETED;}
        if(SewerZone.wasteNode(level,pos)){quantity=ResourceYield.limit(quantity,ledger.sewerWaste(electronic));if(quantity==0)return Result.DEPLETED;}
        var plan=InventoryOps.planAdd(inv,slots,ResourceQuality.family(output)>=0?ResourceQuality.harvested(output,quantity,grade,RecoveryTiers.node(pos,this).tier()):ResourceQuality.stack(output,quantity,grade),quantity);
        if(plan==null)return Result.FULL;
        if(SewerZone.wasteNode(level,pos)){
            var l=WorkshopLedger.get(level);
            int available=l.sewerWaste(electronic);
            if(available<quantity)return Result.DEPLETED;
            boolean exhausted=available==quantity;
            if(exhausted&&!level.setBlock(pos,state.setValue(DEPLETED,true),Block.UPDATE_ALL))return Result.INVALID;
            if(!l.takeSewerWaste(electronic,quantity))return Result.INVALID;
            InventoryOps.apply(inv,plan);return Result.EXTRACTED;
        }
        if(!level.setBlock(pos,state.setValue(DEPLETED,true),Block.UPDATE_ALL))return Result.INVALID;
        if(regional||residue){if(!(regional?ledger.metroRecovery.take(pos,quantity,ledger.activeTicks()):ledger.metroResidues.take(pos,quantity,ledger.activeTicks()))){level.setBlock(pos,state,Block.UPDATE_ALL);return Result.INVALID;}ledger.setDirty();}
        InventoryOps.apply(inv,plan);
        if(!regional&&!residue)level.scheduleTick(pos,this,cooldown());return Result.EXTRACTED;
    }
    @Override protected void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(DangerZones.deposit(pos)!=null||SewerZone.wasteNode(level,pos)||organicKind!=0||level==level.getServer().overworld()&&WorkshopLedger.get(level).metroEnabled()&&(MetroRecovery.isNode(pos,electronic)||MetroResidues.isNode(pos,electronic)))return;
        if(state.getValue(DEPLETED))level.setBlock(pos,state.setValue(DEPLETED,false),Block.UPDATE_ALL);
    }
    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,BlockState state,Level level,BlockPos pos,Player player,net.minecraft.world.InteractionHand hand,BlockHitResult hit){
        if(hand!=net.minecraft.world.InteractionHand.MAIN_HAND)return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if(level.isClientSide)return net.minecraft.world.ItemInteractionResult.SUCCESS;
        if(player instanceof ServerPlayer p&&!p.isCreative()&&!p.isSpectator())RecoveryWork.begin(p,pos,this);
        return net.minecraft.world.ItemInteractionResult.CONSUME;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(level.isClientSide)return InteractionResult.SUCCESS;
        if(!(player instanceof ServerPlayer p)||p.isSpectator()||p.isCreative())return InteractionResult.PASS;
        RecoveryWork.begin(p,pos,this);
        return InteractionResult.CONSUME;
    }
}
