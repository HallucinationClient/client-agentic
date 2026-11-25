package org.codeberg.illusionclient.feature.module.combat.nohitdelay;

import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.AttackEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class NoHitDelayRegular extends Mode<NoHitDelay> {
	public NoHitDelayRegular(NoHitDelay module) {
		super(module, "Regular", "Regular always removes it.");
	}

	@Listen
	public void onAttack(AttackEvent event) {
		event.resetCooldown = true;
	}
}
