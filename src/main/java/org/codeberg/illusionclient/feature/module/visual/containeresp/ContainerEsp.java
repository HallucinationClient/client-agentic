package org.codeberg.illusionclient.feature.module.visual.containeresp;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.DispenserBlockEntity;
import net.minecraft.block.entity.DropperBlockEntity;
import net.minecraft.block.entity.EnderChestBlockEntity;
import net.minecraft.block.entity.FurnaceBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.util.render.EspRenderer;

import java.awt.*;
import java.util.List;

@Description("Draws boxes around containers.")
@ObsHidden
@ModuleInfo(name = "Container ESP", category = Category.VISUAL)
public class ContainerEsp extends Module {
	private final EspRenderer<BlockEntity> renderer = new EspRenderer<>();

	@Description("Draws chests.")
	@Check("Chests")
	public boolean chests = true;

	@Description("The color of chest boxes.")
	@Requires("chests")
	@ColorPicker("Chest color")
	public Color chestColor = new Color(0xFFB74D);

	@Description("Draws trapped chests.")
	@Check("Trapped chests")
	public boolean trappedChests = true;

	@Description("The color of trapped chest boxes.")
	@Requires("trappedChests")
	@ColorPicker("Trapped chest color")
	public Color trappedColor = new Color(0x875100);

	@Description("Draws droppers.")
	@Check("Droppers")
	public boolean droppers = false;

	@Description("The color of dropper boxes.")
	@Requires("droppers")
	@ColorPicker("Dropper color")
	public Color dropperColor = new Color(0x343E46);

	@Description("Draws dispensers.")
	@Check("Dispensers")
	public boolean dispensers = false;

	@Description("The color of dispenser boxes.")
	@Requires("dispensers")
	@ColorPicker("Dispenser color")
	public Color dispenserColor = new Color(0x343E46);

	@Description("Draws furnaces.")
	@Check("Furnaces")
	public boolean furnaces = false;

	@Description("The color of furnace boxes.")
	@Requires("furnaces")
	@ColorPicker("Furnace color")
	public Color furnaceColor = new Color(0x343E46);

	@Description("Draws hoppers.")
	@Check("Hoppers")
	public boolean hoppers = false;

	@Description("The color of hopper boxes.")
	@Requires("hoppers")
	@ColorPicker("Hopper color")
	public Color hopperColor = new Color(0x343E46);

	@Description("Draws ender chests.")
	@Check("Ender chests")
	public boolean enderChests = true;

	@Description("The color of ender chest boxes.")
	@Requires("enderChests")
	@ColorPicker("Ender color")
	public Color enderColor = new Color(0xB388FF);

	@Description("Uses the full block size for chests and ender chests.")
	@Check("Full width")
	public boolean fullWidth = false;

	public ContainerEsp() {
		modes(new Mode<>(this, "2D", "2D draws flat boxes on screen."), new Mode<>(this, "3D", "3D draws boxes in the world."));
	}

	@Override
	public void onDisable() {
		renderer.clear();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		renderer.clear();
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		renderer.clear();

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.world == null) return;

		renderer.begin();
		boolean flat = mode().name.equals("2D");
		List<BlockEntity> blockEntities = minecraft.world.blockEntities;
		for (int i = 0; i < blockEntities.size(); i++) {
			BlockEntity blockEntity = blockEntities.get(i);
			if (!shouldRender(blockEntity)) continue;
			Box box = box(blockEntity);
			if (box == null) continue;

			if (flat) renderer.add(blockEntity, box);
			else renderer.box3D(box, color(blockEntity));
		}
		renderer.end3D();
	}

	@Listen
	public void onRender2D(Render2DEvent.Pre event) {
		renderer.render2D(event, (blockEntity, left, top, right, bottom) -> EspRenderer.box(left, top, right, bottom, color(blockEntity)));
	}

	private Box box(BlockEntity blockEntity) {
		BlockPos pos = blockEntity.getPos();
		int width = 1, depth = 1;
		double inset = getInset(blockEntity);
		if (blockEntity instanceof ChestBlockEntity chest) {
			chest.updateShape();
			if (chest.westNeighbor != null || chest.northNeighbor != null) return null;
			if (chest.eastNeighbor != null) width = 2;
			if (chest.southNeighbor != null) depth = 2;
		}

		return new Box(
			pos.getX() + inset, pos.getY(), pos.getZ() + inset,
			pos.getX() + width - inset, pos.getY() + getHeight(blockEntity), pos.getZ() + depth - inset
		);
	}

	private int color(BlockEntity blockEntity) {
		if (blockEntity instanceof ChestBlockEntity chest) return (isChestTrapped(chest) ? trappedColor : chestColor).getRGB();
		if (blockEntity instanceof DispenserBlockEntity) return dispenserColor.getRGB();
		if (blockEntity instanceof DropperBlockEntity) return dropperColor.getRGB();
		if (blockEntity instanceof FurnaceBlockEntity) return furnaceColor.getRGB();
		if (blockEntity instanceof HopperBlockEntity) return hopperColor.getRGB();
		return enderColor.getRGB();
	}

	private boolean shouldRender(BlockEntity blockEntity) {
		if (blockEntity instanceof ChestBlockEntity chest) return isChestTrapped(chest) ? trappedChests : chests;
		if (blockEntity instanceof DispenserBlockEntity) return dispensers;
		if (blockEntity instanceof DropperBlockEntity) return droppers;
		if (blockEntity instanceof FurnaceBlockEntity) return furnaces;
		if (blockEntity instanceof HopperBlockEntity) return hoppers;
		if (blockEntity instanceof EnderChestBlockEntity) return enderChests;
		return false;
	}

	private boolean isChestTrapped(ChestBlockEntity chest) {
		return chest.getChestType() == 1;
	}

	private double getInset(BlockEntity blockEntity) {
		if (!fullWidth && (blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity)) return 1.0D / 16.0D;
		return 0.0D;
	}

	private double getHeight(BlockEntity blockEntity) {
		if (!fullWidth && (blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity)) return 14.0D / 16.0D;
		return 1.0D;
	}
}
