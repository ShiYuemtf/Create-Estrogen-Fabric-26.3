package dev.mayaqq.estrogen;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.server.Bootstrap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.crafting.Recipe;
import java.io.InputStreamReader;

public class OfflineCheck {
    public static void main(String[] args) throws Exception {
        var d = new Estrogen.Dash();
        assert !d.step(true,true,0);
        assert !d.step(false,true,0);
        assert !d.step(false,false,0);
        assert d.step(false,true,0);
        for(int i=0;i<8;i++) assert !d.step(false,i%2==1,0);
        assert !d.step(true,false,1);
        assert d.step(false,true,1);
        for(int i=0;i<4;i++) assert !d.step(false,i==1,1);
        assert d.step(false,true,1);
        assert d.charges == 0;
        d = new Estrogen.Dash();
        assert !d.step(true,false,1);
        assert d.step(false,true,0);
        assert d.charges == 0;
        System.out.println("Dash checks passed");
        SharedConstants.tryDetectVersion();
        // Standalone JVM: insert content before vanilla freezes registries.
        var flag = Bootstrap.class.getDeclaredField("isBootstrapped");
        flag.setAccessible(true);
        flag.setBoolean(null,true);
        var create = BuiltInRegistries.class.getDeclaredMethod("createContents");
        create.setAccessible(true);
        create.invoke(null);
        var mod = new Estrogen();
        mod.registerContent();
        // No Fabric mixins in this JVM; exercise the same tab with a vanilla builder.
        mod.registerTab(CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0));
        var freeze = BuiltInRegistries.class.getDeclaredMethod("freeze");
        freeze.setAccessible(true);
        freeze.invoke(null);
        var lookup = net.minecraft.data.registries.VanillaRegistries.createWorldLookup();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup).forEach(c -> c.apply());
        var tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValue(Identifier.parse("estrogen:estrogen"));
        tab.buildContents(new CreativeModeTab.ItemDisplayParameters(net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS, false, lookup));
        assert tab.shouldDisplay() && tab.getDisplayItems().size() == 8;
        assert tab.getIconItem().is(BuiltInRegistries.ITEM.getValue(Identifier.parse("estrogen:estrogen_pill")));
        for(String name : "estrogen_pill crystal_estrogen_pill estrogen_chip_cookie balls testosterone_chunk testosterone_powder moth_fuzz colon_three".split(" ")) {
            var id = Identifier.fromNamespaceAndPath("estrogen",name);
            var item = BuiltInRegistries.ITEM.getValue(id);
            assert BuiltInRegistries.ITEM.getKey(item).equals(id);
            assert tab.getDisplayItems().stream().anyMatch(stack -> stack.is(item));
            assert tab.getSearchTabDisplayItems().stream().anyMatch(stack -> stack.is(item));
            if(!name.contains("pill") && !name.contains("cookie")) continue;
            var stack = item.getDefaultInstance();
            var apply = (ApplyStatusEffectsConsumeEffect)stack.get(DataComponents.CONSUMABLE).onConsumeEffects().getFirst();
            var effect = apply.effects().getFirst();
            assert apply.probability()==1 && effect.getDuration()==6000;
            assert effect.getAmplifier()==(name.startsWith("crystal")?1:0);
            assert effect.getEffect().value()==BuiltInRegistries.MOB_EFFECT.getValue(Identifier.parse("estrogen:estrogen"));
            if(name.equals("estrogen_pill")) continue;
            try(var in = new InputStreamReader(OfflineCheck.class.getResourceAsStream("/data/estrogen/recipe/"+name+".json"))) {
                Recipe.DIRECT_CODEC.parse(lookup.createSerializationContext(JsonOps.INSTANCE),JsonParser.parseReader(in)).getOrThrow();
            }
        }
        System.out.println("Registry, effects and recipes passed");
    }
}
