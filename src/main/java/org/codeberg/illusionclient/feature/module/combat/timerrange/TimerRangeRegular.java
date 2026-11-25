package org.codeberg.illusionclient.feature.module.combat.timerrange;

import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class TimerRangeRegular extends Mode<TimerRange> {
	@Description("Most time to skip. Longer reaches farther but looks laggier.")
	@Slider(value = "Duration (ms)", min = 50.0F, max = 500.0F)
	public float duration = 50.0F;

	@Description("Blocks with your sword while frozen to take less damage.")
	@Check("Block while frozen")
	public boolean blockWhileFrozen = false;

	public TimerRangeRegular(TimerRange module) {
		super(module, "Regular", "Regular skips then pauses.");
	}
}
