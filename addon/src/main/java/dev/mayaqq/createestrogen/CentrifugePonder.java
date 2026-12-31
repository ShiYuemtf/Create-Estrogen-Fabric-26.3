package dev.mayaqq.createestrogen;

import com.zurrtum.create.client.foundation.ponder.CreateSceneBuilder;
import com.zurrtum.create.catnip.animation.LerpedFloat;
import com.zurrtum.create.content.fluids.tank.FluidTankBlockEntity;
import com.zurrtum.create.client.ponder.api.registration.PonderPlugin;
import com.zurrtum.create.client.ponder.api.registration.PonderSceneRegistrationHelper;
import com.zurrtum.create.client.ponder.api.scene.SceneBuilder;
import com.zurrtum.create.client.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;

final class CentrifugePonder implements PonderPlugin {
    public String getModId() { return "createestrogen"; }
    @Override public void registerScenes(PonderSceneRegistrationHelper<Identifier> helper) {
        helper.forComponents(CreateEstrogen.id("centrifuge"))
            .addStoryBoard("centrifuge/intro", CentrifugePonder::intro)
            .addStoryBoard("centrifuge/basic", CentrifugePonder::basic);
    }
    private static void intro(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("intro", "Powering the Centrifuge");
        scene.configureBasePlate(0,0,5);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        var rotor = util.select().position(2,1,2);
        scene.world().showSection(rotor, Direction.DOWN);
        scene.world().setKineticSpeed(rotor, 0);
        scene.idle(15);
        scene.overlay().showText(125).placeNearTarget().text("The centrifuge needs 256 RPM to run.")
            .pointAt(util.vector().centerOf(2,1,2));
        scene.idle(40);
        scene.world().showSection(util.select().fromTo(0,1,2,1,2,3), Direction.DOWN);
        scene.world().setKineticSpeed(util.select().position(1,1,2), -256);
        scene.world().setKineticSpeed(rotor, 256);
        scene.idle(90);
        scene.markAsFinished();
    }
    private static void basic(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("basic", "Using the Centrifuge");
        scene.configureBasePlate(0,0,5);
        scene.world().showSection(util.select().layer(0), Direction.UP);
        var rotor = util.select().position(2,3,2);
        // Virtual tanks do not receive the server update that normally starts fluid interpolation.
        for (int y : new int[]{1, 4}) {
            scene.world().modifyBlockEntity(util.grid().at(2,y,2), FluidTankBlockEntity.class,
                tank -> tank.setFluidLevel(LerpedFloat.linear().startWithValue(tank.getFillState())));
        }
        scene.world().showSection(rotor, Direction.DOWN);
        scene.world().setKineticSpeed(rotor, 0);
        scene.idle(15);
        scene.addKeyframe();
        scene.world().showSection(util.select().fromTo(2,1,2,2,2,2), Direction.UP);
        scene.overlay().showText(85).placeNearTarget().text("Supply filtered horse urine from a tank below.")
            .pointAt(util.vector().centerOf(2,1,2));
        scene.idle(95);
        scene.addKeyframe();
        scene.world().showSection(util.select().fromTo(2,4,2,2,5,2), Direction.DOWN);
        var drive = util.select().fromTo(1,3,2,1,4,2);
        scene.world().showSection(drive, Direction.DOWN);
        scene.world().setKineticSpeed(drive, -256);
        scene.world().setKineticSpeed(rotor, 256);
        scene.overlay().showText(90).placeNearTarget().text("Collect liquid estrogen in a tank above.")
            .pointAt(util.vector().centerOf(2,4,2));
        scene.idle(100);
        scene.markAsFinished();
    }
}
