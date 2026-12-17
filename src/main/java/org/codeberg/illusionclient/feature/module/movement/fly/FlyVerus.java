package org.codeberg.illusionclient.feature.module.movement.fly;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.MoveEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.player.UpdateSprintEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.PlayerMoveC2SPacketAccessor;

public class FlyVerus extends Mode<Fly> {
	private final Minecraft minecraft = Minecraft.getInstance();
	private double groundY;

	public FlyVerus(Fly module) {
		super(module, "Verus", "Verus sprint jumps on a fake floor at the height you started.");
	}

	@Override
	public void onEnable() {
		if (minecraft.player != null) groundY = minecraft.player.y;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || player.y > groundY) return;
		player.onGround = true;
		player.velocityY = 0.0D;
		player.fallDistance = 0.0F;
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player != null && player.y <= groundY && event.packet() instanceof PlayerMoveC2SPacket move) {
			((PlayerMoveC2SPacketAccessor) move).illusion$setOnGround(true);
		}
	}

	@Listen
	public void onInput(InputEvent event) {
		IllusionClient.INPUT.client.jump = true;
	}

	@Listen
	public void onUpdateSprint(UpdateSprintEvent event) {
		if (minecraft.player.input.movementForward > 0.0F) event.sprinting = true;
	}

	@Listen
	public void onMove(MoveEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player.y + event.y < groundY) event.y = groundY - player.y;
	}
}
