package org.codeberg.illusionclient.feature.module.combat.velocity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityVelocityS2CPacket;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.util.CombatUtils;

import java.util.Random;

@ModuleInfo(name = "Velocity", category = Category.COMBAT)
@Description("Reduces the knockback you take.")
public class Velocity extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();
	final Random random = new Random();

	@Description("Chance to activate.")
	@Slider(value = "Chance (%)", min = 0.0F, max = 100.0F)
	public float chance = 80.0F;

	@Description("Only activates while looking at a player.")
	@Check("Looking at player")
	public boolean lookingAtPlayer = true;

	@Description("Only works when pressing forward.")
	@Check("Moving forward")
	public boolean movingForward = false;

	@Description("Only activates while the attack key is held.")
	@Check("Left mouse pressed")
	public boolean leftMousePressed = true;

	@Description("Only activates while holding a weapon.")
	@Check("Weapons only")
	public boolean weaponsOnly = true;

	@Description("Only activates while sprinting.")
	@Check("Sprinting")
	public boolean sprinting = true;

	public Velocity() {
		modes(new VelocityJump(this), new VelocityRegular(this), new VelocityIgnore(this));
	}

	EntityVelocityS2CPacket knockback(PacketReceiveEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || !((Packet<?>) event.packet() instanceof EntityVelocityS2CPacket packet) || packet.getId() != player.getNetworkId()) return null;
		if (player.damagedTimer != player.damagedTime) return null;
		if (!conditionsMet(player) || random.nextFloat() * 100.0F >= chance) return null;
		return packet;
	}

	private boolean hasTarget() {
		HitResult crosshair = minecraft.crosshairTarget;
		return crosshair != null && crosshair.entity instanceof PlayerEntity hovered && CombatUtils.isTarget(hovered);
	}

	private boolean conditionsMet(LocalClientPlayerEntity player) {
		if (minecraft.screen != null || !player.isAlive() || player.isSleeping()) return false;
		if (weaponsOnly && !Weapons.isHolding(player)) return false;
		if (leftMousePressed && !IllusionClient.INPUT.held(minecraft.options.attackKey)) return false;
		if (lookingAtPlayer && !hasTarget()) return false;
		if (movingForward && IllusionClient.INPUT.player.forwardAxis() <= 0.0F) return false;
		return !sprinting || player.isSprinting();
	}
}
