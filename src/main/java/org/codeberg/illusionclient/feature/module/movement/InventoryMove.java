package org.codeberg.illusionclient.feature.module.movement;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.screen.game.inventory.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.game.inventory.InventoryMenuScreen;
import net.minecraft.client.gui.screen.game.inventory.SurvivalInventoryScreen;
import net.minecraft.client.options.GameOptions;
import net.minecraft.client.world.villager.trade.ClientTrader;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.MenuInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.inventory.menu.EmptyMenuProvider;
import net.minecraft.item.ItemStack;
import net.minecraft.network.Connection;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.CloseInventoryMenuC2SPacket;
import net.minecraft.network.packet.c2s.play.CreativeMenuSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.InventoryMenuClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.MenuClickButtonC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerHandActionC2SPacket;
import net.minecraft.network.packet.c2s.play.SelectSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.InventoryMenuContentS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryMenuDataS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryMenuSlotContentS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenInventoryMenuS2CPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Advanced;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.RotationUtils;
import org.codeberg.illusionclient.util.input.InputManager;
import org.codeberg.illusionclient.util.input.InputState;
import org.codeberg.illusionclient.util.lag.LagManager;
import org.lwjgl.input.Mouse;

@ModuleInfo(name = "Inventory move", category = Category.MOVEMENT)
@Description("Lets you walk and jump with your inventory or a chest open.")
public class InventoryMove extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();
	private final ObjectArrayList<Held> queuedActions = new ObjectArrayList<>();
	private final LagManager.Lag lag = IllusionClient.LAG.create();
	private boolean sneakTick;
	private boolean freelooking;
	private boolean inventoryOpen;
	private boolean pendingOpen;
	private Inventory previewInventory;
	private int previewMenuId = -1;
	private float realYaw, realPitch, viewYaw, viewPitch;
	private long actionsUntil;

	public InventoryMove() {
		modes(new Mode<>(this, "Normal", "Normal only lets you move."), new Mode<>(this, "Intave", "Intave also sneaks while the inventory is open."));
	}

	@Description("Shows the inventory immediately but holds slot clicks and hotbar actions for this long before sending them to the server.")
	@Slider(value = "Delay (ms)", min = 0.0F, max = 500.0F, step = 10.0F)
	@Advanced
	public float delay = 0.0F;

	@Description("Stops you from jumping while an inventory is open.")
	@Requires(value = "mode", is = "Intave")
	@Check("No jump")
	public boolean noJump = false;

	@Description("Keep leaves the vanilla sneak speed. Remove cancels the sneak slowdown. Alternate sneaks on every other tick.")
	@Requires(value = "mode", is = "Intave")
	@Combo(value = "Sneak slowdown", options = {"Keep", "Remove", "Alternate"})
	@Advanced
	public String sneakSlowdown = "Keep";

	@Description("Off sends nothing. On turns your view normally while an inventory is open. Freelook only turns the camera, the server never sees it.")
	@Combo(value = "Rotate", options = {"Off", "On", "Freelook"})
	@Advanced
	public String rotate = "Off";

	@Description("Only works in your own inventory, not chests or crafting tables, and stops you moving items while you're walking.")
	@Check("Legit")
	@Advanced
	public boolean legit = false;

	@Override
	public void onDisable() {
		lag.release();
		flushActions();
		clearPreview();
		closeFreelook(minecraft.player);
		sneakTick = false;
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		lag.release();
		queuedActions.clear();
		inventoryOpen = false;
		pendingOpen = false;
		clearPreview();
		closeFreelook(minecraft.player);
		sneakTick = false;
	}

	@Listen(priority = 1)
	public void onPacketReceive(PacketReceiveEvent event) {
		if (event.cancelled || !isEnabled() || delay <= 0.0F) return;
		Object packet = event.packet();
		if (packet instanceof OpenInventoryMenuS2CPacket open && minecraft.player != null) {
			pendingOpen = true;
			actionsUntil = System.currentTimeMillis() + (long) delay;
			lag.hold((long) delay);
			openPreview(minecraft.player, open);
		} else if (previewInventory != null && previewMenuId != -1 && hasMenuId(packet, previewMenuId)) {
			readPreviewItems(packet);
		}
	}

	private static boolean hasMenuId(Object packet, int menuId) {
		if (packet instanceof InventoryMenuContentS2CPacket content) return content.getMenuId() == menuId;
		if (packet instanceof InventoryMenuSlotContentS2CPacket slot) return slot.getMenuId() == menuId;
		return packet instanceof InventoryMenuDataS2CPacket data && data.getMenuId() == menuId;
	}

	private void readPreviewItems(Object packet) {
		if (packet instanceof InventoryMenuContentS2CPacket content) {
			ItemStack[] items = content.getItems();
			int count = Math.min(items.length, previewInventory.getSize());
			for (int i = 0; i < count; i++) previewInventory.setItem(i, items[i]);
		} else if (packet instanceof InventoryMenuSlotContentS2CPacket slot) {
			int index = slot.getSlotId();
			if (index >= 0 && index < previewInventory.getSize()) previewInventory.setItem(index, slot.getItem());
		} else if (packet instanceof InventoryMenuDataS2CPacket data) {
			if (data.getDataId() >= 0 && data.getDataId() < previewInventory.getDataSize()) previewInventory.setData(data.getDataId(), data.getValue());
		}
	}

	private void clearPreview() {
		previewInventory = null;
		previewMenuId = -1;
	}

	private void openPreview(LocalClientPlayerEntity player, OpenInventoryMenuS2CPacket open) {
		String type = open.getMenuType();
		Inventory container = null;
		try {
			if ("minecraft:container".equals(type)) {
				container = new SimpleInventory(open.getDisplayName(), open.getSize());
				player.openChestMenu(container);
			} else if ("minecraft:villager".equals(type)) {
				player.openTraderMenu(new ClientTrader(player, open.getDisplayName()));
			} else if (open.hasSize()) {
				container = new MenuInventory(type, open.getDisplayName(), open.getSize());
				player.openChestMenu(container);
			} else {
				player.openMenu(new EmptyMenuProvider(type, open.getDisplayName()));
			}
			previewInventory = container;
			previewMenuId = open.getMenuId();
			player.menu.networkId = previewMenuId;
		} catch (RuntimeException e) {
			clearPreview();
			IllusionClient.LOGGER.error("Failed to open client-side inventory preview", e);
		}
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		trackScreen();
		if (!queuedActions.isEmpty() && System.currentTimeMillis() >= actionsUntil) flushActions();
		if (previewInventory != null && System.currentTimeMillis() >= actionsUntil + 50L) clearPreview();
		if (pendingOpen && System.currentTimeMillis() >= actionsUntil && !inventoryOpen && queuedActions.isEmpty()) pendingOpen = false;
	}

	private void trackScreen() {
		boolean open = isEnabled() && minecraft.screen instanceof InventoryMenuScreen;
		if (open) {
			if (!inventoryOpen && !pendingOpen) actionsUntil = System.currentTimeMillis() + (long) delay;
			pendingOpen = false;
		}
		inventoryOpen = open;
	}

	private boolean serverKnowsInventory() {
		return delay <= 0.0F || System.currentTimeMillis() >= actionsUntil;
	}

	private void flushActions() {
		for (Held held : queuedActions) {
			try {
				held.connection.send(held.packet);
			} catch (RuntimeException e) {
				IllusionClient.LOGGER.error("Failed to send queued inventory packet {}", held.packet.getClass().getSimpleName(), e);
			}
		}
		queuedActions.clear();
	}

	private record Held(Packet<?> packet, Connection connection) {
	}

	@Listen
	public void onInput(InputEvent event) {
		trackScreen();
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || !activeScreen()) {
			closeFreelook(player);
			sneakTick = false;
			return;
		}

		if (rotate.equals("Freelook")) freelook(player);
		else closeFreelook(player);

		if (rotate.equals("On")) rotateCamera(player);

		boolean hidden = !serverKnowsInventory();
		GameOptions options = minecraft.options;
		InputState client = IllusionClient.INPUT.client;
		client.forward = InputManager.down(options.forwardKey);
		client.back = InputManager.down(options.backKey);
		client.left = InputManager.down(options.leftKey);
		client.right = InputManager.down(options.rightKey);
		client.jump = InputManager.down(options.jumpKey) && !(noJump && intave() && !hidden);
		sneakTick = !sneakTick;
		client.sneak = intave() && !hidden && (!sneakSlowdown.equals("Alternate") || sneakTick);
	}

	private boolean activeScreen() {
		if (legit) return minecraft.screen instanceof SurvivalInventoryScreen;
		return minecraft.screen instanceof InventoryMenuScreen && !(minecraft.screen instanceof CreativeInventoryScreen);
	}

	private boolean intave() {
		return mode().name.equals("Intave");
	}

	private void rotateCamera(LocalClientPlayerEntity player) {
		int dx = Mouse.getDX(), dy = Mouse.getDY();
		if (dx == 0 && dy == 0) return;

		float scale = RotationUtils.mouseScale();
		player.updateLocalPlayerCamera(dx * scale, dy * scale);
	}

	private void freelook(LocalClientPlayerEntity player) {
		if (!freelooking) {
			freelooking = true;
			realYaw = viewYaw = player.yaw;
			realPitch = viewPitch = player.pitch;
		}

		int dx = Mouse.getDX(), dy = Mouse.getDY();
		if (dx == 0 && dy == 0) return;

		float factor = RotationUtils.mouseScale() * 0.15F;
		viewYaw += dx * factor;
		viewPitch = Math.clamp(viewPitch - dy * factor, -90.0F, 90.0F);
		float oldYaw = player.yaw, oldPitch = player.pitch;
		player.yaw = viewYaw;
		player.pitch = viewPitch;
		player.lastYaw += viewYaw - oldYaw;
		player.lastPitch += viewPitch - oldPitch;
	}

	private void closeFreelook(LocalClientPlayerEntity player) {
		if (!freelooking) return;
		freelooking = false;
		if (player == null) return;

		float yawDiff = realYaw - player.yaw;
		float pitchDiff = realPitch - player.pitch;
		player.yaw = realYaw;
		player.pitch = realPitch;
		player.lastYaw += yawDiff;
		player.lastPitch += pitchDiff;
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (!isEnabled()) return;

		Packet<?> packet = event.packet();
		if (packet instanceof CloseInventoryMenuC2SPacket) {
			if (!queuedActions.isEmpty() || delay > 0.0F && System.currentTimeMillis() < actionsUntil) {
				event.cancelled = true;
				queuedActions.add(new Held(packet, event.connection()));
			}
			return;
		}
		if (!actionPacket(packet)) return;

		if (legit && minecraft.screen instanceof SurvivalInventoryScreen && moving()) {
			event.cancelled = true;
			return;
		}

		trackScreen();
		boolean pending = !queuedActions.isEmpty();
		if (pending || delay > 0.0F && inventoryOpen && System.currentTimeMillis() < actionsUntil) {
			event.cancelled = true;
			queuedActions.add(new Held(packet, event.connection()));
		}
	}

	private static boolean actionPacket(Packet<?> packet) {
		if (packet instanceof InventoryMenuClickSlotC2SPacket || packet instanceof MenuClickButtonC2SPacket
			|| packet instanceof CreativeMenuSlotC2SPacket || packet instanceof SelectSlotC2SPacket) return true;
		if (packet instanceof PlayerHandActionC2SPacket action) {
			PlayerHandActionC2SPacket.Action type = action.getAction();
			return type == PlayerHandActionC2SPacket.Action.DROP_ITEM || type == PlayerHandActionC2SPacket.Action.DROP_ALL_ITEMS;
		}
		return false;
	}

	private boolean moving() {
		GameOptions options = minecraft.options;
		return InputManager.down(options.forwardKey) || InputManager.down(options.backKey)
			|| InputManager.down(options.leftKey) || InputManager.down(options.rightKey) || InputManager.down(options.jumpKey);
	}

	@Override
	public String details() {
		return mode().name;
	}

	public static boolean removesSneakSlowdown() {
		InventoryMove module = IllusionClient.MODULES.get(InventoryMove.class);
		return module.isEnabled() && module.intave() && module.sneakSlowdown.equals("Remove") && module.activeScreen() && module.serverKnowsInventory();
	}

	public static float freelookYaw(float yaw) {
		InventoryMove module = IllusionClient.MODULES.get(InventoryMove.class);
		return module.freelooking ? module.realYaw : yaw;
	}

	public static float freelookPitch(float pitch) {
		InventoryMove module = IllusionClient.MODULES.get(InventoryMove.class);
		return module.freelooking ? module.realPitch : pitch;
	}
}
