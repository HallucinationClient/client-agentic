package org.codeberg.illusionclient.feature.module.client;

import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.feature.ui.ClickGui;
import org.codeberg.illusionclient.feature.ui.KeybindMenu;

@Description("Opens the keybind list.")
@ObsHidden
@ModuleInfo(name = "Keybinds", category = Category.CLIENT, aliases = {"Binds"})
public class KeybindMenuModule extends Module {
	private KeybindMenu menu;

	@Override
	public void onEnable() {
		if (KeybindMenu.opened()) ClickGui.close();
		else {
			if (menu == null) menu = new KeybindMenu();
			menu.open();
		}
		setEnabled(false);
	}
}
