package dev.mayaqq.createestrogen;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.datafixers.util.Either;
import net.fabricmc.fabric.impl.recipe.ingredient.builtin.ComponentsIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.impl.recipe.ingredient.CustomIngredientImpl;
import net.minecraft.world.item.crafting.Ingredient;
import com.mojang.serialization.JsonOps;
import com.zurrtum.create.foundation.fluid.FluidTank;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Recipe;
import java.util.zip.ZipFile;
import net.fabricmc.loader.impl.metadata.*;
import net.fabricmc.loader.impl.discovery.ModCandidateImpl;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import java.nio.file.Path;
import java.util.List;
import java.io.InputStreamReader;

public class OfflineCheck {
    public static Codec<Ingredient> ingredients(Codec<Ingredient> vanilla) {
        Codec<CustomIngredient> extended = CustomIngredientImpl.CODEC.dispatch("fabric:type", CustomIngredient::getSerializer, s -> s.getCodec());
        return Codec.either(extended, vanilla).xmap(e -> e.map(CustomIngredient::toVanilla, i -> i),
            i -> i instanceof CustomIngredientImpl c ? Either.left(c.getCustomIngredient()) : Either.right(i));
    }
    public static void main(String[] args) throws Exception {
        // SequencedAssemblyRecipe obtains its registration metadata from the Create mod container.
        var dependency = Path.of("../libs/create-fly-26.3-6.0.9-3.jar").toAbsolutePath();
        try (var zip = new ZipFile(dependency.toFile())) {
            var meta = ModMetadataParser.parseMetadata(zip.getInputStream(zip.getEntry("fabric.mod.json")),
                dependency.toString(), List.of(), new VersionOverrides(), new DependencyOverrides(Path.of(".")), false);
            var plain = ModCandidateImpl.class.getDeclaredMethod("createPlain", List.class, LoaderModMetadata.class, boolean.class, java.util.Collection.class);
            plain.setAccessible(true);
            var add = FabricLoaderImpl.class.getDeclaredMethod("addMod",ModCandidateImpl.class);
            add.setAccessible(true);
            add.invoke(FabricLoaderImpl.INSTANCE,plain.invoke(null,List.of(dependency),meta,false,List.of()));
        }
        SharedConstants.tryDetectVersion();
        var flag = Bootstrap.class.getDeclaredField("isBootstrapped");
        flag.setAccessible(true);
        flag.setBoolean(null,true);
        var create = BuiltInRegistries.class.getDeclaredMethod("createContents");
        create.setAccessible(true);
        create.invoke(null);
        var base = new dev.mayaqq.estrogen.Estrogen();
        var init = base.getClass().getDeclaredMethod("registerContent");
        init.setAccessible(true);
        // Exercise the Fabric load order in which moth fuzz is not registered yet.
        CreateEstrogen.content();
        init.invoke(base);
        CreateEstrogen.tab(CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0));
        // Standalone registry fixtures for recipe inputs. No client or server is launched.
        for (String name : "wheat_flour bar_of_chocolate mechanical_pump fluid_tank precision_mechanism filter zinc_nugget copper_sheet".split(" ")) {
            var key = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("create", name));
            Registry.register(BuiltInRegistries.ITEM,key,new Item(new Item.Properties().setId(key)));
        }
        com.zurrtum.create.AllDataComponents.register();
        com.zurrtum.create.AllRecipeTypes.register();
        com.zurrtum.create.AllRecipeSerializers.register();
        var freeze = BuiltInRegistries.class.getDeclaredMethod("freeze");
        freeze.setAccessible(true);
        freeze.invoke(null);
        var lookup = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup).forEach(c -> c.apply());
        var wings = BuiltInRegistries.ITEM.getValue(CreateEstrogen.base("moth_elytra")).getDefaultInstance();
        var fuzz = BuiltInRegistries.ITEM.getValue(CreateEstrogen.base("moth_fuzz")).getDefaultInstance();
        assert !fuzz.isEmpty() && wings.isValidRepairItem(fuzz) && !wings.isValidRepairItem(ItemStack.EMPTY);
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(CreateEstrogen.id("main"));
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS, false, lookup));
        assert tab.shouldDisplay() && tab.getDisplayItems().size() == CreateEstrogen.tabItems.size();
        for (var item : CreateEstrogen.tabItems) {
            assert tab.getSearchTabDisplayItems().stream().anyMatch(stack -> stack.is(item));
            System.out.println("Tab: " + BuiltInRegistries.ITEM.getKey(item));
        }
        CustomIngredientImpl.registerSerializer(ComponentsIngredient.SERIALIZER);
        int count = 0;
        try(var jar = new ZipFile(args[0])) {
            for(var entry : jar.stream().filter(e -> e.getName().startsWith("data/createestrogen/recipe/") && e.getName().endsWith(".json")).toList()) {
                try(var in = new InputStreamReader(jar.getInputStream(entry))) {
                    System.out.println("Parsing " + entry.getName());
                    var recipe = Recipe.DIRECT_CODEC.parse(lookup.createSerializationContext(JsonOps.INSTANCE),JsonParser.parseReader(in)).getOrThrow();
                    if (recipe instanceof CentrifugingRecipe c) testMachine(c);
                    count++;
                }
            }
        }
        System.out.println("Recipes: " + count);
    }
    static void testMachine(CentrifugingRecipe recipe) {
        var in = new FluidTank(81000);
        var out = new FluidTank(20250);
        var raw = CreateEstrogen.liquids.get("filtrated_horse_urine").still;
        var product = CreateEstrogen.liquids.get("liquid_estrogen").still;
        in.setFluid(new FluidStack(raw, 20331));
        assert !recipe.process(255, in, out);
        assert in.getFluid().getAmount() == 20331 && out.isEmpty();
        for (int i = 0; i < 250; i++) assert recipe.process(i % 2 == 0 ? 256 : -256, in, out);
        assert out.getFluid().getAmount() == 20250 && out.getFluid().isOf(product);
        assert !recipe.process(256, in, out) && in.getFluid().getAmount() == 81;
        out.setFluid(FluidStack.EMPTY);
        in.setFluid(new FluidStack(raw,80));
        assert !recipe.process(256,in,out) && out.isEmpty() && in.getFluid().getAmount() == 80;
        var one = recipe.ingredients().getFirst();
        var two = new CentrifugingRecipe(List.of(one, one), recipe.result());
        in.setFluid(one.stack());
        assert !two.process(256, in, out) && out.isEmpty() && in.getFluid().getAmount() == 81;
        var rejecting = new FluidTank(81000) {
            @Override public boolean preciseInsert(FluidStack stack, net.minecraft.core.Direction side) { return false; }
        };
        assert !recipe.process(256, in, rejecting) && rejecting.isEmpty() && in.getFluid().getAmount() == 81;
        assert recipe.process(256, in, out) && in.isEmpty() && out.getFluid().getAmount() == 81;
        System.out.println("Centrifuge passed");
    }
}
