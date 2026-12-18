package org.codeberg.illusionclient.feature.module.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.options.KeyBinding;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.entity.living.mob.monster.Monster;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.PickEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Clicker;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.Recorder;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Rotation;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.mixin.MinecraftAccessor;
import org.codeberg.illusionclient.util.CombatUtils;
import org.codeberg.illusionclient.util.RotationUtils;
import org.codeberg.illusionclient.util.render.EspRenderer;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ModuleInfo(name = "Kill aura", category = Category.COMBAT, aliases = {"SilentAura", "MultiAura"})
@Description("Aims at nearby targets and attacks them.")
public class KillAura extends Module implements Recorder.Target {
	private static final float LEAD_TICKS = 1.0F;
	private static final float FULL_CIRCLE = 360.0F;
	private static final double TARGETING_MARGIN = 0.1D;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Set<LivingEntity> visited = new HashSet<>();
	private final EspRenderer<Void> renderer = new EspRenderer<>();

	@Section("Targeting")
	@Description("Targets players.")
	@Check("Attack players")
	public boolean attackPlayers = true;

	@Description("Targets hostile mobs.")
	@Check("Attack mobs")
	public boolean attackMobs = false;

	@Description("Single keeps one target, Switch picks the best each tick.")
	@Combo(value = "Target mode", options = {"Single", "Switch"})
	public String targetMode = "Switch";

	@Description("Stays on each target this long, then moves to the next one in attack range. 0 always picks the best.")
	@Requires(value = "targetMode", is = "Switch")
	@Slider(value = "Switch delay (ms)", min = 0.0F, max = 1000.0F)
	public float switchDelay = 0.0F;

	@Description("Which target to prefer.")
	@Combo(value = "Sort by", options = {"Distance", "Health", "Hurt time", "Aim angle"})
	public String sortBy = "Distance";

	@Description("Starts aiming at targets within this distance.")
	@Slider(value = "Aim range", min = 0.0F, max = 8.0F)
	public float aimRange = 4.5F;

	@Description("Attacks targets within this distance.")
	@Slider(value = "Attack range", min = 0.0F, max = 6.0F)
	public float attackRange = 3.0F;

	@Description("Swings at the air within this distance when a hit can't land.")
	@Slider(value = "Swing range", min = 0.0F, max = 6.0F)
	public float swingRange = 3.5F;

	@Description("Only targets within this angle of your camera.")
	@Slider(value = "FOV", min = 0.0F, max = FULL_CIRCLE)
	public float fov = FULL_CIRCLE;

	@Section("Aim")
	@Description("Pulls horizontal aim toward the closest edge of the hitbox. 0 is center.")
	@Slider(value = "Horizontal multipoint", min = 0.0F, max = 100.0F)
	public float horizontalMultipoint = 0.0F;

	@Description("Pulls vertical aim toward the closest edge of the hitbox. 0 is eye height.")
	@Slider(value = "Vertical multipoint", min = 0.0F, max = 100.0F)
	public float verticalMultipoint = 0.0F;

	@Description("Wanders the aim point around the hitbox.")
	@Slider(value = "Randomization", min = 0.0F, max = 100.0F)
	public float randomization = 50.0F;

	@Section("Visuals")
	@Description("Draws a box around the target you're attacking.")
	@Check("Highlight target")
	public boolean highlightTarget = false;

	@Description("The color of the target box.")
	@Requires("highlightTarget")
	@ColorPicker("Highlight color")
	public Color highlightColor = new Color(0xFF5555);

	@Description("Draws only the edges of the target box.")
	@Requires("highlightTarget")
	@Check("Outline only")
	public boolean highlightOutline = false;

	@Description("Thickness of the target box edges.")
	@Requires("highlightOutline")
	@Slider(value = "Highlight width", min = 1.0F, max = 10.0F)
	public float highlightWidth = 2.0F;

	private final Clicker clicker = new Clicker();
	private final Recorder recorder = new Recorder(this);
	private final FloatArrayList recordedAimDistances = new FloatArrayList();
	private final FloatArrayList recordedAttackDistances = new FloatArrayList();
	private final FloatArrayList recordedSwingDistances = new FloatArrayList();
	private final FloatArrayList recordedAngles = new FloatArrayList();

	@Section("Conditions")
	@Description("Only works while you hold the attack key.")
	@Check("Require mouse down")
	public boolean requireMouseDown = false;

	@Description("Only attacks while holding a weapon.")
	@Check("Weapons only")
	public boolean weaponsOnly = true;

	@Description("Stops while you are mining a block.")
	@Check("Disable while breaking blocks")
	public boolean breakingBlocks = true;

	@Description("Stops while you block, eat or draw a bow.")
	@Check("Disable while using items")
	public boolean usingItems = false;

	@Description("Skips invisible targets.")
	@Check("Ignore invisibles")
	public boolean ignoreInvisibles = true;

