package org.codeberg.illusionclient.feature.module.movement.speed;

import org.codeberg.illusionclient.feature.module.movement.Timer;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.entity.living.effect.StatusEffectInstance;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.MoveUtils;

@ModuleInfo(name = "Speed", category = Category.MOVEMENT)
@Description("Makes you move faster.")
public class Speed extends Module {
	@Description("Speeds up the game slightly.")
	@Check("Timer")
	public boolean timer = true;

	public Speed() {
		modes(new SpeedRewound(this), new SpeedNCP(this));
	}

	static double[] direction(LocalClientPlayerEntity player) {
		double[] direction = MoveUtils.inputDirection(player);
		double length = Math.hypot(direction[0], direction[1]);
		if (length == 0.0D) return direction;
		direction[0] /= length;
		direction[1] /= length;
		return direction;
	}

	static boolean moving(LocalClientPlayerEntity player) {
		return player.input.movementForward != 0.0F || player.input.movementSideways != 0.0F;
	}

	static int level(LocalClientPlayerEntity player, StatusEffect effect) {
		StatusEffectInstance instance = player.getEffectInstance(effect);
		return instance == null ? 0 : instance.getAmplifier() + 1;
	}
}
