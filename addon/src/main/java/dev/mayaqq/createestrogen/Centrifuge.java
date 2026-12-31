package dev.mayaqq.createestrogen;

import com.zurrtum.create.content.kinetics.base.KineticBlock;
import com.zurrtum.create.content.kinetics.base.KineticBlockEntity;
import com.zurrtum.create.content.kinetics.simpleRelays.ICogWheel;
import com.zurrtum.create.foundation.block.IBE;
import com.zurrtum.create.foundation.fluid.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public final class Centrifuge extends KineticBlock implements ICogWheel, IBE<Centrifuge.Machine> {
    static BlockEntityType<Machine> type;
    Centrifuge(Properties settings) { super(settings); }
    public Class<Machine> getBlockEntityClass() { return Machine.class; }
    public BlockEntityType<Machine> getBlockEntityType() { return type; }
    public Direction.Axis getRotationAxis(BlockState state) { return Direction.Axis.Y; }
    public boolean isSmallCog() { return true; }
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction side) {
        return side == Direction.DOWN;
    }
    public static final class Machine extends KineticBlockEntity {
        final BlockPos lowerPos, upperPos;
        Machine(BlockPos pos, BlockState state) {
            super(Centrifuge.type, pos, state);
            lowerPos = worldPosition.below();
            upperPos = worldPosition.above();
        }
        @Override public void tick() {
            super.tick();
            if (!(level instanceof ServerLevel server) || isVirtual()) return;
            float rpm = getSpeed();
            if (Math.abs(rpm) < 256) return;
            var lower = FluidHelper.getFluidInventory(server, lowerPos, Direction.UP);
            if (lower == null || lower.isEmpty()) return;
            var upper = FluidHelper.getFluidInventory(server, upperPos, Direction.DOWN);
            if (upper != null && lower != upper) CentrifugingRecipe.run(server, rpm, lower, upper);
        }
    }
}
