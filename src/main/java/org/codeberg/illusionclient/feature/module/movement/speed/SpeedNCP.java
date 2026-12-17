package org.codeberg.illusionclient.feature.module.movement.speed;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.TimerEvent;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.player.MoveEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.util.input.InputState;

import static org.codeberg.illusionclient.feature.module.movement.speed.Speed.direction;
import static org.codeberg.illusionclient.feature.module.movement.speed.Speed.level;
import static org.codeberg.illusionclient.feature.module.movement.speed.Speed.moving;

public class SpeedNCP extends Mode<Speed> {
	private static final double JUMP_VELOCITY = 0.42F;
	private static final double SPEED_CONSTANT = 0.199999999D;
	private static final double GROUND_CONSTANT = 0.281D;
	private static final double AIR_CONSTANT = 0.2D;
	private static final double BOOST_CONSTANT = 0.00718D;
	private static final double PULL_DOWN = 0.1523351824467155D;
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Pulls you down mid-hop so you land sooner.")
	@Check("Pull down")
	public boolean pullDown = true;

	@Description("How hard Pull Down pulls.")
	@Requires("pullDown")
	@Slider(value = "Pull multiplier", min = 0.01F, max = 10.0F, step = 0.01F)
	public float pullMultiplier = 1.0F;

	@Description("Ticks in the air before Pull Down kicks in.")
	@Requires("pullDown")
	@Slider(value = "Pull tick", min = 1.0F, max = 9.0F, step = 1.0F)
	public float pullTick = 5.0F;

	@Description("Also pulls you down while rising after taking a hit.")
	@Requires("pullDown")
	@Check("Pull on hurt")
	public boolean pullOnHurt = true;

	@Description("Nudges your speed up every tick while moving.")
	@Check("Boost")
	public boolean boost = true;

	@Description("How strong Boost is.")
	@Requires("boost")
	@Slider(value = "Boost multiplier", min = 0.01F, max = 10.0F, step = 0.01F)
	public float boostMultiplier = 1.0F;

	@Description("Speeds you up after taking a hit. Can flag alongside Criticals.")
	@Check("Damage boost")
	public boolean damageBoost = true;

	@Description("Jumps slightly lower.")
	@Check("Low hop")
	public boolean lowHop = true;

	@Description("Steers toward your input while airborne.")
	@Check("Air strafe")
	public boolean airStrafe = true;

	private float timerSpeed;
	private int ticksInAir;

	public SpeedNCP(Speed module) {
		super(module, "NCP", "NCP bunny hops and strafes (made for NoCheatPlus).");
	}

	@Override
	public void onEnable() {
		timerSpeed = 1.0F;
		ticksInAir = 0;
	}

	@Listen
	public void onTimer(TimerEvent event) {
		if (minecraft.player != null && timerSpeed != 1.0F) event.speed = timerSpeed;
	}

	@Listen
	public void onInput(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		InputState input = IllusionClient.INPUT.client;
		if (player != null && player.onGround && (input.forwardAxis() != 0.0F || input.sidewaysAxis() != 0.0F)) input.jump = true;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;

		if (pullDown) pullDown(player);
		boolean moving = moving(player);
		if (boost && moving) {
			player.velocityX *= 1.0D + BOOST_CONSTANT * boostMultiplier;
			player.velocityZ *= 1.0D + BOOST_CONSTANT * boostMultiplier;
		}

		int amplifier = Math.max(0, level(player, StatusEffect.SPEED) - 1);
		if (moving) {
			if (player.onGround) {
				strafe(player, Math.max(horizontalSpeed(player), GROUND_CONSTANT + SPEED_CONSTANT * amplifier), 1.0D);
			} else if (airStrafe) {
				strafe(player, Math.max(horizontalSpeed(player), AIR_CONSTANT + SPEED_CONSTANT * amplifier), 0.7D);
			}
		}
		timerSpeed = module.timer ? 1.08F : 1.0F;
		if (damageBoost && player.damagedTimer >= 1) strafe(player, Math.max(horizontalSpeed(player), 0.5D), 1.0D);
	}

	@Listen
	public void onMove(MoveEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (lowHop && player.onGround && Math.abs(player.velocityY - jumpVelocity(player)) < 1.0E-6D) {
			player.velocityY = 0.4D;
			event.y = 0.4D;
		}
	}

	private void pullDown(LocalClientPlayerEntity player) {
		if (player.onGround) {
			ticksInAir = 0;
			return;
		}
		if (++ticksInAir == (int) pullTick) {
			strafe(player, horizontalSpeed(player), 1.0D);
			player.velocityY -= PULL_DOWN * pullMultiplier;
		}
		if (pullOnHurt && player.damagedTimer >= 5 && player.velocityY >= 0.0D) player.velocityY -= 0.1D;
	}

	private static void strafe(LocalClientPlayerEntity player, double speed, double strength) {
		double[] direction = direction(player);
		player.velocityX = player.velocityX * (1.0D - strength) + direction[0] * speed * strength;
		player.velocityZ = player.velocityZ * (1.0D - strength) + direction[1] * speed * strength;
	}

	private static double horizontalSpeed(LocalClientPlayerEntity player) {
		return Math.hypot(player.velocityX, player.velocityZ);
	}

	private static double jumpVelocity(LocalClientPlayerEntity player) {
		return JUMP_VELOCITY + level(player, StatusEffect.JUMP_BOOST) * 0.1F;
	}
}
