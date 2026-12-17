package org.codeberg.illusionclient.feature.module.combat.nohitdelay;

import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.MiningCooldownEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;

@ModuleInfo(name = "No hit delay", category = Category.COMBAT)
@Description("Removes the cooldown after a missed swing.")
public class NoHitDelay extends Module {
	@Description("Removes the delay between mining blocks.")
	@Check("Remove mining penalty")
	public boolean removeMiningPenalty = false;

	public NoHitDelay() {
		modes(new NoHitDelayRegular(this), new NoHitDelayLegit(this));
	}

	@Listen
	public void onMiningCooldown(MiningCooldownEvent event) {
		if (removeMiningPenalty) event.cooldown = 0;
	}
}
