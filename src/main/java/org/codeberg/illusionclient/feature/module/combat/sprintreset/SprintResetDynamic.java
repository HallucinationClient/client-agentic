package org.codeberg.illusionclient.feature.module.combat.sprintreset;

import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class SprintResetDynamic extends Mode<SprintReset> {
	@Description("How long Dynamic usually stops sprinting for when you're the one pressing the attack.")
	@Slider(value = "Stop duration (ms)", min = 50.0F, max = 300.0F)
	public float stopDuration = 50.0F;

	@Description("Holds forward for two hits and lets go for the third against opponents walking into you.")
	@Check("Zest tap")
	public boolean zestTap = false;

	@Description("Strafes randomly left and right while zest tapping, avoiding walls and drops.")
	@Requires("zestTap")
	@Check("Zest tap strafe")
	public boolean zestTapStrafe = false;

	public SprintResetDynamic(SprintReset module) {
		super(module, "Dynamic", "Dynamic picks for you.");
	}
}
