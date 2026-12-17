package org.codeberg.illusionclient.feature.module.player.nofall;

import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.PlayerMoveC2SPacketAccessor;

public class NoFallSpoofGround extends Mode<NoFall> {
	public NoFallSpoofGround(NoFall module) {
		super(module, "Spoof Ground", "Spoof Ground marks every movement packet as on ground.");
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (event.packet() instanceof PlayerMoveC2SPacket move) ((PlayerMoveC2SPacketAccessor) move).illusion$setOnGround(true);
	}
}
