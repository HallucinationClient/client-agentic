package org.codeberg.illusionclient.feature.module.movement.noslow;

import org.codeberg.illusionclient.feature.module.movement.Sprint;
import org.codeberg.illusionclient.feature.module.movement.speed.Speed;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.item.UseAction;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.ItemSlowdownEvent;
import org.codeberg.illusionclient.event.player.UpdateSprintEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.MoveUtils;

@ModuleInfo(name = "No slow", category = Category.MOVEMENT)
@Description("Reduces the slowdown from blocking, eating and drawing bows.")
public class NoSlow extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Speed kept while blocking with a sword. 0.2 is vanilla.")
	@Slider(value = "Sword", min = 0.2F, max = 1.0F)
	public float sword = 1.0F;

	@Description("Speed kept while eating or drinking. 0.2 is vanilla.")
	@Slider(value = "Consumables", min = 0.2F, max = 1.0F)
	public float consumables = 1.0F;

	@Description("Speed kept while drawing a bow. 0.2 is vanilla.")
	@Slider(value = "Bow", min = 0.2F, max = 1.0F)
	public float bow = 1.0F;

	@Description("Lets you start sprinting while using an item, and keeps the sprint you had going even when the slowdown would end it.")
	@Check("Sprint")
	public boolean sprint = true;

	@Description("Keeps the sprinting field of view while using an item, so modes that stop and start sprint don't flicker the screen.")
	@Check("Force visual sprint")
	public boolean forceVisualSprint = false;

	private boolean wasSprinting;

	public NoSlow() {
		modes(new Mode<>(this, "Vanilla", "Vanilla only changes the slowdown."), new NoSlowOldNcp(this), new NoSlowSwitch(this),
			new NoSlowAlternating(this, "Grim", false), new NoSlowAlternating(this, "Intave", true));
	}

	@Listen
	public void onItemSlowdown(ItemSlowdownEvent event) {
		if (mode() instanceof NoSlowAlternating alternating && !alternating.unslowedTick) return;
		UseAction action = useAction();
		if (action == UseAction.BLOCK) event.multiplier = sword;
		else if (action == UseAction.EAT || action == UseAction.DRINK) event.multiplier = consumables;
		else if (action == UseAction.BOW) event.multiplier = bow;
	}

	@Listen(priority = -1)
	public void onUpdateSprint(UpdateSprintEvent event) {
		if (mode() instanceof NoSlowAlternating alternating && alternating.stopsSprint
			&& (useAction() != null ? !alternating.unslowedTick : alternating.releaseSlowdown)) {
			event.sprinting = false;
			return;
		}
		LocalClientPlayerEntity player = minecraft.player;
		if (sprint && useAction() != null && !MoveUtils.isSprintBlocked() && canSprint(player)
			&& (wasSprinting || IllusionClient.INPUT.held(minecraft.options.sprintKey))) {
			event.sprinting = true;
		}
		wasSprinting = event.sprinting;
	}

	private static boolean canSprint(LocalClientPlayerEntity player) {
		if (player.input.movementForward <= 0.0F || player.collidingHorizontally || player.hasStatusEffect(StatusEffect.BLINDNESS)) return false;
		return player.getHungerManager().getFoodLevel() > 6 || player.abilities.canFly;
	}

	public static boolean slowsRelease() {
		NoSlow module = IllusionClient.MODULES.get(NoSlow.class);
		return module.isEnabled() && module.mode() instanceof NoSlowAlternating alternating
			&& alternating.releaseSlowdown && module.useAction() == null;
	}

	public static float fovModifier(float fov) {
		NoSlow module = IllusionClient.MODULES.get(NoSlow.class);
		if (!module.isEnabled() || !module.forceVisualSprint) return fov;

		LocalClientPlayerEntity player = Minecraft.getInstance().player;
		if (player == null || module.useAction() == null || player.isSprinting()) return fov;
		return fov * 1.15F;
	}

	UseAction useAction() {
		LocalClientPlayerEntity player = minecraft.player;
		return player != null && player.hasItemInUse() ? player.getItemInUse().getUseAction() : null;
	}
}
