package org.codeberg.illusionclient.feature.module.visual;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;

@ModuleInfo(name = "View clip", category = Category.VISUAL)
@Description("Lets your third person camera pass through blocks and sit farther away.")
public class ViewClip extends Module {
	@Description("How far the camera sits from you in third person.")
	@Slider(value = "Distance", min = 1.0F, max = 20.0F, step = 0.5F)
	public float distance = 4.0F;

	@Description("Ignores blocks between you and the camera, so it can clip through walls.")
	@Check("Clip through blocks")
	public boolean clip = true;

	public static float distance() {
		ViewClip module = IllusionClient.MODULES.get(ViewClip.class);
		return module.isEnabled() ? module.distance : 4.0F;
	}

	public static boolean clips() {
		ViewClip module = IllusionClient.MODULES.get(ViewClip.class);
		return module.isEnabled() && module.clip;
	}
}
