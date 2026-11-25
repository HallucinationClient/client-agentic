package org.codeberg.illusionclient.feature.module.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.game.inventory.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.game.inventory.InventoryMenuScreen;
import net.minecraft.client.options.GameOptions;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.input.InputManager;
import org.codeberg.illusionclient.util.input.InputState;

@ModuleInfo(name = "Inventory move", category = Category.MOVEMENT)
@Description("Lets you walk and jump with your inventory or a chest open.")
public class InventoryMove extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();
	private boolean sneakTick;

	public InventoryMove() {
		modes(new Mode<>(this, "Normal", "Normal only lets you move."), new Mode<>(this, "Sneak", "Sneak also sneaks while the inventory is open."),
			new Mode<>(this, "Sneak alternating", "Sneak alternating sneaks on every other tick while the inventory is open."));
	}

	@Listen
	public void onInput(InputEvent event) {
		if (!(minecraft.screen instanceof InventoryMenuScreen) || minecraft.screen instanceof CreativeInventoryScreen) {
			sneakTick = false;
			return;
		}

		GameOptions options = minecraft.options;
		InputState client = IllusionClient.INPUT.client;
		client.forward = InputManager.down(options.forwardKey);
		client.back = InputManager.down(options.backKey);
		client.left = InputManager.down(options.leftKey);
		client.right = InputManager.down(options.rightKey);
		client.jump = InputManager.down(options.jumpKey);
		sneakTick = !sneakTick;
		switch (mode().name) {
			case "Sneak" -> client.sneak = true;
			case "Sneak alternating" -> client.sneak = sneakTick;
			default -> {
			}
		}
	}
}
