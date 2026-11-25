package org.codeberg.illusionclient.feature.module.combat.autoblock;

import org.codeberg.illusionclient.feature.module.combat.KillAura;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.AttackEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.CombatUtils;
import org.codeberg.illusionclient.util.KeyboardUtils;
import org.codeberg.illusionclient.util.MouseUtils;
import org.codeberg.illusionclient.util.lag.LagManager;

import java.util.Random;

@ModuleInfo(name = "Auto block", category = Category.COMBAT)
@Description("Blocks with your sword right before you can take damage again, or the whole time Kill Aura attacks.")
public class AutoBlock extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();
	private final LagManager.Lag lag = IllusionClient.LAG.createOutbound();
	private final Random random = new Random();

	@Description("Starts blocking when a player is this close. Above 3.5 you may get comboed.")
	@Slider(value = "Range", min = 0.0F, max = 8.0F)
	public float range = 3.0F;

	private boolean blocking;
	private boolean useHeld;
	private long blockedAt;
	private long lagEndsAt;

	public AutoBlock() {
		modes(new AutoBlockTimed(this), new Mode<>(this, "Full", "Full keeps blocking the whole time Kill Aura has a target in Range."));
	}

	@Override
	public String details() {
		return super.details() + " " + number(range);
	}

	@Override
	public void onDisable() {
		reset();
	}

	public boolean forcesBlockAnimation() {
		return isEnabled() && mode() instanceof AutoBlockTimed timed && timed.forceBlockAnimation && holdingSword(minecraft.player)
			&& (!timed.animationOnlyWithTarget || targetInRange());
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		reset();
	}

	@Listen
	public void onAttack(AttackEvent event) {
		if (lagEndsAt != 0L && mode() instanceof AutoBlockTimed timed && timed.preventDelayingAttacks) lag.release();
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null || minecraft.screen != null) {
			reset();
			return;
		}
		if (!(mode() instanceof AutoBlockTimed timed)) {
			fullBlock(player);
			return;
		}

		long now = System.currentTimeMillis();
		boolean held = IllusionClient.INPUT.held(minecraft.options.useKey);
		if (held != useHeld) {
			useHeld = held;
			restore();
			blocking = held && timed.rightMousePressed;
			if (blocking) blockedAt = now;
		}

		if (lagEndsAt != 0L && (now >= lagEndsAt || timed.preventDelayingAttacks && IllusionClient.INPUT.held(minecraft.options.attackKey))) {
			lag.release();
			lagEndsAt = 0L;
			if (timed.blockAgainImmediately && shouldBlock(player, timed)) block(true, now);
		}

		if (blocking) {
			if (!shouldBlock(player, timed) || now - blockedAt >= timed.maximumHoldDuration) unblock(now, timed);
			return;
		}
		if (lagEndsAt == 0L && now - blockedAt >= timed.maximumHurtTime && shouldBlock(player, timed)) block(true, now);
	}

	private boolean shouldBlock(LocalClientPlayerEntity player, AutoBlockTimed timed) {
		if (!player.isAlive() || (timed.rightMousePressed ? !useHeld : useHeld)) return false;
		if (!holdingSword(player)) return false;
		if (timed.leftMousePressed && !IllusionClient.INPUT.held(minecraft.options.attackKey)) return false;
		if (timed.damaged && player.damagedTimer == 0) return false;

		float untilHittable = Math.max(0, player.invulnerableTimer - player.invulnerableTicks / 2) * MS_PER_TICK;
		if (untilHittable > timed.maximumHurtTime) return false;
		return targetInRange();
	}

	private void fullBlock(LocalClientPlayerEntity player) {
		LivingEntity target = IllusionClient.MODULES.get(KillAura.class).livingTarget();
		boolean shouldBlock = target != null && holdingSword(player) && CombatUtils.distanceTo(target) <= range
			&& !IllusionClient.INPUT.held(minecraft.options.useKey);
		if (shouldBlock == blocking) return;
		if (shouldBlock) {
			block(true, System.currentTimeMillis());
		} else {
			restore();
			blocking = false;
		}
	}

	private boolean holdingSword(LocalClientPlayerEntity player) {
		ItemStack stack = player.getItemInHand();
		return stack != null && stack.getItem() instanceof SwordItem;
	}

	private boolean targetInRange() {
		return CombatUtils.best(other -> other.isAlive() && CombatUtils.isTarget(other) && CombatUtils.distanceTo(other) <= range,
			CombatUtils::distanceTo) != null;
	}

	private void unblock(long now, AutoBlockTimed timed) {
		block(false, now);
		if (random.nextFloat() * 100.0F < timed.lagChance) {
			lag.hold((long) timed.lagMaximumDuration);
			lagEndsAt = now + (long) timed.lagMaximumDuration;
		}
	}

	private void block(boolean pressed, long now) {
		KeyBinding key = minecraft.options.useKey;
		int code = key.getKeyCode();
		if (code < 0) MouseUtils.toggle(code + 100);
		else KeyboardUtils.set(key, pressed);
		blocking = pressed;
		if (pressed) blockedAt = now;
	}

	private void restore() {
		KeyBinding key = minecraft.options.useKey;
		int code = key.getKeyCode();
		if (code < 0) MouseUtils.resync(code + 100);
		else KeyboardUtils.set(key, IllusionClient.INPUT.held(key));
	}

	private void reset() {
		if (blocking != useHeld) restore();
		blocking = false;
		useHeld = false;
		lag.release();
		lagEndsAt = 0L;
		blockedAt = 0L;
	}
}
