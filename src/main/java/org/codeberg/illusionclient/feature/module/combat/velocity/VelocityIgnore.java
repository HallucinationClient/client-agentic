package org.codeberg.illusionclient.feature.module.combat.velocity;

import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class VelocityIgnore extends Mode<Velocity> {
	public VelocityIgnore(Velocity module) {
		super(module, "Ignore", "Ignore prevents knockback entirely.");
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		if (module.knockback(event) != null) event.cancelled = true;
	}
}
