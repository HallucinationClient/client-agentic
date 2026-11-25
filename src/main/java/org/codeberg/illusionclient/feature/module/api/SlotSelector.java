package org.codeberg.illusionclient.feature.module.api;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;

public final class SlotSelector {
	private static SlotSelector owner;
	private final Minecraft minecraft = Minecraft.getInstance();
	private int previousSlot = -1;
	private int selectedSlot = -1;
	private long restoreAt = -1L;

	@Section("Switching")
	@Description("Keeps showing your previous item in your hand and hotbar while another one is used.")
	@Check("Silent")
	public boolean silentSwap = false;

	@Description("Returns to your previous slot when done.")
	@Check("Swap back")
	public boolean swapBack = true;

	@Description("How long to wait before swapping back.")
	@Requires("swapBack")
	@Slider(value = "Swap back time (ms)", min = 0.0F, max = 1000.0F)
	public float swapBackTime = 0.0F;

	public static boolean claimed() {
		return owner != null;
	}

	public static int shownSlot(int slot) {
		return owner != null && owner.silentSwap && owner.previousSlot != -1 ? owner.previousSlot : slot;
	}

	public static ItemStack shownItem(ItemStack stack) {
		LocalClientPlayerEntity player = Minecraft.getInstance().player;
		int slot = shownSlot(-1);
		return slot == -1 || player == null ? stack : player.inventory.items[slot];
	}

	public static void switchTo(int slot) {
		if (owner == null) Minecraft.getInstance().player.inventory.selectedSlot = slot;
	}

	public boolean claim() {
		if (owner != null && owner != this) return false;
		owner = this;
		return true;
	}

	public boolean select(int slot) {
		if (!claim()) return false;
		cancelRestore();
		PlayerInventory inventory = minecraft.player.inventory;
		if (previousSlot == -1) previousSlot = inventory.selectedSlot;
		inventory.selectedSlot = selectedSlot = slot;
		return true;
	}

	public boolean swapped() {
		return previousSlot != -1;
	}

	public void restore() {
		if (previousSlot == -1 || !swapBack) {
			release();
		} else if (swapBackTime <= 0.0F) {
			restoreNow();
		} else if (restoreAt == -1L) {
			restoreAt = System.currentTimeMillis() + (long) swapBackTime;
			IllusionClient.BUS.subscribe(this);
		}
	}

	public void release() {
		cancelRestore();
		if (owner == this) owner = null;
		previousSlot = selectedSlot = -1;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		if (minecraft.player == null || minecraft.player.inventory.selectedSlot != selectedSlot) release();
		else if (System.currentTimeMillis() >= restoreAt) restoreNow();
	}

	private void restoreNow() {
		if (minecraft.player != null) minecraft.player.inventory.selectedSlot = previousSlot;
		release();
	}

	private void cancelRestore() {
		if (restoreAt == -1L) return;
		restoreAt = -1L;
		IllusionClient.BUS.unsubscribe(this);
	}
}
