package org.codeberg.illusionclient.feature.module.movement.fly;

import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;

@ModuleInfo(name = "Fly", category = Category.MOVEMENT)
@Description("Lets you fly.")
public class Fly extends Module {
	public Fly() {
		modes(new FlyRewound(this), new FlyVanilla(this), new FlyVerus(this));
	}
}
