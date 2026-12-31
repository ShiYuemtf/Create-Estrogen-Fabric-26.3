package dev.mayaqq.estrogen;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import java.util.WeakHashMap;

public class Estrogen implements ModInitializer {
    private static Identifier id(String name) { return Identifier.fromNamespaceAndPath("estrogen", name); }
    static final class Dash {
        boolean pressed;
        int charges, cooldown;
        boolean step(boolean grounded, boolean jump, int amplifier) {
            if (cooldown > 0) cooldown--;
            int limit = Math.min(2, amplifier + 1);
            charges = grounded ? limit : Math.min(charges, limit);
            boolean fire = !grounded && jump && !pressed && charges > 0 && cooldown == 0;
            pressed = jump;
            if (fire) {
                charges--;
                cooldown = 5;
            }
            return fire;
        }
    }
    private final WeakHashMap<ServerPlayer, Dash> states = new WeakHashMap<>();
    private Holder<MobEffect> effect;
    private final java.util.List<Item> tabItems = new java.util.ArrayList<>();
    private void register(String name, Item.Properties props) {
        var key = ResourceKey.create(Registries.ITEM, id(name));
        tabItems.add(Registry.register(BuiltInRegistries.ITEM, key, new Item(props.setId(key))));
    }
    private void food(String name, int tier, int nutrition, Rarity rarity) {
        var food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(nutrition == 0 ? 0 : 1.5f).alwaysEdible().build();
        var use = Consumable.builder().consumeSeconds(.8f)
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect,6000,tier,false,false,true),1f)).build();
        register(name,new Item.Properties().food(food,use).stacksTo(nutrition == 0 ? 16 : 64).rarity(rarity));
    }
    public void onInitialize() {
        registerContent();
        registerTab(net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab.builder());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            var players = server.getPlayerList().getPlayers();
            for (int i = 0; i < players.size(); i++) tick(players.get(i));
        });
    }
    void registerContent() {
        effect = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("estrogen"),new MobEffect(MobEffectCategory.BENEFICIAL,104164161){});
        food("estrogen_pill",0,0,Rarity.RARE);
        food("crystal_estrogen_pill",1,0,Rarity.EPIC);
        food("estrogen_chip_cookie",0,8,Rarity.RARE);
        for(String name : new String[]{"balls","testosterone_chunk","testosterone_powder","moth_fuzz","colon_three"}) register(name,new Item.Properties());

    }
    void registerTab(CreativeModeTab.Builder builder) {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("estrogen"), builder
            .title(net.minecraft.network.chat.Component.translatable("itemGroup.estrogen.estrogen"))
            .icon(() -> tabItems.getFirst().getDefaultInstance())
            .displayItems((parameters, output) -> tabItems.forEach(output::accept))
            .build());
    }
    private void tick(ServerPlayer player) {
        var active = player.getEffect(effect);
        if(active == null || !player.isAlive() || player.isPassenger() || player.getAbilities().flying) {
            if (!states.isEmpty()) states.remove(player);
            return;
        }
        var state = states.computeIfAbsent(player, p -> new Dash());
        boolean jump = player.getLastClientInput().jump();
        if (state.step(player.onGround(), jump, active.getAmplifier())) {
            player.setDeltaMovement(player.getLookAngle().scale(1.5));
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
            player.fallDistance = 0;
        }
    }
}
