package org.codeberg.illusionclient.feature.module.combat;

import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.entity.living.player.PlayerInventory;
import net.minecraft.item.ItemStack;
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
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.util.CombatUtils;

@ModuleInfo(name = "Auto weapon", category = Category.COMBAT, aliases = {"AutoSword"})
@Description("Selects your weapon for you when aiming on a player.")
public class AutoWeapon extends Module implements Recorder.Target {
	private final Minecraft minecraft = Minecraft.getInstance();
	@Description("The amount of time to aim on a player before activating.")
	@Slider(value = "Activation time", min = 0.0F, max = 250.0F)
	public float activationTime = 150.0F;

	@Description("Only activates while the attack key is held.")
	@Check("Left mouse pressed")
	public boolean leftMousePressed = true;

	private final SlotSelector slotSelector = new SlotSelector();
	private final Recorder recorder = new Recorder(this);
	private int countdown;
	private int recordSlot = -1;

	public AutoWeapon() {
		slotSelector.swapBack = false;
	}

	@Override
	public void onEnable() {
		countdown = ticks(activationTime);
	}

	@Override
	public void onDisable() {
		recorder.finish();
		slotSelector.restore();
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;
      
		PlayerInventory inventory = player.inventory;

		if (recorder.recording()) {
			recorder.observe(conditionsMet(player));
			if (recordSlot != -1 && inventory.selectedSlot != recordSlot) recorder.action();
			recordSlot = inventory.selectedSlot;
			return;
		}
		recordSlot = inventory.selectedSlot;

		if (!conditionsMet(player)) {
			countdown = ticks(activationTime);
			slotSelector.restore();
			return;
		}

		if (countdown > 0) {
			countdown--;
			slotSelector.restore();
			return;
		}

        int slotToUse = -1;

        for (int i = 0; i < PlayerInventory.getHotbarSize(); i++) {
			int slot = (inventory.selectedSlot + i) % PlayerInventory.getHotbarSize();
			ItemStack stack = inventory.items[slot];
			if (Weapons.isWeapons(stack)) {
				slotToUse = slot;
				break;
			}
		}

		if (slotToUse != -1) slotSelector.select(slotToUse);
	}

	@Override
	public void applyRecording(Recorder recorder) {
		if (recorder.hasActivations()) activationTime = Math.clamp(recorder.averageActivation(), 0.0F, 250.0F);
	}

  	private boolean hasTarget(LocalClientPlayerEntity player) {
		HitResult crosshair = minecraft.crosshairTarget;

		return crosshair != null && crosshair.entity instanceof PlayerEntity hovered && CombatUtils.isTarget(hovered);
	}

  	private boolean conditionsMet(LocalClientPlayerEntity player) {
		if (minecraft.screen != null || !player.isAlive() || player.isSleeping()) return false;
      	if (Weapons.isHolding(player)) return false;
		if (leftMousePressed && !IllusionClient.INPUT.held(minecraft.options.attackKey)) return false;
		if (!hasTarget(player)) return false;
		return true;
	}
}