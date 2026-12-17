package org.codeberg.illusionclient.feature.module.visual.itemesp;

import net.minecraft.client.Minecraft;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.util.render.EspRenderer;

import java.awt.*;
import java.util.IdentityHashMap;
import java.util.Map;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;

@Description("Draws boxes around dropped items.")
@ObsHidden
@ModuleInfo(name = "Item ESP", category = Category.VISUAL)
public class ItemEsp extends Module {
	private static final double RADIUS = 0.2D;
	private static final double HEIGHT = 0.45D;
	private static final double CLUSTER_DISTANCE = 2.0D;

	private final EspRenderer<ItemEntity> renderer = new EspRenderer<>();
	private final Map<ItemEntity, Integer> totals = new IdentityHashMap<>();

	@Description("Draws the faces of the 3D box.")
	@Requires(value = "mode", is = "3D")
	@Check("Faces")
	public boolean faces = true;

	@Description("Draws the edges of the 3D box.")
	@Requires(value = "mode", is = "3D")
	@Check("Outline")
	public boolean outline = false;

	@Description("Thickness of the edges of the 3D box.")
	@Requires(value = "mode", is = "3D")
	@Slider(value = "Outline width", min = 1.0F, max = 10.0F)
	public float outlineWidth = 2.0F;

	@Description("How far away dropped items are drawn.")
	@Slider(value = "Range", min = 4.0F, max = 128.0F, step = 1.0F)
	public float range = 64.0F;

	@Description("Shows how many items are in a stack. Single items show no count.")
	@Check("Show count")
	public boolean showCount = true;

	@Section("Items")
	@Description("Highlights iron ingots.")
	@Check("Iron")
	public boolean iron = true;

	@Description("The color of iron boxes.")
	@Requires("iron")
	@ColorPicker("Iron color")
	public Color ironColor = new Color(0xE0E0E0);

	@Description("Highlights gold ingots.")
	@Check("Gold")
	public boolean gold = true;

	@Description("The color of gold boxes.")
	@Requires("gold")
	@ColorPicker("Gold color")
	public Color goldColor = new Color(0xFFD54F);

	@Description("Highlights diamonds.")
	@Check("Diamond")
	public boolean diamond = true;

	@Description("The color of diamond boxes.")
	@Requires("diamond")
	@ColorPicker("Diamond color")
	public Color diamondColor = new Color(0x4DD0E1);

	@Description("Highlights emeralds.")
	@Check("Emerald")
	public boolean emerald = true;

	@Description("The color of emerald boxes.")
	@Requires("emerald")
	@ColorPicker("Emerald color")
	public Color emeraldColor = new Color(0x66BB6A);

	@Description("Highlights golden apples.")
	@Check("Golden apple")
	public boolean goldenApple = true;

	@Description("The color of golden apple boxes.")
	@Requires("goldenApple")
	@ColorPicker("Golden apple color")
	public Color goldenAppleColor = new Color(0xFFA000);

	@Description("Highlights ender pearls.")
	@Check("Ender pearl")
	public boolean enderPearl = true;

	@Description("The color of ender pearl boxes.")
	@Requires("enderPearl")
	@ColorPicker("Ender pearl color")
	public Color enderPearlColor = new Color(0x26A69A);

	@Description("Highlights every other dropped item.")
	@Check("Highlight all")
	public boolean highlightAll = false;

	@Description("The color of default item boxes.")
	@Requires("highlightAll")
	@ColorPicker("Default color")
	public Color defaultColor = new Color(0xFFFFFF);

	public ItemEsp() {
		modes(new Mode<>(this, "2D", "2D draws flat boxes on screen."), new Mode<>(this, "3D", "3D draws boxes in the world."));
	}

	@Override
	public void onDisable() {
		renderer.clear();
		totals.clear();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		renderer.clear();
		totals.clear();
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		renderer.clear();
		totals.clear();

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.world == null || minecraft.player == null) return;

		renderer.begin();
		boolean flat = mode().name.equals("2D");
		float tickDelta = event.partialTicks();
		double maxDistance = range * range;
		for (Entity entity : minecraft.world.entities) {
			if (!(entity instanceof ItemEntity item) || item.getItem() == null) continue;
			if (item.squaredDistanceTo(minecraft.player) > maxDistance) continue;

			int color = color(item.getItem().getItem());
			if (color == 0) continue;

			int total = total(minecraft, item);
			totals.put(item, total);
			double x = item.prevX + (item.x - item.prevX) * tickDelta;
			double y = item.prevY + (item.y - item.prevY) * tickDelta;
			double z = item.prevZ + (item.z - item.prevZ) * tickDelta;
			Box box = new Box(x - RADIUS, y, z - RADIUS, x + RADIUS, y + HEIGHT, z + RADIUS);

			if (flat || showCount && total > 1) renderer.add(item, box);
			if (!flat) {
				if (faces) renderer.box3D(box, color);
				if (outline) renderer.outline3D(box, color, outlineWidth);
			}
		}
		renderer.end3D();
	}

	private int total(Minecraft minecraft, ItemEntity item) {
		Item type = item.getItem().getItem();
		double max = CLUSTER_DISTANCE * CLUSTER_DISTANCE;
		int total = 0;
		for (Entity entity : minecraft.world.entities) {
			if (!(entity instanceof ItemEntity other) || other.getItem() == null) continue;
			if (other.getItem().getItem() != type) continue;
			if (other.squaredDistanceTo(item) > max) continue;
			total += Math.max(1, other.getItem().size);
		}
		return total;
	}

	@Listen
	public void onRender2D(Render2DEvent.Pre event) {
		boolean flat = mode().name.equals("2D");
		int scale = event.window().getScale();

		renderer.render2D(event, (item, left, top, right, bottom) -> {
			ItemStack stack = item.getItem();
			if (flat) EspRenderer.box(left, top, right, bottom, color(stack.getItem()));
			int total = totals.getOrDefault(item, Math.max(1, stack.size));
			if (showCount && total > 1) count(String.valueOf(total), (left + right) / 2.0F / scale, top / (float) scale, scale);
		});
	}

	private static void count(String text, float centerX, float top, int scale) {
		CANVAS.flush();
		GlStateManager.pushMatrix();
		GlStateManager.scaled(scale, scale, 1.0D);
		CANVAS.text(text, centerX - CANVAS.width(text, LABEL) / 2.0F, top - CANVAS.textHeight(LABEL) - 1.0F, 0xFFFFFFFF, LABEL);
		CANVAS.flush();
		GlStateManager.popMatrix();
	}

	private int color(Item item) {
		if (item == Items.IRON_INGOT) return iron ? ironColor.getRGB() : 0;
		if (item == Items.GOLD_INGOT) return gold ? goldColor.getRGB() : 0;
		if (item == Items.DIAMOND) return diamond ? diamondColor.getRGB() : 0;
		if (item == Items.EMERALD) return emerald ? emeraldColor.getRGB() : 0;
		if (item == Items.GOLDEN_APPLE) return goldenApple ? goldenAppleColor.getRGB() : 0;
		if (item == Items.ENDER_PEARL) return enderPearl ? enderPearlColor.getRGB() : 0;
		return highlightAll ? defaultColor.getRGB() : 0;
	}
}