	@Description("Skips targets fully behind blocks and won't hit through them.")
	@Check("Not behind blocks")
	public boolean notBehindBlocks = true;

	private final Rotation rotation = new Rotation();

	private LivingEntity target;
	private long switchedAt;
	private int clicks;

	public KillAura() {
		rotation.turnMode = "Smooth";
		clicker.targetCps = 12.0F;
	}

	public LivingEntity livingTarget() {
		return target;
	}

	public PlayerEntity target() {
		return target instanceof PlayerEntity player ? player : null;
	}

	@Override
	public String details() {
		return targetMode + " " + number(attackRange);
	}

	@Override
	public void onDisable() {
		recorder.finish();
		reset();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		reset();
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		if (recorder.recording()) {
			clicker.stop();
			return;
		}
		if (minecraft.player != null && target != null && !rotation.silent()) rotation.aim(aimPoint(event.partialTicks()));
		if (minecraft.player != null && target != null && highlightTarget) renderHighlight(event.partialTicks());
		if (minecraft.player == null || target == null || !clicker.ready() || CombatUtils.distanceTo(target) > Math.max(effectiveAttack(), effectiveSwing())) {
			clicker.stop();
			clicks = 0;
			return;
		}
		clicker.advance(event.delta());
		clicks += clicker.presses();
	}

	private void renderHighlight(float tickDelta) {
		double x = target.prevX + (target.x - target.prevX) * tickDelta - target.x;
		double y = target.prevY + (target.y - target.prevY) * tickDelta - target.y;
		double z = target.prevZ + (target.z - target.prevZ) * tickDelta - target.z;
		Box box = target.getShape().moved(x, y, z).grown(0.05D, 0.05D, 0.05D);
		renderer.begin();
		if (!highlightOutline) renderer.box3D(box, highlightColor.getRGB());
		renderer.end3D();
		renderer.outline3D(box, highlightColor.getRGB(), highlightWidth);
	}

	@Listen(priority = 1)
	public void onPick(PickEvent event) {
		if (recorder.recording() || minecraft.player == null || target == null) return;
		if (canHit(RotationUtils.look(IllusionClient.ROTATION.sentYaw(), IllusionClient.ROTATION.sentPitch()))) minecraft.crosshairTarget = new HitResult(target);
	}

	@Listen(priority = -1)
	public void onPickAttack(PickEvent event) {
		if (recorder.recording()) return;
		int presses = clicks;
		clicks = 0;
		if (presses == 0 || minecraft.player == null || target == null) return;

		HitResult crosshair = minecraft.crosshairTarget;
		if ((crosshair == null || crosshair.entity != target) && !canSwing()) return;

		IllusionClient.STATS.autoClicks += presses;
		if (minecraft.player.hasItemInUse()) {
			for (; presses > 0; presses--) ((MinecraftAccessor) minecraft).illusion$doAttack();
		} else {
			for (; presses > 0; presses--) KeyBinding.click(minecraft.options.attackKey.getKeyCode());
		}
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (!recorder.recording() || minecraft.player == null) return;
		if (!(event.packet() instanceof PlayerInteractEntityC2SPacket packet) || packet.getAction() != PlayerInteractEntityC2SPacket.Action.ATTACK) return;
		if (!(packet.getInteractTarget(minecraft.world) instanceof PlayerEntity attacked) || !attacked.isAlive()) return;

		float distance = (float) CombatUtils.distanceTo(attacked);
		recordedAttackDistances.add(distance);
		recordedSwingDistances.add(distance);
		recordedAngles.add((float) RotationUtils.angleTo(attacked, minecraft.player.yaw, minecraft.player.pitch));
	}

	@Listen
	public void onInput(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (recorder.recording()) {
			if (player != null && minecraft.crosshairTarget != null && minecraft.crosshairTarget.entity instanceof PlayerEntity hovered && hovered.isAlive()) {
				recordedAimDistances.add((float) CombatUtils.distanceTo(hovered));
				recordedAngles.add((float) RotationUtils.angleTo(hovered, player.yaw, player.pitch));
			}
			target = null;
			rotation.release();
			clicker.stop();
			return;
		}
		if (player == null || minecraft.world == null) return;
		clampRanges();
		target = findTarget(player);
		if (target != null) rotation.aim(aimPoint(1.0F));
		else rotation.release();
	}

	@Override
	public void applyRecording(Recorder recorder) {
		if (recordedAimDistances.size() >= 3) aimRange = Math.clamp(max(recordedAimDistances) + 0.1F, 0.5F, 8.0F);
		if (recordedAttackDistances.size() >= 3) attackRange = Math.clamp(max(recordedAttackDistances) + 0.1F, 0.5F, 6.0F);
		if (recordedSwingDistances.size() >= 3) swingRange = Math.clamp(max(recordedSwingDistances, attackRange) + 0.1F, 0.5F, 6.0F);
		if (recordedAngles.size() >= 3) fov = Math.clamp(max(recordedAngles) * 2.0F + 5.0F, 30.0F, 360.0F);
		if (recorder.hasIntervals()) {
			clicker.clickPattern = "Jitter";
			clicker.targetCps = Math.clamp(recorder.cps(), 1.0F, 25.0F);
			clicker.randomize = true;
		}
		if (recorder.hasRotations()) {
			float speed = Math.clamp(recorder.averageRotationSpeed() * 2.0F, 1.0F, 100.0F);
			rotation.horizontalSpeed = speed;
			rotation.verticalSpeed = speed;
			rotation.acceleration = 100.0F;
		}
	}

