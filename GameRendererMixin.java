package dev.violet.mixin;

import dev.violet.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void violet$zoom(Camera camera, float tickDelta, boolean useSetting, CallbackInfoReturnable<Float> cir) {
        if (useSetting) cir.setReturnValue(cir.getReturnValue() / Modules.zoomFactor());
    }
}
