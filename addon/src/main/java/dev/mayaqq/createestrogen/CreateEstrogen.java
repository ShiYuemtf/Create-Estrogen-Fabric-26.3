package dev.mayaqq.createestrogen;

import com.zurrtum.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.zurrtum.create.api.behaviour.movement.MovementBehaviour;
import com.zurrtum.create.api.stress.BlockStressValues;
import com.zurrtum.create.content.contraptions.actors.seat.*;
import com.zurrtum.create.content.logistics.box.PackageItem;
import com.zurrtum.create.content.logistics.box.PackageStyles;
import com.zurrtum.create.content.processing.sequenced.SequencedAssemblyItem;
import com.zurrtum.create.infrastructure.fluids.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.registry.RegistryAttribute;
import net.fabricmc.fabric.api.event.registry.RegistryAttributeHolder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.util.Unit;
import java.util.*;
import java.util.function.Function;

public final class CreateEstrogen implements ModInitializer {
    static final List<Item> tabItems = new ArrayList<>();
    static final Map<String, FluidEntry> liquids = new LinkedHashMap<>();
    static final List<PackageItem> packages = new ArrayList<>();
    private static final Identifier PILL = base("estrogen_pill");
    private static final Identifier CRYSTAL_PILL = base("crystal_estrogen_pill");
    private static final Identifier PILL_BLOCK = base("estrogen_pill_block");
    static Identifier id(String path) { return Identifier.fromNamespaceAndPath("createestrogen", path); }
    static Identifier base(String path) { return Identifier.fromNamespaceAndPath("estrogen", path); }

