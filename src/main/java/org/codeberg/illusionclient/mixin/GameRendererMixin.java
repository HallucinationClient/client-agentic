package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.render.EffectVisualEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.render.ScreenRenderEvent;
import org.codeberg.illusionclient.feature.module.visual.NoHurtCam;
import org.codeberg.illusionclient.feature.module.visual.ViewClip;
import org.codeberg.illusionclient.feature.ui.ClickGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Shadow
	private float oldCamPos;
	@Shadow
	private float newCamPos;

	@Inject(method = "transformCamera", at = @At("HEAD"))
	private void illusion$viewClipDistance(float tickDelta, CallbackInfo ci) {
		float distance = ViewClip.distance();
		oldCamPos = distance;
		newCamPos = distance;
	}

	@ModifyExpressionValue(
		method = "transformCamera",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/world/ClientWorld;rayTrace(Lnet/minecraft/util/math/Vec3d;Lnet/minecraft/util/math/Vec3d;)Lnet/minecraft/world/HitResult;")
	)
	private HitResult illusion$viewClip(HitResult hit) {
		return ViewClip.clips() ? null : hit;
	}

	@Inject(method = "render(IFJ)V", at = @At(value = "CONSTANT", args = "stringValue=hand"))
	private void illusion$render3D(int pass, float tickDelta, long renderTimeLimit, CallbackInfo ci) {
		IllusionClient.BUS.publish(Render3DEvent.of(tickDelta));
	}

	@WrapOperation(method = "render(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(IIF)V"))
	private void illusion$renderClickGui(Screen screen, int mouseX, int mouseY, float tickDelta, Operation<Void> original) {
		boolean open = ClickGui.isOpen();
		original.call(screen, open ? -1 : mouseX, open ? -1 : mouseY, tickDelta);
	}

	@Inject(method = "render(FJ)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/Screen;render(IIF)V", shift = At.Shift.AFTER))
	private void illusion$renderClickGuiOverlay(float tickDelta, long renderTimeLimit, CallbackInfo ci) {
		IllusionClient.BUS.publish(ScreenRenderEvent.INSTANCE);
		ClickGui.render(tickDelta);
	}

	@WrapOperation(
		method = {"setupClearColor", "setupFog"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/LivingEntity;hasStatusEffect(Lnet/minecraft/entity/living/effect/StatusEffect;)Z")
	)
	private boolean illusion$effectVisual(LivingEntity entity, StatusEffect effect, Operation<Boolean> original) {
		EffectVisualEvent event = EffectVisualEvent.of(effect, original.call(entity, effect));
		IllusionClient.BUS.publish(event);
		return event.visible;
	}

	@WrapWithCondition(method = {"setupCamera", "renderItemInHand"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;applyHurtCam(F)V"))
	private boolean illusion$noHurtCam(GameRenderer renderer, float tickDelta) {
		return !IllusionClient.MODULES.get(NoHurtCam.class).isEnabled();
	}
}
