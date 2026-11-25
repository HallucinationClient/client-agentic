package org.codeberg.illusionclient.feature.module.movement.noslow;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.item.UseAction;
import net.minecraft.network.packet.c2s.play.SelectSlotC2SPacket;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.MotionEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class NoSlowSwitch extends Mode<NoSlow> {
	private final Minecraft minecraft = Minecraft.getInstance();

	public NoSlowSwitch(NoSlow module) {
		super(module, "Switch", "Switch swaps slots each tick, only with swords.");
	}

	@Listen
	public void onMotion(MotionEvent event) {
		if (!event.pre || module.useAction() != UseAction.BLOCK) return;

		LocalClientPlayerEntity player = minecraft.player;
		int slot = player.inventory.selectedSlot;
		player.networkHandler.sendPacket(new SelectSlotC2SPacket((slot + 1) % 9));
		player.networkHandler.sendPacket(new SelectSlotC2SPacket(slot));
	}
}
