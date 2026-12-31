package dev.mayaqq.createestrogen;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

final class ChangePotion extends Item {
    private static AttachmentType<Boolean> feminine;
    static void register() {
        feminine = AttachmentRegistry.create(CreateEstrogen.base("feminine"),
            builder -> builder.persistent(Codec.BOOL).copyOnDeath());
    }
    ChangePotion(Properties properties) { super(properties); }

    @Override public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        var result = super.finishUsingItem(stack, level, entity);
        if (level instanceof ServerLevel server && entity instanceof ServerPlayer player) {
            var target = (AttachmentTarget) player;
            boolean enabled = !target.getAttachedOrElse(feminine, false);
            target.setAttached(feminine, enabled);
            player.sendOverlayMessage(Component.translatable("createestrogen.change." + (enabled ? "feminine" : "masculine")));
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI / 8;
                double x = Math.cos(angle) * .5, z = Math.sin(angle) * .5;
                double y = player.getY() + player.getBbHeight() * i / 32;
                for (int side : new int[] {1,-1}) {
                    server.sendParticles(new DustParticleOptions(side == 1 ? 0xff77ad : 0x4097df, 1),
                        player.getX() + x * side, y, player.getZ() + z * side, 1, 0, 0, 0, 0);
                }
            }
        }
        return result;
    }
}
