package org.codeberg.illusionclient.feature.module.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.living.LivingEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.CombatUtils;

@ModuleInfo(name = "Anti invis", category = Category.VISUAL)
@Description("Renders invisible players, either translucent or completely solid.")
public class AntiInvis extends Module {
	@Description("Translucent draws invisible players like the backtrack ghost. Solid draws them like they aren't invisible at all.")
	@Combo(value = "Mode", options = {"Translucent", "Solid"})
	public String mode = "Translucent";

	@Description("How visible translucent players are.")
	@Requires(value = "mode", is = "Translucent")
	@Slider(value = "Opacity", min = 5.0F, max = 100.0F, step = 1.0F)
	public float opacity = 50.0F;

	@Description("Only renders targets, skipping friends, teammates and ignored players.")
	@Check("Targets only")
	public boolean targetsOnly = false;

	public static boolean applies(LivingEntity entity) {
		AntiInvis module = IllusionClient.MODULES.get(AntiInvis.class);
		if (!module.isEnabled() || !(entity instanceof PlayerEntity player)) return false;
		if (!player.isInvisible() || player == Minecraft.getInstance().player) return false;
		return !module.targetsOnly || CombatUtils.isTarget(player);
	}

	public static boolean solid(LivingEntity entity) {
		return IllusionClient.MODULES.get(AntiInvis.class).mode.equals("Solid");
	}

	public static float opacity() {
		return Math.clamp(IllusionClient.MODULES.get(AntiInvis.class).opacity / 100.0F, 0.05F, 1.0F);
	}
}
