package org.codeberg.illusionclient.feature.module.combat.hitselect;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class HitSelectBurst extends Mode<HitSelect> {
	@Description("Holds your first hit on a fresh target for this long.")
	@Slider(value = "Wait for first hit (ms)", min = 0.0F, max = 1000.0F)
	public float waitForFirstHit = 0.0F;

	@Description("Pauses this much longer while you're trading hits without getting hit.")
	@Slider(value = "Hit later in trades (ms)", min = 0.0F, max = 500.0F)
	public float hitLaterInTrades = 0.0F;

	public HitSelectBurst(HitSelect module) {
		super(module, "Burst", "Burst clicks only when the target can take damage.");
	}
}
