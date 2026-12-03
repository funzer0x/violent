package dev.violet.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.violet.Modules;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void violet$before(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing,
                               ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.pushPose();
        Modules.moveHand(pose, hand == InteractionHand.MAIN_HAND);
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void violet$after(AbstractClientPlayer player, float partial, float pitch, InteractionHand hand, float swing,
                              ItemStack stack, float equip, PoseStack pose, SubmitNodeCollector collector, int light, CallbackInfo ci) {
        pose.popPose();
    }
}
