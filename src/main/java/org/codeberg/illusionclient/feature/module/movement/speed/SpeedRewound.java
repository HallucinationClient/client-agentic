package org.codeberg.illusionclient.feature.module.movement.speed;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.network.packet.s2c.play.PlayerMoveS2CPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.TimerEvent;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.player.MoveEvent;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.util.input.InputState;

import static org.codeberg.illusionclient.feature.module.movement.speed.Speed.direction;
import static org.codeberg.illusionclient.feature.module.movement.speed.Speed.level;
import static org.codeberg.illusionclient.feature.module.movement.speed.Speed.moving;

public class SpeedRewound extends Mode<Speed> {
	private static final double BASE_SPEED = 0.2873D;
	private static final int RECOVER = 0;
	private static final int BOOST = 1;
	private static final int AIR = 2;
	private final Minecraft minecraft = Minecraft.getInstance();

	private float timerSpeed;
	private int phase;
	private int phaseTicks;
	private boolean collided;
	private int stairTicks;
	private double hopLoad;
	private boolean slowHop;
	private boolean slowAfterSetback;
	private long lastSetback;
	private double lastY;

	public SpeedRewound(Speed module) {
		super(module, "Rewound", "Rewound hops on its own with a decaying boost (made for NoCheatPlus on rewound.cc).");
	}

	@Override
	public void onEnable() {
		LocalClientPlayerEntity player = minecraft.player;
		timerSpeed = 1.0F;
		phase = AIR;
		phaseTicks = 2;
		collided = player != null && player.collidingHorizontally;
		hopLoad = 0.0D;
		slowHop = false;
		lastY = player == null ? 0.0D : player.y;
	}

	@Listen
	public void onTimer(TimerEvent event) {
		if (minecraft.player != null && timerSpeed != 1.0F) event.speed = timerSpeed;
	}

	@Listen
	public void onInput(InputEvent event) {
		InputState input = IllusionClient.INPUT.client;
		if (minecraft.player != null && (input.forwardAxis() != 0.0F || input.sidewaysAxis() != 0.0F)) input.jump = false;
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		if ((Object) event.packet() instanceof PlayerMoveS2CPacket) {
			recover(4);
			lastSetback = System.currentTimeMillis();
		}
	}

	@Listen
	public void onMove(MoveEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		boolean stepped = Math.abs(player.y - lastY - 0.5D) < 1.0E-4D;
		lastY = player.y;

		collided = collided || player.collidingHorizontally;
		if (collided) recover(1);
		timerSpeed = module.timer && !collided ? 1.2F : 1.0F;

		if (stepped) stairTicks = 3;
		stairTicks = Math.max(0, stairTicks - 1);
		hopLoad = Math.max(0.0D, hopLoad - (hopLoad > 1.0D ? 0.12D : 0.11D));

		if (!moving(player)) return;

		double y = event.y;
		if (!inLiquid(player) && groundWithin(player, 0.01D)) {
			collided = player.collidingHorizontally;
			if (phase != RECOVER || collided) {
				phase = BOOST;
				if (stairTicks == 0) {
					y = 0.407D + level(player, StatusEffect.JUMP_BOOST) * 0.1D;
					player.velocityY = y;
				}

				hopLoad++;
				slowHop = hopLoad > 1.0D && !slowHop;
				hopLoad = Math.min(hopLoad, 1.12D);
			}
		}

		if (phase == BOOST) slowAfterSetback = !setbackElapsed();

		double[] direction = direction(player);
		double speed = speed(player);
		event.x = direction[0] * speed;
		event.y = y;
		event.z = direction[1] * speed;
		advance();
	}

	private void recover(int ticks) {
		phase = RECOVER;
		phaseTicks = ticks;
	}

	private void advance() {
		switch (phase) {
			case RECOVER -> {
				if (--phaseTicks == 0) phase = BOOST;
			}
			case BOOST -> {
				phase = AIR;
				phaseTicks = 1;
			}
			default -> phaseTicks++;
		}
	}

	private double speed(LocalClientPlayerEntity player) {
		if (inLiquid(player)) return 0.12D;

		double speed;
		if (phase == RECOVER) speed = baseSpeed(player);
		else if (stairTicks > 0) speed = (hopSpeed(player) + 0.0331D) * 0.91D * (0.7D - level(player, StatusEffect.SPEED) * 0.1D);
		else speed = (hopSpeed(player) + 0.0331D) * 0.91D;
		return slowHop ? speed * 0.95D : speed;
	}

	private double hopSpeed(LocalClientPlayerEntity player) {
		if (slowAfterSetback) return phase == BOOST ? 0.0D : 0.2D;

		int level = level(player, StatusEffect.SPEED);
		double floor = baseSpeed(player) + 0.028D * level;
		if (!setbackElapsed() || collided) return floor;

		double first = 0.4145D + level / 12.5D;
		double speed;
		if (phase == BOOST) speed = 0.64D + (level + 0.028D * level) * 0.134D;
		else if (phaseTicks == 1) speed = first;
		else speed = first - phaseTicks / 250.0D;
		return Math.max(speed, floor);
	}

	private boolean setbackElapsed() {
		return System.currentTimeMillis() - lastSetback >= 500L;
	}

	private boolean groundWithin(LocalClientPlayerEntity player, double height) {
		return !minecraft.world.getCollisions(player, player.getShape().moved(0.0D, -height, 0.0D)).isEmpty();
	}

	private static boolean inLiquid(LocalClientPlayerEntity player) {
		return player.isInWater() || player.isInLava();
	}

	private static double baseSpeed(LocalClientPlayerEntity player) {
		return BASE_SPEED * (1.0D + 0.2D * level(player, StatusEffect.SPEED)) / (1.0D + 0.2D * level(player, StatusEffect.SLOWNESS));
	}
}
