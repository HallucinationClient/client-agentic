package org.codeberg.illusionclient.feature.hud;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.platform.GlStateManager;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.HudElement;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.KeyPressEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.visual.ModOverlay;
import org.codeberg.illusionclient.feature.module.visual.Notifications;
import org.codeberg.illusionclient.feature.module.visual.TargetHud;
import org.codeberg.illusionclient.feature.ui.HudEditor;
import org.codeberg.illusionclient.util.HiddenLayer;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;

public final class HudManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private final Path file = FabricLoader.getInstance().getConfigDir().resolve(IllusionClient.ID).resolve("hud.json");
	private final Path addons = FabricLoader.getInstance().getConfigDir().resolve(IllusionClient.ID).resolve("addons");
	private final Path themes = FabricLoader.getInstance().getConfigDir().resolve(IllusionClient.ID).resolve("themes");
	private final List<HudElement> elements = new ObjectArrayList<>();
	private final List<JsonHudElement> jsonElements = new ObjectArrayList<>();
	private final Reference2ObjectMap<HudElement, HudElementState> states = new Reference2ObjectOpenHashMap<>();
	private final HudTargets targets = new HudTargets();
	private JsonObject layout = new JsonObject();
	private String[] themeNames;

	public HudManager() {
		load();
		register(new TextElement("watermark", "Watermark", IllusionClient.NAME));
		TargetHud targetHud = IllusionClient.MODULES.get(TargetHud.class);
		registerModule(targetHud, targetHud::hudWidth, targetHud::hudHeight, 0.4F, 0.8F);
		ModOverlay overlay = IllusionClient.MODULES.get(ModOverlay.class);
		ModuleHudElement overlayElement = registerModule(overlay, overlay::hudWidth, overlay::hudHeight, 0.75F, 0.02F);
		overlayElement.offsets(overlay::anchorOffsetX, overlay::anchorOffsetY);
		Notifications notifications = IllusionClient.MODULES.get(Notifications.class);
		registerModule(notifications, notifications::hudWidth, notifications::hudHeight, 0.98F, 0.98F);
		IllusionClient.BUS.subscribe(this);
		IllusionClient.BUS.subscribe(targets);
		reloadJson();
	}

	public void reloadJson() {
		Map<String, HudElementState> previous = new HashMap<>();
		for (JsonHudElement element : jsonElements) {
			previous.put(element.id(), state(element));
		}
		for (JsonHudElement element : jsonElements) {
			elements.remove(element);
			states.remove(element);
		}
		jsonElements.clear();

		for (JsonHudElement element : JsonHudElement.load(addons)) {
			int before = elements.size();
			register(element);
			if (elements.size() == before) continue;

			jsonElements.add(element);
			HudElementState state = state(element);
			HudElementState old = previous.get(element.id());
			if (old != null) {
				state.x = old.x;
				state.y = old.y;
				state.scale = old.scale;
				state.enabled = old.enabled;
			} else if (!layout.has(element.id())) {
				state.x = element.defaultX() >= 0.0F ? element.defaultX() : 0.02F;
				state.y = element.defaultY() >= 0.0F ? element.defaultY() : 0.06F + jsonElements.size() * 0.05F;
			}
		}
	}

	public ModuleHudElement registerModule(Module module, DoubleSupplier width, DoubleSupplier height, float x, float y) {
		ModuleHudElement element = new ModuleHudElement(module, width, height);
		register(element);
		if (!layout.has(element.id())) {
			HudElementState state = state(element);
			state.x = x;
			state.y = y;
		}
		return element;
	}

	public HudElementState moduleState(Module module) {
		for (HudElement element : elements) {
			if (element instanceof ModuleHudElement entry && entry.module() == module) return state(element);
		}
		return null;
	}

	public void register(HudElement element) {
		for (HudElement existing : elements) {
			if (existing.id().equals(element.id())) return;
		}

		elements.add(element);
		HudElementState state = new HudElementState(element.id());
		states.put(element, state);
		if (layout.get(element.id()) instanceof JsonObject entry) read(element, state, entry);
	}

	public void remove(HudElement element) {
		elements.remove(element);
		states.remove(element);
		save();
	}

	public List<HudElement> elements() {
		return elements;
	}

	public HudElementState state(HudElement element) {
		return states.get(element);
	}

	@Listen
	public void onRender2D(Render2DEvent.Post event) {
		if (Minecraft.getInstance().options.hideGui || elements.isEmpty() || HudEditor.editing()) return;

		boolean any = false;
		for (HudElement element : elements) {
			if (state(element).enabled) any = true;
		}
		if (!any) return;

		HiddenLayer.begin();
		for (HudElement element : elements) {
			HudElementState state = state(element);
			if (!state.enabled) continue;

			element.render(state, state.x * event.window().getWidth(), state.y * event.window().getHeight());
		}
		CANVAS.flush();
		GlStateManager.enableBlend();
		HiddenLayer.end();
	}

	@Listen(priority = 1)
	public void onKey(KeyPressEvent event) {
		if (!event.down() || Minecraft.getInstance().screen != null || HudEditor.editing()) return;
		for (HudElement element : elements) {
			HudElementState state = state(element);
			if (state.enabled && element.onKey(event.key())) return;
		}
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		if (Minecraft.getInstance().options.hideGui) return;
		for (HudElement element : elements) {
			if (state(element).enabled) element.onTick();
		}
	}

	private void load() {
		if (!Files.exists(file)) return;
		try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (parsed.isJsonObject()) layout = parsed.getAsJsonObject();
		} catch (IOException | RuntimeException e) {
			IllusionClient.LOGGER.error("Failed to load {}", file, e);
		}
	}

	public synchronized void save() {
		JsonObject root = snapshot();
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
				GSON.toJson(root, writer);
			}
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
			layout = root;
		} catch (IOException e) {
			IllusionClient.LOGGER.error("Failed to save {}", file, e);
		}
	}

	public JsonObject snapshot() {
		JsonObject root = new JsonObject();
		for (HudElement element : elements) {
			HudElementState state = state(element);
			JsonObject entry = new JsonObject();
			entry.addProperty("x", state.x);
			entry.addProperty("y", state.y);
			entry.addProperty("scale", state.scale);
			entry.addProperty("enabled", state.enabled);
			JsonObject settings = new JsonObject();
			element.save(settings);
			entry.add("settings", settings);
			root.add(element.id(), entry);
		}
		return root;
	}

	public String[] themes() {
		if (themeNames != null) return themeNames;
		List<String> names = new ArrayList<>();
		try (var files = Files.list(themes)) {
			files.map(path -> path.getFileName().toString())
				.filter(name -> name.endsWith(".json"))
				.map(name -> name.substring(0, name.length() - 5))
				.filter(name -> isProfile(themes.resolve(name + ".json")))
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.forEach(names::add);
		} catch (IOException _) {
		}
		themeNames = names.toArray(String[]::new);
		return themeNames;
	}

	public void reloadThemes() {
		themeNames = null;
	}

	public boolean applyTheme(String name) {
		Path theme = themes.resolve(name + ".json");
		if (!Files.exists(theme)) return false;
		try (Reader reader = Files.newBufferedReader(theme, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			if (!parsed.isJsonObject()) return false;
			JsonObject root = parsed.getAsJsonObject();
			if (!isProfileObject(root)) return false;
			for (HudElement element : elements) {
				if (root.get(element.id()) instanceof JsonObject entry) read(element, state(element), entry);
			}
			save();
			return true;
		} catch (IOException | RuntimeException e) {
			IllusionClient.LOGGER.error("Failed to load HUD theme {}", theme, e);
			return false;
		}
	}

	public boolean saveTheme(String name) {
		Path theme = themes.resolve(name + ".json");
		try {
			Files.createDirectories(themes);
			try (Writer writer = Files.newBufferedWriter(theme, StandardCharsets.UTF_8)) {
				GSON.toJson(snapshot(), writer);
			}
			themeNames = null;
			return true;
		} catch (IOException e) {
			IllusionClient.LOGGER.error("Failed to save HUD theme {}", theme, e);
			return false;
		}
	}

	private static boolean isProfile(Path path) {
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			JsonElement parsed = JsonParser.parseReader(reader);
			return parsed.isJsonObject() && isProfileObject(parsed.getAsJsonObject());
		} catch (IOException | RuntimeException _) {
			return false;
		}
	}

	private static boolean isProfileObject(JsonObject root) {
		for (String key : root.keySet()) {
			if (!(root.get(key) instanceof JsonObject entry)) continue;
			if (entry.has("x") || entry.has("y") || entry.has("scale") || entry.has("enabled") || entry.has("settings")) return true;
		}
		return false;
	}

	private void read(HudElement element, HudElementState state, JsonObject entry) {
		if (entry.get("x") instanceof JsonElement value) state.x = Math.clamp(value.getAsFloat(), 0.0F, 1.0F);
		if (entry.get("y") instanceof JsonElement value) state.y = Math.clamp(value.getAsFloat(), 0.0F, 1.0F);
		if (entry.get("scale") instanceof JsonElement value) state.scale = Math.clamp(value.getAsFloat(), 0.25F, 4.0F);
		if (entry.get("enabled") instanceof JsonElement value) state.enabled = value.getAsBoolean();
		if (entry.get("settings") instanceof JsonObject settings) {
			try {
				element.load(settings);
			} catch (RuntimeException e) {
				IllusionClient.LOGGER.warn("Ignoring invalid HUD settings for {}: {}", element.id(), e.toString());
			}
		}
	}
}
