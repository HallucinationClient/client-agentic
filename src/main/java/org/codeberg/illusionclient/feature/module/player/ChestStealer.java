package org.codeberg.illusionclient.feature.module.player;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.screen.game.inventory.ChestScreen;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.entity.living.player.PlayerInventory;
import net.minecraft.inventory.menu.ChestMenu;
import net.minecraft.inventory.slot.InventorySlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.CloseInventoryMenuC2SPacket;
import net.minecraft.network.packet.c2s.play.InventoryMenuClickSlotC2SPacket;
import net.minecraft.network.packet.s2c.play.CloseInventoryMenuS2CPacket;
import net.minecraft.network.packet.s2c.play.InventoryMenuContentS2CPacket;
import net.minecraft.network.packet.s2c.play.OpenInventoryMenuS2CPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.render.ScreenRenderEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.RangeSlider;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.mixin.InventoryMenuScreenAccessor;
import org.codeberg.illusionclient.util.HiddenLayer;
import org.codeberg.illusionclient.util.StatUtils;
import org.codeberg.illusionclient.util.inventory.ClickTimer;
import org.codeberg.illusionclient.util.inventory.InventoryManager;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

@ModuleInfo(name = "Chest stealer", category = Category.PLAYER)
@Description("Takes items out of chests for you.")
public class ChestStealer extends Module {
	private static final int MAX_CLICKS_PER_TICK = 4;
	private static final float SLOT_SIZE = 18.0F;
	private static final int MIN_TAKES = 20;
	private static final int MIN_SAMPLES = 3;
	private static final float ORDER_MATCH = 0.6F;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final InventoryManager inventory = IllusionClient.INVENTORY;
	private final ClickTimer timer = new ClickTimer();

	@Section("Items")
	@Description("Nearest moves to the closest item like a mouse would. Slot goes in chest order. Random picks any.")
	@Combo(value = "Order", options = {"Nearest", "Slot", "Random"})
	public String order = "Nearest";

	@Description("Takes armor, weapons, tools and bows before anything else.")
	@Check("Gear first")
	public boolean gearFirst = true;

	@Description("Leaves items Inventory Cleaner would throw away, using its settings, even while it's off.")
	@Check("Skip junk")
	public boolean skipJunk = true;

	@Description("Moves items straight into their empty Inventory Cleaner hotbar slot.")
	@Check("Hotbar slots")
	public boolean hotbarSlots = true;

	@Description("Ignores chests with a custom name, which are usually server menus.")
	@Check("Real chests only")
	public boolean realChestsOnly = true;

	@Description("Hides the chest screen while taking items.")
	@Check("Hide inventory")
	public boolean hideInventory = false;

	@Description("Watches you loot chests without helping, then sets the options to match and saves them as a new profile.")
	@Check("Record")
	public boolean record = false;

	@Section("Timing")
	@Description("Time between taking two items.")
	@RangeSlider(value = "Delay (ms)", min = 0.0F, max = 500.0F)
	public float[] delay = {0.0F, 10.0F};

	@Description("Time to wait after the chest opens before taking the first item.")
	@RangeSlider(value = "Start delay (ms)", min = 0.0F, max = 1000.0F)
	public float[] startDelay = {120.0F, 220.0F};

	@Description("Extra time to move the cursor to a far slot. Grows slower the farther it goes, like a real mouse.")
	@Slider(value = "Travel delay (ms)", min = 0.0F, max = 200.0F, step = 1.0F)
	public float travelDelay = 130.0F;

	@Description("Chance after each item to stop for a moment.")
	@Slider(value = "Short stop chance (%)", min = 0.0F, max = 100.0F, step = 1.0F)
	public float shortStopChance = 0.0F;

	@Description("How long a short stop lasts.")
	@RangeSlider(value = "Short stop length (ms)", min = 0.0F, max = 1000.0F)
	public float[] shortStopLength = {350.0F, 650.0F};

