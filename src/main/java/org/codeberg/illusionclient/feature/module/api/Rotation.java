package org.codeberg.illusionclient.feature.module.api;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.feature.config.api.Advanced;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.util.RotationUtils;
import org.codeberg.illusionclient.util.render.EspRenderer;
import org.codeberg.illusionclient.util.rotation.Rotator;
import java.awt.Color;

public final class Rotation {
	private static final float AIMED = 2.0F;
	private static final float RETURNING = 3.0F;
	private static final int MAX_AIM_TICKS = 40;
	private static final int SERVER_SLACK_TICKS = 2;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Rotator rotator = new Rotator();
	private final EspRenderer<Void> renderer = new EspRenderer<>();

	@Section("Rotation")
	@Description("Silent only turns what the server sees, Camera turns your view.")
	@Combo(value = "Rotations", options = {"Silent", "Camera"})
	public String rotations = "Silent";

	@Description("Smooth turns at your speed, Lock-on snaps.")
	@Combo(value = "Turn mode", options = {"Smooth", "Lock-on"})
	public String turnMode = "Lock-on";

	@Description("How much the turn eases in. 0 is steady, 100 slows down as it reaches the target.")
	@Requires(value = "turnMode", is = "Smooth")
	@Slider(value = "Acceleration", min = 0.0F, max = 100.0F)
	@Advanced
	public float acceleration = 100.0F;

	@Description("Horizontal turn speed.")
	@Requires(value = "turnMode", is = "Smooth")
	@Slider(value = "Horizontal speed", min = 0.0F, max = 100.0F)
	@Advanced
	public float horizontalSpeed = 60.0F;

	@Description("Vertical turn speed.")
	@Requires(value = "turnMode", is = "Smooth")
	@Slider(value = "Vertical speed", min = 0.0F, max = 100.0F)
	@Advanced
	public float verticalSpeed = 40.0F;

	@Description("How your movement follows the rotation. Silent keeps you moving where you look, Strict moves you along the rotation like vanilla, Off ignores it.")
	@Requires(value = "rotations", is = "Silent")
	@Combo(value = "Rotation strafe", options = {"Silent", "Strict", "Off"})
	@Advanced
	public String strafe = "Silent";

	@Section("Aim point")
	@Description("Draws a box where the server sees you aiming.")
	@Requires(value = "rotations", is = "Silent")
	@Check("Show aim point")
	@Advanced
	public boolean showAimPoint = false;

	@Requires("showAimPoint")
	@Slider(value = "Aim point radius", min = 0.01F, max = 0.1F)
	@Advanced
	public float aimPointRadius = 0.05F;

	@Requires("showAimPoint")
	@ColorPicker(value = "Aim point color", alpha = true)
	@Advanced
	public Color aimPointColor = new Color(0xFF55FF55);

	@Requires("showAimPoint")
	@Check("Filled box")
	@Advanced
	public boolean box = true;

	@Requires("showAimPoint")
	@Check("Interpolate position")
	@Advanced
	public boolean interpolate = true;

	@Requires("showAimPoint")
	@Check("Outline")
	@Advanced
	public boolean outline = true;

	@Requires("outline")
	@ColorPicker(value = "Outline color", alpha = true)
	@Advanced
	public Color outlineColor = new Color(0xFF55FF55);

	@Requires("outline")
	@Slider(value = "Outline Width", min = 0.5F, max = 2.0F)
	@Advanced
	public float outlineWidth = 2.0F;

	public double noiseSeed;
	private float[] goal;
	private Vec3d point;
	private Vec3d shownPoint;
	private boolean rotating;
	private float originYaw;
	private float originPitch;
	private int aimTicks;

	public void aim(Vec3d point) {
		aim(RotationUtils.rotationTo(point), point);
	}

	public void aim(float[] rotation) {
		aim(rotation, null);
	}

	public void aim(float[] rotation, Vec3d point) {
		if (goal == null) aimTicks = 0;
		if (!rotating) {
			originYaw = minecraft.player.yaw;
			originPitch = minecraft.player.pitch;
			rotating = true;
		}
		goal = rotation;
		this.point = point;
	}

	public void release() {
		goal = null;
		point = null;
	}

	public void stopRotating() {
		release();
		rotating = false;
	}

	public void snapBack() {
		LocalClientPlayerEntity player = minecraft.player;
		if (rotating && !silent()) {
			float yawDiff = MathHelper.wrapDegrees(originYaw - player.yaw);
			float pitchDiff = originPitch - player.pitch;
			rotator.clearRemainder();
			rotator.turnCamera(player, yawDiff, pitchDiff, yawDiff, pitchDiff);
		}
		stopRotating();
	}

	public boolean rotating() {
		return rotating;
	}

	public boolean aimed() {
		return goal != null && Math.hypot(MathHelper.wrapDegrees(goal[0] - aimYaw()), goal[1] - aimPitch()) <= AIMED;
	}

	public boolean aimTimedOut() {
		return aimTicks > MAX_AIM_TICKS;
	}

