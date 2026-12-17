package org.codeberg.illusionclient.feature.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.RangeSlider;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.Rotation;
import org.codeberg.illusionclient.util.CombatUtils;
import org.codeberg.illusionclient.util.RotationUtils;

@ModuleInfo(name = "Bow aimbot", category = Category.COMBAT)
@Description("Aims your bow at a target, taking arrow drop and movement into account.")
public class BowAimbot extends Module {
	private static final double ARROW_DRAG = 0.99D;
	private static final double ARROW_GRAVITY = 0.05D;
	private static final double ARROW_SPEED = 3.0D;
	private static final int MAX_FLIGHT_TICKS = 120;
	private static final double HIT_MARGIN = 0.15D;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Rotation rotation = new Rotation();

	@Section("Targeting")
	@Description("Only aims at targets within this distance.")
	@RangeSlider(value = "Range", min = 2.0F, max = 64.0F)
	public float[] range = {2.0F, 40.0F};

	@Description("Only aims at targets within this many degrees of your crosshair.")
	@Slider(value = "FOV", min = 10.0F, max = 360.0F, step = 1.0F)
	public float fov = 90.0F;

	@Description("Skips targets behind blocks.")
	@Check("Visible only")
	public boolean visibleOnly = true;

	@Section("Shooting")
	@Description("Waits until the bow is drawn at least this much. 1 is a full charge.")
	@Slider(value = "Minimum power", min = 0.1F, max = 1.0F, step = 0.05F)
	public float minimumPower = 0.5F;

	@Description("Releases the arrow automatically once the aim is on target.")
	@Check("Auto release")
	public boolean autoRelease = true;

	@Description("Only releases at or above this charge. 1 is a full charge.")
	@Requires("autoRelease")
	@Slider(value = "Release power", min = 0.5F, max = 1.0F, step = 0.05F)
	public float releasePower = 0.95F;

	public BowAimbot() {
		rotation.turnMode = "Lock-on";
	}

	@Override
	public String details() {
		return rotation.turnMode;
	}

	@Override
	public void onDisable() {
		rotation.stopRotating();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		rotation.stopRotating();
	}

	@Listen
	public void onInput(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null || minecraft.screen != null || !player.isAlive()) {
			rotation.release();
			return;
		}

		ItemStack using = player.getItemInUse();
		if (using == null || using.getItem() != Items.BOW) {
			rotation.release();
			return;
		}

		float power = power(player, using);
		PlayerEntity target = power < minimumPower ? null : findTarget(player);
		float[] angles = target == null ? null : solve(player, target, power);
		if (angles == null) {
			rotation.release();
			return;
		}

		rotation.aim(angles);
		if (autoRelease && power >= releasePower && rotation.aimed()) minecraft.interactionManager.stopUsingHand(player);
	}

	private static float power(LocalClientPlayerEntity player, ItemStack stack) {
		int duration = stack.getItem().getUseDuration(stack);
		int elapsed = duration - player.getRemainingItemUseDuration();
		float draw = elapsed / 20.0F;
		return Math.clamp((draw * draw + draw * 2.0F) / 3.0F, 0.0F, 1.0F);
	}

	private PlayerEntity findTarget(LocalClientPlayerEntity player) {
		double low = range[0] * range[0], high = range[1] * range[1];
		return CombatUtils.best(other -> {
			if (!other.isAlive() || !CombatUtils.isTarget(other)) return false;
			double distance = player.squaredDistanceTo(other);
			if (distance < low || distance > high) return false;
			if (RotationUtils.angleTo(other, player.yaw, player.pitch) > fov) return false;
			return !visibleOnly || CombatUtils.isVisible(other);
		}, CombatUtils::distanceTo);
	}

	private float[] solve(LocalClientPlayerEntity player, PlayerEntity target, float power) {
		Vec3d eye = player.getEyePosition(1.0F);
		Box shape = target.getShape();
		double centerX = (shape.minX + shape.maxX) / 2.0D;
		double centerY = (shape.minY + shape.maxY) / 2.0D;
		double centerZ = (shape.minZ + shape.maxZ) / 2.0D;
		double targetVX = target.x - target.prevX;
		double targetVY = target.y - target.prevY;
		double targetVZ = target.z - target.prevZ;

		double distance = Math.hypot(centerX - eye.x, centerZ - eye.z);
		double flight = distance / Math.max(0.2D, power * ARROW_SPEED);
		double yaw = RotationUtils.rotationTo(eye, new Vec3d(centerX + targetVX * flight, eye.y, centerZ + targetVZ * flight))[0];
		double radians = Math.toRadians(yaw);
		Vec3d launch = new Vec3d(eye.x - Math.cos(radians) * 0.16D, eye.y - 0.1D, eye.z - Math.sin(radians) * 0.16D);

		double direct = -Math.toDegrees(Math.atan2(centerY + targetVY * flight - launch.y, Math.max(1.0E-4D, distance)));
		double speed = power * ARROW_SPEED;
		double bestPitch = Double.NaN;
		double bestMiss = Double.MAX_VALUE;

		for (int step = 0; step <= 60; step++) {
			for (int side = 0; side < (step == 0 ? 1 : 2); side++) {
				double pitch = direct + (side == 0 ? -step : step);
				if (pitch < -90.0D || pitch > 90.0D) continue;

				double miss = miss(launch, yaw, pitch, speed, target, targetVX, targetVY, targetVZ, HIT_MARGIN);
				if (miss <= 0.0D) return new float[]{(float) yaw, (float) pitch};
				if (miss < bestMiss) {
					bestMiss = miss;
					bestPitch = pitch;
				}
			}
		}

		if (Double.isNaN(bestPitch)) return null;
		for (double pitch = bestPitch - 1.5D; pitch <= bestPitch + 1.5D; pitch += 0.1D) {
			if (pitch < -90.0D || pitch > 90.0D) continue;
			double miss = miss(launch, yaw, pitch, speed, target, targetVX, targetVY, targetVZ, HIT_MARGIN);
			if (miss <= 0.0D) return new float[]{(float) yaw, (float) pitch};
			if (miss < bestMiss) {
				bestMiss = miss;
				bestPitch = pitch;
			}
		}
		return bestMiss < 0.5D ? new float[]{(float) yaw, (float) bestPitch} : null;
	}

	private static double miss(Vec3d launch, double yaw, double pitch, double speed, PlayerEntity target,
		double targetVX, double targetVY, double targetVZ, double margin) {
		Vec3d look = RotationUtils.look((float) yaw, (float) pitch);
		double x = launch.x, y = launch.y, z = launch.z;
		double vx = look.x * speed, vy = look.y * speed, vz = look.z * speed;
		Box shape = target.getShape().grown(margin, margin, margin);
		double best = Double.MAX_VALUE;

		for (int tick = 1; tick <= MAX_FLIGHT_TICKS; tick++) {
			x += vx;
			y += vy;
			z += vz;
			vx *= ARROW_DRAG;
			vy = vy * ARROW_DRAG - ARROW_GRAVITY;
			vz *= ARROW_DRAG;

			Box box = shape.moved(targetVX * tick, targetVY * tick, targetVZ * tick);
			double dx = x - Math.clamp(x, box.minX, box.maxX);
			double dy = y - Math.clamp(y, box.minY, box.maxY);
			double dz = z - Math.clamp(z, box.minZ, box.maxZ);
			double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
			if (distance < 1.0E-6D) return 0.0D;
			best = Math.min(best, distance);
			if (y < box.minY - 8.0D && vy < 0.0D) break;
		}
		return best;
	}
}
