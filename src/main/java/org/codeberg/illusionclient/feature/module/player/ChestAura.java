package org.codeberg.illusionclient.feature.module.player;

import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.Rotation;

@ModuleInfo(name = "Chest aura", category = Category.PLAYER)
@Description("Finds nearby chests and opens them for you.")
public class ChestAura extends Module {
	private static final double FACE_INSET = 0.5D;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Rotation rotation = new Rotation();
	private final Object2LongMap<BlockPos> opened = new Object2LongOpenHashMap<>();

	@Section("General")
	@Description("How far away chests are opened.")
	@Slider(value = "Range", min = 1.0F, max = 6.0F)
	public float range = 4.0F;

	@Description("Waits this long after opening a chest before opening it again.")
	@Slider(value = "Cooldown (s)", min = 0.5F, max = 30.0F, step = 0.5F)
	public float cooldown = 3.0F;

	@Description("Time between opening two chests.")
	@Slider(value = "Open delay (ms)", min = 50.0F, max = 1000.0F, step = 10.0F)
	public float openDelay = 150.0F;

	@Description("Ignores chests with a custom name, which are usually server menus.")
	@Check("Real chests only")
	public boolean realChestsOnly = true;

	@Section("Blocks")
	@Description("Opens chests.")
	@Check("Chests")
	public boolean chests = true;

	@Description("Opens trapped chests.")
	@Check("Trapped chests")
	public boolean trappedChests = true;

	@Description("Opens ender chests.")
	@Check("Ender chests")
	public boolean enderChests = false;

	private long nextOpenAt;

	@Override
	public String details() {
		return number(range) + "m";
	}

	@Override
	public void onDisable() {
		opened.clear();
		rotation.stopRotating();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		opened.clear();
		rotation.stopRotating();
	}

	@Listen
	public void onInput(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null || minecraft.screen != null || !player.isAlive() || System.currentTimeMillis() < nextOpenAt) {
			rotation.release();
			return;
		}

		Vec3d eye = player.getEyePosition(1.0F);
		BlockPos best = null;
		Vec3d bestPoint = null;
		Direction bestFace = null;
		double bestDistance = Double.MAX_VALUE;

		int radius = (int) Math.ceil(range);
		BlockPos origin = new BlockPos(player);
		long now = System.currentTimeMillis();
		trim(now);
		for (int x = -radius; x <= radius; x++) {
			for (int y = -radius; y <= radius; y++) {
				for (int z = -radius; z <= radius; z++) {
					BlockPos pos = origin.add(x, y, z);
					if (opened.getLong(pos) > now || !valid(pos)) continue;

					for (Direction face : Direction.values()) {
						Vec3d point = new Vec3d(
							pos.getX() + 0.5D + face.getOffsetX() * FACE_INSET,
							pos.getY() + 0.5D + face.getOffsetY() * FACE_INSET,
							pos.getZ() + 0.5D + face.getOffsetZ() * FACE_INSET);
						double distance = eye.distanceTo(point);
						if (distance > range || distance >= bestDistance) continue;

						HitResult hit = minecraft.world.rayTrace(eye, point);
						if (hit == null || hit.type != HitResult.Type.BLOCK || !hit.getPos().equals(pos)) continue;

						best = pos;
						bestPoint = point;
						bestFace = face;
						bestDistance = distance;
					}
				}
			}
		}

		if (best == null) {
			rotation.release();
			return;
		}

		rotation.aim(bestPoint);
		if (!rotation.aimed()) return;

		minecraft.interactionManager.useBlock(player, minecraft.world, player.inventory.getSelectedItem(), best, bestFace, bestPoint);
		opened.put(best, System.currentTimeMillis() + (long) (cooldown * 1000.0F));
		nextOpenAt = System.currentTimeMillis() + (long) openDelay;
		rotation.release();
	}

	private void trim(long now) {
		opened.object2LongEntrySet().removeIf(entry -> entry.getLongValue() <= now);
	}

	private boolean valid(BlockPos pos) {
		Block block = minecraft.world.getBlockState(pos).getBlock();
		if (block == Blocks.CHEST) {
			if (!chests) return false;
			return !realChestsOnly || unnamed(pos);
		}
		if (block == Blocks.TRAPPED_CHEST) return trappedChests;
		if (block == Blocks.ENDER_CHEST) return enderChests;
		return false;
	}

	private boolean unnamed(BlockPos pos) {
		BlockEntity entity = minecraft.world.getBlockEntity(pos);
		return !(entity instanceof ChestBlockEntity chest) || !chest.hasCustomName();
	}
}
