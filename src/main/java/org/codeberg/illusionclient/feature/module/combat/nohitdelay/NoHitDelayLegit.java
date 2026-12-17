package org.codeberg.illusionclient.feature.module.combat.nohitdelay;

import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.AttackEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.util.PlayerUtils;

public class NoHitDelayLegit extends Mode<NoHitDelay> {
	public NoHitDelayLegit(NoHitDelay module) {
		super(module, "Legit", "Legit only removes it while aiming at a player.");
	}

	@Listen
	public void onAttack(AttackEvent event) {
		event.resetCooldown = PlayerUtils.aimingAtPlayer();
	}
}
