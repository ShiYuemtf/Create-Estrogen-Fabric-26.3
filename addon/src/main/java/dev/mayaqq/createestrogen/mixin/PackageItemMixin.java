package dev.mayaqq.createestrogen.mixin;

import com.zurrtum.create.AllDataComponents;
import com.zurrtum.create.content.logistics.box.PackageItem;
import dev.mayaqq.createestrogen.CreateEstrogen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PackageItem.class)
abstract class PackageItemMixin {
    @Inject(method = "containing(Lnet/minecraft/world/item/component/ItemContainerContents;)Lnet/minecraft/world/item/ItemStack;",
        at = @At("HEAD"), cancellable = true)
    private static void createestrogen$selectBox(ItemContainerContents contents, CallbackInfoReturnable<ItemStack> callback) {
        var box = CreateEstrogen.pillBox(contents);
        if (!box.isEmpty()) {
            box.set(AllDataComponents.PACKAGE_CONTENTS, contents);
            callback.setReturnValue(box);
        }
    }
}
