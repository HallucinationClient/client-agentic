package org.codeberg.illusionclient.feature.module.combat.criticals;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class CriticalsTick extends Mode<Criticals> {
	@Description("Most time to skip. Longer reaches the fall from lower in your jump but looks laggier.")
	@Slider(value = "Maximum duration (ms)", min = 50.0F, max = 500.0F)
	public float maximumDuration = 300.0F;

	@Description("Cooldown before skipping again.")
	@Slider(value = "Cooldown (s)", min = 0.1F, max = 5.0F)
	public float cooldown = 1.0F;

	public CriticalsTick(Criticals module) {
		super(module, "Tick", "Tick skips ahead to the moment you start falling.");
	}
}