	@Section("Mistakes")
	@Description("Chance to click an empty slot next to the item first, then pause.")
	@Slider(value = "Miss click chance (%)", min = 0.0F, max = 100.0F, step = 1.0F)
	public float missClickChance = 1.0F;

	@Description("Raises the miss click chance for items that are farther away.")
	@Check("Scale with distance")
	public boolean missClickScale = true;

	@Description("How long to pause after a miss click.")
	@RangeSlider(value = "Miss click pause (ms)", min = 0.0F, max = 1000.0F)
	public float[] missClickPause = {200.0F, 300.0F};

	@Section("Closing")
	@Description("Closes the chest once there is nothing left to take or your inventory is full.")
	@Check("Auto close")
	public boolean autoClose = true;

	@Description("Time to wait before closing the chest.")
	@Requires("autoClose")
	@RangeSlider(value = "Close delay (ms)", min = 0.0F, max = 1000.0F)
	public float[] closeDelay = {60.0F, 90.0F};

	@Section("Path")
	@Description("Draws lines between the slots clicked in the open chest, green for items taken and red for miss clicks.")
	@Check("Show path")
	public boolean showPath = false;

	@Requires("showPath")
	@Slider(value = "Line width", min = 0.5F, max = 3.0F, step = 0.5F)
	public float lineWidth = 1.0F;

	@Requires("showPath")
	@ColorPicker(value = "Take color", alpha = true)
	public Color takeColor = new Color(0x55FF55);

	@Requires("showPath")
	@ColorPicker(value = "Miss color", alpha = true)
	public Color missColor = new Color(0xFF5555);

	private final List<Click> path = new ArrayList<>();
	private int loadedMenu = -1;
	private long loadedAt;
	private int menu = -1;
	private boolean ignored;
	private boolean cursorEmpty;
	private long lastClickAt;
	private FloatArrayList recordedStarts;
	private FloatArrayList recordedIntervals;
	private FloatArrayList recordedTravels;
	private FloatArrayList recordedPauses;
	private FloatArrayList recordedCloses;
	private int recordedTakes;
	private int recordedMisses;
	private int orderSamples;
	private int slotOrderMatches;
	private int nearestMatches;

	@Override
	public String details() {
		if (recordedStarts != null) return recordedTakes + " items";
		return order;
	}

	@Override
	public void onDisable() {
		syncRecording();
		reset();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		loadedMenu = -1;
		reset();
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		Object packet = event.packet();
		if (packet instanceof OpenInventoryMenuS2CPacket || packet instanceof CloseInventoryMenuS2CPacket) loadedMenu = -1;
		else if (packet instanceof InventoryMenuContentS2CPacket content && content.getMenuId() != 0) {
			loadedMenu = content.getMenuId();
			loadedAt = System.currentTimeMillis();
		}
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (event.packet() instanceof CloseInventoryMenuC2SPacket) {
			if (recordedCloses != null && !path.isEmpty() && !path.getLast().miss()) recordedCloses.add(System.currentTimeMillis() - lastClickAt);
			return;
		}
		if (!(event.packet() instanceof InventoryMenuClickSlotC2SPacket click) || click.getMenuId() != menu || ignored
			|| player == null || !(player.menu instanceof ChestMenu chest)) return;

		boolean wasEmpty = cursorEmpty;
		cursorEmpty = player.inventory.getCursorItem() == null;
		int action = click.getAction();
		if (!wasEmpty || click.getSlot() < 0 || click.getSlot() >= chest.getChest().getSize()) return;

		boolean take = action == InventoryManager.SWAP || action <= InventoryManager.QUICK_MOVE && click.getItem() != null;
		boolean miss = action <= InventoryManager.QUICK_MOVE && click.getItem() == null;
		if (!take && !miss) return;

		InventorySlot slot = chest.getSlot(click.getSlot());
		if (recordedStarts != null) recordClick(chest, player, slot, miss);
		path.add(new Click(slot, miss));
	}

