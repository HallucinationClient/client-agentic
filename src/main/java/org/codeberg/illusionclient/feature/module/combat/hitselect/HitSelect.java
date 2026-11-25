package org.codeberg.illusionclient.feature.module.combat.hitselect;

import org.codeberg.illusionclient.feature.module.combat.sprintreset.SprintReset;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.block.Blocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.event.player.PickEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.player.SwingEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.client.AttackDelay;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.mixin.LivingEntityAccessor;

import java.util.Random;

@ModuleInfo(name = "Hit select", category = Category.COMBAT)
@Description("Cancels clicks that wouldn't deal damage.")
public class HitSelect extends Module {
	private static final int NO_PAUSE = 1001;
	private static final int HURT_TICKS = 10;
	private static final double HIT_SLOWDOWN = 0.4D;
	private static final double MIN_REDUCTION = 0.03D;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Random random = new Random();
	private final BlockPos.Mutable cursor = new BlockPos.Mutable();

	@Description("Replays up to this many held back clicks as soon as the target can take damage again.")
	@Slider(value = "Burst clicks", min = 0.0F, max = 5.0F)
	public float burstClicks = 0.0F;

	@Description("Waits for the server to confirm hits instead of predicting them.")
	@Check("Use server attack time")
	public boolean useServerAttackTime = false;

	@Description("Only cancels clicks while you sprint.")
	@Check("Sprinting")
	public boolean sprinting = false;

	@Description("Only cancels clicks while you hold a weapon.")
	@Check("Holding weapon")
	public boolean holdingWeapon = false;

	@Description("Still plays the swing animation for cancelled clicks.")
	@Check("Fake swing")
	public boolean fakeSwing = false;

	@Description("Chance to cancel a click that wouldn't deal damage.")
	@Slider(value = "Cancel rate in combat (%)", min = 0.0F, max = 100.0F)
	public float cancelRateInCombat = 100.0F;

	@Description("Chance to cancel a swing at the air.")
	@Slider(value = "Cancel rate missed swings (%)", min = 0.0F, max = 100.0F)
	public float cancelRateMissedSwings = 0.0F;

	private boolean decided;
	private boolean cancelling;
	private int undamagedTicks;
	private int clock = NO_PAUSE;
	private boolean serverReset;
	private int waitingHits;
	private Entity target;
	private int held;
	private int heldTick;

	public HitSelect() {
		modes(new HitSelectBurst(this), new HitSelectCriticals(this));
	}

	@Override
	public void onDisable() {
		reset();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		reset();
	}

	@Listen
	public void onPick(PickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		decided = false;
		undamagedTicks = player != null && minecraft.focused && player.damagedTimer == 0 ? undamagedTicks + 1 : 0;
		if (held == 0 || player == null || minecraft.world == null) return;

		HitResult crosshair = minecraft.crosshairTarget;
		if (player.ticks - heldTick > HURT_TICKS || minecraft.screen != null || crosshair == null || crosshair.type != HitResult.Type.ENTITY) {
			held = 0;
			return;
		}
		cancelling = cancel(player);
		decided = true;
		if (cancelling) return;

		for (int clicks = Math.min(held, (int) burstClicks); clicks > 0; clicks--) KeyBinding.click(minecraft.options.attackKey.getKeyCode());
		held = 0;
	}

	@Listen
	public void onSwing(SwingEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null) return;

		if (!decided) {
			cancelling = cancel(player);
			decided = true;
		}
		if (!cancelling) return;

		HitResult crosshair = minecraft.crosshairTarget;
		if (burstClicks >= 1.0F && crosshair != null && crosshair.type == HitResult.Type.ENTITY) {
			held++;
			heldTick = player.ticks;
		}
		event.cancelled = true;
		if (fakeSwing && player.getItemInUse() == null) swingLocally(player);
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null) return;

		if (target != null && target.removed) target = null;
		HitResult crosshair = minecraft.crosshairTarget;
		if (crosshair != null && crosshair.entity instanceof LivingEntity hovered) target = hovered;

		updateClock();
	}

	private boolean cancel(LocalClientPlayerEntity player) {
		if (sprinting && !player.isSprinting()) return false;
		if (holdingWeapon && !Weapons.isHolding(player)) return false;

		HitResult crosshair = minecraft.crosshairTarget;
		if (crosshair == null) return false;
		if (crosshair.type == HitResult.Type.MISS) return roll(cancelRateMissedSwings);
		if (crosshair.type != HitResult.Type.ENTITY || crosshair.entity == null) return false;

		if (!useServerAttackTime) clock = Math.clamp(IllusionClient.COMBAT.hurtTime(crosshair.entity) - 1L, 0, NO_PAUSE);
		int pause = roundRandomly(AttackDelay.ms() / MS_PER_TICK);
		boolean reducing = reducing(player);

		if (mode() instanceof HitSelectCriticals criticals) {
			boolean closer = (!player.onGround || player.velocityY > 0.0D) && reducing;
			boolean cycle = clock < 2 || clock > 8 || useServerAttackTime;
			if (!player.onGround && player.fallDistance > 0.0F && cycle) return false;
			if (closer && (!cycle || criticals.disableDuringKnockback)) return false;
			if (minecraft.world.getBlockState(cursor.set(MathHelper.floor(player.x), MathHelper.floor(player.y), MathHelper.floor(player.z))).getBlock() != Blocks.AIR) return false;
			if (!player.onGround && player.velocityY > 0.0D && !(criticals.onlyWhileDamaged && player.damagedTimer == 0)) return true;
		} else {
			HitSelectBurst burst = (HitSelectBurst) mode();
			boolean zesting = IllusionClient.MODULES.get(SprintReset.class).zestTapping();
			if (reducing && !zesting) return false;
			if (zesting || clock < 15) waitingHits = 0;
			else if (++waitingHits <= ticks(burst.waitForFirstHit)) return true;

			if (undamagedTicks < 10 && !zesting) pause += ticks(burst.hitLaterInTrades);
			if (serverReset) {
				serverReset = false;
				return false;
			}
		}
		return clock + 1 < pause && roll(cancelRateInCombat);
	}

	private static boolean reducing(LocalClientPlayerEntity player) {
		double yaw = Math.toRadians(IllusionClient.ROTATION.sentYaw());
		double forward = -Math.sin(yaw) * player.velocityX + Math.cos(yaw) * player.velocityZ;
		return -forward * HIT_SLOWDOWN > MIN_REDUCTION;
	}

	private void updateClock() {
		if (!useServerAttackTime) return;

		if (target != null && target.isAlive() && ((LivingEntity) target).damagedTimer == HURT_TICKS) {
			clock = 0;
			serverReset = true;
		} else {
			tickClock();
		}
	}

	private void tickClock() {
		clock = Math.min(clock + 1, NO_PAUSE);
	}

	private int roundRandomly(float value) {
		int whole = (int) value;
		return random.nextFloat() < value - whole ? whole + 1 : whole;
	}

	private boolean roll(float percent) {
		return random.nextFloat() * 100.0F < percent;
	}

	private static void swingLocally(LocalClientPlayerEntity player) {
		int duration = ((LivingEntityAccessor) player).illusion$getArmSwingDuration();
		if (player.armSwinging && player.armSwingingTicks >= 0 && player.armSwingingTicks < duration / 2) return;
		player.armSwingingTicks = -1;
		player.armSwinging = true;
	}

	private void reset() {
		decided = false;
		undamagedTicks = 0;
		clock = NO_PAUSE;
		serverReset = false;
		waitingHits = 0;
		target = null;
		held = 0;
	}
}