	private static float max(FloatArrayList values) {
		float result = 0.0F;
		for (int i = 0; i < values.size(); i++) result = Math.max(result, values.getFloat(i));
		return result;
	}

	private static float max(FloatArrayList values, float fallback) {
		return values.isEmpty() ? fallback : max(values);
	}

	private void clampRanges() {
		if (swingRange > aimRange) swingRange = aimRange;
		if (attackRange > swingRange) attackRange = swingRange;
	}

	private float effectiveAttack() {
		return Math.min(attackRange, effectiveSwing());
	}

	private float effectiveSwing() {
		return Math.min(swingRange, aimRange);
	}

	private Vec3d aimPoint(float partialTicks) {
		return RotationUtils.aimPoint(target,
			CombatUtils.predictedShape(target, partialTicks, LEAD_TICKS), horizontalMultipoint, verticalMultipoint, randomization, rotation.noiseSeed);
	}

	private boolean canHit(Vec3d look) {
		if (!CombatUtils.isHovered(target, look, effectiveAttack(), TARGETING_MARGIN)) return false;
		return !notBehindBlocks || !CombatUtils.isBlocked(target, look, effectiveAttack(), TARGETING_MARGIN);
	}

	private boolean canSwing() {
		HitResult crosshair = minecraft.crosshairTarget;
		return CombatUtils.distanceTo(target) <= effectiveSwing() && crosshair != null && crosshair.type == HitResult.Type.MISS;
	}

	private LivingEntity findTarget(LocalClientPlayerEntity player) {
		if (minecraft.screen != null || !player.isAlive()) return null;
		if (requireMouseDown && !IllusionClient.INPUT.held(minecraft.options.attackKey)) return null;
		if (weaponsOnly && !Weapons.isHolding(player)) return null;
		if (breakingBlocks && minecraft.interactionManager.isMiningBlock()) return null;
		if (usingItems && player.isUsingItem()) return null;

		long now = System.currentTimeMillis();
		boolean cycling = targetMode.equals("Switch") && switchDelay > 0.0F;
		if (target != null && valid(player, target)) {
			if (targetMode.equals("Single")) return target;
			if (cycling && now - switchedAt < switchDelay && inAttackRange(target)) return target;
		}

		List<LivingEntity> options = new ArrayList<>();
		for (Entity entity : minecraft.world.entities) {
			if (entity instanceof LivingEntity other && valid(player, other)) options.add(other);
		}
		if (options.isEmpty()) return null;

		int bestTier = Integer.MAX_VALUE;
		for (LivingEntity other : options) bestTier = Math.min(bestTier, tier(other));
		int chosenTier = bestTier;
		options.removeIf(other -> tier(other) != chosenTier);
		options.sort(Comparator.comparingDouble(other -> CombatUtils.score(other, sortBy, player.yaw, player.pitch)));
		if (!cycling) return options.getFirst();

		visited.retainAll(options);
		if (visited.containsAll(options)) visited.clear();
		LivingEntity next = options.stream().filter(other -> !visited.contains(other)).findFirst().orElseThrow();
		visited.add(next);
		switchedAt = now;
		return next;
	}

	private int tier(LivingEntity other) {
		if (inAttackRange(other)) return 0;
		if (CombatUtils.distanceTo(other) <= effectiveSwing()) return 1;
		return 2;
	}

	private boolean inAttackRange(LivingEntity other) {
		return CombatUtils.distanceTo(other) <= effectiveAttack();
	}

	private boolean valid(LocalClientPlayerEntity player, LivingEntity other) {
		if (other == player || !other.isAlive()) return false;
		if (other instanceof PlayerEntity enemy) {
			if (!attackPlayers || enemy.isSpectator() || !CombatUtils.isTarget(enemy)) return false;
		} else if (!attackMobs || !(other instanceof Monster)) {
			return false;
		}
		if (ignoreInvisibles && other.isInvisible()) return false;
		if (CombatUtils.distanceTo(other) > aimRange) return false;
		if (fov < FULL_CIRCLE && RotationUtils.angleTo(other, player.yaw, player.pitch) * 2.0D > fov) return false;
		return !notBehindBlocks || CombatUtils.isVisible(other);
	}

	private void reset() {
		target = null;
		rotation.stopRotating();
		clicks = 0;
		visited.clear();
		clicker.stop();
	}
}
