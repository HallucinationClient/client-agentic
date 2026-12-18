package org.codeberg.illusionclient.feature.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.addon.AddonManager;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.ui.Palette;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

public final class ThemeManager {
	private static final String[] BUILT_IN = {"Dark", "Light"};
	private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve(IllusionClient.ID).resolve("palettes");
	private static Palette palette;
	private static String paletteName;
	private static int paletteAccent, paletteSeed;

	private ThemeManager() {
	}

	public static int seed() {
		ClickGuiModule gui = IllusionClient.MODULES.get(ClickGuiModule.class);
		return gui.color.getRGB() ^ gui.theme.hashCode();
	}

	public static Palette palette(int seed) {
		ClickGuiModule gui = IllusionClient.MODULES.get(ClickGuiModule.class);
		int accent = gui.color.getRGB();
		if (palette != null && paletteName.equals(gui.theme) && paletteAccent == accent && paletteSeed == seed) return palette;

		Palette base = gui.theme.equals("Light") ? Palette.light(accent) : Palette.dark(accent);
		IntFunction<Palette> custom = AddonManager.theme(gui.theme);
		palette = custom != null ? custom.apply(accent) : gui.theme.equals("Dark") || gui.theme.equals("Light") ? base : custom(base, gui.theme);
		if (palette == null) palette = base;
		paletteName = gui.theme;
		paletteAccent = accent;
		paletteSeed = seed;
		return palette;
	}

	public static String[] themes() {
		List<String> names = new ArrayList<>(List.of(BUILT_IN));
		for (String name : AddonManager.themeNames()) {
			if (!names.contains(name)) names.add(name);
		}
		try (var files = Files.list(DIR)) {
			files.map(path -> path.getFileName().toString())
				.filter(name -> name.endsWith(".json"))
				.map(name -> name.substring(0, name.length() - 5))
				.filter(name -> !names.contains(name))
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.forEach(names::add);
		} catch (IOException _) {
		}
		return names.toArray(String[]::new);
	}

	private static Palette custom(Palette base, String name) {
		Path file = DIR.resolve(name + ".json");
		if (!Files.exists(file)) return base;

		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (!parsed.isJsonObject()) return base;
			JsonObject json = parsed.getAsJsonObject();
			return new Palette(
				color(json, "accent", base.accent()),
				color(json, "onAccent", base.onAccent()),
				color(json, "surface", base.surface()),
				color(json, "surfaceLow", base.surfaceLow()),
				color(json, "container", base.container()),
				color(json, "containerHigh", base.containerHigh()),
				color(json, "containerHighest", base.containerHighest()),
				color(json, "primary", base.primary()),
				color(json, "primaryContainer", base.primaryContainer()),
				color(json, "primaryContainerHover", base.primaryContainerHover()),
				color(json, "onPrimaryContainer", base.onPrimaryContainer()),
				color(json, "secondaryContainer", base.secondaryContainer()),
				color(json, "onSecondaryContainer", base.onSecondaryContainer()),
				color(json, "tertiaryContainer", base.tertiaryContainer()),
				color(json, "onTertiaryContainer", base.onTertiaryContainer()),
				color(json, "text", base.text()),
				color(json, "muted", base.muted()),
				color(json, "faint", base.faint()),
				color(json, "divider", base.divider()),
				color(json, "track", base.track()),
				color(json, "tooltip", base.tooltip()),
				color(json, "scrim", base.scrim()),
				color(json, "shadow", base.shadow()));
		} catch (IOException | RuntimeException e) {
			IllusionClient.LOGGER.error("Failed to load theme {}", file, e);
			return base;
		}
	}

	private static int color(JsonObject json, String key, int fallback) {
		if (!(json.get(key) instanceof JsonElement value)) return fallback;
		if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) return value.getAsInt();
		if (!value.isJsonPrimitive()) return fallback;

		String text = value.getAsString().strip();
		if (text.startsWith("#")) text = text.substring(1);
		try {
			return (int) Long.parseLong(text, 16);
		} catch (NumberFormatException _) {
			return fallback;
		}
	}
}
