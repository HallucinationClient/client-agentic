package org.codeberg.illusionclient.feature.module.combat;

import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.inventory.InventoryMenuScreen;
import net.minecraft.client.options.KeyBinding;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.input.KeyPressEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.input.ScreenInputEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Clicker;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.feature.ui.ClickGui;
import org.codeberg.illusionclient.mixin.ScreenInvoker;
import org.codeberg.illusionclient.util.ClickRecorder;
import org.codeberg.illusionclient.util.MouseUtils;
import org.codeberg.illusionclient.util.PlayerUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.time.Instant;

@ModuleInfo(name = "Auto clicker", category = Category.COMBAT)
@Description("Clicks for you while the attack key is held.")
public class AutoClicker extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();

	private final Clicker clicker = new Clicker();

	@Description("Saves your own clicks to a new profile instead of clicking.")
	@Requires(value = "clickPattern", is = "Recorded")
	@Check("Record")
	public boolean record = false;

	@Description("Pauses on blocks so you can mine.")
	@Check("Allow breaking blocks")
	public boolean allowBreakingBlocks = true;

	@Description("Clicks while Shift-clicking in inventories.")
	@Check("Inventory")
	public boolean inventory = false;

	@Description("Uses the click pattern in inventories, not max speed.")
	@Requires("inventory")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Check("Randomize inventory")
	public boolean randomizeInventorySpeed = true;

	@Description("Only clicks while holding a weapon.")
	@Check("Weapons only")
	public boolean weaponsOnly = true;

	@Description("Pauses while you use an item.")
	@Check("Not using item")
	public boolean notUsingItem = false;

	private boolean inScreen;
	private int inventoryClicks;
	private ClickRecorder recorder;
	private String session;

	@Override
	public String details() {
		return recorder != null ? recorder.clicks() + " clicks" : clicker.details();
	}

	@Override
	public void onDisable() {
		syncRecording();
		stop();
	}

	@Listen
	public void onKeyPress(KeyPressEvent event) {
		syncRecording();
		int key = minecraft.options.attackKey.getKeyCode();
		if (recorder == null || key == 0 || event.key() != key) return;

		long nanos = key < 0 ? Mouse.getEventNanoseconds() : Keyboard.getEventNanoseconds();
		if (fighting() ? recorder.input(event.down(), nanos) : recorder.interrupt()) recorder.profile.save(session);
	}

	@Listen
	public void onScreenInput(ScreenInputEvent event) {
		if (!activeInInventory()) {
			inventoryClicks = 0;
			return;
		}
		if (!pacedInventory()) inventoryClicks = 1;

		Screen screen = minecraft.screen;
		int x = Mouse.getX() * screen.width / minecraft.width;
		int y = screen.height - Mouse.getY() * screen.height / minecraft.height - 1;
		ScreenInvoker invoker = (ScreenInvoker) screen;
		for (; inventoryClicks > 0; inventoryClicks--) {
			invoker.illusion$mouseClicked(x, y, 0);
			invoker.illusion$mouseReleased(x, y, 0);
			IllusionClient.STATS.autoClicks++;
		}
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		syncRecording();
		boolean idle = recorder != null || !clicker.ready();

		LocalClientPlayerEntity player = minecraft.player;
		boolean screen = minecraft.screen != null;
		if (player == null || idle || screen != inScreen || !(screen ? activeInInventory() : activeInGame(player))) {
			inScreen = screen;
			stop();
			return;
		}
		if (screen && !pacedInventory()) return;

		int edges = clicker.advance(event.delta());
		if (screen) {
			inventoryClicks += clicker.presses();
			return;
		}
		IllusionClient.STATS.autoClicks += clicker.presses();

		int key = minecraft.options.attackKey.getKeyCode();
		if (key < 0) {
			for (; edges > 0; edges--) MouseUtils.toggle(key + 100);
		} else {
			for (int presses = clicker.presses(); presses > 0; presses--) KeyBinding.click(key);
		}
	}

	private void stop() {
		clicker.stop();
		MouseUtils.resync(minecraft.options.attackKey.getKeyCode() + 100);
	}

	private void syncRecording() {
		boolean recording = isEnabled() && record && clicker.recorded();
		if (recording == (recorder != null)) return;

		if (recording) {
			recorder = new ClickRecorder();
			session = String.valueOf(Instant.now().getEpochSecond());
			return;
		}
		if (recorder.interrupt()) recorder.profile.save(session);
		if (!recorder.profile.streaks.isEmpty()) clicker.profile = session;
		recorder = null;
	}

	private boolean fighting() {
		LocalClientPlayerEntity player = minecraft.player;
		return player != null && player.isAlive() && minecraft.screen == null
			&& (!weaponsOnly || Weapons.isHolding(player)) && !PlayerUtils.aimingAtBlock();
	}

	private boolean activeInGame(LocalClientPlayerEntity player) {
		if (!IllusionClient.INPUT.held(minecraft.options.attackKey) || !player.isAlive()) return false;
		if (weaponsOnly && !Weapons.isHolding(player)) return false;
		if (notUsingItem && player.getItemInUse() != null) return false;
		return !allowBreakingBlocks || !PlayerUtils.canBreakAimedBlock();
	}

	private boolean pacedInventory() {
		return randomizeInventorySpeed || clicker.recorded();
	}

	private boolean activeInInventory() {
		return inventory && minecraft.screen instanceof InventoryMenuScreen && !ClickGui.isOpen()
			&& Mouse.isButtonDown(0) && Screen.isShiftDown();
	}
}
