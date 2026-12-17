package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import org.codeberg.illusionclient.feature.module.movement.noslow.NoSlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {
	@ModifyReturnValue(method = "getFovModifier", at = @At("RETURN"))
	private float illusion$forceVisualSprint(float fov) {
		return NoSlow.fovModifier(fov);
	}
}
