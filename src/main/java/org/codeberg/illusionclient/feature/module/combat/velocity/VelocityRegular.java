package org.codeberg.illusionclient.feature.module.combat.velocity;

import net.minecraft.network.packet.s2c.play.EntityVelocityS2CPacket;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.EntityVelocityS2CPacketAccessor;

public class VelocityRegular extends Mode<Velocity> {
	@Description("How much horizontal knockback to keep.")
	@Slider(value = "Horizontal (%)", min = 0.0F, max = 100.0F)
	public float horizontal = 90.0F;

	@Description("How much vertical knockback to keep.")
	@Slider(value = "Vertical (%)", min = 0.0F, max = 100.0F)
	public float vertical = 100.0F;

	public VelocityRegular(Velocity module) {
		super(module, "Regular", "Regular reduces motion.");
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		EntityVelocityS2CPacket packet = module.knockback(event);
		if (packet == null) return;

		EntityVelocityS2CPacketAccessor scaled = (EntityVelocityS2CPacketAccessor) packet;
		scaled.illusion$setVelocityX(Math.round(packet.getVelocityX() * horizontal / 100.0F));
		scaled.illusion$setVelocityY(Math.round(packet.getVelocityY() * vertical / 100.0F));
		scaled.illusion$setVelocityZ(Math.round(packet.getVelocityZ() * horizontal / 100.0F));
	}
}
