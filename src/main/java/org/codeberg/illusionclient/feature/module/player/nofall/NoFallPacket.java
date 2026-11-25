package org.codeberg.illusionclient.feature.module.player.nofall;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class NoFallPacket extends Mode<NoFall> {
	private final Minecraft minecraft = Minecraft.getInstance();

	public NoFallPacket(NoFall module) {
		super(module, "Packet", "Packet sends an on-ground packet while falling.");
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player != null && player.fallDistance > 2.0F) player.networkHandler.sendPacket(new PlayerMoveC2SPacket(true));
	}
}
