package org.codeberg.illusionclient.feature.module.player.bedaura;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class BedAuraPacket extends Mode<BedAura> {
	@Description("How far the server's own count of your mining has to get before finishing. Vanilla servers accept 70%. Raise it if breaks get rejected when you lag.")
	@Slider(value = "Break progress", min = 70.0F, max = 100.0F)
	public float breakProgress = 80.0F;

	public BedAuraPacket(BedAura module) {
		super(module, "Packet", "Packet only sends dig packets for the bed itself, through any blocks covering it. It never turns, keeps going while you fight or use items, and switches to the best tool only for the final packet.");
	}
}
