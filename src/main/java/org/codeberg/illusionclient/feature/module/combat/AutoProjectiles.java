package org.codeberg.illusionclient.feature.module.combat;

import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.FishingBobberEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.entity.living.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.MultiSelect;
import org.codeberg.illusionclient.feature.config.api.RangeSlider;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Rotation;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.util.CombatUtils;
import org.codeberg.illusionclient.util.RotationUtils;
import org.codeberg.illusionclient.util.SimulatedPlayer;

@ModuleInfo(name = "Auto projectiles", category = Category.COMBAT, aliases = {"AutoRod", "AutoSnowball"})
@Description("Throws a fishing rod, snowball or egg at opponents you can't reach with a sword hit, timed to land as they can take damage again. Uses the leftmost one in your hotbar and swaps back as soon as it's going to miss.")
public class AutoProjectiles extends Module {
	private static final double SPEED = 1.5D;
	private static final double HIT_MARGIN = 0.3D;
	private static final double REACH = 3.0D;
	private static final int MAX_FLIGHT = 20;
	private static final int HURT_TICKS = 10;
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Projectiles to throw.")
	@MultiSelect(value = "Items", options = {"Fishing Rod", "Snowballs", "Eggs"})
	public Set<String> items = Set.of("Fishing Rod", "Snowballs", "Eggs");

	@Description("Only throws at opponents this far away.")
	@RangeSlider(value = "Range", min = 0.0F, max = 12.0F)
	public float[] range = {0.0F, 8.0F};

	@Description("Only throws at opponents within this many degrees of your crosshair.")
	@Slider(value = "FOV", min = 0.0F, max = 180.0F)
	public float fov = 60.0F;

	@Description("Throws this many ticks before the opponent can take damage again, so the projectile still lands if they recover early.")
	@Slider(value = "Hurt time lead (ticks)", min = 0.0F, max = 5.0F, step = 1.0F)
	public float hurtTimeLead = 1.0F;

	@Description("Swaps back from the fishing rod once it hits or is going to miss, or after this long. Snowballs and eggs swap back right away.")
	@Requires(value = "items", is = "Fishing Rod")
	@Slider(value = "Rod timeout (ms)", min = 50.0F, max = 1000.0F)
	public float swapBackDelay = 500.0F;

	@Description("Time between throws. Skipped when the thrown projectile is going to miss.")
	@Slider(value = "Cooldown (ms)", min = 0.0F, max = 2000.0F)
	public float cooldown = 600.0F;

	@Description("Only throws while holding a weapon.")
	@Check("Weapons only")
	public boolean weaponsOnly = true;

	private enum Projectile {
		ROD("Fishing Rod", Items.FISHING_ROD, 0.92D, 0.04D),
		SNOWBALL("Snowballs", Items.SNOWBALL, 0.99D, 0.03D),
		EGG("Eggs", Items.EGG, 0.99D, 0.03D);

		final String label;
		final Item item;
		final double drag;
		final double gravity;

		Projectile(String label, Item item, double drag, double gravity) {
			this.label = label;
			this.item = item;
			this.drag = drag;
			this.gravity = gravity;
		}

		static Projectile of(ItemStack stack) {
			if (stack == null) return null;
			for (Projectile projectile : values()) {
				if (projectile.item == stack.getItem()) return projectile;
			}
			return null;
		}
	}

	private enum Stage { IDLE, AIMED, THROWN }

	private Stage stage = Stage.IDLE;
	private Projectile projectile;
	private PlayerEntity target;
	private int timer;
	private boolean spawned;
	private Vec3d hook;
	private Vec3d hookVelocity;
	private final Rotation rotation = new Rotation();
	private final SlotSelector slotSelector = new SlotSelector();

	@Override
	public void onDisable() {
		finish();
		rotation.stopRotating();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		finish();
	}

	@Listen
	public void onInput(InputEvent event) {
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null || minecraft.world == null) return;

