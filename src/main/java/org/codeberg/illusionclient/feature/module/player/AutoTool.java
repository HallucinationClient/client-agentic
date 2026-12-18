package org.codeberg.illusionclient.feature.module.player;

import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShearsItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ToolItem;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.Recorder;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;

@ModuleInfo(name = "Auto tool", category = Category.PLAYER)
@Description("Switches to the best tool when you mine a block.")
public class AutoTool extends Module implements Recorder.Target {
	private final Minecraft minecraft = Minecraft.getInstance();
	@Description("How long to mine before switching.")
	@Slider(value = "Activation time", min = 0.0F, max = 500.0F)
	public float activationTime = 150.0F;

	@Description("Works while holding a sword.")
	@Check("Sword")
	public boolean sword = true;

	@Description("Works while holding a tool.")
	@Check("Tool")
	public boolean tool = true;

	@Description("Works while your hand is empty.")
	@Check("Fists")
	public boolean fists = true;

	@Description("Works while holding any other item.")
	@Check("Other")
	public boolean other = true;

	@Description("Switches even when the new tool would not break the block any sooner.")
	@Check("Swap on equal speed")
	public boolean swapOnEqualSpeed = false;

	@Description("Only works while you hold sneak.")
	@Check("Sneaking")
	public boolean sneaking = false;

	private final SlotSelector slotSelector = new SlotSelector();
	private final Recorder recorder = new Recorder(this);
	private int countdown;
	private int toolSlot = -1;
	private int recordSlot = -1;

	@Override
	public void onEnable() {
		countdown = ticks(activationTime);
	}

	@Override
	public void onDisable() {
		recorder.finish();
		release();
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.screen != null) return;
		PlayerInventory inventory = player.inventory;

		if (recorder.recording()) {
			recorder.observe(target(player) != null);
			if (recordSlot != -1 && inventory.selectedSlot != recordSlot) recorder.action();
			recordSlot = inventory.selectedSlot;
			return;
		}
		recordSlot = inventory.selectedSlot;

		if (toolSlot != -1 && inventory.selectedSlot != toolSlot) {
			toolSlot = -1;
			slotSelector.release();
			return;
		}
		if (toolSlot == -1 && !allowed(inventory.getSelectedItem())) return;

		BlockPos pos = target(player);
		if (pos == null) {
			countdown = ticks(activationTime);
			release();
			return;
		}
		if (countdown > 0) {
			countdown--;
			release();
			return;
		}

		int best = bestSlot(player, pos);
		if (best == inventory.selectedSlot || !slotSelector.select(best)) return;
		toolSlot = best;
	}

	@Override
	public void applyRecording(Recorder recorder) {
		if (recorder.hasActivations()) activationTime = Math.clamp(recorder.averageActivation(), 0.0F, 500.0F);
	}

	private int bestSlot(LocalClientPlayerEntity player, BlockPos pos) {
		PlayerInventory inventory = player.inventory;
		Block block = minecraft.world.getBlockState(pos).getBlock();
		int current = inventory.selectedSlot;
		int best = current;
		float bestScore = score(player, block, pos);
		for (int i = 1; i < PlayerInventory.getHotbarSize(); i++) {
			inventory.selectedSlot = (current + i) % PlayerInventory.getHotbarSize();
			float score = score(player, block, pos);
			if (score <= bestScore) continue;
			best = inventory.selectedSlot;
			bestScore = score;
		}
		inventory.selectedSlot = current;
		return best;
	}

	private float score(LocalClientPlayerEntity player, Block block, BlockPos pos) {
		float speed = block.getMiningSpeed(player, minecraft.world, pos);
		return swapOnEqualSpeed ? speed : (float) -Math.ceil(1.0F / speed);
	}

	private BlockPos target(LocalClientPlayerEntity player) {
		if (!IllusionClient.INPUT.held(minecraft.options.attackKey) || player.getItemInUse() != null) return null;
		if (sneaking && !IllusionClient.INPUT.player.sneak) return null;

		HitResult target = minecraft.crosshairTarget;
		if (target == null || target.type != HitResult.Type.BLOCK) return null;
		return target.getPos();
	}

	private boolean allowed(ItemStack stack) {
		if (stack == null) return fists;
		Item item = stack.getItem();
		if (item instanceof SwordItem) return sword;
		if (item instanceof ToolItem || item instanceof ShearsItem) return tool;
		return other;
	}

	private void release() {
		slotSelector.restore();
		toolSlot = -1;
	}
}
