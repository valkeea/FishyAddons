package me.valkeea.fishyaddons.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import me.valkeea.fishyaddons.feature.item.SkullPreview;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.LivingEntity;

@SuppressWarnings("java:S1118")
@Mixin(HumanoidMobRenderer.class)
public abstract class MixinHumanoidMobRenderer {
    
    @Inject(method = "extractHumanoidRenderState", at = @At("RETURN"))
    private static void previewSkull(LivingEntity entity, HumanoidRenderState state, float partialTicks,
            ItemModelResolver resolver, CallbackInfo ci) {
        SkullPreview.apply(entity, state);
    }
}
