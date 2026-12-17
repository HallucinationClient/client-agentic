package org.codeberg.illusionclient.feature.module.player.blockin;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class BlockInAuto extends Mode<BlockIn> {
	@Description("How close an opponent has to be before blocking in.")
	@Slider(value = "Trigger range", min = 1.0F, max = 12.0F)
	public float triggerRange = 6.0F;

	public BlockInAuto(BlockIn module) {
		super(module, "Auto", "Auto blocks you in whenever an opponent gets close while you stand still.");
	}
}
