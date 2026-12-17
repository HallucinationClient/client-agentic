package org.codeberg.illusionclient.feature.addon;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.AddonContext;
import org.codeberg.illusionclient.api.HudElement;
import org.codeberg.illusionclient.api.IllusionAddon;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.ui.Palette;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.IntFunction;

public final class AddonManager {
	private static final List<IllusionAddon> addons = new ArrayList<>();
	private static final Map<String, IntFunction<Palette>> themes = new LinkedHashMap<>();

	private AddonManager() {
	}

	public static void load() {
		try {
			ServiceLoader.load(IllusionAddon.class).forEach(AddonManager::register);
		} catch (ServiceConfigurationError e) {
			IllusionClient.LOGGER.error("Failed to load addons", e);
		}
	}

	public static void register(IllusionAddon addon) {
		for (IllusionAddon existing : addons) {
			if (existing.id().equals(addon.id())) {
				IllusionClient.LOGGER.warn("Ignoring duplicate addon {}", addon.id());
				return;
			}
		}

		addons.add(addon);
		addon.onInitialize(new Context(addon));
		IllusionClient.LOGGER.info("Loaded addon {} {}", addon.name(), addon.version());
	}

	public static List<IllusionAddon> addons() {
		return addons;
	}

	public static IntFunction<Palette> theme(String name) {
		return themes.get(name);
	}

	public static Set<String> themeNames() {
		return themes.keySet();
	}

	private record Context(IllusionAddon addon) implements AddonContext {
		@Override
		public String addonId() {
			return addon.id();
		}

		@Override
		public void registerModule(Module module) {
			IllusionClient.MODULES.register(module);
		}

		@Override
		public void registerHudElement(HudElement element) {
			IllusionClient.HUD.register(element);
		}

		@Override
		public void registerTheme(String name, IntFunction<Palette> theme) {
			themes.put(name, theme);
		}
	}
}
