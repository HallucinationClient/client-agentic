package org.codeberg.illusionclient.feature.module.movement;

import net.minecraft.block.Block;
import net.minecraft.block.BlockWithBlockEntity;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.Rotation;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;
import org.codeberg.illusionclient.util.ItemUtils;
import org.codeberg.illusionclient.util.RotationUtils;
import org.codeberg.illusionclient.util.input.InputState;
import org.codeberg.illusionclient.util.render.EspRenderer;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

@ModuleInfo(name = "Scaffold", category = Category.MOVEMENT, aliases = {"Tower"})
@Description("Places blocks under and in front of you while you walk.")
public class Scaffold extends Module {
	private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
	private static final Direction[] FACES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Rotation rotation = new Rotation();
	private final EspRenderer<Void> renderer = new EspRenderer<>();

	@Section("Rotation")
	@Description("Normal aims at the placement face, Telly uses your movement yaw and Static its own angles.")
	@Combo(value = "Rotations", options = {"Normal", "Static", "Telly"})
	public String rotations = "Normal";

	@Description("Yaw used while moving straight in Static mode.")
	@Requires(value = "rotations", is = "Static")
	@Slider(value = "Straight yaw", min = -180.0F, max = 180.0F, step = 1.0F)
	public float straightYaw = 0.0F;

	@Description("Yaw used while moving diagonally in Static mode.")
	@Requires(value = "rotations", is = "Static")
	@Slider(value = "Diagonal yaw", min = -180.0F, max = 180.0F, step = 1.0F)
	public float diagonalYaw = 45.0F;

	@Description("Pitch used by Static and Telly modes.")
	@Requires(value = "rotations", is = "Static")
	@Slider(value = "Static pitch", min = 0.0F, max = 90.0F, step = 1.0F)
	public float staticPitch = 75.0F;

	@Requires(value = "rotations", is = "Telly")
	@Slider(value = "Telly pitch", min = 0.0F, max = 90.0F, step = 1.0F)
	public float tellyPitch = 70.0F;

	@Section("Sneak")
	@Description("Sneaks briefly after placing blocks so you do not walk off the edge.")
	@Check("Sneak")
	public boolean sneak = true;

	@Description("How many blocks to place between sneak pulses.")
	@Requires("sneak")
	@Slider(value = "Blocks per sneak", min = 1.0F, max = 6.0F, step = 1.0F)
	public float blocksPerSneak = 2.0F;

	@Section("Placing")
	@Description("Burst places every tick, Constant one block per tick, Timed waits for the delay.")
	@Combo(value = "Placing", options = {"Burst", "Constant", "Timed"})
	public String placing = "Timed";

	@Description("Delay between placements in Timed mode.")
	@Requires(value = "placing", is = "Timed")
	@Slider(value = "Delay (ms)", min = 0.0F, max = 500.0F)
	public float delay = 85.0F;

	@Description("Varies the delay and aim point.")
	@Slider(value = "Randomization", min = 0.0F, max = 100.0F)
	public float randomization = 20.0F;

	@Description("Places even while standing still.")
	@Check("Always place")
	public boolean alwaysPlace = false;

	@Description("Swaps to blocks in your hotbar.")
	@Combo(value = "Select blocks", options = {"No", "On depletion", "Always"})
	public String selectBlocks = "On depletion";

	@Description("Only places within this distance.")
	@Slider(value = "Range", min = 2.0F, max = 6.0F, step = 1.0F)
	public float range = 4.0F;

	@Section("Render")
	@Description("Highlights the next block position.")
	@Check("Block ESP")
	public boolean showEsp = false;

	@Requires("showEsp")
	@ColorPicker(value = "ESP color", alpha = true)
	public Color espColor = new Color(0xFF29E38F);

	private final java.util.Random random = new java.util.Random();
	private Target target;
	private long nextPlaceAt;
	private int sneakTicks;
	private int placedSinceSneak;
	private int placed;
	private int lastSlot = -1;
	private Block lastBlock;

	private record Target(BlockPos cell, BlockPos support, Direction face, Vec3d point, HitResult hit) {
	}

