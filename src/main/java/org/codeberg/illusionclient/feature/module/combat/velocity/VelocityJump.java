package org.codeberg.illusionclient.feature.module.combat.velocity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.s2c.play.EntityVelocityS2CPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.player.JumpEvent;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class VelocityJump extends Mode<Velocity> {
	private static final int MAX_LATE_TICKS = 3;
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("How often the jump lands on the right tick. Missed jumps come 1 to 3 ticks late.")
	@Slider(value = "Accuracy (%)", min = 0.0F, max = 100.0F)
	public float accuracy = 80.0F;

	private int jumpDelay = -1;
	private boolean resetting;
	private EntityVelocityS2CPacket knockback;

	public VelocityJump(Velocity module) {
		super(module, "Jump", "Jump automatically jumps after knockback.");
	}

	@Override
	public void onDisable() {
		jumpDelay = -1;
		resetting = false;
		knockback = null;
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		EntityVelocityS2CPacket packet = module.knockback(event);
		if (packet == null || !minecraft.player.onGround) return;

		jumpDelay = module.random.nextFloat() * 100.0F < accuracy ? 0 : 1 + module.random.nextInt(MAX_LATE_TICKS);
		knockback = packet;
	}

	@Listen
	public void onInput(InputEvent event) {
		if (knockback != null && IllusionClient.LAG.isHeld(knockback)) return;
		knockback = null;
		LocalClientPlayerEntity player = minecraft.player;
		resetting = jumpDelay == 0 && player != null && player.onGround;
		if (jumpDelay < 0 || jumpDelay-- > 0) return;

		IllusionClient.INPUT.client.jump = true;
	}

	@Listen
	public void onJump(JumpEvent event) {
		if (!resetting) return;

		resetting = false;
		if (!minecraft.player.isSprinting()) event.cancelled = true;
	}
}
