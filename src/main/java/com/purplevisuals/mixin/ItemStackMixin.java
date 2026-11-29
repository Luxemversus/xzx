package com.purplevisuals.mixin;

import com.purplevisuals.PurpleVisualsClient;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
    // Когда собран полный алмазный сет, предметы сета получают "эффект зачарования".
    // Цвет свечения задаёт ресурс-пак (textures/misc/enchanted_glint_*.png).
    @Inject(method = "hasGlint", at = @At("HEAD"), cancellable = true)
    private void purplevisuals$glint(CallbackInfoReturnable<Boolean> cir) {
        if (PurpleVisualsClient.setComplete && PurpleVisualsClient.isSetItem((ItemStack) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
