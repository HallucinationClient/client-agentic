package org.codeberg.illusionclient.feature.module.combat.autoblock;

import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class AutoBlockTimed extends Mode<AutoBlock> {
	@Description("How early blocking starts before you can be hit again. Try your ping + 100.")
	@Slider(value = "Maximum hurt time (ms)", min = 50.0F, max = 500.0F)
	public float maximumHurtTime = 200.0F;

	@Description("How long the sword stays blocked. Keep it at least 50 below Maximum Hurt Time.")
	@Slider(value = "Maximum hold duration (ms)", min = 50.0F, max = 450.0F)
	public float maximumHoldDuration = 100.0F;

	@Description("Keeps your sword looking blocked, with block hits if an old animations mod adds them. Only you see it, other players still see you unblock.")
	@Check("Force block animation")
	public boolean forceBlockAnimation = false;

	@Description("Only forces the animation while a player is within Range.")
	@Requires("forceBlockAnimation")
	@Check("Only with target")
	public boolean animationOnlyWithTarget = true;

	@Description("Chance to hold back your unblock so the server thinks you blocked for longer.")
	@Slider(value = "Lag chance (%)", min = 0.0F, max = 100.0F)
	public float lagChance = 0.0F;

	@Description("How long the unblock is held back.")
	@Requires("lagChance")
	@Slider(value = "Lag maximum duration (ms)", min = 50.0F, max = 500.0F)
	public float lagMaximumDuration = 150.0F;

	@Description("Ends the lag as soon as you attack so hits are never delayed.")
	@Requires("lagChance")
	@Check("Prevent delaying attacks")
	public boolean preventDelayingAttacks = true;

	@Description("Blocks again as soon as the lag ends.")
	@Requires("lagChance")
	@Check("Block again immediately")
	public boolean blockAgainImmediately = false;

	@Description("Only blocks while you hold left click.")
	@Check("Left mouse pressed")
	public boolean leftMousePressed = false;

	@Description("Only blocks while you hold right click.")
	@Check("Right mouse pressed")
	public boolean rightMousePressed = false;

	@Description("Only blocks after you took damage.")
	@Check("Damaged")
	public boolean damaged = false;

	public AutoBlockTimed(AutoBlock module) {
		super(module, "Timed", "Timed blocks right before you can be hit again.");
	}
}
