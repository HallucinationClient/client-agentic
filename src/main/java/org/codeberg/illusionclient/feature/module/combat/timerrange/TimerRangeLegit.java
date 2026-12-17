package org.codeberg.illusionclient.feature.module.combat.timerrange;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class TimerRangeLegit extends Mode<TimerRange> {
	@Description("Most time to skip. Longer reaches farther but looks laggier.")
	@Slider(value = "Duration (ms)", min = 50.0F, max = 200.0F)
	public float duration = 100.0F;

	public TimerRangeLegit(TimerRange module) {
		super(module, "Legit", "Legit pauses then skips like a lag spike.");
	}
}