		switch (stage) {
			case IDLE -> {
				if (timer > 0) timer--;
				else start(player);
			}
			case AIMED -> {
				ItemStack held = player.inventory.getSelectedItem();
				if (held == null || held.getItem() != projectile.item || !target.isAlive()) {
					finish();
					return;
				}
				if (!rotation.aimed()) {
					float[] angles = lead(player, target);
					if (angles == null || rotation.aimTimedOut()) finish();
					else rotation.aim(angles);
					return;
				}
				minecraft.interactionManager.useItem(player, minecraft.world, held);
				cast(player);
				if (projectile != Projectile.ROD) {
					boolean hits = onCourse();
					finish();
					if (!hits) timer = 0;
					return;
				}
				rotation.release();
				timer = ticks(swapBackDelay);
				stage = Stage.THROWN;
			}
			case THROWN -> {
				FishingBobberEntity bobber = player.fishingBobber;
				if (target.damagedTimer == HURT_TICKS || --timer <= 0 || bobber != null && bobber.hookedEntity != null || !trackHook(bobber)) {
					finish();
				} else if (!onCourse()) {
					finish();
					timer = 0;
				}
			}
		}
	}

	private void start(LocalClientPlayerEntity player) {
		if (minecraft.screen != null || !player.isAlive() || player.getItemInUse() != null || player.fishingBobber != null) return;
		if (weaponsOnly && !Weapons.isHolding(player)) return;

		int slot = projectileSlot(player.inventory);
		if (slot == -1) return;
		projectile = Projectile.of(player.inventory.items[slot]);

		PlayerEntity found = CombatUtils.best(other -> other.isAlive() && CombatUtils.isTarget(other)
			&& CombatUtils.distanceTo(other) >= range[0] && CombatUtils.distanceTo(other) <= range[1]
			&& RotationUtils.angleTo(other, player.yaw, player.pitch) <= fov, CombatUtils::distanceTo);
		float[] angles = found == null ? null : lead(player, found);
		if (angles == null || !slotSelector.select(slot)) return;

		rotation.aim(angles);
		target = found;
		stage = Stage.AIMED;
	}

	private int projectileSlot(PlayerInventory inventory) {
		for (int slot = 0; slot < PlayerInventory.getHotbarSize(); slot++) {
			Projectile type = Projectile.of(inventory.items[slot]);
			if (type != null && items.contains(type.label)) return slot;
		}
		return -1;
	}

	private float[] lead(LocalClientPlayerEntity player, PlayerEntity found) {
		Vec3d eye = player.getEyePosition(1.0F);
		double vx = found.x - found.prevX;
		double vz = found.z - found.prevZ;
		double travelled = 0.0D;
		double speed = SPEED;
		double drop = 0.0D;
		double fall = 0.0D;
		int ticks = 0;
		while (travelled < Math.hypot(found.x + vx * ticks - eye.x, found.z + vz * ticks - eye.z)) {
			if (++ticks > MAX_FLIGHT) return null;
			travelled += speed;
			drop += fall;
			speed *= projectile.drag;
			fall = fall * projectile.drag - projectile.gravity;
		}
		if (IllusionClient.COMBAT.ticksUntilDamageable(found) > ticks + hurtTimeLead) return null;
		if (meleeLands(player, found, ticks)) return null;

		Box box = found.getShape();
		Vec3d point = new Vec3d(
			(box.minX + box.maxX) / 2.0D + vx * ticks,
			(box.minY + box.maxY) / 2.0D - drop,
			(box.minZ + box.maxZ) / 2.0D + vz * ticks);
		return RotationUtils.rotationTo(eye, point);
	}

	private static boolean meleeLands(LocalClientPlayerEntity player, PlayerEntity found, int ticks) {
		int damageable = IllusionClient.COMBAT.ticksUntilDamageable(found);
		SimulatedPlayer self = SimulatedPlayer.of(player);
		Box box = found.getShape();
		double vx = found.x - found.prevX;
		double vz = found.z - found.prevZ;
		for (int tick = 0; tick <= ticks; tick++) {
			if (tick >= damageable && CombatUtils.distanceTo(self.eyePosition(), box) <= REACH) return true;
			self.tick();
			box = box.moved(vx, 0.0D, vz);
		}
		return false;
	}

	private void cast(LocalClientPlayerEntity player) {
		float yaw = rotation.aimYaw();
		Vec3d look = RotationUtils.look(yaw, rotation.aimPitch());
		double radians = Math.toRadians(yaw);
		hook = player.getEyePosition(1.0F).add(-Math.cos(radians) * 0.16D, -0.1D, -Math.sin(radians) * 0.16D);
		hookVelocity = new Vec3d(look.x * SPEED, look.y * SPEED, look.z * SPEED);
		spawned = false;
	}

	private boolean trackHook(FishingBobberEntity bobber) {
		if (bobber != null) {
			spawned = true;
			hook = new Vec3d(bobber.x, bobber.y, bobber.z);
			hookVelocity = new Vec3d(bobber.velocityX, bobber.velocityY, bobber.velocityZ);
			return true;
		}
		if (spawned) return false;

		hook = hook.add(hookVelocity);
		hookVelocity = new Vec3d(hookVelocity.x * projectile.drag, hookVelocity.y * projectile.drag - projectile.gravity, hookVelocity.z * projectile.drag);
		return true;
	}

	private boolean onCourse() {
		Box box = target.getShape().grown(HIT_MARGIN, HIT_MARGIN, HIT_MARGIN);
		double tx = target.x - target.prevX;
		double tz = target.z - target.prevZ;
		Vec3d pos = hook;
		double vx = hookVelocity.x;
		double vy = hookVelocity.y;
		double vz = hookVelocity.z;
		if (box.contains(pos)) return true;
		for (int tick = 0; tick < MAX_FLIGHT; tick++) {
			Vec3d next = pos.add(vx, vy, vz);
			HitResult wall = minecraft.world.rayTrace(pos, next);
			if (box.clip(pos, wall == null ? next : wall.facePos) != null) return true;
			if (wall != null) return false;
			pos = next;
			box = box.moved(tx, 0.0D, tz);
			vx *= projectile.drag;
			vy = vy * projectile.drag - projectile.gravity;
			vz *= projectile.drag;
		}
		return false;
	}

	private void finish() {
		slotSelector.restore();
		if (stage != Stage.IDLE) timer = ticks(cooldown);
		rotation.release();
		target = null;
		hook = null;
		hookVelocity = null;
		stage = Stage.IDLE;
	}
}
