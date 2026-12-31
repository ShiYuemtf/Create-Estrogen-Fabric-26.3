package dev.mayaqq.createestrogen;

import net.fabricmc.api.ClientModInitializer;
import com.zurrtum.create.client.content.kinetics.base.SingleAxisRotatingVisual;
import com.zurrtum.create.client.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderingRegistry;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;

public final class CreateEstrogenClient implements ClientModInitializer {
    @Override public void onInitializeClient() {
        com.zurrtum.create.client.ponder.foundation.PonderIndex.addPlugin(new CentrifugePonder());
        var cog = PartialModel.of(CreateEstrogen.id("block/centrifuge/cog"));
        SimpleBlockEntityVisualizer.builder(Centrifuge.type)
            .factory(SingleAxisRotatingVisual.of(cog)).neverSkipVanillaRender().apply();
        BlockEntityRendererRegistry.register(Centrifuge.type, context -> new CentrifugeRenderer(context, cog));
        CreateEstrogen.liquids.forEach((name, f) -> {
            int color = switch (name) {
                case "horse_urine" -> 0xff8c8b05;
                case "filtrated_horse_urine" -> 0xffe1e114;
                case "testosterone_mixture" -> 0xffe8d4aa;
                case "molten_amethyst" -> 0xffae7afd;
                case "molten_slime" -> 0xff90ee90;
                default -> 0xffffffff;
            };
            var texture = color == 0xffffffff ? CreateEstrogen.base("block/" + name + "/" + name)
                : Identifier.withDefaultNamespace("block/water");
            var model = new FluidModel.Unbaked(new Material(texture.withSuffix("_still"), true),
                new Material(texture.withSuffix("_flow"), true), null, state -> color);
            FluidRenderingRegistry.register(f.still, f.flowing, model);
            var cauldron = ProcessingCauldron.byBucket.get(f.bucket);
            if (cauldron != null)
                net.fabricmc.fabric.api.client.rendering.v1.BlockColorRegistry.register(java.util.List.of(state -> color), cauldron);
        });
    }
}
