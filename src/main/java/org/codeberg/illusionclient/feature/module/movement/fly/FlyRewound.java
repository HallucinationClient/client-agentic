package org.codeberg.illusionclient.feature.module.movement.fly;

import org.codeberg.illusionclient.feature.module.movement.Timer;
import org.codeberg.illusionclient.feature.module.movement.speed.Speed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.entity.living.effect.StatusEffectInstance;
import net.minecraft.network.Connection;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.s2c.play.EntityVelocityS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerMoveS2CPacket;
import org.codeberg.illusionclient.event.TimerEvent;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.MoveEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.mixin.PlayerMoveC2SPacketAccessor;
import org.codeberg.illusionclient.util.MoveUtils;

public class FlyRewound extends Mode<Fly> {
	private static final double BASE_SPEED = 0.2873D;
	private static final double DAMAGE_OFFSET = 0.425D;
	private static final int DAMAGE_ITERATIONS = (int) Math.ceil(3.0D / DAMAGE_OFFSET);
	private static final int START = 0;
	private static final int DAMAGED = 1;
	private static final int LAUNCH = 2;
	private static final int BOOST = 3;
	private static final int FLYING = 4;
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Reports you as always on the ground.")
	@Check("Spoof ground")
	public boolean spoofGround = false;

	@Description("Starting speed as a multiple of normal speed.")
	@Slider(value = "Speed", min = 3.5F, max = 5.5F)
	public float speed = 4.2F;

	@Description("How slowly the speed wears off. Higher keeps it longer.")
	@Slider(value = "Decay", min = 159.0F, max = 600.0F, step = 1.0F)
	public float decay = 159.0F;

	@Description("Game speed at the start of the flight. It eases back to normal over Boost Ticks.")
	@Slider(value = "Boost timer", min = 1.0F, max = 3.5F)
	public float boostTimer = 2.0F;

	@Description("How many ticks the timer boost lasts.")
	@Slider(value = "Boost ticks", min = 1.0F, max = 40.0F, step = 1.0F)
	public float boostTicks = 15.0F;

	@Description("Keeps the game slightly sped up after the boost.")
	@Check("Timer")
	public boolean timer = false;

	private int stage;
	private double moveSpeed;
	private Double motionY;
	private int boostTick;
	private float timerSpeed;

	public FlyRewound(Fly module) {
		super(module, "Rewound", "Rewound damages you, then glides with a decaying speed boost (made for NoCheatPlus).");
	}

	@Override
	public void onEnable() {
		stage = START;
		moveSpeed = 0.0D;
		motionY = null;
		boostTick = Integer.MAX_VALUE;
		timerSpeed = 1.0F;
	}

	@Override
	public void onDisable() {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;
		player.velocityX = 0.0D;
		player.velocityZ = 0.0D;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return;

		switch (stage) {
			case START -> {
				if (player.onGround) {
					selfDamage(player);
					stage = DAMAGED;
				} else {
					boost(player);
				}
			}
			case DAMAGED -> {
				moveSpeed = baseSpeed(player, 0.3D);
				stage = LAUNCH;
			}
			case LAUNCH -> {
				moveSpeed = currentSpeed(player) * 2.149D;
				motionY = 0.3999D;
				stage = BOOST;
			}
			case BOOST -> boost(player);
			default -> {
				double current = currentSpeed(player);
				moveSpeed = current - current / decay;
				motionY = 0.0D;
				if (!nearGround(player)) player.setPosition(player.x, player.y - 1.0E-14D, player.z);
				requestTimer();
			}
		}
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		Object packet = event.packet();
		if (player == null) return;

		if (packet instanceof EntityVelocityS2CPacket velocity && velocity.getId() == player.getNetworkId()) {
			event.cancelled = true;
		} else if (packet instanceof PlayerMoveS2CPacket) {
			moveSpeed = baseSpeed(player, BASE_SPEED);
			boostTick = Integer.MAX_VALUE;
		}
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (spoofGround && minecraft.player != null && event.packet() instanceof PlayerMoveC2SPacket move) {
			((PlayerMoveC2SPacketAccessor) move).illusion$setOnGround(true);
		}
	}

	@Listen
	public void onMove(MoveEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (motionY != null) {
			player.velocityY = motionY;
			event.y = motionY;
			motionY = null;
		}

		double[] direction = MoveUtils.inputDirection(player);
		double length = Math.hypot(direction[0], direction[1]);
		double horizontal = Math.max(moveSpeed, baseSpeed(player, BASE_SPEED));
		event.x = length == 0.0D ? 0.0D : direction[0] / length * horizontal;
		event.z = length == 0.0D ? 0.0D : direction[1] / length * horizontal;
	}

	@Listen
	public void onTimer(TimerEvent event) {
		if (minecraft.player != null) event.speed = timerSpeed;
	}

	private void boost(LocalClientPlayerEntity player) {
		moveSpeed = baseSpeed(player, BASE_SPEED) * speed;
		boostTick = 0;
		requestTimer();
		stage = FLYING;
	}

	private void requestTimer() {
		float normal = timer ? 1.0766F : 1.0F;
		timerSpeed = boostTick < boostTicks && boostTimer > normal
			? boostTimer - (boostTimer - normal) * boostTick / boostTicks
			: normal;
		if (boostTick < Integer.MAX_VALUE) boostTick++;
	}

	private void selfDamage(LocalClientPlayerEntity player) {
		Connection connection = player.networkHandler.getConnection();
		for (int i = 0; i <= DAMAGE_ITERATIONS; i++) {
			connection.send(new PlayerMoveC2SPacket.Position(player.x, player.y + DAMAGE_OFFSET, player.z, false));
			connection.send(new PlayerMoveC2SPacket.Position(player.x, player.y, player.z, i == DAMAGE_ITERATIONS));
		}
	}

	private double currentSpeed(LocalClientPlayerEntity player) {
		boolean moving = player.input.movementForward != 0.0F || player.input.movementSideways != 0.0F;
		return player.collidingHorizontally || !moving ? baseSpeed(player, BASE_SPEED) : moveSpeed;
	}

	private boolean nearGround(LocalClientPlayerEntity player) {
		return !minecraft.world.getCollisions(player, player.getShape().moved(0.0D, -1.0E-4D, 0.0D)).isEmpty();
	}

	private static double baseSpeed(LocalClientPlayerEntity player, double base) {
		StatusEffectInstance effect = player.getEffectInstance(StatusEffect.SPEED);
		return effect == null ? base : base * (1.0D + 0.2D * (effect.getAmplifier() + 1));
	}
}
