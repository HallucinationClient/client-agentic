package org.codeberg.illusionclient.feature.module.player.bedaura;

import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class BedAuraSwap extends Mode<BedAura> {
	@Description("How far the server's own count of your mining has to get before finishing. Vanilla servers accept 70%. Raise it if breaks get rejected when you lag.")
	@Slider(value = "Break progress", min = 70.0F, max = 100.0F)
	public float breakProgress = 80.0F;

	@Description("Breaks the blocks covering a bed to get to it.")
	@Check("Break cover")
	public boolean breakCover = true;

	public BedAuraSwap(BedAura module) {
		super(module, "Swap", "Swap also finishes as soon as the server accepts the break, but keeps your item in hand and switches to the best tool only for the final packet.");
	}
}
