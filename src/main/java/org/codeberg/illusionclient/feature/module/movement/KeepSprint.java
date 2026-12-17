package org.codeberg.illusionclient.feature.module.movement;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;

@ModuleInfo(name = "Keep sprint", category = Category.MOVEMENT)
@Description("Keeps your sprint and speed after hitting a player.")
public class KeepSprint extends Module {
	@Description("How much of the hit slowdown is removed. 100 keeps full speed.")
	@Slider(value = "Strength (%)", min = 0.0F, max = 100.0F)
	public float strength = 100.0F;

	@Override
	public String details() {
		return number(strength);
	}

	public double slowdown(double slowdown) {
		return slowdown + (1.0D - slowdown) * strength / 100.0F;
	}
}