	@Listen
	public void onScreenRender(ScreenRenderEvent event) {
		if (!showPath || path.size() < 2 || !(minecraft.screen instanceof ChestScreen chestScreen)) return;

		InventoryMenuScreenAccessor screen = (InventoryMenuScreenAccessor) chestScreen;
		float size = 2.0F + lineWidth * 2.0F;
		HiddenLayer.begin();
		GlStateManager.disableLighting();
		GlStateManager.disableDepthTest();
		for (int i = 1; i < path.size(); i++) {
			InventorySlot from = path.get(i - 1).slot();
			Click to = path.get(i);
			float fromX = screen.illusion$x() + from.x + 8.0F;
			float fromY = screen.illusion$y() + from.y + 8.0F;
			float toX = screen.illusion$x() + to.slot().x + 8.0F;
			float toY = screen.illusion$y() + to.slot().y + 8.0F;
			float length = (float) Math.hypot(toX - fromX, toY - fromY);
			if (length < size) continue;

			float dirX = (toX - fromX) / length;
			float dirY = (toY - fromY) / length;
			int color = (to.miss() ? missColor : takeColor).getRGB();
			line(fromX, fromY, toX - dirX * size, toY - dirY * size, dirX, dirY, color);
			CANVAS.pointer(toX - dirX * size, toY - dirY * size, dirX, dirY, size, color, colors().tooltip());
		}
		CANVAS.flush();
		GlStateManager.enableDepthTest();
		HiddenLayer.end();
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		syncRecording();
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || !(minecraft.screen instanceof ChestScreen) || !(player.menu instanceof ChestMenu chest)) {
			reset();
			return;
		}
		if (chest.networkId != loadedMenu) return;

		if (chest.networkId != menu) {
			menu = chest.networkId;
			ignored = realChestsOnly && chest.getChest().hasCustomName();
			cursorEmpty = player.inventory.getCursorItem() == null;
			path.clear();
			timer.start(System.currentTimeMillis(), startDelay);
		}
		if (ignored || recordedStarts != null || !inventory.claim(this) || player.inventory.getCursorItem() != null) return;

