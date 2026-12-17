package org.codeberg.illusionclient.api;

import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.ui.Palette;

import java.util.function.IntFunction;

public interface AddonContext {
	String addonId();

	void registerModule(Module module);

	void registerHudElement(HudElement element);

	void registerTheme(String name, IntFunction<Palette> theme);
}
