package org.codeberg.illusionclient.feature.module.movement.fly;

import org.codeberg.illusionclient.feature.module.movement.speed.Speed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.PlayerMoveC2SPacketAccessor;

public class FlyVanilla extends Mode<Fly> {
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Creative flight speed. 0.05 is vanilla.")
	@Slider(value = "Fly speed", min = 0.01F, max = 0.5F)
	public float flySpeed = 0.05F;

	@Description("Reports you as always on the ground.")
	@Check("Spoof ground")
	public boolean spoofGround = false;

	private boolean wasFlying;
	private float previousFlySpeed;

	public FlyVanilla(Fly module) {
		super(module, "Vanilla", "Vanilla uses creative flight.");
	}

	@Override
	public void onEnable() {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;
		wasFlying = player.abilities.flying;
		previousFlySpeed = player.abilities.getFlySpeed();
	}

	@Override
	public void onDisable() {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;
		player.abilities.flying = wasFlying;
		player.abilities.setFlySpeed(previousFlySpeed);
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;
		player.abilities.flying = true;
		player.abilities.setFlySpeed(flySpeed);
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (spoofGround && minecraft.player != null && event.packet() instanceof PlayerMoveC2SPacket move) {
			((PlayerMoveC2SPacketAccessor) move).illusion$setOnGround(true);
		}
	}
}
