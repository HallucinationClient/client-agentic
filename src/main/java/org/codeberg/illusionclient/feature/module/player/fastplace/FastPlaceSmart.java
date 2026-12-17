package org.codeberg.illusionclient.feature.module.player.fastplace;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.player.UseItemEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.util.ItemUtils;

public class FastPlaceSmart extends Mode<FastPlace> {
	private static final double DIAGONAL_RATIO = Math.sin(Math.toRadians(22.5D));
	private final Minecraft minecraft = Minecraft.getInstance();

	private Direction lockedFace;
	private BlockPos lockedPos;

	public FastPlaceSmart(FastPlace module) {
		super(module, "Smart", "Smart only places on the face you started on, except while bridging.");
	}

	@Override
	public void onDisable() {
		lockedFace = null;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		if (!IllusionClient.INPUT.held(minecraft.options.useKey)) lockedFace = null;
	}

	@Listen
	public void onUseItem(UseItemEvent event) {
		HitResult target = minecraft.crosshairTarget;
		boolean block = target != null && target.type == HitResult.Type.BLOCK;
		boolean bridging = block && target.getPos().getY() < MathHelper.floor(minecraft.player.y);
		if (bridging || event.click && !module.syntheticClick) lockedFace = null;
		if (bridging || !block) return;
		if (!ItemUtils.isBlock(minecraft.player.inventory.getSelectedItem())) return;

		if (target.face == Direction.DOWN) {
			event.cancelled = true;
		} else if (lockedFace == null || target.face == lockedFace || !reachable()) {
			lockedFace = target.face;
			lockedPos = target.getPos();
		} else if (!diagonal(target.face)) {
			event.cancelled = true;
		}
	}

	private boolean reachable() {
		BlockPos front = lockedPos.offset(lockedFace);
		BlockPos pos = minecraft.world.isAir(front) ? lockedPos : front;
		Vec3d eye = minecraft.player.getEyePosition(1.0F);
		double outward = (eye.x - pos.getX() - 0.5D) * lockedFace.getOffsetX()
			+ (eye.y - pos.getY() - 0.5D) * lockedFace.getOffsetY()
			+ (eye.z - pos.getZ() - 0.5D) * lockedFace.getOffsetZ();
		if (outward <= 0.5D) return false;

		double x = Math.max(0.0D, Math.max(pos.getX() - eye.x, eye.x - pos.getX() - 1.0D));
		double y = Math.max(0.0D, Math.max(pos.getY() - eye.y, eye.y - pos.getY() - 1.0D));
		double z = Math.max(0.0D, Math.max(pos.getZ() - eye.z, eye.z - pos.getZ() - 1.0D));
		double reach = minecraft.interactionManager.getReach();
		return x * x + y * y + z * z <= reach * reach;
	}

	private boolean diagonal(Direction face) {
		double yaw = Math.toRadians(minecraft.player.yaw);
		double x = Math.sin(yaw);
		double z = -Math.cos(yaw);
		return Math.min(Math.abs(x), Math.abs(z)) > DIAGONAL_RATIO * Math.hypot(x, z)
			&& along(face, x, z) && along(lockedFace, x, z);
	}

	private static boolean along(Direction face, double x, double z) {
		return face.getOffsetX() * x + face.getOffsetZ() * z > 0.0D;
	}
}
