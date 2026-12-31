package dev.mayaqq.createestrogen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zurrtum.create.client.catnip.render.CachedBuffers;
import com.zurrtum.create.client.catnip.render.FluidRenderHelper;
import com.zurrtum.create.client.catnip.render.QuadRenderHelper;
import com.zurrtum.create.client.catnip.render.SuperByteBuffer;
import com.zurrtum.create.client.content.kinetics.base.KineticBlockEntityRenderer;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;
import com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity;
import com.zurrtum.create.infrastructure.fluids.FluidStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.FluidStateModelSet;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class CentrifugeRenderer extends KineticBlockEntityRenderer<Centrifuge.Machine, CentrifugeRenderer.State> {
    static final class State extends KineticRenderState {
        FluidRenderHelper.FluidRenderState lower, upper;
    }
    private final PartialModel cog;
    private final Window lower = new Window("filtrated_horse_urine", .01f, .30f);
    private final Window upper = new Window("liquid_estrogen", .71f, .97f);
    CentrifugeRenderer(BlockEntityRendererProvider.Context context, PartialModel cog) {
        super(context);
        this.cog = cog;
    }
    @Override public State createRenderState() { return new State(); }
    @Override protected SuperByteBuffer getRotatedModel(Centrifuge.Machine machine, State state) {
        return CachedBuffers.partial(cog, machine.getBlockState());
    }
    @Override public void extractRenderState(Centrifuge.Machine machine, State state, float partialTick, Vec3 camera,
                                             ModelFeatureRenderer.CrumblingOverlay overlay) {
        state.model = null;
        super.extractRenderState(machine, state, partialTick, camera, overlay);
        // Flywheel handles the rotor when enabled. The two liquid windows still need light and position.
        if (state.support) updateBaseRenderState(machine, state, machine.getLevel(), overlay);
        state.lower = lower.extract(machine, state, machine.lowerPos);
        state.upper = upper.extract(machine, state, machine.upperPos);
    }
    // Each pane has a fixed shape and one common, fixed-tint fluid. Share only its immutable
    // render data, never the tank, world or the per-frame kinetic state.
    private static final class Window {
        private final FluidStack expected;
        private final float bottom, top;
        private FluidStateModelSet models;
        private FluidRenderHelper.FluidRenderState cached;
        Window(String name, float bottom, float top) {
            expected = new FluidStack(CreateEstrogen.liquids.get(name).still, 1);
            this.bottom = bottom;
            this.top = top;
        }
        FluidRenderHelper.FluidRenderState extract(Centrifuge.Machine machine, State state, BlockPos pos) {
            if (!(machine.getLevel().getBlockEntity(pos) instanceof FluidTankBlockEntity tank)) return null;
            var controller = tank.getControllerBE();
            if (controller == null) return null;
            var fluid = controller.getTankInventory().getFluid();
            if (fluid.isEmpty()) return null;
            var current = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
            // Create adds fluid_max_capacity even to ordinary fluids. It cannot affect the tint.
            boolean reuse = FluidStack.areFluidsAndComponentsEqualIgnoreCapacity(fluid, expected);
            if (reuse && models == current && cached != null && cached.lightCoords() == state.lightCoords) {
                QuadRenderHelper.markSpriteActive(cached.fluidTexture());
                return cached;
            }
            var result = FluidRenderHelper.extractFluidRenderState(null, state.blockPos, current, fluid.getFluid(),
                fluid.getComponentChanges(), .01f, bottom, .01f, .99f, top, .99f, state.lightCoords, false, false);
            if (reuse) {
                models = current;
                cached = result;
            }
            return result;
        }
    }
    @Override public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.lower != null) state.lower.submit(pose, collector);
        if (state.upper != null) state.upper.submit(pose, collector);
        super.submit(state, pose, collector, camera);
    }
}