	public Scaffold() {
		rotation.rotations = "Silent";
		rotation.turnMode = "Lock-on";
	}

	@Override
	public void onDisable() {
		rotation.stopRotating();
		target = null;
		sneakTicks = 0;
		placedSinceSneak = 0;
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		target = null;
		sneakTicks = 0;
		placedSinceSneak = 0;
		rotation.stopRotating();
	}

	@Listen
	public void onInput(InputEvent event) {
		InputState client = IllusionClient.INPUT.client;
		if (sneakTicks > 0) client.sneak = true;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null || minecraft.screen != null || !player.isAlive()) {
			rotation.stopRotating();
			target = null;
			return;
		}
		if (sneakTicks > 0) sneakTicks--;

		PlayerInventory inventory = player.inventory;
		selectBlock(inventory);
		if (!ItemUtils.isBlock(inventory.getSelectedItem())) {
			rotation.stopRotating();
			target = null;
			return;
		}
		if (!alwaysPlace && player.onGround && !moving(player)) {
			rotation.stopRotating();
			target = null;
			return;
		}

		Target found = rotations.equals("Normal") ? normalTarget(player) : rotatedTarget(player);
		if (found == null) {
			rotation.stopRotating();
			target = null;
			return;
		}
		target = found;

		float[] angles = rotations.equals("Normal") ? RotationUtils.rotationTo(found.point()) : targetAngles(player);
		if (angles == null) {
			rotation.stopRotating();
			return;
		}
		rotation.aim(angles, found.point());
		if (!rotation.aimed()) return;

		long now = System.currentTimeMillis();
		if (placing.equals("Timed") && now < nextPlaceAt) return;

