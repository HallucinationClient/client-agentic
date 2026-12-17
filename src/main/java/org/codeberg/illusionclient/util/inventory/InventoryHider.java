package org.codeberg.illusionclient.util.inventory;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.config.api.Option;
import org.codeberg.illusionclient.feature.module.api.Module;

import java.util.ArrayList;
import java.util.List;

public final class InventoryHider {
	private static List<Entry> entries;
	private static int version = -1;

	private InventoryHider() {
	}

	public static boolean hidden() {
		if (entries == null || version != IllusionClient.MODULES.version) collect();
		for (Entry entry : entries) {
			if (entry.module.isEnabled() && entry.option.getBoolean()) return true;
		}
		return false;
	}

	private static void collect() {
		version = IllusionClient.MODULES.version;
		entries = new ArrayList<>();
		for (Module module : IllusionClient.MODULES.modules) {
			for (Option option : module.options()) {
				if (option.key.equals("hideInventory")) entries.add(new Entry(module, option));
			}
		}
	}

	private record Entry(Module module, Option option) {
	}
}