	public int serverTicks() {
		return Math.max(0, Math.round(IllusionClient.STATS.ping() / Module.MS_PER_TICK)) + SERVER_SLACK_TICKS;
	}

	public float aimYaw() {
		return silent() ? IllusionClient.ROTATION.sentYaw() : minecraft.player.yaw;
	}

	public float aimPitch() {
		return silent() ? IllusionClient.ROTATION.sentPitch() : minecraft.player.pitch;
	}

	public float originYaw() {
		return rotating && !silent() ? originYaw : minecraft.player.yaw;
	}

	public float originPitch() {
		return rotating && !silent() ? originPitch : minecraft.player.pitch;
	}

	public HitResult aimedHit() {
		LocalClientPlayerEntity player = minecraft.player;
		Vec3d eye = player.getEyePosition(1.0F);
		Vec3d look = RotationUtils.look(aimYaw(), aimPitch());
		double reach = minecraft.interactionManager.getReach();
		return minecraft.world.rayTrace(eye, eye.add(look.x * reach, look.y * reach, look.z * reach));
	}

	public void useHeldItem(LocalClientPlayerEntity player) {
		float yaw = player.yaw;
		float pitch = player.pitch;
		player.yaw = aimYaw();
		player.pitch = aimPitch();
		minecraft.interactionManager.useItem(player, minecraft.world, player.inventory.getSelectedItem());
		player.yaw = yaw;
		player.pitch = pitch;
	}

	public boolean silent() {
		return rotations.equals("Silent");
	}

	public float[] steps(float yawDiff, float pitchDiff, float delta) {
		return rotator.steps(yawDiff, pitchDiff, horizontalSpeed, verticalSpeed, delta, turnMode.equals("Lock-on"), acceleration / 100.0F);
	}

	@Listen(priority = -1)
	public void turnOnTick(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || !rotating) return;

		aimTicks = aimed() ? 0 : aimTicks + 1;
		if (silent() && (goal != null || !IllusionClient.ROTATION.active())) {
			rotating = rotator.turnSilently(goal, horizontalSpeed, verticalSpeed, turnMode.equals("Lock-on"), acceleration / 100.0F, strafe);
			noiseSeed += rotator.turned() * RotationUtils.NOISE_PER_DEGREE;
		}
	}

	@Listen
	public void turnOnFrame(Render3DEvent event) {
		float delta = event.delta();
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || !rotating || silent()) return;

		float gcd = RotationUtils.mouseScale() * 0.15F;
		int mouseY = minecraft.options.invertMouseY ? -minecraft.mouse.y : minecraft.mouse.y;
		originYaw += minecraft.mouse.x * gcd;
		originPitch = Math.clamp(originPitch - mouseY * gcd, -90.0F, 90.0F);

		float yawDiff = MathHelper.wrapDegrees((goal == null ? originYaw : goal[0]) - player.yaw);
		float pitchDiff = (goal == null ? originPitch : goal[1]) - player.pitch;
		double distance = Math.hypot(yawDiff, pitchDiff);
		if (goal == null && distance < gcd) {
			rotating = false;
			return;
		}

		float[] steps = goal == null && distance < RETURNING
			? rotator.steps(yawDiff, pitchDiff, horizontalSpeed, verticalSpeed, delta, false, 0.0F)
			: steps(yawDiff, pitchDiff, delta);
		rotator.turnCamera(player, steps[0], steps[1], yawDiff, pitchDiff);
		noiseSeed += (Math.abs(steps[0]) + Math.abs(steps[1])) * RotationUtils.NOISE_PER_DEGREE;
	}

	@Listen
	public void renderAimPoint(Render3DEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (!showAimPoint || player == null || point == null || !silent()) return;

		Vec3d eye = player.getEyePosition(event.partialTicks());
		double distance = eye.distanceTo(point);
		Vec3d look = RotationUtils.look(IllusionClient.ROTATION.sentYaw(), IllusionClient.ROTATION.sentPitch());
		Vec3d raw = new Vec3d(eye.x + look.x * distance, eye.y + look.y * distance, eye.z + look.z * distance);
		if (!interpolate) shownPoint = raw;
		else if (shownPoint == null || shownPoint.distanceTo(raw) > 4.0D) shownPoint = raw;
		else {
			float alpha = 1.0F - (float) Math.exp(-24.0D * event.delta());
			shownPoint = new Vec3d(
				shownPoint.x + (raw.x - shownPoint.x) * alpha,
				shownPoint.y + (raw.y - shownPoint.y) * alpha,
				shownPoint.z + (raw.z - shownPoint.z) * alpha);
		}
		double radius = (double) aimPointRadius;

		Box cube = new Box(shownPoint.x - radius, shownPoint.y - radius, shownPoint.z - radius, shownPoint.x + radius, shownPoint.y + radius, shownPoint.z + radius);
		renderer.begin();
		if (box) renderer.box3D(cube, aimPointColor.getRGB());
		renderer.end3D();
		if (outline) renderer.outline3D(cube, outlineColor.getRGB(), outlineWidth);
	}
}