    static <T extends Item> T item(Identifier name, Function<Item.Properties, T> factory) {
        var key = ResourceKey.create(Registries.ITEM, name);
        T value = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        tabItems.add(value);
        return value;
    }
    static <T extends Block> T block(Identifier name, Block template, Function<BlockBehaviour.Properties,T> factory) {
        var key = ResourceKey.create(Registries.BLOCK, name);
        T value = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(BlockBehaviour.Properties.ofFullCopy(template).setId(key)));
        item(name, p -> new BlockItem(value, p.useBlockDescriptionPrefix()));
        return value;
    }
    static void liquid(String name) {
        var entry = new FluidEntry();
        Registry.register(BuiltInRegistries.FLUID, base(name), entry.still);
        Registry.register(BuiltInRegistries.FLUID, base("flowing_" + name), entry.flowing);
        var key = ResourceKey.create(Registries.BLOCK, base(name));
        entry.block = Registry.register(BuiltInRegistries.BLOCK, key,
            new FluidBlock(entry.still, BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).setId(key)));
        entry.bucket = item(base(name + "_bucket"), p -> new BucketItem(entry.still, p.stacksTo(1).craftRemainder(Items.BUCKET)));
        liquids.put(name, entry);
    }
    private static void registerPackage(int width, int height, float offset) {
        var style = new PackageStyles.PackageStyle("createestrogen", "estrogen_cardboard", width, height, offset, false);
        var box = item(style.getItemId(), p -> new PackageItem(p.stacksTo(1), style));
        PackageStyles.STANDARD_BOXES.remove(box);
        packages.add(box);
    }
    private static Equippable wearable(EquipmentSlot slot, String asset) {
        return Equippable.builder(slot).setAsset(ResourceKey.create(EquipmentAssets.ROOT_ID, base(asset)))
            .setDamageOnHurt(false).build();
    }
    public static ItemStack pillBox(ItemContainerContents contents) {
        if (packages.isEmpty()) return ItemStack.EMPTY;
        long balance = 0;
        for (var stack : contents.nonEmptyItems()) {
            var key = stack.item().unwrapKey().orElseThrow().identifier();
            long amount = stack.count();
            if (key.equals(PILL_BLOCK)) balance += amount * 9;
            else if (key.equals(PILL) || key.equals(CRYSTAL_PILL)) balance += amount;
            else balance -= amount;
        }
        if (balance <= 0) return ItemStack.EMPTY;
        return packages.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(packages.size())).getDefaultInstance();
    }
    static void content() {
        var centrifuge = block(id("centrifuge"), BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("copper_block")), p -> new Centrifuge(p.noOcclusion()));
        Centrifuge.type = Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("centrifuge"),
            new BlockEntityType<>(Centrifuge.Machine::new, Set.of(centrifuge)));
        var seat = block(id("moth_seat"), Blocks.STRIPPED_SPRUCE_WOOD, p -> new SeatBlock(null, p.noOcclusion()));
        BlockStressValues.IMPACTS.register(centrifuge, () -> 8.0);
        MovingInteractionBehaviour.REGISTRY.register(seat, new SeatInteractionBehaviour());
        MovementBehaviour.REGISTRY.register(seat, new SeatMovementBehaviour());
        item(id("used_filter"), Item::new);
        item(id("incomplete_estrogen_patches"), p -> new SequencedAssemblyItem(p.stacksTo(1)));
        item(id("incomplete_uwu"), p -> new SequencedAssemblyItem(p.stacksTo(1)));
        registerPackage(12, 12, 23); registerPackage(10, 12, 22);
        registerPackage(10, 8, 18); registerPackage(12, 10, 21);
        for (String fluid : List.of("horse_urine", "filtrated_horse_urine", "liquid_estrogen", "molten_amethyst",
                "molten_slime", "testosterone_mixture", "gender_fluid")) liquid(fluid);
        item(base("horse_urine_bottle"), p -> new Item(p.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE)));
        item(base("estrogen_patch"), p -> new PatchItem(p.stacksTo(1).equippable(EquipmentSlot.OFFHAND)
            .component(PatchItem.AMOUNT, 0)));
        item(base("thigh_highs"), p -> new Item(p.stacksTo(1)
            .component(DataComponents.EQUIPPABLE, wearable(EquipmentSlot.LEGS, "thigh_highs"))
            .attributes(ItemAttributeModifiers.builder().add(Attributes.FALL_DAMAGE_MULTIPLIER,
                new AttributeModifier(base("thigh_highs"), -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                EquipmentSlotGroup.LEGS).build())));
        // The add-on may initialize before the core mod registers moth fuzz.
        var fuzz = ResourceKey.create(Registries.ITEM, base("moth_fuzz"));
        item(base("moth_elytra"), p -> new Item(p.durability(432)
            .component(DataComponents.EQUIPPABLE, wearable(EquipmentSlot.CHEST, "moth_elytra"))
            .component(DataComponents.GLIDER, Unit.INSTANCE)
            .delayedComponent(DataComponents.REPAIRABLE,
                lookup -> new Repairable(HolderSet.direct(lookup.getOrThrow(fuzz))))));
        item(base("gender_change_potion"), p -> new ChangePotion(p.stacksTo(1)
            .component(DataComponents.CONSUMABLE, Consumables.defaultDrink().consumeSeconds(2).build())
            .usingConvertsTo(Items.GLASS_BOTTLE)));
        block(base("estrogen_pill_block"), Blocks.PACKED_MUD, Block::new);
        block(base("moth_wool"), BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_wool")), Block::new);
        block(base("quilted_moth_wool"), BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("white_wool")), Block::new);
        block(base("dream_block"), Blocks.TINTED_GLASS, Block::new);
        block(base("cookie_jar"), Blocks.GLASS, p -> new CookieJar(p.noOcclusion()));
        CentrifugingRecipe.register();
    }
    static void tab(CreativeModeTab.Builder builder) {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), builder
            .title(Component.translatable("itemGroup.createestrogen.main"))
            .icon(() -> tabItems.getFirst().getDefaultInstance())
            .displayItems((params, output) -> tabItems.forEach(output::accept)).build());
    }
    @Override public void onInitialize() {
        // Nested Create assembly steps use numeric serializer IDs over the wire.
        RegistryAttributeHolder.get(Registries.RECIPE_SERIALIZER).addAttribute(RegistryAttribute.SYNCED);
        content();
        CentrifugingRecipe.registerCache();
        ProcessingCauldron.register();
        PatchItem.registerStorage();
        ChangePotion.register();
        tab(FabricCreativeModeTab.builder());
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            var stack = player.getItemInHand(hand);
            if (player.isSpectator() || !(entity instanceof Horse horse) || horse.isBaby() || !stack.is(Items.GLASS_BOTTLE))
                return InteractionResult.PASS;
            if (!level.isClientSide()) {
                if (player.getCooldowns().isOnCooldown(stack)) return InteractionResult.FAIL;
                player.getCooldowns().addCooldown(stack, 100);
                var filled = BuiltInRegistries.ITEM.getValue(base("horse_urine_bottle")).getDefaultInstance();
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, filled));
            }
            return InteractionResult.SUCCESS;
        });
    }
}
