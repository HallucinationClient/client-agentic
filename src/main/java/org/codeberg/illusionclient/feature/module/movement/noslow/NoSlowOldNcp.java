package org.codeberg.illusionclient.feature.module.movement.noslow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.item.UseAction;
import net.minecraft.network.packet.c2s.play.PlayerHandActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerUseC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.MotionEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class NoSlowOldNcp extends Mode<NoSlow> {
	private final Minecraft minecraft = Minecraft.getInstance();

	public NoSlowOldNcp(NoSlow module) {
		super(module, "Old NCP", "Old NCP re-blocks around each movement packet, only with swords.");
	}

	@Listen
	public void onMotion(MotionEvent event) {
		if (module.useAction() != UseAction.BLOCK) return;

		LocalClientPlayerEntity player = minecraft.player;
		if (event.pre) {
			player.networkHandler.sendPacket(new PlayerHandActionC2SPacket(PlayerHandActionC2SPacket.Action.RELEASE_USE_ITEM, BlockPos.ORIGIN, Direction.DOWN));
		} else {
			player.networkHandler.sendPacket(new PlayerUseC2SPacket(player.inventory.getSelectedItem()));
		}
	}
}