		InventoryCleaner cleaner = IllusionClient.MODULES.get(InventoryCleaner.class);
		for (int count = 0; count < MAX_CLICKS_PER_TICK; count++) {
			int slot = next(chest, player, cleaner);
			if (slot == -1) {
				if (autoClose && timer.closing(closeDelay)) player.closeMenu();
				return;
			}

			InventorySlot target = chest.getSlot(slot);
			if (!timer.ready(target, travelDelay)) return;

			int miss = missClick(chest, target);
			if (miss != -1) {
				inventory.pickup(miss);
				timer.clicked(chest.getSlot(miss), missClickPause);
				continue;
			}

			int hotbar = hotbarSlots ? cleaner.hotbarSlot(player.inventory, target.getItem()) : -1;
			if (hotbar != -1) inventory.swap(slot, hotbar);
			else inventory.quickMove(slot);
			timer.clicked(target, delay, shortStopChance, shortStopLength);
		}
	}

	private int next(ChestMenu chest, LocalClientPlayerEntity player, InventoryCleaner cleaner) {
		IntArrayList pool = candidates(chest, player, cleaner);
		if (pool.isEmpty()) return -1;

		return switch (order) {
			case "Random" -> pool.getInt(ThreadLocalRandom.current().nextInt(pool.size()));
			case "Nearest" -> nearest(chest, pool);
			default -> pool.getInt(0);
		};
	}

	private IntArrayList candidates(ChestMenu chest, LocalClientPlayerEntity player, InventoryCleaner cleaner) {
		IntArrayList items = new IntArrayList();
		IntArrayList gear = new IntArrayList();
		int size = chest.getChest().getSize();
		for (int i = 0; i < size; i++) {
			ItemStack stack = chest.getSlot(i).getItem();
			if (stack == null || !fits(player.inventory, stack) || skipJunk && !cleaner.wants(player, stack)) continue;
			items.add(i);
			if (cleaner.isGear(stack)) gear.add(i);
		}

		return gearFirst && !gear.isEmpty() ? gear : items;
	}

	private int nearest(ChestMenu chest, IntArrayList slots) {
		int nearest = slots.getInt(0);
		for (int slot : slots) {
			if (timer.distance(chest.getSlot(slot)) < timer.distance(chest.getSlot(nearest))) nearest = slot;
		}
		return nearest;
	}

	private int missClick(ChestMenu chest, InventorySlot target) {
		float chance = missClickChance * (missClickScale ? 1.0F + timer.distance(target) / 4.0F : 1.0F);
		if (chance <= 0.0F || ThreadLocalRandom.current().nextFloat() * 100.0F >= chance) return -1;

		int miss = -1;
		float closest = Float.MAX_VALUE;
		int size = chest.getChest().getSize();
		for (int i = 0; i < size; i++) {
			InventorySlot slot = chest.getSlot(i);
			if (slot.hasItem()) continue;

			float distance = (float) Math.hypot(slot.x - target.x, slot.y - target.y);
			if (distance < closest) {
				closest = distance;
				miss = i;
			}
		}
		return miss;
	}

	private static boolean fits(PlayerInventory playerInventory, ItemStack stack) {
		int room = 0;
		for (ItemStack own : playerInventory.items) {
			if (own == null) return true;
			if (own.isStackable() && own.matchesItem(stack) && ItemStack.matchesNbt(own, stack)) room += own.getMaxSize() - own.size;
		}
		return room >= stack.size;
	}

	private void recordClick(ChestMenu chest, LocalClientPlayerEntity player, InventorySlot slot, boolean miss) {
		long now = System.currentTimeMillis();
		Click last = path.isEmpty() ? null : path.getLast();
		if (last == null) recordedStarts.add(now - loadedAt);
		else if (last.miss()) recordedPauses.add(now - lastClickAt);
		else if (!miss) {
			recordedIntervals.add(now - lastClickAt);
			recordedTravels.add((float) (Math.log1p(distance(last.slot(), slot)) / Math.log(2.0D)));
		}
		lastClickAt = now;
		if (miss) {
			recordedMisses++;
			return;
		}

		recordedTakes++;
		detailsChanged();
		IntArrayList left = candidates(chest, player, IllusionClient.MODULES.get(InventoryCleaner.class));
		left.rem(slot.index);
		if (left.isEmpty() || last == null) return;

		orderSamples++;
		if (slot.index < left.getInt(0)) slotOrderMatches++;
		float closest = Float.MAX_VALUE;
		for (int index : left) closest = Math.min(closest, distance(last.slot(), chest.getSlot(index)));
		if (distance(last.slot(), slot) <= closest + 0.01F) nearestMatches++;
	}

	private void syncRecording() {
		boolean recording = isEnabled() && record;
		if (recording == (recordedStarts != null)) return;

		if (recording) {
			recordedStarts = new FloatArrayList();
			recordedIntervals = new FloatArrayList();
			recordedTravels = new FloatArrayList();
			recordedPauses = new FloatArrayList();
			recordedCloses = new FloatArrayList();
			recordedTakes = recordedMisses = orderSamples = slotOrderMatches = nearestMatches = 0;
			return;
		}
		if (recordedTakes >= MIN_TAKES) {
			applyRecording();
			record = false;
			IllusionClient.CONFIG.createProfile("Looting");
		}
		recordedStarts = null;
		recordedIntervals = null;
		recordedTravels = null;
		recordedPauses = null;
		recordedCloses = null;
		detailsChanged();
	}

	private void applyRecording() {
		if (recordedIntervals.size() >= MIN_SAMPLES) applyTiming();
		if (recordedStarts.size() >= MIN_SAMPLES) startDelay = range(recordedStarts, 1000.0F);
		if (recordedPauses.size() >= MIN_SAMPLES) missClickPause = range(recordedPauses, 1000.0F);
		if (recordedCloses.size() >= MIN_SAMPLES) {
			autoClose = true;
			closeDelay = range(recordedCloses, 1000.0F);
		}
		missClickScale = false;
		missClickChance = Math.round(Math.clamp(recordedMisses * 100.0F / recordedTakes, 0.0F, 100.0F));
		if (orderSamples >= MIN_SAMPLES) {
			float slotShare = slotOrderMatches / (float) orderSamples;
			float nearestShare = nearestMatches / (float) orderSamples;
			if (Math.max(slotShare, nearestShare) < ORDER_MATCH) order = "Random";
			else order = nearestShare >= slotShare ? "Nearest" : "Slot";
		}
	}

	private void applyTiming() {
		FloatArrayList sorted = new FloatArrayList(recordedIntervals);
		sorted.sort(null);
		float median = sorted.getFloat(sorted.size() / 2);
		FloatArrayList travels = new FloatArrayList();
		FloatArrayList intervals = new FloatArrayList();
		FloatArrayList stops = new FloatArrayList();
		for (int i = 0; i < recordedIntervals.size(); i++) {
			float interval = recordedIntervals.getFloat(i);
			if (interval > median * 3.0F + 100.0F) {
				stops.add(interval - median);
			} else {
				intervals.add(interval);
				travels.add(recordedTravels.getFloat(i));
			}
		}

		float meanTravel = StatUtils.mean(travels);
		float meanInterval = StatUtils.mean(intervals);
		float covariance = 0.0F;
		float variance = 0.0F;
		for (int i = 0; i < intervals.size(); i++) {
			covariance += (travels.getFloat(i) - meanTravel) * (intervals.getFloat(i) - meanInterval);
			variance += (travels.getFloat(i) - meanTravel) * (travels.getFloat(i) - meanTravel);
		}
		travelDelay = variance > 1.0E-4F ? Math.round(Math.clamp(covariance / variance, 0.0F, 200.0F)) : 0.0F;

		FloatArrayList residuals = new FloatArrayList();
		for (int i = 0; i < intervals.size(); i++) residuals.add(intervals.getFloat(i) - travelDelay * travels.getFloat(i));
		delay = range(residuals, 500.0F);
		shortStopChance = Math.round(stops.size() * 100.0F / recordedIntervals.size());
		if (!stops.isEmpty()) shortStopLength = range(stops, 1000.0F);
	}

	private static float[] range(FloatArrayList values, float max) {
		float mean = StatUtils.mean(values);
		float deviation = StatUtils.deviation(values, mean);
		return new float[]{Math.round(Math.clamp(mean - deviation, 0.0F, max)), Math.round(Math.clamp(mean + deviation, 0.0F, max))};
	}

	private static float distance(InventorySlot from, InventorySlot to) {
		return (float) Math.hypot(to.x - from.x, to.y - from.y) / SLOT_SIZE;
	}

	private void line(float fromX, float fromY, float toX, float toY, float dirX, float dirY, int color) {
		float offsetX = -dirY * lineWidth / 2.0F;
		float offsetY = dirX * lineWidth / 2.0F;
		CANVAS.triangle(fromX + offsetX, fromY + offsetY, toX + offsetX, toY + offsetY, toX - offsetX, toY - offsetY, color);
		CANVAS.triangle(fromX + offsetX, fromY + offsetY, toX - offsetX, toY - offsetY, fromX - offsetX, fromY - offsetY, color);
	}

	private void reset() {
		menu = -1;
		path.clear();
		timer.reset();
	}

	private record Click(InventorySlot slot, boolean miss) {
	}
}
