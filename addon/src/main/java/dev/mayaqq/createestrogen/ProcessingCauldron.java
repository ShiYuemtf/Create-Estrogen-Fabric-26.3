package dev.mayaqq.createestrogen;

import com.zurrtum.create.api.behaviour.spouting.CauldronSpoutingBehavior;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.transfer.v1.fluid.CauldronFluidContent;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.minecraft.core.*;
import net.minecraft.core.cauldron.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import java.util.*;

final class ProcessingCauldron extends AbstractCauldronBlock {
    static final Map<Item, ProcessingCauldron> byBucket = new IdentityHashMap<>();
    private final Item bucket;

    private ProcessingCauldron(Properties properties, Item bucket) {
        super(properties, new CauldronInteraction.Dispatcher());
        this.bucket = bucket;
    }
    static void register() {
        for (var name : List.of("horse_urine", "filtrated_horse_urine", "liquid_estrogen")) {
            var fluid = CreateEstrogen.liquids.get(name);
            var key = ResourceKey.create(Registries.BLOCK, CreateEstrogen.base(name + "_cauldron"));
            var properties = Properties.ofFullCopy(Blocks.CAULDRON).setId(key)
                .overrideLootTable(Blocks.CAULDRON.getLootTable());
            var full = Registry.register(BuiltInRegistries.BLOCK, key, new ProcessingCauldron(properties, fluid.bucket));
            byBucket.put(fluid.bucket, full);
            CauldronFluidContent.registerCauldron(full, fluid.still, FluidConstants.BUCKET, null);
            CauldronSpoutingBehavior.CAULDRON_INFO.register(fluid.still,
                new CauldronSpoutingBehavior.CauldronInfo((int) FluidConstants.BUCKET, full));
        }
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            var stack = player.getItemInHand(hand);
            var full = byBucket.get(stack.getItem());
            var pos = hit.getBlockPos();
            if (full == null || player.isSpectator() || player.isSecondaryUseActive()
                    || !level.getBlockState(pos).is(Blocks.CAULDRON)) return InteractionResult.PASS;
            return CauldronInteractions.emptyBucket(level, pos, player, hand, stack,
                full.defaultBlockState(), SoundEvents.BUCKET_EMPTY);
        });
    }
    @Override public boolean isFull(BlockState state) { return true; }
    @Override protected double getContentHeight(BlockState state) { return 15 / 16.0; }
    @Override protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) { return 3; }
    @Override protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data) {
        return new ItemStack(Items.CAULDRON);
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                     Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(Items.BUCKET)) return InteractionResult.PASS;
        return CauldronInteractions.fillBucket(state, level, pos, player, hand, stack,
            new ItemStack(bucket), s -> true, SoundEvents.BUCKET_FILL);
    }
}
