package org.codeberg.illusionclient.feature.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.render.entity.ItemRenderer;
import net.minecraft.client.render.model.PlayerModelPart;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.client.render.platform.Lighting;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.HudElement;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Option;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.ui.Font;
import org.codeberg.illusionclient.ui.TextStyle;
import org.codeberg.illusionclient.ui.Texture;
import org.codeberg.illusionclient.ui.ornithe.MinecraftBackend;
import org.codeberg.illusionclient.util.CombatUtils;

import java.awt.Color;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.lwjgl.input.Keyboard;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;

public final class JsonHudElement implements HudElement {
	private static final float DEFAULT_TEXT_SIZE = 9.5F;
	private static final float DEFAULT_RADIUS = 3.0F;
	private static final float SKIN_SIZE = 64.0F;
	private static final float ITEM_SIZE = 16.0F;

	private final String id;
	private final String name;
	private final float fixedWidth;
	private final float minWidth;
	private final float height;
	private final float paddingRight;
	private final float defaultX;
	private final float defaultY;
	private final boolean requiresTarget;
	private final String backgroundColor;
	private final float backgroundRadius;
	private final String outlineColor;
	private final float outlineWidth;
	private final List<Part> parts;

	private JsonHudElement(String id, String name, float fixedWidth, float minWidth, float height, float paddingRight,
		float defaultX, float defaultY, boolean requiresTarget, String backgroundColor, float backgroundRadius, String outlineColor, float outlineWidth, List<Part> parts) {
		this.id = id;
		this.name = name;
		this.fixedWidth = fixedWidth;
		this.minWidth = minWidth;
		this.height = height;
		this.paddingRight = paddingRight;
		this.defaultX = defaultX;
		this.defaultY = defaultY;
		this.requiresTarget = requiresTarget;
		this.backgroundColor = backgroundColor;
		this.backgroundRadius = backgroundRadius;
		this.outlineColor = outlineColor;
		this.outlineWidth = outlineWidth;
		this.parts = parts;
	}

	public static JsonHudElement parse(JsonObject json, String fallbackId) {
		List<JsonHudElement> out = new ArrayList<>();
		read(json, fallbackId, out);
		return out.isEmpty() ? null : out.getFirst();
	}

