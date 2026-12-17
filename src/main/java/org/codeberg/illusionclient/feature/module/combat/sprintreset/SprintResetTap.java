package org.codeberg.illusionclient.feature.module.combat.sprintreset;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class SprintResetTap extends Mode<SprintReset> {
	final SprintReset.Tap tap;

	@Description("How long to wait after a hit before resetting.")
	@Slider(value = "Delay after attack (ms)", min = 0.0F, max = 500.0F)
	public float delayAfterAttack = 100.0F;

	@Description("How long to stop sprinting for.")
	@Slider(value = "Stop duration (ms)", min = 50.0F, max = 500.0F)
	public float stopDuration = 50.0F;

	public SprintResetTap(SprintReset module, String name, SprintReset.Tap tap) {
		super(module, name, "No Stop only drops sprint, W-Tap lets go of forward, S-Tap holds forward and back together, Sneak sneaks.");
		this.tap = tap;
	}
}
