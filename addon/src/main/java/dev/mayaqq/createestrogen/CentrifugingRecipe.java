package dev.mayaqq.createestrogen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity.FluidTankInventory;
import com.zurrtum.create.infrastructure.fluids.FluidInventory;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import java.util.List;

public record CentrifugingRecipe(List<Rate> ingredients, Rate result) implements Recipe<CentrifugingRecipe.Input> {
    static final RecipeType<CentrifugingRecipe> TYPE = new RecipeType<>() {
        @Override public String toString() { return "createestrogen:centrifuging"; }
    };
    record Rate(Fluid fluid, int amount) {
        static final Codec<Rate> CODEC = RecordCodecBuilder.create(b -> b.group(
            BuiltInRegistries.FLUID.byNameCodec().fieldOf("fluid").forGetter(Rate::fluid),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("amount_per_tick").forGetter(Rate::amount)
        ).apply(b, Rate::new));
        FluidStack stack() { return new FluidStack(fluid, amount); }
    }
    static final MapCodec<CentrifugingRecipe> CODEC = RecordCodecBuilder.mapCodec(b -> b.group(
        Rate.CODEC.listOf(1, 64).fieldOf("ingredients").forGetter(CentrifugingRecipe::ingredients),
        Rate.CODEC.fieldOf("result").forGetter(CentrifugingRecipe::result)
    ).apply(b, CentrifugingRecipe::new));
    static final RecipeSerializer<CentrifugingRecipe> SERIALIZER = new RecipeSerializer<>(CODEC,
        ByteBufCodecs.fromCodecWithRegistries(CODEC.codec()));
    static void register() {
        var id = CreateEstrogen.id("centrifuging");
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id, TYPE);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, SERIALIZER);
    }
    // Only the standard tanks treat both request stacks as read-only and notify on success.
    // Never retain a tank or its contents: controllers can change while the machine is running.
    private record Transfer(RecipeManager manager, FluidStack input, FluidStack output) {}
    private static Transfer transfer;
    static void registerCache() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> refresh(server.getRecipeManager()));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) refresh(server.getRecipeManager());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> transfer = null);
    }
    private static void refresh(RecipeManager manager) {
        transfer = null;
        CentrifugingRecipe only = null;
        for (var holder : manager.getRecipes()) {
            if (holder.value().getType() != TYPE) continue;
            // Let vanilla choose between overlapping data pack recipes in its usual order.
            if (only != null || !(holder.value() instanceof CentrifugingRecipe r) || r.ingredients.size() != 1) return;
            only = r;
        }
        if (only == null) return;
        var input = only.ingredients.getFirst().stack();
        var output = only.result.stack();
        if (!input.isEmpty() && !output.isEmpty()) transfer = new Transfer(manager, input, output);
    }
    static void run(ServerLevel level, float rpm, FluidInventory lower, FluidInventory upper) {
        var manager = level.getServer().getRecipeManager();
        var cached = transfer;
        if (cached != null && cached.manager == manager &&
            lower.getClass() == FluidTankInventory.class && upper.getClass() == FluidTankInventory.class) {
            if (lower.count(cached.input, Direction.UP) < cached.input.getAmount() ||
                upper.countSpace(cached.output, Direction.DOWN) < cached.output.getAmount()) return;
            if (lower.preciseExtract(cached.input, Direction.UP) && !upper.preciseInsert(cached.output, Direction.DOWN))
                lower.forcePreciseInsert(cached.input.copy());
            return;
        }
        var match = manager.getRecipeFor(TYPE, new Input(lower), level);
        if (match.isPresent()) match.get().value().process(rpm, lower, upper);
    }
    record Input(FluidInventory tank) implements RecipeInput {
        public ItemStack getItem(int index) { return ItemStack.EMPTY; }
        public int size() { return 0; }
        public boolean isEmpty() { return tank.isEmpty(); }
    }
    public boolean matches(Input input, Level level) {
        for (int i = 0; i < ingredients.size(); i++) {
            Rate rate = ingredients.get(i);
            if (input.tank.count(rate.stack(), Direction.UP) < rate.amount) return false;
        }
        return true;
    }
    boolean process(float rpm, FluidInventory lower, FluidInventory upper) {
        if (Math.abs(rpm) < 256 || lower == upper) return false;
        if (upper.countSpace(result.stack(), Direction.DOWN) < result.amount) return false;
        for (int i = 0; i < ingredients.size(); i++) {
            if (!lower.preciseExtract(ingredients.get(i).stack(), Direction.UP)) {
                restore(lower, i);
                return false;
            }
        }
        if (!upper.preciseInsert(result.stack(), Direction.DOWN)) {
            restore(lower, ingredients.size());
            return false;
        }
        if (lower.getClass() != FluidTankInventory.class) lower.markDirty();
        if (upper.getClass() != FluidTankInventory.class) upper.markDirty();
        return true;
    }
    private void restore(FluidInventory tank, int taken) {
        for (int i = 0; i < taken; i++) tank.forcePreciseInsert(ingredients.get(i).stack());
        tank.markDirty();
    }
    public ItemStack assemble(Input input) { return ItemStack.EMPTY; }
    public boolean isSpecial() { return true; }
    public boolean showNotification() { return false; }
    public String group() { return ""; }
    public RecipeSerializer<CentrifugingRecipe> getSerializer() { return SERIALIZER; }
    public RecipeType<CentrifugingRecipe> getType() { return TYPE; }
    public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }
    public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
