package dev.mayaqq.createestrogen;

import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

final class CookieJar extends Block {
    static final IntegerProperty COOKIES = IntegerProperty.create("cookies", 0, 16);
    CookieJar(Properties properties) { super(properties); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(COOKIES); }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return box(3,0,3,13,14,13);
    }
    private Item cookie() { return BuiltInRegistries.ITEM.getValue(CreateEstrogen.base("estrogen_chip_cookie")); }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int count = state.getValue(COOKIES);
        if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!stack.is(cookie())) return InteractionResult.PASS;
        if (count >= 16) return InteractionResult.CONSUME;
        if (!level.isClientSide()) {
            stack.consume(1, player);
            level.setBlockAndUpdate(pos, state.setValue(COOKIES, count + 1));
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int count = state.getValue(COOKIES);
        if (count == 0) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(pos, state.setValue(COOKIES, count - 1));
            player.getInventory().placeItemBackInInventory(new ItemStack(cookie()),net.minecraft.util.Prediction.SERVER_ONLY);
        }
        return InteractionResult.SUCCESS;
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos, boolean moved) {
        if (!moved && state.getValue(COOKIES) > 0) popResource(level, pos, new ItemStack(cookie(), state.getValue(COOKIES)));
        super.affectNeighborsAfterRemoval(state,level,pos,moved);
    }
}
