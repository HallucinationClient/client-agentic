package org.codeberg.illusionclient.feature.module.combat.criticals;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.PlayerMoveC2SPacketAccessor;

public class CriticalsRewound extends Mode<Criticals> {
	private final Minecraft minecraft = Minecraft.getInstance();
	private int ticks;

	public CriticalsRewound(Criticals module) {
		super(module, "Rewound", "Rewound reports tiny hops while you stand on the ground so every hit counts as falling.");
	}

	@Override
	public void onEnable() {
		ticks = 0;
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || !(event.packet() instanceof PlayerMoveC2SPacket move)) return;

		ticks = player.onGround && player.y <= player.prevY && module.active(player) ? ticks + 1 : 0;
		if (ticks < 2) return;

		PlayerMoveC2SPacketAccessor accessor = (PlayerMoveC2SPacketAccessor) move;
		if (move.hasPos()) accessor.illusion$setMinY(move.getMinY() + (ticks == 2 ? 0.003D : Math.max(0.001D - 1.0E-10D * ticks, 0.0D)));
		accessor.illusion$setOnGround(false);
	}
}
