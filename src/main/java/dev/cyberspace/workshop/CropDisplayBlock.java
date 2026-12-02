package dev.cyberspace.workshop;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
/** Display only. The saved plot ledger owns growth and harvest, not vanilla random ticks. */
final class CropDisplayBlock extends Block {
    static final IntegerProperty AGE=IntegerProperty.create("age",0,7);
    CropDisplayBlock(Properties p){super(p);registerDefaultState(stateDefinition.any().setValue(AGE,0));}
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(AGE);}
}
