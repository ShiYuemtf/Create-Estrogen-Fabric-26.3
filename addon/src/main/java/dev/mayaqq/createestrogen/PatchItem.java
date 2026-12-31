package dev.mayaqq.createestrogen;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.base.SingleVariantItemStorage;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

final class PatchItem extends Item {
    static final int CAPACITY = 81000;
    private static final int TICKS_PER_MB = 144;
    // Resolve after all mod initializers ran, not while registering the item.
    private static final class Effect {
        static final Holder<MobEffect> ESTROGEN = BuiltInRegistries.MOB_EFFECT.get(CreateEstrogen.base("estrogen")).orElseThrow();
    }
    static final DataComponentType<Integer> AMOUNT = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE,
        CreateEstrogen.id("patch_fluid"), DataComponentType.<Integer>builder()
            .persistent(Codec.intRange(0, CAPACITY)).networkSynchronized(ByteBufCodecs.VAR_INT).build());
    PatchItem(Properties properties) { super(properties); }
    static void registerStorage() {
        FluidStorage.ITEM.registerForItems((stack, context) -> new Storage(context),
            BuiltInRegistries.ITEM.getValue(CreateEstrogen.base("estrogen_patch")));
    }
    private static final class Storage extends SingleVariantItemStorage<FluidVariant> {
        private final FluidVariant estrogen = FluidVariant.of(CreateEstrogen.liquids.get("liquid_estrogen").still);
        Storage(ContainerItemContext context) { super(context); }
        @Override protected FluidVariant getBlankResource() { return FluidVariant.blank(); }
        @Override protected FluidVariant getResource(ItemVariant item) {
            return getAmount(item) > 0 ? estrogen : FluidVariant.blank();
        }
        @Override protected long getAmount(ItemVariant item) { return item.getOrDefault(AMOUNT, 0); }
        @Override protected long getCapacity(FluidVariant fluid) { return CAPACITY; }
        @Override protected boolean canInsert(FluidVariant fluid) { return estrogen.equals(fluid); }
        @Override protected ItemVariant getUpdatedVariant(ItemVariant item, FluidVariant fluid, long volume) {
            var stack = item.toStack();
            stack.set(AMOUNT, Math.toIntExact(volume));
            return ItemVariant.of(stack);
        }
    }
    private static int amount(ItemStack stack) { return stack.getOrDefault(AMOUNT, 0); }
    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Math.round(13f * amount(stack) / CAPACITY); }
    @Override public int getBarColor(ItemStack stack) { return 0x70bfdb; }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                         Consumer<Component> output, TooltipFlag flag) {
        output.accept(Component.translatable("fluid.estrogen.liquid_estrogen").append(": " + amount(stack)/81 + " / 1000 mB"));
        output.accept(Component.translatable("createestrogen.patch.hint"));
    }
    @Override public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        if (slot != EquipmentSlot.OFFHAND || !(entity instanceof Player wearer) || amount(stack) < 81) return;
        var effect = Effect.ESTROGEN;
        var current = wearer.getEffect(effect);
        // Pay for each interval as it starts. Swapping hands cannot reset the cost.
        if (current != null && (current.getAmplifier() > 0 || current.isInfiniteDuration() || current.getDuration() > 1)) return;
        if (wearer.addEffect(new MobEffectInstance(effect, TICKS_PER_MB + 1, 0, false, false, true))
                && !wearer.getAbilities().instabuild)
            stack.set(AMOUNT, amount(stack) - 81);
    }
}
