package org.codeberg.illusionclient.feature.module.movement.noslow;

import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.MotionEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class NoSlowAlternating extends Mode<NoSlow> {
	final boolean stopsSprint;
	boolean unslowedTick;
	boolean releaseSlowdown;

	public NoSlowAlternating(NoSlow module, String name, boolean stopsSprint) {
		super(module, name, "Grim only removes the slowdown on every other tick and Intave does the same but stops sprinting on the slowed ticks.");
		this.stopsSprint = stopsSprint;
	}

	@Listen
	public void onMotion(MotionEvent event) {
		if (!event.pre) return;
		boolean using = module.useAction() != null;
		releaseSlowdown = using && unslowedTick;
		unslowedTick = using && !unslowedTick;
	}
}