	public static List<JsonHudElement> load(Path folder) {
		List<JsonHudElement> elements = new ArrayList<>();
		try {
			Files.createDirectories(folder);
			try (var files = Files.list(folder)) {
				for (Path file : files.filter(path -> path.getFileName().toString().endsWith(".json")).sorted().toList()) {
					try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
						JsonElement root = JsonParser.parseReader(reader);
						readFile(root, file.getFileName().toString().replace(".json", ""), elements);
					} catch (IOException | RuntimeException e) {
						IllusionClient.LOGGER.error("Failed to load HUD element {}", file, e);
					}
				}
			}
		} catch (IOException e) {
			IllusionClient.LOGGER.error("Failed to read HUD elements from {}", folder, e);
		}
		return elements;
	}

	private static void readFile(JsonElement root, String fallbackId, List<JsonHudElement> out) {
		if (root.isJsonObject() && root.getAsJsonObject().has("elements")) {
			JsonElement entries = root.getAsJsonObject().get("elements");
			if (entries.isJsonArray()) {
				for (JsonElement entry : entries.getAsJsonArray()) read(entry, fallbackId, out);
				return;
			}
		}
		if (root.isJsonArray()) {
			for (JsonElement entry : root.getAsJsonArray()) read(entry, fallbackId, out);
			return;
		}
		read(root, fallbackId, out);
	}

	private static void read(JsonElement root, String fallbackId, List<JsonHudElement> out) {
		if (!root.isJsonObject()) return;

		JsonObject json = root.getAsJsonObject();
		String id = string(json, "id", fallbackId);
		String name = string(json, "name", id);
		String width = spec(json, "width", "auto");
		float height = number(json, "height", 0.0F);
		float minWidth = number(json, "min_width", 80.0F);
		float paddingRight = number(json, "padding_right", 0.0F);
		float defaultX = number(json, "default_x", -1.0F);
		float defaultY = number(json, "default_y", -1.0F);
		float fixedWidth = width.equalsIgnoreCase("auto") ? -1.0F : HudValues.number(width, null, 0.0F, height, 0.0F);
		if (id.isEmpty() || height <= 0.0F || fixedWidth == 0.0F && width.equalsIgnoreCase("auto") == false) {
			IllusionClient.LOGGER.warn("Ignoring HUD element with missing id, width or height");
			return;
		}
		if (minWidth <= 0.0F) minWidth = 80.0F;

		boolean requiresTarget = string(json, "requires", "").equalsIgnoreCase("target");
		JsonObject background = object(json, "background");
		String backgroundColor = spec(background, "color", "");
		float backgroundRadius = number(background, "radius", DEFAULT_RADIUS);
		String outlineColor = spec(background, "outline", "");
		float outlineWidth = number(background, "outline_width", 1.0F);

		List<Part> parts = new ArrayList<>();
		JsonElement partList = json.get("parts");
		if (partList != null && partList.isJsonArray()) {
			for (JsonElement entry : partList.getAsJsonArray()) {
				Part part = part(entry);
				if (part != null) parts.add(part);
			}
		}
		out.add(new JsonHudElement(id, name, fixedWidth, minWidth, height, paddingRight, defaultX, defaultY, requiresTarget,
			backgroundColor, backgroundRadius, outlineColor, outlineWidth, parts));
	}

	private static Part part(JsonElement root) {
		if (!root.isJsonObject()) return null;

		JsonObject json = root.getAsJsonObject();
		return switch (string(json, "type", "")) {
			case "text" -> new TextPart(json);
			case "bar" -> new BarPart(json);
			case "rect" -> new RectPart(json);
			case "head" -> new HeadPart(json);
			case "items" -> new ItemsPart(json);
			case "tabgui" -> new TabGuiPart(json);
			case "sessioninfo" -> new SessionPart(json);
			default -> null;
		};
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public String name() {
		return name;
	}

	public float defaultX() {
		return defaultX;
	}

	public float defaultY() {
		return defaultY;
	}

	@Override
	public float width(HudElementState state) {
		return baseWidth(HudTargets.target()) * state.scale;
	}

	@Override
	public float height(HudElementState state) {
		return height * state.scale;
	}

	private float baseWidth(PlayerEntity target) {
		if (fixedWidth > 0.0F) return fixedWidth;

		float measured = minWidth;
		for (int pass = 0; pass < 2; pass++) {
			float width = measured;
			for (Part part : parts) measured = Math.max(measured, part.measure(target, width, height));
		}
		return measured + paddingRight;
	}

	@Override
	public void render(HudElementState state, float x, float y) {
		PlayerEntity target = HudTargets.target();
		if (requiresTarget && target == null) return;

		float elementWidth = baseWidth(target);
		GlStateManager.pushMatrix();
		GlStateManager.translatef(x, y, 0.0F);
		GlStateManager.scalef(state.scale, state.scale, 1.0F);
		int background = color(backgroundColor, 0);
		if (background != 0) CANVAS.rounded(0, 0, elementWidth, height, backgroundRadius, background);
		int outline = color(outlineColor, 0);
		if (outline != 0) CANVAS.roundedOutline(0, 0, elementWidth, height, backgroundRadius, outlineWidth, outline);
		for (Part part : parts) part.render(target, elementWidth, height);
		CANVAS.flush();
		GlStateManager.popMatrix();
	}

	@Override
	public boolean onKey(int key) {
		for (Part part : parts) {
			if (part.onKey(key)) return true;
		}
		return false;
	}

	@Override
	public void onTick() {
		for (Part part : parts) part.onTick();
	}

	private interface Part {
		float measure(PlayerEntity target, float width, float height);

		void render(PlayerEntity target, float width, float height);

		default boolean onKey(int key) {
			return false;
		}

		default void onTick() {
		}
	}

	private static final class TextPart implements Part {
		private final String text;
		private final String x, y, size, color, fontName, weight, align;
		private final float marginRight;

		private TextPart(JsonObject json) {
			text = string(json, "text", "");
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			size = spec(json, "size", String.valueOf(DEFAULT_TEXT_SIZE));
			color = spec(json, "color", "#FFFFFFFF");
			fontName = string(json, "font", "Inter");
			weight = string(json, "weight", "regular");
			align = string(json, "align", "left");
			marginRight = number(json, "margin_right", 0.0F);
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			String rendered = HudValues.text(text, target);
			TextStyle style = new TextStyle(HudValues.number(size, target, width, height, DEFAULT_TEXT_SIZE), weight(weight));
			float textWidth = CANVAS.width(rendered, style, ClickGuiModule.font(fontName));
			float anchor = HudValues.number(x, target, width, height, 0.0F);
			float right = switch (align.toLowerCase(Locale.ROOT)) {
				case "center" -> anchor + textWidth / 2.0F;
				case "right" -> anchor;
				default -> anchor + textWidth;
			};
			return right + marginRight;
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			String rendered = HudValues.text(text, target);
			TextStyle style = new TextStyle(HudValues.number(size, target, width, height, DEFAULT_TEXT_SIZE), weight(weight));
			Font font = ClickGuiModule.font(fontName);
			float textWidth = CANVAS.width(rendered, style, font);
			float anchor = HudValues.number(x, target, width, height, 0.0F);
			float left = switch (align.toLowerCase(Locale.ROOT)) {
				case "center" -> anchor - textWidth / 2.0F;
				case "right" -> anchor - textWidth;
				default -> anchor;
			};
			CANVAS.text(rendered, left, HudValues.number(y, target, width, height, 0.0F), color(color, 0xFFFFFFFF), style, font);
		}
	}

	private static final class BarPart implements Part {
		private final String x, y, width, height, value, max, color, background, trailColor, absorptionColor;
		private final float min, radius, marginRight;
		private final boolean trail, absorption;
		private float healthAnim = -1.0F, trailAnim = -1.0F, absorptionAnim = -1.0F;
		private long lastFrame;

		private BarPart(JsonObject json) {
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			width = spec(json, "width", "fill");
			height = spec(json, "height", "4");
			value = spec(json, "value", "0");
			max = spec(json, "max", "1");
			color = spec(json, "color", "#FF29E38F");
			background = spec(json, "background", "#40000000");
			trailColor = spec(json, "trail_color", "");
			absorptionColor = spec(json, "absorption_color", "");
			min = number(json, "min", 0.0F);
			radius = number(json, "radius", -1.0F);
			marginRight = number(json, "margin_right", 1.5F);
			trail = bool(json, "trail", false);
			absorption = bool(json, "absorption", false);
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			float left = HudValues.number(x, target, width, height, 0.0F);
			if (this.width.equalsIgnoreCase("fill")) return left;
			return left + HudValues.number(this.width, target, width, height, 80.0F);
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			float left = HudValues.number(x, target, width, height, 0.0F);
			float top = HudValues.number(y, target, width, height, 0.0F);
			float barWidth = this.width.equalsIgnoreCase("fill") ? Math.max(1.0F, width - left - marginRight) : HudValues.number(this.width, target, width, height, 80.0F);
			float barHeight = HudValues.number(this.height, target, width, height, 4.0F);
			float high = HudValues.number(max, target, width, height, 1.0F);
			float low = min;
			float amount = HudValues.number(value, target, width, height, low);
			float fraction = Math.clamp((amount - low) / Math.max(1.0E-4F, high - low), 0.0F, 1.0F);
			float rounding = radius < 0.0F ? barHeight / 2.0F : radius;

			int fill = fillColor(fraction);
			float now = System.currentTimeMillis();
			float delta = lastFrame == 0L ? 0.0F : Math.clamp((now - lastFrame) / 1000.0F, 0.0F, 0.25F);
			lastFrame = (long) now;
			healthAnim = animate(healthAnim, fraction, delta, 220.0F);
			trailAnim = animate(trailAnim, fraction, delta, 1660.0F);

			int bg = color(background, 0x40000000);
			if (bg != 0) CANVAS.rounded(left, top, barWidth, barHeight, rounding, bg);
			if (trail && trailAnim > 0.0F) {
				int trailFill = color(trailColor, dim(fill, 0.63F));
				CANVAS.rounded(left, top, barWidth * trailAnim, barHeight, rounding, trailFill);
			}
			if (healthAnim > 0.0F) CANVAS.rounded(left, top, barWidth * healthAnim, barHeight, rounding, fill);
			if (!absorption || target == null) return;

			float absorptionFraction = Math.clamp(target.getAbsorption() / Math.max(1.0E-4F, high), 0.0F, 1.0F);
			absorptionAnim = animate(absorptionAnim, absorptionFraction, delta, 220.0F);
			if (absorptionAnim > 0.0F) {
				int absorptionFill = color(absorptionColor, brighten(fill));
				CANVAS.rounded(left, top, barWidth * absorptionAnim, barHeight, rounding, absorptionFill);
			}
		}

		private int fillColor(float fraction) {
			if (color.equalsIgnoreCase("health")) return Color.HSBtoRGB(fraction / 3.0F, 0.9F, 0.9F);
			return color(color, 0xFF29E38F);
		}

		private static float animate(float current, float target, float delta, float duration) {
			if (current < 0.0F || delta <= 0.0F) return target;
			return current + (target - current) * (1.0F - (float) Math.exp(-delta * 1000.0F / duration));
		}
	}

	private static final class RectPart implements Part {
		private final String x, y, width, height, color;
		private final float radius;

		private RectPart(JsonObject json) {
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			width = spec(json, "width", "10");
			height = spec(json, "height", "10");
			color = spec(json, "color", "#FFFFFFFF");
			radius = number(json, "radius", 0.0F);
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			float left = HudValues.number(x, target, width, height, 0.0F);
			return left + HudValues.number(this.width, target, width, height, 10.0F);
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			CANVAS.rounded(
				HudValues.number(x, target, width, height, 0.0F),
				HudValues.number(y, target, width, height, 0.0F),
				HudValues.number(this.width, target, width, height, 10.0F),
				HudValues.number(this.height, target, width, height, 10.0F),
				radius,
				color(color, 0xFFFFFFFF));
		}
	}

	private static final class HeadPart implements Part {
		private final String x, y, size;
		private final float radius;
		private final boolean hat, hurtTint;

		private HeadPart(JsonObject json) {
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			size = spec(json, "size", "24");
			radius = number(json, "radius", DEFAULT_RADIUS);
			hat = bool(json, "hat", true);
			hurtTint = bool(json, "hurt_tint", false);
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			float left = HudValues.number(x, target, width, height, 0.0F);
			return left + HudValues.number(size, target, width, height, 24.0F);
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			if (!(target instanceof ClientPlayerEntity player)) return;

			float left = HudValues.number(x, target, width, height, 0.0F);
			float top = HudValues.number(y, target, width, height, 0.0F);
			float headSize = HudValues.number(size, target, width, height, 24.0F);
			int tint = 0xFFFFFFFF;
			if (hurtTint) {
				float ratio = player.damagedTimer > 0 ? Math.min(player.damagedTimer / (float) Math.max(1, player.damagedTime), 1.0F)
					: player.deathTicks > 0 ? Math.min(player.deathTicks / 20.0F, 1.0F) : 0.0F;
				int r = (int) (ratio * 237.0F + 255.0F * (1.0F - ratio));
				int g = (int) (ratio * 60.0F + 255.0F * (1.0F - ratio));
				int b = (int) (ratio * 60.0F + 255.0F * (1.0F - ratio));
				tint = 0xFF000000 | r << 16 | g << 8 | b;
			}
			Texture skin = MinecraftBackend.texture(player.getSkinTextureLocation());
			CANVAS.roundedTexture(skin, left, top, headSize, radius, 8 / SKIN_SIZE, 8 / SKIN_SIZE, 16 / SKIN_SIZE, 16 / SKIN_SIZE, tint);
			if (hat && player.isModelPartVisible(PlayerModelPart.HAT)) {
				CANVAS.roundedTexture(skin, left, top, headSize, radius, 40 / SKIN_SIZE, 8 / SKIN_SIZE, 48 / SKIN_SIZE, 16 / SKIN_SIZE, tint);
			}
		}
	}

	private static final class ItemsPart implements Part {
		private final String x, y, size, spacing;

		private ItemsPart(JsonObject json) {
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			size = spec(json, "size", "8");
			spacing = spec(json, "spacing", "8");
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			float left = HudValues.number(x, target, width, height, 0.0F);
			float gap = HudValues.number(spacing, target, width, height, 8.0F);
			return left + gap * 5.0F;
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			if (target == null) return;

			ItemStack[] items = {
				target.inventory.getSelectedItem(),
				target.inventory.armor[3],
				target.inventory.armor[2],
				target.inventory.armor[1],
				target.inventory.armor[0]
			};
			float left = HudValues.number(x, target, width, height, 0.0F);
			float top = HudValues.number(y, target, width, height, 0.0F);
			float iconSize = HudValues.number(size, target, width, height, 8.0F);
			float gap = HudValues.number(spacing, target, width, height, 8.0F);
			float offset = 0.0F;
			ItemRenderer renderer = Minecraft.getInstance().getItemRenderer();

			GlStateManager.enableRescaleNormal();
			Lighting.turnOnGui();
			for (ItemStack stack : items) {
				if (stack == null) continue;

				GlStateManager.pushMatrix();
				GlStateManager.translatef(left + offset, top, 0.0F);
				GlStateManager.scalef(iconSize / ITEM_SIZE, iconSize / ITEM_SIZE, 1.0F);
				renderer.renderGuiItem(stack, 0, 0);
				GlStateManager.popMatrix();
				offset += gap;
			}
			Lighting.turnOff();
			GlStateManager.disableRescaleNormal();
		}
	}

	private static final class TabGuiPart implements Part {
		private static final float GAP = 2.0F;
		private static final TextStyle STYLE = new TextStyle(7.5F, Font.Weight.MEDIUM);

		private final String x, y, width, rowHeight, background, accent, textColor, activeColor, selectedColor;
		private final boolean gradient, autoClose, settings;
		private final List<Category> categories = new ArrayList<>();
		private final int[] selected = new int[3];
		private int depth;
		private int idleTicks;

		private TabGuiPart(JsonObject json) {
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			width = spec(json, "width", "49");
			rowHeight = spec(json, "row_height", "8");
			background = spec(json, "background", "#FF131313");
			accent = spec(json, "accent", "accent");
			textColor = spec(json, "text_color", "#FF787878");
			activeColor = spec(json, "active_color", "#FFFFFFFF");
			selectedColor = spec(json, "selected_color", "#FFFFFFFF");
			gradient = bool(json, "gradient", true);
			autoClose = bool(json, "auto_close", true);
			settings = bool(json, "settings", true);

			JsonElement list = json.get("categories");
			if (list != null && list.isJsonArray()) {
				for (JsonElement entry : list.getAsJsonArray()) {
					try {
						categories.add(Category.valueOf(entry.getAsString().toUpperCase(Locale.ROOT)));
					} catch (IllegalArgumentException ignored) {
					}
				}
			}
			if (categories.isEmpty()) {
				categories.add(Category.CLIENT);
				categories.add(Category.COMBAT);
				categories.add(Category.MOVEMENT);
				categories.add(Category.PLAYER);
				categories.add(Category.VISUAL);
			}
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			float left = value(x, 0.0F);
			float total = left;
			List<String> labels = categoryLabels();
			total += columnWidth(labels) + GAP;
			if (depth >= 1) {
				List<String> modules = moduleLabels();
				if (!modules.isEmpty()) total += columnWidth(modules) + GAP;
			}
			if (depth >= 2) {
				List<String> options = optionLabels();
				if (!options.isEmpty()) total += columnWidth(options) + GAP;
			}
			return total;
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			float left = value(x, 0.0F);
			float top = value(y, 0.0F);
			List<String> categoryLabels = categoryLabels();
			drawColumn(left, top, categoryLabels, selected[0], null);
			float cursor = left + columnWidth(categoryLabels) + GAP;

			if (depth >= 1 && !categoryLabels.isEmpty()) {
				List<String> moduleLabels = moduleLabels();
				if (!moduleLabels.isEmpty()) {
					List<Module> modules = currentModules();
					boolean[] active = new boolean[modules.size()];
					for (int i = 0; i < modules.size(); i++) active[i] = modules.get(i).isEnabled();
					drawColumn(cursor, top, moduleLabels, selected[1], active);
					cursor += columnWidth(moduleLabels) + GAP;

					if (depth >= 2 && settings) {
						List<String> optionLabels = optionLabels();
						if (!optionLabels.isEmpty()) drawColumn(cursor, top, optionLabels, selected[2], null);
					}
				}
			}
		}

		private void drawColumn(float left, float top, List<String> labels, int selectedIndex, boolean[] active) {
			if (labels.isEmpty()) return;

			float rowHeightValue = value(rowHeight, 8.0F);
			float columnWidth = columnWidth(labels);
			float height = labels.size() * rowHeightValue;
			int backgroundValue = color(background, 0xFF131313);
			CANVAS.rect(left, top, columnWidth, height, backgroundValue);

			if (selectedIndex >= 0 && selectedIndex < labels.size()) {
				float rowY = top + selectedIndex * rowHeightValue;
				int accentValue = color(accent, 0xFF29E38F);
				if (gradient) CANVAS.gradient(left, rowY, columnWidth, rowHeightValue, accentValue, dim(accentValue, 0.65F), accentValue, dim(accentValue, 0.65F));
				else CANVAS.rect(left, rowY, columnWidth, rowHeightValue, accentValue);
			}

			Font font = ClickGuiModule.font("Inter");
			for (int i = 0; i < labels.size(); i++) {
				int rowColor = i == selectedIndex ? color(selectedColor, 0xFFFFFFFF) : active != null && active[i] ? color(activeColor, 0xFFFFFFFF) : color(textColor, 0xFF787878);
				CANVAS.text(labels.get(i), left + 2.0F, CANVAS.textY(top + i * rowHeightValue, rowHeightValue, STYLE), rowColor, STYLE, font);
			}
		}

		private float columnWidth(List<String> labels) {
			float minWidth = value(width, 49.0F);
			Font font = ClickGuiModule.font("Inter");
			for (String label : labels) minWidth = Math.max(minWidth, CANVAS.width(label, STYLE, font) + 4.0F);
			return minWidth;
		}

		private float value(String expression, float fallback) {
			return HudValues.number(expression, null, 0.0F, 0.0F, fallback);
		}

		private List<String> categoryLabels() {
			List<String> labels = new ArrayList<>();
			for (Category category : categories) labels.add(category.title());
			return labels;
		}

		private List<Module> currentModules() {
			if (categories.isEmpty()) return List.of();
			int index = Math.clamp(selected[0], 0, categories.size() - 1);
			Category category = categories.get(index);
			return IllusionClient.MODULES.modules.stream().filter(module -> module.category == category && !module.hudOnly).toList();
		}

		private List<String> moduleLabels() {
			List<String> labels = new ArrayList<>();
			for (Module module : currentModules()) labels.add(module.label());
			return labels;
		}

		private List<Option> currentOptions() {
			List<Module> modules = currentModules();
			if (modules.isEmpty()) return List.of();
			int index = Math.clamp(selected[1], 0, modules.size() - 1);
			return modules.get(index).options().stream().filter(Option::visible).toList();
		}

		private List<String> optionLabels() {
			List<String> labels = new ArrayList<>();
			for (Option option : currentOptions()) labels.add(option.name);
			return labels;
		}

		@Override
		public boolean onKey(int key) {
			if (key == Keyboard.KEY_ESCAPE) {
				if (depth == 0) return false;
				depth = 0;
				idleTicks = 0;
				return true;
			}
			if (key == Keyboard.KEY_UP || key == Keyboard.KEY_DOWN) {
				List<?> items = itemsAt(depth);
				if (items.isEmpty()) return false;
				int delta = key == Keyboard.KEY_UP ? -1 : 1;
				selected[depth] = (Math.clamp(selected[depth], 0, items.size() - 1) + delta + items.size()) % items.size();
				if (depth == 0) selected[1] = 0;
				idleTicks = 0;
				return true;
			}
			if (key == Keyboard.KEY_RIGHT) {
				if (depth == 0 && !currentModules().isEmpty()) depth = 1;
				else if (depth == 1 && settings && !currentOptions().isEmpty()) depth = 2;
				else return false;
				idleTicks = 0;
				return true;
			}
			if (key == Keyboard.KEY_LEFT) {
				if (depth == 0) return false;
				depth--;
				idleTicks = 0;
				return true;
			}
			if (key == Keyboard.KEY_RETURN) {
				if (depth == 0) {
					if (currentModules().isEmpty()) return false;
					depth = 1;
				} else if (depth == 1) {
					List<Module> modules = currentModules();
					if (modules.isEmpty()) return false;
					modules.get(Math.clamp(selected[1], 0, modules.size() - 1)).toggle();
				} else {
					List<Option> options = currentOptions();
					if (options.isEmpty()) return false;
					activate(options.get(Math.clamp(selected[2], 0, options.size() - 1)));
				}
				idleTicks = 0;
				return true;
			}
			return false;
		}

		private List<?> itemsAt(int level) {
			if (level == 0) return categories;
			if (level == 1) return currentModules();
			return currentOptions();
		}

		private void activate(Option option) {
			if (option.info instanceof Check) {
				option.set(!option.getBoolean());
			} else if (option.info instanceof Combo) {
				String[] choices = option.choices();
				if (choices.length == 0) return;
				String current = option.get();
				int index = 0;
				for (int i = 0; i < choices.length; i++) if (choices[i].equals(current)) index = i;
				option.set(choices[(index + 1) % choices.length]);
			} else if (option.info instanceof Slider slider) {
				float next = option.getFloat() + slider.step();
				if (next > slider.max()) next = slider.min();
				option.set(next);
			}
		}

		@Override
		public void onTick() {
			if (!autoClose || depth == 0) return;
			boolean moving = Keyboard.isKeyDown(Keyboard.KEY_W) || Keyboard.isKeyDown(Keyboard.KEY_A)
				|| Keyboard.isKeyDown(Keyboard.KEY_S) || Keyboard.isKeyDown(Keyboard.KEY_D) || Keyboard.isKeyDown(Keyboard.KEY_SPACE);
			if (moving) idleTicks++;
			else idleTicks = Math.max(0, idleTicks - 3);
			if (idleTicks > 200) {
				depth = 0;
				idleTicks = 0;
			}
		}
	}

	private static final class SessionPart implements Part {
		private static final float HEADER = 9.0F;
		private static final float CONTENT_HEIGHT = 22.5F;
		private static final float PANEL_HEIGHT = HEADER + CONTENT_HEIGHT;
		private static final TextStyle TITLE_STYLE = new TextStyle(7.5F, Font.Weight.MEDIUM);
		private static final TextStyle NAME_STYLE = new TextStyle(9.5F, Font.Weight.SEMIBOLD);
		private static final TextStyle VALUE_STYLE = new TextStyle(7.5F, Font.Weight.MEDIUM);

		private final String x, y, minWidth, background, outline, accent, title, titleColor, nameColor, valueColor, kdrColor, barColor;

		private SessionPart(JsonObject json) {
			x = spec(json, "x", "0");
			y = spec(json, "y", "0");
			minWidth = spec(json, "min_width", "93");
			background = spec(json, "background", "#8C131313");
			outline = spec(json, "outline", "#8C1B1B1B");
			accent = spec(json, "accent", "accent");
			title = string(json, "title", "Session Information");
			titleColor = spec(json, "title_color", "#F0F0F0DE");
			nameColor = spec(json, "name_color", "#D7DBD5D7");
			valueColor = spec(json, "value_color", "#D7DBD5D7");
			kdrColor = spec(json, "kdr_color", "#E6E1DCEB");
			barColor = spec(json, "bar_color", "#8CA2A2A2");
		}

		@Override
		public float measure(PlayerEntity target, float width, float height) {
			return value(x, 0.0F) + panelWidth();
		}

		@Override
		public void render(PlayerEntity target, float width, float height) {
			Minecraft minecraft = Minecraft.getInstance();
			String name = minecraft.getSession() == null ? "Player" : minecraft.getSession().getUsername();
			Font font = ClickGuiModule.font("Inter");
			float left = value(x, 0.0F);
			float top = value(y, 0.0F);
			float panelWidth = panelWidth();

			int backgroundValue = color(background, 0x8C131313);
			int outlineValue = color(outline, 0x8C1B1B1B);
			CANVAS.rect(left, top, panelWidth, PANEL_HEIGHT, backgroundValue);
			CANVAS.rect(left, top, panelWidth, HEADER, backgroundValue);
			CANVAS.rect(left, top + HEADER, panelWidth, 0.5F, outlineValue);
			CANVAS.roundedOutline(left, top, panelWidth, PANEL_HEIGHT, 0.0F, 0.5F, outlineValue);

			CANVAS.text(title, left + panelWidth / 2.0F - CANVAS.width(title, TITLE_STYLE, font) / 2.0F, top + 4.0F,
				color(titleColor, 0xF0F0F0DE), TITLE_STYLE, font);

			PlayerEntity player = minecraft.player;
			if (player instanceof ClientPlayerEntity client) {
				Texture skin = MinecraftBackend.texture(client.getSkinTextureLocation());
				float headX = left + 4.0F;
				float headY = top + 12.5F;
				CANVAS.roundedTexture(skin, headX, headY, 16.0F, 0.0F, 8 / SKIN_SIZE, 8 / SKIN_SIZE, 16 / SKIN_SIZE, 16 / SKIN_SIZE, 0xFFFFFFFF);
				if (client.isModelPartVisible(PlayerModelPart.HAT)) {
					CANVAS.roundedTexture(skin, headX, headY, 16.0F, 0.0F, 40 / SKIN_SIZE, 8 / SKIN_SIZE, 48 / SKIN_SIZE, 16 / SKIN_SIZE, 0xFFFFFFFF);
				}
			}

			CANVAS.text(name, left + 23.5F, top + 13.5F, color(nameColor, 0xD7DBD5D7), NAME_STYLE, font);

			int kills = IllusionClient.STATS.kills;
			int deaths = IllusionClient.STATS.deaths;
			float kdr = deaths == 0 ? kills : kills / (float) deaths;
			String kdrText = String.format(Locale.ROOT, "%.2f KDR", kdr);
			float kdrLeft = left + panelWidth - 3.0F - CANVAS.width(kdrText, VALUE_STYLE, font);
			CANVAS.text(kdrText, kdrLeft, top + 24.5F, color(kdrColor, 0xE6E1DCEB), VALUE_STYLE, font);
			CANVAS.text(duration(IllusionClient.STATS.playtime()), left + 22.5F, top + 24.5F, color(valueColor, 0xD7DBD5D7), VALUE_STYLE, font);

			float barLeft = left + 22.5F;
			float barTop = top + 20.0F;
			float barWidth = panelWidth - 25.5F;
			int barBackground = color(barColor, 0x8CA2A2A2);
			CANVAS.rect(barLeft, barTop, barWidth, 1.0F, barBackground);
			float fraction = kills + deaths == 0 ? 0.0F : kills / (float) (kills + deaths);
			int accentValue = color(accent, 0xFF29E38F);
			CANVAS.rect(barLeft, barTop, barWidth * fraction, 1.0F, (accentValue & 0xFFFFFF) | 0xC3000000);
		}

		private float panelWidth() {
			Minecraft minecraft = Minecraft.getInstance();
			String name = minecraft.getSession() == null ? "Player" : minecraft.getSession().getUsername();
			Font font = ClickGuiModule.font("Inter");
			return Math.max(value(minWidth, 93.0F), CANVAS.width(name, NAME_STYLE, font) * 1.42F + 35.0F);
		}

		private float value(String expression, float fallback) {
			return HudValues.number(expression, null, 0.0F, 0.0F, fallback);
		}

		private static String duration(long millis) {
			long seconds = millis / 1000L % 60L;
			long minutes = millis / 60000L;
			long hours = millis / 3600000L;
			long days = millis / 86400000L;
			if (days >= 1L) return String.format(Locale.ROOT, "%dd %dh %dm", days, hours % 24L, minutes % 60L);
			if (hours % 24L > 0L) return String.format(Locale.ROOT, "%dh %dm %ds", hours % 24L, minutes % 60L, seconds);
			if (minutes % 60L > 0L) return String.format(Locale.ROOT, "%dm %ds", minutes % 60L, seconds);
			return String.format(Locale.ROOT, "%ds", seconds);
		}
	}

	private static final class HudValues {
		private HudValues() {
		}

		private static String text(String template, PlayerEntity target) {
			String out = HudText.resolve(template);
			if (target == null) return out;

			Minecraft minecraft = Minecraft.getInstance();
			float ownHealth = minecraft.player == null ? 0.0F : minecraft.player.getHealth() + minecraft.player.getAbsorption();
			float targetHealth = target.getHealth() + target.getAbsorption();
			float change = ownHealth - targetHealth;
			out = out.replace("{target}", target.getName());
			out = out.replace("{target_name}", target.getName());
			out = out.replace("{target_health}", String.valueOf(Math.round(target.getHealth())));
			out = out.replace("{target_max_health}", String.valueOf(Math.round(target.getMaxHealth())));
			out = out.replace("{target_health_percent}", String.valueOf(Math.round(target.getHealth() / target.getMaxHealth() * 100.0F)));
			out = out.replace("{target_absorption}", String.valueOf(Math.round(target.getAbsorption())));
			out = out.replace("{target_health_change}", Math.abs(change) < 0.05F ? "" : String.format(Locale.ROOT, "%+.1f", change));
			out = out.replace("{target_armor}", String.valueOf(target.getArmorProtection()));
			out = out.replace("{target_distance}", String.valueOf(Math.round(CombatUtils.distanceTo(target))));
				return out;
		}

		private static float number(String template, PlayerEntity target, float width, float height, float fallback) {
			try {
				String text = text(template, target);
				text = text.replace("{width}", trim(width)).replace("{height}", trim(height));
				text = text.replaceAll("\\bwidth\\b", trim(width)).replaceAll("\\bheight\\b", trim(height));
				return new Expression(text).parse();
			} catch (RuntimeException _) {
				return fallback;
			}
		}

		private static String trim(float value) {
			return value == Math.round(value) ? String.valueOf((int) value) : String.valueOf(value);
		}

		private static final class Expression {
			private final String text;
			private int position;

			private Expression(String text) {
				this.text = text;
			}

			private float parse() {
				float value = additive();
				skip();
				if (position != text.length()) throw new IllegalArgumentException("Unexpected " + text.substring(position));
				return value;
			}

			private float additive() {
				float value = multiply();
				while (true) {
					skip();
					if (take('+')) value += multiply();
					else if (take('-')) value -= multiply();
					else return value;
				}
			}

			private float multiply() {
				float value = unary();
				while (true) {
					skip();
					if (take('*')) value *= unary();
					else if (take('/')) value /= unary();
					else return value;
				}
			}

			private float unary() {
				skip();
				if (take('-')) return -unary();
				if (take('+')) return unary();
				if (take('(')) {
					float value = additive();
					skip();
					if (!take(')')) throw new IllegalArgumentException("Missing )");
					return value;
				}
				return number();
			}

			private float number() {
				skip();
				int start = position;
				while (position < text.length()) {
					char chr = text.charAt(position);
					if (chr >= '0' && chr <= '9' || chr == '.') position++;
					else break;
				}
				if (start == position) throw new IllegalArgumentException("Expected number");
				return Float.parseFloat(text.substring(start, position));
			}

			private boolean take(char chr) {
				if (position >= text.length() || text.charAt(position) != chr) return false;
				position++;
				return true;
			}

			private void skip() {
				while (position < text.length() && Character.isWhitespace(text.charAt(position))) position++;
			}
		}
	}

	private static JsonObject object(JsonObject json, String key) {
		if (json == null) return new JsonObject();

		JsonElement value = json.get(key);
		return value != null && value.isJsonObject() ? value.getAsJsonObject() : new JsonObject();
	}

	private static String string(JsonObject json, String key, String fallback) {
		if (json == null) return fallback;

		JsonElement value = json.get(key);
		return value != null && value.isJsonPrimitive() ? value.getAsString() : fallback;
	}

	private static String spec(JsonObject json, String key, String fallback) {
		if (json == null) return fallback;

		JsonElement value = json.get(key);
		if (value == null || !value.isJsonPrimitive()) return fallback;
		return value.getAsJsonPrimitive().isNumber() ? value.getAsString() : value.getAsString();
	}

	private static float number(JsonObject json, String key, float fallback) {
		if (json == null) return fallback;

		JsonElement value = json.get(key);
		if (value == null || !value.isJsonPrimitive()) return fallback;
		try {
			return value.getAsFloat();
		} catch (RuntimeException _) {
			return fallback;
		}
	}

	private static boolean bool(JsonObject json, String key, boolean fallback) {
		if (json == null) return fallback;

		JsonElement value = json.get(key);
		if (value == null || !value.isJsonPrimitive()) return fallback;
		try {
			return value.getAsBoolean();
		} catch (RuntimeException _) {
			return fallback;
		}
	}

	private static int color(String text, int fallback) {
		if (text == null || text.isEmpty()) return fallback;
		if (text.equalsIgnoreCase("accent") || text.equalsIgnoreCase("theme")) {
			return IllusionClient.MODULES.get(ClickGuiModule.class).color.getRGB();
		}
		if (text.startsWith("#")) text = text.substring(1);
		if (text.length() == 6) text = "FF" + text;
		try {
			return (int) Long.parseLong(text, 16);
		} catch (NumberFormatException _) {
			return fallback;
		}
	}

	private static int dim(int color, float factor) {
		int alpha = color >>> 24;
		int red = (int) (((color >> 16) & 255) * factor);
		int green = (int) (((color >> 8) & 255) * factor);
		int blue = (int) ((color & 255) * factor);
		return alpha << 24 | clamp(red) << 16 | clamp(green) << 8 | clamp(blue);
	}

	private static int brighten(int color) {
		int alpha = color >>> 24;
		int red = clamp((int) (((color >> 16) & 255) / 0.45F));
		int green = clamp((int) (((color >> 8) & 255) / 0.45F));
		int blue = clamp((int) ((color & 255) / 0.45F));
		return alpha << 24 | red << 16 | green << 8 | blue;
	}

	private static int clamp(int value) {
		return Math.clamp(value, 0, 255);
	}

	private static Font.Weight weight(String name) {
		return switch (name.toLowerCase(Locale.ROOT)) {
			case "medium" -> Font.Weight.MEDIUM;
			case "semibold", "bold" -> Font.Weight.SEMIBOLD;
			default -> Font.Weight.REGULAR;
		};
	}
}
