package org.codeberg.illusionclient.feature.module.player.nofall;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.PlayerMoveC2SPacketAccessor;

public class NoFallLift extends Mode<NoFall> {
	private final Minecraft minecraft = Minecraft.getInstance();
	private boolean landing;

	public NoFallLift(NoFall module) {
		super(module, "Lift", "Lift raises you off the ground for one packet after a long fall.");
	}

	@Override
	public void onDisable() {
		landing = false;
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (!(event.packet() instanceof PlayerMoveC2SPacket.Position move) || player == null) return;
		if (player.fallDistance >= 3.3F) landing = true;
		if (!landing || !player.onGround) return;

		((PlayerMoveC2SPacketAccessor) move).illusion$setOnGround(false);
		if (!IllusionClient.INPUT.held(minecraft.options.jumpKey)) {
			player.setPosition(move.getX(), move.getMinY() + 0.09, move.getZ());
		}
		landing = false;
	}
}
