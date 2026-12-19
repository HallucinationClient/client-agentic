package org.codeberg.illusionclient.feature.ui;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.render.platform.GlStateManager;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.feature.hud.JsonHudElement;
import org.lwjgl.input.Keyboard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.codeberg.illusionclient.feature.ui.Ui.BODY;
import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class CustomElementCreator extends ClickGui {
	private static final int PAD = 10;
	private static final int ROW = 17;
	private static final int FIELD = 15;
	private static final int BUTTON = 16;
	private static final int LEFT = 250;
	private static final String[] META = {"id", "name", "width", "height", "default_x", "default_y"};
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final String[] PART_TYPES = {"text", "rect", "bar", "head", "items", "model"};

	private final Map<String, String> meta = new LinkedHashMap<>();
	private final List<PartEntry> parts = new ArrayList<>();
	private final List<Field> fields = new ArrayList<>();
	private int x, y, panelWidth, panelHeight;
	private int selectedPart = -1;
	private Field editing;
	private String editBuffer = "";
	private String status = "";

	private record PartEntry(String type, JsonObject json) {
	}

	private record Field(int x, int y, int width, String label, String key, JsonObject target) {
		boolean isMeta() {
			return target == null;
		}

		boolean same(Field other) {
			return other != null && key.equals(other.key) && target == other.target;
		}
	}

	public CustomElementCreator() {
		meta.put("id", "custom-element");
		meta.put("name", "Custom element");
		meta.put("width", "120");
		meta.put("height", "40");
		meta.put("default_x", "0.02");
		meta.put("default_y", "0.02");
	}

	@Override
	protected void init() {
		panelWidth = Math.min(720, width - PAD * 2);
		panelHeight = Math.min(440, height - PAD * 2);
		x = (width - panelWidth) / 2;
		y = (height - panelHeight) / 2;
		rebuildFields();
	}

	private int contentTop() {
		return y + 32;
	}

	private int leftX() {
		return x + PAD;
	}

	private int leftWidth() {
		return Math.min(LEFT, panelWidth / 2);
	}

	private int rightX() {
		return leftX() + leftWidth() + PAD;
	}

	private int rightWidth() {
		return x + panelWidth - PAD - rightX();
	}

	private int saveY() {
		return y + panelHeight - PAD - BUTTON;
	}

	private void rebuildFields() {
		fields.clear();
		int left = leftX();
		int width = leftWidth();
		int top = contentTop();
		for (int i = 0; i < META.length; i++) {
			fields.add(new Field(left, top + i * ROW, width, META[i].toUpperCase(Locale.ROOT).replace('_', ' '), META[i], null));
		}

		if (selectedPart < 0 || selectedPart >= parts.size()) return;
		PartEntry part = parts.get(selectedPart);
		int right = rightX();
		int rightW = rightWidth();
		int fieldTop = contentTop();
		for (String key : properties(part.type())) {
			fields.add(new Field(right, fieldTop, rightW, key, key, part.json()));
			fieldTop += FIELD;
		}
	}

	private static List<String> properties(String type) {
		return switch (type) {
			case "text" -> List.of("text", "x", "y", "size", "color", "align", "weight", "font");
			case "rect" -> List.of("x", "y", "width", "height", "radius", "color");
			case "bar" -> List.of("x", "y", "width", "height", "value", "max", "min", "color", "background", "trail", "absorption");
			case "head" -> List.of("x", "y", "size", "radius", "hat", "hurt_tint");
			case "items" -> List.of("x", "y", "size", "spacing");
			case "model" -> List.of("x", "y", "scale", "yaw", "pitch", "source");
			default -> List.of();
		};
	}

	@Override
	protected void renderScaled(int mouseX, int mouseY, float tickDelta) {
		rebuildFields();
		CANVAS.shadow(x, y + 2, panelWidth, panelHeight, 8.0F, 8.0F, colors().shadow());
		CANVAS.rounded(x, y, panelWidth, panelHeight, 8.0F, colors().surface());
		CANVAS.text("Element creator", x + PAD, CANVAS.textY(y, 28, LABEL), colors().text(), LABEL);
		if (!status.isEmpty()) CANVAS.textRight(CANVAS.ellipsize(status, panelWidth - 160, BODY), x + panelWidth - PAD, CANVAS.textY(y, 28, BODY), colors().muted(), BODY);

		CANVAS.text("Element", leftX(), contentTop() - 12, colors().muted(), BODY);
		for (Field field : fields) {
			if (!field.isMeta()) continue;
			drawField(field, mouseX, mouseY);
		}

		int addTop = contentTop() + META.length * ROW + 4;
		int addWidth = (leftWidth() - 6) / 2;
		for (int i = 0; i < PART_TYPES.length; i++) {
			int bx = leftX() + (i % 2) * (addWidth + 6);
			int by = addTop + (i / 2) * (BUTTON + 4);
			button(bx, by, addWidth, "+ " + partLabel(PART_TYPES[i]));
		}

		int listTop = addTop + 3 * (BUTTON + 4) + 4;
		for (int i = 0; i < parts.size(); i++) {
			int rowY = listTop + i * ROW;
			if (rowY + ROW > saveY() - 8) break;
			boolean hovered = mouseX >= leftX() && mouseX < leftX() + leftWidth() && mouseY >= rowY && mouseY < rowY + ROW - 2;
			CANVAS.rounded(leftX(), rowY, leftWidth(), ROW - 2, 3.0F, i == selectedPart ? colors().primaryContainer() : hovered ? colors().containerHigh() : colors().container());
			CANVAS.text(CANVAS.ellipsize((i + 1) + ". " + partLabel(parts.get(i).type()), leftWidth() - 12, BODY), leftX() + 6, CANVAS.textY(rowY, ROW - 2, BODY), i == selectedPart ? colors().onPrimaryContainer() : colors().text(), BODY);
		}

		CANVAS.text("Properties", rightX(), contentTop() - 12, colors().muted(), BODY);
		int propertyBottom = contentTop();
		for (Field field : fields) {
			if (field.isMeta()) continue;
			drawField(field, mouseX, mouseY);
			propertyBottom = field.y() + FIELD;
		}

		int previewTop = Math.min(propertyBottom + 12, saveY() - 100);
		renderPreview(mouseX, mouseY, previewTop);

		int buttonWidth = Math.min(90, (rightWidth() - 8) / 2);
		button(rightX(), saveY(), buttonWidth, "Save");
		button(rightX() + buttonWidth + 6, saveY(), buttonWidth, "Close");
		if (selectedPart >= 0) button(rightX() + rightWidth() - buttonWidth, saveY(), buttonWidth, "Delete");
	}

	private void drawField(Field field, int mouseX, int mouseY) {
		boolean hovered = inside(mouseX, mouseY, field.x(), field.y(), field.width(), FIELD);
		boolean active = editing != null && editing.same(field);
		CANVAS.rounded(field.x(), field.y(), field.width(), FIELD, 3.0F, active ? colors().primaryContainer() : hovered ? colors().containerHigh() : colors().container());
		String value = fieldValue(field);
		String shown = active ? editBuffer + "_" : value;
		String label = field.label();
		int labelWidth = Math.min(80, field.width() / 2);
		CANVAS.text(CANVAS.ellipsize(label, labelWidth, BODY), field.x() + 5, CANVAS.textY(field.y(), FIELD, BODY), active ? colors().onPrimaryContainer() : colors().muted(), BODY);
		int valueWidth = field.width() - labelWidth - 8;
		CANVAS.textRight(CANVAS.ellipsize(shown, valueWidth, BODY), field.x() + field.width() - 5, CANVAS.textY(field.y(), FIELD, BODY), active ? colors().onPrimaryContainer() : colors().text(), BODY);
	}

	private void renderPreview(int mouseX, int mouseY, int top) {
		int left = rightX();
		int width = rightWidth();
		int bottom = saveY() - 8;
		if (bottom - top < 40) return;

		CANVAS.rounded(left, top, width, bottom - top, 4.0F, colors().container());
		CANVAS.text("Preview", left + 6, top + 5, colors().muted(), BODY);
		JsonHudElement preview = JsonHudElement.parse(elementJson(), meta.get("id"));
		if (preview == null) {
			CANVAS.text("Invalid element", left + 6, top + 20, colors().faint(), BODY);
			return;
		}
		HudElementState state = new HudElementState(preview.id());
		float previewWidth = preview.width(state);
		float previewHeight = preview.height(state);
		if (previewWidth <= 0.0F || previewHeight <= 0.0F) return;
		float factor = Math.min(1.0F, Math.min((width - 12.0F) / previewWidth, (bottom - top - 24.0F) / previewHeight));
		state.scale = factor;
		float drawWidth = previewWidth * factor;
		float drawHeight = previewHeight * factor;
		float drawX = left + (width - drawWidth) / 2.0F;
		float drawY = top + 18.0F + (bottom - top - 20.0F - drawHeight) / 2.0F;
		GlStateManager.pushMatrix();
		preview.render(state, drawX, drawY);
		GlStateManager.popMatrix();
	}

	private void button(int bx, int by, int width, String label) {
		CANVAS.rounded(bx, by, width, BUTTON, 3.0F, colors().containerHigh());
		CANVAS.text(CANVAS.ellipsize(label, width - 8, BODY), bx + 4, CANVAS.textY(by, BUTTON, BODY), colors().text(), BODY);
	}

	private static String partLabel(String type) {
		return switch (type) {
			case "text" -> "Text";
			case "rect" -> "Rect";
			case "bar" -> "Bar";
			case "head" -> "Head";
			case "items" -> "Items";
			case "model" -> "Model";
			default -> type;
		};
	}

	private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private String fieldValue(Field field) {
		if (field.isMeta()) return meta.getOrDefault(field.key(), "");
		JsonElement value = field.target().get(field.key());
		return value == null ? "" : value.getAsString();
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (editing != null) commit();
		if (button != 0) return;

		for (Field field : fields) {
			if (inside(mouseX, mouseY, field.x(), field.y(), field.width(), FIELD)) {
				editing = field;
				editBuffer = fieldValue(field);
				return;
			}
		}

		int addTop = contentTop() + META.length * ROW + 4;
		int addWidth = (leftWidth() - 6) / 2;
		for (int i = 0; i < PART_TYPES.length; i++) {
			int bx = leftX() + (i % 2) * (addWidth + 6);
			int by = addTop + (i / 2) * (BUTTON + 4);
			if (inside(mouseX, mouseY, bx, by, addWidth, BUTTON)) {
				addPart(PART_TYPES[i]);
				return;
			}
		}

		int listTop = addTop + 3 * (BUTTON + 4) + 4;
		for (int i = 0; i < parts.size(); i++) {
			int rowY = listTop + i * ROW;
			if (inside(mouseX, mouseY, leftX(), rowY, leftWidth(), ROW - 2)) {
				selectedPart = i;
				rebuildFields();
				return;
			}
		}

		int buttonWidth = Math.min(90, (rightWidth() - 8) / 2);
		if (inside(mouseX, mouseY, rightX(), saveY(), buttonWidth, BUTTON)) {
			save();
			return;
		}
		if (inside(mouseX, mouseY, rightX() + buttonWidth + 6, saveY(), buttonWidth, BUTTON)) {
			close();
			HudEditor.reopen();
			return;
		}
		if (selectedPart >= 0 && inside(mouseX, mouseY, rightX() + rightWidth() - buttonWidth, saveY(), buttonWidth, BUTTON)) {
			parts.remove(selectedPart);
			selectedPart = Math.min(selectedPart, parts.size() - 1);
			rebuildFields();
		}
	}

	private void addPart(String type) {
		JsonObject json = new JsonObject();
		switch (type) {
			case "text" -> {
				json.addProperty("text", "Text");
				json.addProperty("x", 4);
				json.addProperty("y", 4);
				json.addProperty("size", 9.5F);
				json.addProperty("color", "#FFFFFFFF");
				json.addProperty("align", "left");
				json.addProperty("weight", "regular");
			}
			case "rect" -> {
				json.addProperty("x", 4);
				json.addProperty("y", 4);
				json.addProperty("width", 40);
				json.addProperty("height", 12);
				json.addProperty("radius", 2);
				json.addProperty("color", "#FF29E38F");
			}
			case "bar" -> {
				json.addProperty("x", 4);
				json.addProperty("y", 4);
				json.addProperty("width", 80);
				json.addProperty("height", 4);
				json.addProperty("value", "{health}");
				json.addProperty("max", 20);
				json.addProperty("color", "health");
				json.addProperty("background", "#40000000");
			}
			case "head" -> {
				json.addProperty("x", 4);
				json.addProperty("y", 4);
				json.addProperty("size", 16);
				json.addProperty("radius", 2);
				json.addProperty("hat", true);
			}
			case "items" -> {
				json.addProperty("x", 4);
				json.addProperty("y", 4);
				json.addProperty("size", 8);
				json.addProperty("spacing", 8);
			}
			case "model" -> {
				json.addProperty("x", 4);
				json.addProperty("y", 4);
				json.addProperty("scale", 24);
				json.addProperty("yaw", 30);
				json.addProperty("pitch", 0);
				json.addProperty("source", "target");
			}
			default -> {
				return;
			}
		}
		parts.add(new PartEntry(type, json));
		selectedPart = parts.size() - 1;
		rebuildFields();
	}

	private void save() {
		String id = meta.getOrDefault("id", "").trim();
		if (id.isEmpty()) {
			status = "ID is required";
			return;
		}
		String file = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]", "-");
		Path folder = FabricLoader.getInstance().getConfigDir().resolve(IllusionClient.ID).resolve("addons");
		try {
			Files.createDirectories(folder);
			Files.writeString(folder.resolve(file + ".json"), GSON.toJson(elementJson()), StandardCharsets.UTF_8);
			IllusionClient.HUD.reloadJson();
			status = "Saved " + file + ".json";
		} catch (IOException e) {
			status = "Save failed";
			IllusionClient.LOGGER.error("Failed to save custom HUD element", e);
		}
	}

	private JsonObject elementJson() {
		JsonObject root = new JsonObject();
		root.addProperty("id", meta.getOrDefault("id", "custom-element"));
		root.addProperty("name", meta.getOrDefault("name", "Custom element"));
		String width = meta.getOrDefault("width", "120");
		if (width.equalsIgnoreCase("auto")) root.addProperty("width", "auto");
		else root.addProperty("width", number(width, 120.0F));
		root.addProperty("height", number(meta.getOrDefault("height", "40"), 40.0F));
		root.addProperty("default_x", number(meta.getOrDefault("default_x", "0.02"), 0.02F));
		root.addProperty("default_y", number(meta.getOrDefault("default_y", "0.02"), 0.02F));
		JsonArray array = new JsonArray();
		for (PartEntry part : parts) array.add(part.json());
		root.add("parts", array);
		return root;
	}

	private static void setProperty(JsonObject target, String key, String value) {
		JsonElement current = target.get(key);
		boolean number = current != null && current.isJsonPrimitive() && current.getAsJsonPrimitive().isNumber();
		boolean bool = current != null && current.isJsonPrimitive() && current.getAsJsonPrimitive().isBoolean();

		if (value.isEmpty()) {
			target.remove(key);
			return;
		}
		if (!number && !bool) {
			number = isNumberKey(key);
			bool = isBooleanKey(key);
		}

		if (bool) {
			target.addProperty(key, Boolean.parseBoolean(value));
		} else if (number) {
			try {
				target.addProperty(key, Float.parseFloat(value));
			} catch (NumberFormatException _) {
				target.addProperty(key, value);
			}
		} else {
			target.addProperty(key, value);
		}
	}

	private static boolean isNumberKey(String key) {
		return switch (key) {
			case "x", "y", "width", "height", "radius", "size", "spacing", "scale", "yaw", "pitch", "min", "max" -> true;
			default -> false;
		};
	}

	private static boolean isBooleanKey(String key) {
		return switch (key) {
			case "hat", "hurt_tint", "trail", "absorption" -> true;
			default -> false;
		};
	}

	private static float number(String value, float fallback) {
		try {
			return Float.parseFloat(value);
		} catch (NumberFormatException _) {
			return fallback;
		}
	}

	private void commit() {
		if (editing == null) return;
		Field field = editing;
		editing = null;
		if (field.isMeta()) {
			meta.put(field.key(), editBuffer);
		} else {
			setProperty(field.target(), field.key(), editBuffer);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int button) {
	}

	@Override
	protected void scrolled(int mouseX, int direction) {
	}

	@Override
	protected void keyPressed(char chr, int key) {
		if (editing != null) {
			if (key == Keyboard.KEY_ESCAPE) {
				editing = null;
				return;
			}
			if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
				commit();
				return;
			}
			if (key == Keyboard.KEY_BACK) {
				if (!editBuffer.isEmpty()) editBuffer = editBuffer.substring(0, editBuffer.length() - 1);
				return;
			}
			if (chr >= ' ' && chr <= '~' && editBuffer.length() < 96) editBuffer += chr;
			return;
		}
		if (key == Keyboard.KEY_ESCAPE) {
			close();
			HudEditor.reopen();
		}
	}

	@Override
	protected void removed() {
		commit();
	}
}
