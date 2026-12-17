package org.codeberg.illusionclient.feature.module.movement.nojumpdelay;

import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.player.JumpDelayEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.KeyboardUtils;

@ModuleInfo(name = "No jump delay", category = Category.MOVEMENT)
@Description("Removes the jump cooldown while holding jump.")
public class NoJumpDelay extends Module {
	private final Minecraft minecraft = Minecraft.getInstance();

	private int cooldown;

	public NoJumpDelay() {
		modes(new Mode<>(this, "Regular", "Regular jumps on landing."), new NoJumpDelaySmart(this));
	}

	@Override
	public void onDisable() {
		cooldown = 0;
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		cooldown = IllusionClient.INPUT.client.jump ? Math.max(0, cooldown - 1) : 0;
	}

	@Listen
	public void onJumpDelay(JumpDelayEvent event) {
		if (cooldown > 0 && IllusionClient.INPUT.held(minecraft.options.jumpKey)) {
			KeyboardUtils.set(minecraft.options.jumpKey, false);
		}
		cooldown = event.ticks;
		event.ticks = 0;
	}
}
