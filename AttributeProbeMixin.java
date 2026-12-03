package dev.violet.sky;

import dev.violet.World;
import net.minecraft.world.attribute.EnvironmentAttribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.attribute.EnvironmentAttributeProbe")
public class AttributeProbeMixin {
    @Inject(method = "getValue", at = @At("RETURN"), cancellable = true, require = 0)
    private void violet$visuals(EnvironmentAttribute<?> attribute, float partial, CallbackInfoReturnable<Object> cir) {
        Object changed = World.visual(attribute, cir.getReturnValue());
        if (changed != null) cir.setReturnValue(changed);
    }
}
