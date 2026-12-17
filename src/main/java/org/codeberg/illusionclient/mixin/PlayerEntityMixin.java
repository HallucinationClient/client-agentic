package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import net.minecraft.entity.living.player.PlayerEntity;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.combat.autoblock.AutoBlock;
import org.codeberg.illusionclient.feature.module.movement.KeepSprint;
import org.codeberg.illusionclient.util.PlayerUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerEntity.class)
public class PlayerEntityMixin {
	@ModifyReturnValue(method = "getItemUseTimer", at = @At("RETURN"))
	private int illusion$forceBlockAnimation(int timer) {
		return timer > 0 || !PlayerUtils.isLocalPlayer(this) || !IllusionClient.MODULES.get(AutoBlock.class).forcesBlockAnimation() ? timer : 1;
	}

	@ModifyExpressionValue(method = "attack", at = @At(value = "CONSTANT", args = "doubleValue=0.6"))
	private double illusion$keepSprintSlowdown(double slowdown) {
		KeepSprint keepSprint = IllusionClient.MODULES.get(KeepSprint.class);
		return PlayerUtils.isLocalPlayer(this) && keepSprint.isEnabled() ? keepSprint.slowdown(slowdown) : slowdown;
	}

	@WrapWithCondition(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/player/PlayerEntity;setSprinting(Z)V"))
	private boolean illusion$keepSprint(PlayerEntity player, boolean sprinting) {
		return !PlayerUtils.isLocalPlayer(this) || !IllusionClient.MODULES.get(KeepSprint.class).isEnabled();
	}
}
