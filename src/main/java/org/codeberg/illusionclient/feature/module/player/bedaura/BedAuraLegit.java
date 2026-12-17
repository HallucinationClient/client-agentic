package org.codeberg.illusionclient.feature.module.player.bedaura;

import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class BedAuraLegit extends Mode<BedAura> {
	@Description("Breaks the blocks covering a bed to get to it.")
	@Check("Break cover")
	public boolean breakCover = true;

	@Description("Switches to the best tool while breaking.")
	@Check("Auto tool")
	public boolean autoTool = true;

	public BedAuraLegit(BedAura module) {
		super(module, "Legit", "Legit mines as if you held attack.");
	}
}
