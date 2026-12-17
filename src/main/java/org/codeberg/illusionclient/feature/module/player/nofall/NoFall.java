package org.codeberg.illusionclient.feature.module.player.nofall;

import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;

@ModuleInfo(name = "No fall", category = Category.PLAYER)
@Description("Avoids fall damage.")
public class NoFall extends Module {
	public NoFall() {
		modes(new NoFallPacket(this), new NoFallSpoofGround(this), new NoFallLift(this));
	}
}
