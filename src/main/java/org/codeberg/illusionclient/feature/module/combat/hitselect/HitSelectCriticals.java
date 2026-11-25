package org.codeberg.illusionclient.feature.module.combat.hitselect;

import org.codeberg.illusionclient.feature.module.combat.criticals.Criticals;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class HitSelectCriticals extends Mode<HitSelect> {
	@Description("Doesn't wait for criticals while you take knockback.")
	@Check("Disable during knockback")
	public boolean disableDuringKnockback = false;

	@Description("Only waits for criticals after you get hit.")
	@Check("Only while damaged")
	public boolean onlyWhileDamaged = false;

	public HitSelectCriticals(HitSelect module) {
		super(module, "Criticals", "Criticals also waits until you fall.");
	}
}
