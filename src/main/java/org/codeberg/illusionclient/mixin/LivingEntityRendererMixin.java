package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.model.Model;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.visual.AntiInvis;
import org.codeberg.illusionclient.feature.module.visual.Chams;
import org.codeberg.illusionclient.feature.module.visual.Nametags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin extends EntityRenderer<LivingEntity> {
	@Shadow
	protected Model model;

	protected LivingEntityRendererMixin(EntityRenderDispatcher dispatcher) {
		super(dispatcher);
	}

	@ModifyExpressionValue(method = "renderModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/LivingEntity;isInvisible()Z"))
	private boolean illusion$antiInvisSolid(boolean invisible, LivingEntity entity) {
		return invisible && AntiInvis.applies(entity) && AntiInvis.solid(entity) ? false : invisible;
	}

	@Inject(method = "renderModel", at = @At("HEAD"), cancellable = true)
	private void illusion$antiInvisTranslucent(LivingEntity entity, float limbAngle, float limbDistance, float age, float headYaw, float headPitch, float scale, CallbackInfo ci) {
		if (!AntiInvis.applies(entity) || AntiInvis.solid(entity)) return;

		ci.cancel();
		if (!bindTexture(entity)) return;
		GlStateManager.pushMatrix();
		GlStateManager.color4f(1.0F, 1.0F, 1.0F, AntiInvis.opacity());
		GlStateManager.depthMask(false);
		GlStateManager.enableBlend();
		GlStateManager.blendFunc(770, 771);
		GlStateManager.alphaFunc(516, 0.003921569F);
		this.model.render(entity, limbAngle, limbDistance, age, headYaw, headPitch, scale);
		GlStateManager.disableBlend();
		GlStateManager.alphaFunc(516, 0.1F);
		GlStateManager.popMatrix();
		GlStateManager.depthMask(true);
	}

	@ModifyReturnValue(method = "shouldRenderNameTag(Lnet/minecraft/entity/living/LivingEntity;)Z", at = @At("RETURN"))
	private boolean illusion$hideNameTag(boolean shown, LivingEntity entity) {
		return shown && !(entity instanceof PlayerEntity && IllusionClient.MODULES.get(Nametags.class).isEnabled());
	}

	@Inject(method = "render(Lnet/minecraft/entity/living/LivingEntity;DDDFF)V", at = @At("HEAD"))
	private void illusion$serverRotationModel(LivingEntity entity, double x, double y, double z, float yaw, float tickDelta,
		CallbackInfo ci, @Share("swapped") LocalBooleanRef swapped) {
		if (!dispatcher.shouldRenderShadow()) return;

		swapped.set(IllusionClient.ROTATION.swapModelRotation(entity));
	}

	@Inject(method = "render(Lnet/minecraft/entity/living/LivingEntity;DDDFF)V", at = @At("RETURN"))
	private void illusion$restoreRotationModel(LivingEntity entity, double x, double y, double z, float yaw, float tickDelta,
		CallbackInfo ci, @Share("swapped") LocalBooleanRef swapped) {
		if (swapped.get()) IllusionClient.ROTATION.restoreModelRotation(entity);
	}

	@Inject(method = "renderModel(Lnet/minecraft/entity/living/LivingEntity;FFFFFF)V", at = @At("HEAD"))
	private void illusion$chamsColor(LivingEntity entity, float walkAnimationProgress, float walkAnimationSpeed, float bob,
		float yaw, float pitch, float scale, CallbackInfo ci, @Share("chams") LocalBooleanRef colored) {
		colored.set(Chams.colorsModel());
		if (colored.get()) Chams.beginColor();
	}

	@Inject(method = "renderModel(Lnet/minecraft/entity/living/LivingEntity;FFFFFF)V", at = @At("RETURN"))
	private void illusion$restoreChamsColor(LivingEntity entity, float walkAnimationProgress, float walkAnimationSpeed, float bob,
		float yaw, float pitch, float scale, CallbackInfo ci, @Share("chams") LocalBooleanRef colored) {
		if (colored.get()) Chams.endColor();
	}
}