		minecraft.crosshairTarget = found.hit();
		rotation.useHeldItem(player);
		placed++;
		sneakTicks = Math.max(sneakTicks, 2);
		placedSinceSneak++;
		if (sneak && placedSinceSneak >= Math.round(blocksPerSneak)) {
			sneakTicks = 3;
			placedSinceSneak = 0;
		}
		long wait = placing.equals("Timed") ? Math.round(delay) : placing.equals("Constant") ? 50L : 0L;
		long jitter = Math.round(wait * randomization / 100.0F * (random.nextFloat() - 0.5F));
		nextPlaceAt = now + Math.max(0L, wait + jitter);
	}

	private void selectBlock(PlayerInventory inventory) {
		boolean always = selectBlocks.equals("Always") && !ItemUtils.isBlock(inventory.getSelectedItem());
		boolean depleted = selectBlocks.equals("On depletion") && lastSlot >= 0 && inventory.selectedSlot == lastSlot && !ItemUtils.isBlock(inventory.getSelectedItem());
		if (always || depleted) {
			int slot = ItemUtils.bestBlockSlot(inventory, lastBlock);
			if (slot != -1) SlotSelector.switchTo(slot);
		}
		lastBlock = ItemUtils.block(inventory.getSelectedItem());
		lastSlot = inventory.selectedSlot;
	}

	private float[] targetAngles(LocalClientPlayerEntity player) {
		float yaw;
		float pitch;
		if (rotations.equals("Telly")) {
			yaw = movementYaw(player);
			pitch = tellyPitch;
		} else {
			boolean diagonal = IllusionClient.INPUT.player.forwardAxis() != 0.0F && IllusionClient.INPUT.player.sidewaysAxis() != 0.0F;
			yaw = diagonal ? diagonalYaw : straightYaw;
			pitch = staticPitch;
		}
		return new float[]{yaw, pitch};
	}

	private Target normalTarget(LocalClientPlayerEntity player) {
		BlockPos below = new BlockPos(MathHelper.floor(player.x), MathHelper.floor(player.y) - 1, MathHelper.floor(player.z));
		List<BlockPos> cells = new ArrayList<>();
		cells.add(below);
		float movementYaw = movementYaw(player);
		float movementX = -(float) Math.sin(Math.toRadians(movementYaw));
		float movementZ = (float) Math.cos(Math.toRadians(movementYaw));
		for (Direction direction : HORIZONTAL) {
			BlockPos cell = below.offset(direction);
			double dot = direction.getOffsetX() * movementX + direction.getOffsetZ() * movementZ;
			if (dot > 0.0D) cells.add(1, cell);
			else cells.add(cell);
		}

		Vec3d eye = player.getEyePosition(1.0F);
		Target best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos cell : cells) {
			if (!empty(cell) || player.getShape().intersects(cellBox(cell))) continue;
			for (Direction face : FACES) {
				BlockPos support = cell.offset(face.getOpposite());
				if (!support(support)) continue;

				Vec3d point = faceCenter(support, face);
				double distance = eye.distanceTo(point);
				if (distance > Math.min(range, minecraft.interactionManager.getReach()) || distance >= bestDistance) continue;

				Vec3d inside = point.add(-face.getOffsetX() * 0.01D, -face.getOffsetY() * 0.01D, -face.getOffsetZ() * 0.01D);
				HitResult hit = minecraft.world.rayTrace(eye, inside);
				if (hit == null || hit.type != HitResult.Type.BLOCK || !hit.getPos().equals(support)) continue;

				best = new Target(cell, support, face, point, hit);
				bestDistance = distance;
			}
		}
		return best;
	}

	private Target rotatedTarget(LocalClientPlayerEntity player) {
		float[] angles = targetAngles(player);
		Vec3d eye = player.getEyePosition(1.0F);
		Vec3d direction = RotationUtils.look(angles[0], angles[1]);
		double reach = Math.min(range, minecraft.interactionManager.getReach());
		HitResult hit = minecraft.world.rayTrace(eye, eye.add(direction.x * reach, direction.y * reach, direction.z * reach));
		if (hit == null || hit.type != HitResult.Type.BLOCK) return null;

		BlockPos support = hit.getPos();
		BlockPos cell = support.offset(hit.face);
		if (!empty(cell) || player.getShape().intersects(cellBox(cell))) return null;

		Vec3d point = faceCenter(support, hit.face);
		return new Target(cell, support, hit.face, point, hit);
	}

	private static float movementYaw(LocalClientPlayerEntity player) {
		InputState input = IllusionClient.INPUT.player;
		float forward = input.forwardAxis();
		float sideways = input.sidewaysAxis();
		if (forward == 0.0F && sideways == 0.0F) return player.yaw;
		return (float) Math.toDegrees(Math.atan2(-sideways, forward)) + player.yaw;
	}

	private static boolean moving(LocalClientPlayerEntity player) {
		InputState input = IllusionClient.INPUT.player;
		return input.forwardAxis() != 0.0F || input.sidewaysAxis() != 0.0F || input.jump
			|| Math.hypot(player.velocityX, player.velocityZ) > 0.02D;
	}

	private boolean empty(BlockPos pos) {
		return minecraft.world.getBlockState(pos).getBlock().getMaterial().isReplaceable();
	}

	private boolean support(BlockPos pos) {
		Block block = minecraft.world.getBlockState(pos).getBlock();
		return block.isCube() && !(block instanceof BlockWithBlockEntity) && block != Blocks.CRAFTING_TABLE;
	}

	private static Box cellBox(BlockPos pos) {
		return new Box(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
	}

	private static Vec3d faceCenter(BlockPos pos, Direction face) {
		return new Vec3d(pos.getX() + 0.5D + face.getOffsetX() * 0.5D, pos.getY() + 0.5D + face.getOffsetY() * 0.5D, pos.getZ() + 0.5D + face.getOffsetZ() * 0.5D);
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		if (!showEsp || target == null) return;

		Box box = cellBox(target.cell());
		renderer.begin();
		renderer.box3D(box, espColor.getRGB());
		renderer.end3D();
		renderer.outline3D(box, espColor.getRGB(), 1.0F);
	}

	@Override
	public String details() {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return "0 blocks";

		int count = 0;
		for (int i = 0; i < PlayerInventory.getHotbarSize(); i++) {
			ItemStack stack = player.inventory.items[i];
			if (ItemUtils.isBlock(stack)) count += stack.size;
		}
		return count + " blocks";
	}
}
