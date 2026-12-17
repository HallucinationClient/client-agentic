package org.codeberg.illusionclient.feature.module.player.bedaura;

import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.ArmSwingC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerHandActionC2SPacket;
import net.minecraft.network.packet.c2s.play.SelectSlotC2SPacket;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;
import org.codeberg.illusionclient.feature.module.api.Rotation;
import org.codeberg.illusionclient.feature.module.combat.KillAura;
import org.codeberg.illusionclient.util.ItemUtils;
import org.codeberg.illusionclient.util.bed.Bed;

@ModuleInfo(name = "Bed aura", category = Category.PLAYER, aliases = {"BedNuker", "Breaker", "Fucker", "Nuker"})
@Description("Breaks enemy beds in reach.")
public class BedAura extends Module {
	private static final double BED_MID_HEIGHT = 0.28D;
	private final Minecraft minecraft = Minecraft.getInstance();

	private final Rotation rotation = new Rotation();
	private final SlotSelector slotSelector = new SlotSelector();
	private boolean mining;
	private BlockPos digPos;
	private int digTicks;
	private int waitTicks;

	public BedAura() {
		modes(new BedAuraLegit(this), new BedAuraPacket(this), new BedAuraSwap(this));
	}

	public static boolean mining() {
		BedAura module = IllusionClient.MODULES.get(BedAura.class);
		return module.isEnabled() && module.mining;
	}

	@Override
	public void onDisable() {
		stop();
		rotation.stopRotating();
		waitTicks = 0;
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		mining = false;
		digPos = null;
		waitTicks = 0;
		slotSelector.release();
	}

	@Listen
	public void onInput(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		Mode<?> mode = mode();
		boolean packet = mode instanceof BedAuraPacket;
		if (player == null || minecraft.world == null || !packet && (minecraft.screen != null || !player.isAlive()
			|| player.getItemInUse() != null || IllusionClient.MODULES.get(KillAura.class).target() != null)) {
			stop();
			return;
		}
		if (waitTicks > 0) {
			waitTicks--;
			return;
		}

		Vec3d eye = player.getEyePosition(1.0F);
		BlockPos bed = target(eye);
		if (bed == null) {
			stop();
			return;
		}
		if (packet) {
			rotation.release();
			mining = true;
			dig(player, bed, Direction.UP);
			return;
		}
		rotation.aim(center(bed));
		if (!rotation.aimed()) return;

		HitResult hit = rotation.aimedHit();
		if (hit == null || hit.type != HitResult.Type.BLOCK) return;
		BlockPos pos = hit.getPos();
		Direction face = hit.face;
		if (!(mode instanceof BedAuraLegit legit ? legit.breakCover : ((BedAuraSwap) mode).breakCover) && minecraft.world.getBlockState(pos).getBlock() != Blocks.BED) return;

		if (mode instanceof BedAuraLegit legit && legit.autoTool) selectTool(player, pos);
		mining = true;
		if (mode instanceof BedAuraLegit) {
			if (minecraft.interactionManager.tickBlockMining(pos, face)) player.swingArm();
		} else {
			dig(player, pos, face);
		}
	}

	private void dig(LocalClientPlayerEntity player, BlockPos pos, Direction face) {
		if (!pos.equals(digPos)) {
			if (digPos != null) send(player, PlayerHandActionC2SPacket.Action.ABORT_DESTROY_BLOCK, digPos, Direction.DOWN);
			send(player, PlayerHandActionC2SPacket.Action.START_DESTROY_BLOCK, pos, face);
			digPos = pos;
			digTicks = 0;
		} else {
			digTicks++;
		}
		Mode<?> mode = mode();
		if (mode instanceof BedAuraPacket) player.networkHandler.sendPacket(new ArmSwingC2SPacket());
		else player.swingArm();

		int held = player.inventory.selectedSlot;
		int tool = ItemUtils.bestToolSlot(player.inventory, minecraft.world.getBlockState(pos).getBlock());
		int slot = tool == -1 ? held : tool;
		float breakProgress = mode instanceof BedAuraSwap swap ? swap.breakProgress : ((BedAuraPacket) mode).breakProgress;
		if (serverSpeed(player, pos, slot) * (digTicks + 1) < breakProgress / 100.0F) return;

		if (slot != held) player.networkHandler.sendPacket(new SelectSlotC2SPacket(slot));
		send(player, PlayerHandActionC2SPacket.Action.STOP_DESTROY_BLOCK, pos, face);
		if (slot != held) player.networkHandler.sendPacket(new SelectSlotC2SPacket(held));
		digPos = null;
		waitTicks = rotation.serverTicks();
	}

	private float serverSpeed(LocalClientPlayerEntity player, BlockPos pos, int slot) {
		int held = player.inventory.selectedSlot;
		player.inventory.selectedSlot = slot;
		float speed = minecraft.world.getBlockState(pos).getBlock().getMiningSpeed(player, minecraft.world, pos);
		player.inventory.selectedSlot = held;
		return speed;
	}

	private static void send(LocalClientPlayerEntity player, PlayerHandActionC2SPacket.Action action, BlockPos pos, Direction face) {
		player.networkHandler.sendPacket(new PlayerHandActionC2SPacket(action, pos, face));
	}

	private static Vec3d center(BlockPos pos) {
		return new Vec3d(pos.getX() + 0.5D, pos.getY() + BED_MID_HEIGHT, pos.getZ() + 0.5D);
	}

	private BlockPos target(Vec3d eye) {
		double reach = minecraft.interactionManager.getReach();
		double best = reach * reach;
		BlockPos target = null;
		Bed own = IllusionClient.BEDS.own();
		for (Bed bed : IllusionClient.BEDS.beds()) {
			if (bed == own) continue;
			for (BlockPos half : new BlockPos[]{new BlockPos(bed.x, bed.y, bed.z), new BlockPos(bed.footX, bed.y, bed.footZ)}) {
				double distance = eye.squaredDistanceTo(center(half));
				if (distance > best) continue;
				best = distance;
				target = half;
			}
		}
		return target;
	}

	private void selectTool(LocalClientPlayerEntity player, BlockPos pos) {
		int slot = ItemUtils.bestToolSlot(player.inventory, minecraft.world.getBlockState(pos).getBlock());
		if (slot != -1 && slot != player.inventory.selectedSlot) slotSelector.select(slot);
	}

	private void stop() {
		if (mining && minecraft.interactionManager != null) minecraft.interactionManager.stopMiningBlock();
		if (digPos != null && minecraft.player != null) send(minecraft.player, PlayerHandActionC2SPacket.Action.ABORT_DESTROY_BLOCK, digPos, Direction.DOWN);
		digPos = null;
		mining = false;
		slotSelector.restore();
		rotation.release();
	}
}
