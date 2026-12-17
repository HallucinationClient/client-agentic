package org.codeberg.illusionclient.feature.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.TimerEvent;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.AttackEvent;
import org.codeberg.illusionclient.event.player.PickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.util.CombatUtils;
import org.codeberg.illusionclient.util.SimulatedPlayer;
import org.codeberg.illusionclient.util.TickShifter;
import org.codeberg.illusionclient.util.lag.LagManager;

@ModuleInfo(name = "Tick lag", category = Category.COMBAT)
@Description("Pauses you for a few ticks to land the last hit before you leave range. On servers that predict your movement while you lag, like Hypixel, your opponent sees you move out of range.")
public class TickLag extends Module {
	private static final double REACH = 3.0D;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final LagManager.Lag lag = IllusionClient.LAG.createOutbound();
	private final TickShifter shifter = new TickShifter();

	@Description("Longest pause. Longer catches more hits but looks laggier.")
	@Slider(value = "Maximum pause (ms)", min = 50.0F, max = 300.0F)
	public float maximumPause = 100.0F;

	@Description("Cooldown before pausing again.")
	@Slider(value = "Cooldown (s)", min = 0.1F, max = 5.0F)
	public float cooldown = 0.5F;

	@Description("Only activates while the attack key is held.")
	@Check("Left mouse pressed")
	public boolean leftMousePressed = true;

	@Description("Only activates while holding a weapon.")
	@Check("Weapons only")
	public boolean weaponsOnly = false;

	@Description("Releases held packets one at a time instead of all at once.")
	@Check("Gradual release")
	public boolean gradualRelease = false;

	@Description("Time between releasing each held packet.")
	@Requires("gradualRelease")
	@Slider(value = "Release interval (ms)", min = 1.0F, max = 100.0F, step = 1.0F)
	public float releaseInterval = 10.0F;

	private PlayerEntity target;
	private int planned;
	private boolean strike;
	private boolean attacking;
	private long readyAt;

	@Override
	public String details() {
		return number(maximumPause) + " ms";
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
	public void onAttack(AttackEvent event) {
		if (!attacking) return;
		event.resetCooldown = true;
		attacking = false;
	}

	@Listen
	public void onTimer(TimerEvent event) {
		if (planned > 0 && shifter.available() && System.currentTimeMillis() >= readyAt) {
			shifter.freeze(planned);
			lag.hold(Long.MAX_VALUE, gradualRelease ? (long) releaseInterval : 0L);
		}
		planned = 0;

		if (shifter.onTimer(event)) {
			lag.release();
			readyAt = secondsFromNow(cooldown);
			strike = true;
		}
	}

	@Listen
	public void onPick(PickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		attacking = false;
		if (minecraft.world == null || player == null) {
			reset();
			return;
		}

		HitResult crosshair = minecraft.crosshairTarget;
		PlayerEntity hovered = crosshair != null && crosshair.entity instanceof PlayerEntity entity && valid(entity) ? entity : null;
		if (strike) {
			strike = false;
			if (hovered != null && hovered == target && player.getItemInUse() == null) {
				attacking = true;
				KeyBinding.click(minecraft.options.attackKey.getKeyCode());
			}
		}

		target = hovered;
		if (target == null || !conditionsMet(player)) return;
		int wait = IllusionClient.COMBAT.ticksUntilDamageable(target);
		if (wait > 0 && wait <= ticks(maximumPause) && outOfReachAfter(player, wait)) planned = wait;
	}

	private boolean outOfReachAfter(LocalClientPlayerEntity player, int ticks) {
		SimulatedPlayer self = SimulatedPlayer.of(player);
		for (int tick = 0; tick < ticks; tick++) self.tick();

		Vec3d look = player.getRotationVector(1.0F);
		Vec3d eye = self.eyePosition();
		Box box = new Box(target.x - 0.4D, target.y - 0.1D, target.z - 0.4D, target.x + 0.4D, target.y + 1.9D, target.z + 0.4D);
		return box.clip(eye, eye.add(look.x * REACH, look.y * REACH, look.z * REACH)) == null;
	}

	private static boolean valid(PlayerEntity player) {
		return player.isAlive() && !player.isSleeping() && CombatUtils.isTarget(player);
	}

	private boolean conditionsMet(LocalClientPlayerEntity player) {
		if (minecraft.screen != null || !player.isAlive() || player.getItemInUse() != null) return false;
		if (leftMousePressed && !IllusionClient.INPUT.held(minecraft.options.attackKey)) return false;
		return !weaponsOnly || Weapons.isHolding(player);
	}

	private void reset() {
		target = null;
		planned = 0;
		strike = false;
		shifter.reset();
		lag.release();
	}
}
