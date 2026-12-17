package org.codeberg.illusionclient.feature.module.player.fastplace;

import org.codeberg.illusionclient.feature.module.player.BedWars;
import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.options.KeyBinding;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.player.UseDelayEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.mixin.MinecraftAccessor;
import org.codeberg.illusionclient.util.ItemUtils;
import org.codeberg.illusionclient.util.KeyboardUtils;
import org.codeberg.illusionclient.util.MouseUtils;

@ModuleInfo(name = "Fast place", category = Category.PLAYER)
@Description("Removes the delay between block placements.")
public class FastPlace extends Module {
	private static final float TICKS_PER_SECOND = 20.0F;
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("The most blocks placed per second.")
	@Slider(value = "Maximum CPS", min = 5.0F, max = 20.0F)
	public float maximumCps = 20.0F;

	@Description("Ticks to hold use before placing speeds up.")
	@Slider(value = "Activate delay", min = 0.0F, max = 4.0F)
	public float activateDelay = 0.0F;

	@Description("Only speeds up blocks, not other items.")
	@Check("Blocks only")
	public boolean blocksOnly = true;

	@Description("Places at normal speed on your own bed defense, so you don't waste blocks like obsidian.")
	@Check("Bed defense guard")
	public boolean bedDefenseGuard = true;

	private int heldTicks;
	private float remainder;
	private boolean shortened;
	private boolean released;
	boolean syntheticClick;

	public FastPlace() {
		modes(new Mode<>(this, "Regular", "Regular places on any face."), new FastPlaceSmart(this));
	}

	@Override
	public String details() {
		return super.details() + " " + number(maximumCps) + "cps";
	}

	@Override
	public void onDisable() {
		heldTicks = 0;
		remainder = 0.0F;
		shortened = false;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		KeyBinding useKey = minecraft.options.useKey;
		syntheticClick = false;
		if (!IllusionClient.INPUT.held(useKey)) {
			heldTicks = 0;
			remainder = 0.0F;
			shortened = false;
			return;
		}
		heldTicks++;
		if (!shortened || minecraft.player == null || minecraft.player.isUsingItem()) return;

		int cooldown = ((MinecraftAccessor) minecraft).illusion$useKeyCooldown();
		if (cooldown == 2) {
			tap(useKey, false);
			released = true;
		} else if (cooldown == 1) {
			if (!released) tap(useKey, false);
			tap(useKey, true);
			syntheticClick = true;
		}
	}

	private static void tap(KeyBinding key, boolean pressed) {
		int code = key.getKeyCode();
		if (code < 0) MouseUtils.toggle(code + 100);
		else KeyboardUtils.set(key, pressed);
	}

	@Listen
	public void onUseDelay(UseDelayEvent event) {
		shortened = false;
		released = false;
		if (blocksOnly && !ItemUtils.isBlock(minecraft.player.inventory.getSelectedItem())) return;
		HitResult target = minecraft.crosshairTarget;
		if (bedDefenseGuard && target != null && target.type == HitResult.Type.BLOCK && BedWars.atDefense(target.getPos().offset(target.face))) return;

		float ticks = TICKS_PER_SECOND / maximumCps + remainder;
		int delay = (int) ticks;
		remainder = ticks - delay;

		int untilActive = Math.round(activateDelay) - heldTicks;
		if (untilActive > 0) {
			remainder = 0.0F;
			delay = Math.max(delay, untilActive);
		}
		shortened = delay < event.delay;
		event.delay = Math.min(event.delay, delay);
	}
}
