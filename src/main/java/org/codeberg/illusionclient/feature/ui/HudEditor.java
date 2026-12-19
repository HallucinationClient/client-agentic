package org.codeberg.illusionclient.feature.ui;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.render.platform.GlStateManager;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.HudElement;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.feature.hud.ModuleHudElement;
import org.codeberg.illusionclient.feature.hud.TextElement;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.ui.component.Component;
import org.codeberg.illusionclient.feature.ui.component.KeybindComponent;
import org.codeberg.illusionclient.feature.ui.component.ModuleComponent;
import org.codeberg.illusionclient.feature.ui.component.OptionComponent;
import org.codeberg.illusionclient.ui.Scroll;
import org.codeberg.illusionclient.ui.ornithe.MinecraftBackend;
import org.lwjgl.input.Keyboard;

import java.util.List;

import static org.codeberg.illusionclient.feature.ui.Ui.BODY;
import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class HudEditor extends ClickGui {
	private static final int PAD = 8;
	private static final int PANEL = 210;
	private static final int SETTINGS = 230;
	private static final int ROW = 18;
	private static final int SETTING = 20;
	private static final int MAX_TEXT = 64;
	private static final int[] COLORS = {
		0xFFFFFFFF, 0xFF29E38F, 0xFFFF5555, 0xFFFFD54F, 0xFF4DD0E1, 0xFF74C3FF, 0xFFFF80AB, 0xFFAAAAAA, 0xFF303030
	};
	private static HudEditor instance;

	private final Reference2ObjectMap<HudElement, List<Component>> options = new Reference2ObjectOpenHashMap<>();
	private final List<Component> visibleOptions = new ObjectArrayList<>();
	private final Scroll optionScroll = new Scroll(CANVAS);
	private final Scroll elementScroll = new Scroll(CANVAS);
	private HudElement selected;
	private HudElement dragging;
	private float dragX, dragY;
	private boolean editing;
	private boolean minimized;
	private String editBuffer = "";
	private int themeIndex;

	public HudEditor() {
		instance = this;
	}

	public static boolean editing() {
		return instance != null && instance.isCurrent();
	}

	public static void reopen() {
		if (instance == null) instance = new HudEditor();
		instance.open();
	}

	@Override
	public void open() {
		IllusionClient.HUD.reloadJson();
		IllusionClient.HUD.reloadThemes();
		selected = null;
		optionScroll.reset();
		elementScroll.reset();
		super.open();
	}

	@Override
	protected int scrimColor() {
		return 0x50000000;
	}

	@Override
	protected void init() {
		if (selected == null || !IllusionClient.HUD.elements().contains(selected)) {
			selected = IllusionClient.HUD.elements().isEmpty() ? null : IllusionClient.HUD.elements().getFirst();
		}
	}

	private List<HudElement> elements() {
		return IllusionClient.HUD.elements();
	}

	private HudElementState state(HudElement element) {
		return IllusionClient.HUD.state(element);
	}

	private static boolean elementEnabled(HudElement element, HudElementState state) {
		return element instanceof ModuleHudElement module ? module.module().isEnabled() : state.enabled;
	}

	private TextElement selectedText() {
		return selected instanceof TextElement text ? text : null;
	}

	private Module selectedModule() {
		return selected instanceof ModuleHudElement module ? module.module() : null;
	}

	private int panelRight() {
		return PAD + PANEL;
	}

	private int settingsWidth() {
		return Math.max(120, Math.min(SETTINGS, width - PAD * 3 - PANEL));
	}

	private int settingsLeft() {
		return width - PAD - settingsWidth();
	}

	private int settingsRight() {
		return settingsLeft() + settingsWidth();
	}

	private int listTop() {
		return PAD + 42;
	}

	private int rowY(int index) {
		return listTop() + index * ROW;
	}

	private int addButtonY() {
		return height - PAD - SETTING * 2 - 6;
	}

	private int themeY() {
		return height - PAD - SETTING * 3 - 12;
	}

	private int listBottom() {
		return themeY() - 4;
	}

	private int listHeight() {
		return listBottom() - listTop();
	}

	private int reloadY() {
		return height - PAD - SETTING;
	}

	private int settingsTop() {
		return PAD + 30;
	}

	private int settingsContentTop() {
		return PAD + 54;
	}

	private float factor() {
		return MinecraftBackend.vanillaScale() / (float) scale;
	}

	private float elementX(HudElement element, HudElementState state) {
		float offset = element instanceof ModuleHudElement module ? module.offsetX() * state.scale * factor() : 0.0F;
		return state.x * width + offset;
	}

	private float elementY(HudElement element, HudElementState state) {
		float offset = element instanceof ModuleHudElement module ? module.offsetY() * state.scale * factor() : 0.0F;
		return state.y * height + offset;
	}

	private float elementWidth(HudElement element, HudElementState state) {
		return element.width(state) * factor();
	}

	private float elementHeight(HudElement element, HudElementState state) {
		return element.height(state) * factor();
	}

	@Override
	protected void renderScaled(int mouseX, int mouseY, float tickDelta) {
		if (dragging != null) {
			HudElementState state = state(dragging);
			if (state == null) dragging = null;
			else {
				state.x = Math.clamp((mouseX - dragX) / width, 0.0F, 1.0F);
				state.y = Math.clamp((mouseY - dragY) / height, 0.0F, 1.0F);
			}
		}

		if (minimized) {
			visibleOptions.clear();
			renderTab();
		} else {
			renderPanel(mouseX, mouseY);
			renderSettings(mouseX, mouseY);
		}
		renderElements(mouseX, mouseY);
	}

	private void renderTab() {
		CANVAS.rounded(PAD, PAD, 64, 18, 5.0F, colors().containerHigh());
		CANVAS.text("HUD", PAD + 8, CANVAS.textY(PAD, 18, LABEL), colors().text(), LABEL);
	}

	private void renderPanel(int mouseX, int mouseY) {
		CANVAS.shadow(PAD, PAD + 2, PANEL, height - PAD * 2, 8.0F, 8.0F, colors().shadow());
		CANVAS.rounded(PAD, PAD, PANEL, height - PAD * 2, 8.0F, colors().surface());
		CANVAS.text("HUD editor", PAD * 2, PAD + 8, colors().text(), LABEL);
		CANVAS.text("Drag elements on the screen.", PAD * 2, PAD + 24, colors().muted(), BODY);

		CANVAS.rounded(panelRight() - 20, PAD + 6, 14, 14, 4.0F, colors().containerHigh());
		CANVAS.text("-", panelRight() - 15, CANVAS.textY(PAD + 6, 14, LABEL), colors().muted(), LABEL);

		List<HudElement> elements = elements();
		int listTop = listTop();
		int listHeight = listHeight();
		elementScroll.bounds(elements.size() * ROW, listHeight);
		int offset = elementScroll.offset();
		CANVAS.push();
		CANVAS.clip(PAD + 6, listTop, PANEL - 12, listHeight);
		for (int i = 0; i < elements.size(); i++) {
			int y = listTop - offset + i * ROW;
			if (y + ROW <= listTop || y >= listTop + listHeight) continue;
			HudElement element = elements.get(i);
			HudElementState state = state(element);
			boolean isSelected = element == selected;
			CANVAS.rounded(PAD + 6, y, PANEL - 12, ROW, 4.0F, isSelected ? colors().primaryContainer() : colors().container());
			CANVAS.text(element.name(), PAD + 12, CANVAS.textY(y, ROW, LABEL), isSelected ? colors().onPrimaryContainer() : colors().text(), LABEL);
			CANVAS.rounded(panelRight() - 18, y + 6, 6, 6, 3.0F, elementEnabled(element, state) ? colors().primary() : colors().faint());
		}
		CANVAS.flush();
		CANVAS.pop();
		elementScroll.render(panelRight() - 9, listTop, mouseX, mouseY);

		String[] themes = IllusionClient.HUD.themes();
		String theme = themes.length == 0 ? "No HUD themes" : "Theme: " + themes[Math.floorMod(themeIndex, themes.length)];
		int themeWidth = PANEL - 16;
		int saveWidth = 54;
		button(PAD + 6, themeY(), themeWidth - saveWidth - 4, CANVAS.ellipsize(theme, themeWidth - saveWidth - 16, LABEL));
		button(PAD + 10 + themeWidth - saveWidth, themeY(), saveWidth, "Save");
		button(PAD + 6, addButtonY(), (PANEL - 16) / 2, "+ Text");
		button(PAD + 10 + (PANEL - 16) / 2, addButtonY(), (PANEL - 16) / 2, "Custom");
		button(PAD + 6, reloadY(), PANEL - 12, "Reload addons");
	}

	private void renderSettings(int mouseX, int mouseY) {
		CANVAS.shadow(settingsLeft(), PAD + 2, settingsWidth(), height - PAD * 2, 8.0F, 8.0F, colors().shadow());
		CANVAS.rounded(settingsLeft(), PAD, settingsWidth(), height - PAD * 2, 8.0F, colors().surface());
		String title = selected == null ? "No element" : selected.name();
		CANVAS.text(CANVAS.ellipsize(title, settingsWidth() - PAD * 2, LABEL), settingsLeft() + PAD, PAD + 8, colors().text(), LABEL);
		if (selected == null) return;

		HudElementState state = state(selected);
		if (state == null) {
			selected = null;
			return;
		}
		buttonRow(settingsTop(), "Scale", Math.round(state.scale * 10.0F) / 10.0F + "x");

		TextElement text = selectedText();
		if (text != null) {
			renderTextSettings(text);
			return;
		}

		Module module = selectedModule();
		if (module != null) renderModuleSettings(mouseX, mouseY);
	}

	private void renderTextSettings(TextElement text) {
		int y = settingsContentTop();
		String label = editing ? editBuffer + "_" : CANVAS.ellipsize(text.text, settingsWidth() - 70, BODY);
		buttonRow(y, "Text", label);
		y += SETTING;
		buttonRow(y, "Color", "");
		CANVAS.rounded(settingsRight() - 34, y + 5, 12, 10, 3.0F, text.color);
		y += SETTING;
		buttonRow(y, "Font", text.font);
		y += SETTING;
		buttonRow(y, "Background", text.background ? "On" : "Off");
		y += SETTING;
		button(settingsLeft() + 6, y, settingsWidth() - 12, "Delete element");
	}

	private void renderModuleSettings(int mouseX, int mouseY) {
		List<Component> list = options(selected);
		visibleOptions.clear();
		for (Component component : list) {
			if (component.visible()) visibleOptions.add(component);
		}
		if (visibleOptions.isEmpty()) return;

		int top = settingsContentTop();
		int viewport = height - PAD - top;
		int content = 0;
		for (Component component : visibleOptions) content += component.height();
		optionScroll.bounds(content, viewport);

		CANVAS.push();
		CANVAS.clip(settingsLeft() + 1, top, settingsWidth() - 2, viewport);
		int y = top - optionScroll.offset();
		for (int i = 0; i < visibleOptions.size(); i++) {
			Component component = visibleOptions.get(i);
			component.place(settingsLeft() + 8, y, settingsWidth() - 16, i == visibleOptions.size() - 1);
			component.render(mouseX, mouseY);
			y += component.height();
		}
		CANVAS.pop();
		optionScroll.render(settingsRight() - 6, top, mouseX, mouseY);
	}

	private void button(float x, int y, int width, String label) {
		CANVAS.rounded(x, y, width, SETTING, 4.0F, colors().containerHigh());
		CANVAS.text(label, x + 6, CANVAS.textY(y, SETTING, LABEL), colors().text(), LABEL);
	}

	private void buttonRow(int y, String label, String value) {
		button(settingsLeft() + 6, y, settingsWidth() - 12, label);
		if (!value.isEmpty()) CANVAS.textRight(value, settingsRight() - 12, CANVAS.textY(y, SETTING, LABEL), colors().muted(), LABEL);
	}

	private void renderElements(int mouseX, int mouseY) {
		float factor = factor();
		for (HudElement element : elements()) {
			HudElementState state = state(element);
			boolean module = element instanceof ModuleHudElement;
			if (!module && !state.enabled) continue;

			float x = elementX(element, state), y = elementY(element, state);
			float elementWidth = elementWidth(element, state), elementHeight = elementHeight(element, state);
			boolean hovered = mouseX >= x && mouseX < x + elementWidth && mouseY >= y && mouseY < y + elementHeight;

			if (!module) {
				GlStateManager.pushMatrix();
				GlStateManager.scalef(factor, factor, 1.0F);
				element.render(state, state.x * (minecraft.width / (float) MinecraftBackend.vanillaScale()), state.y * (minecraft.height / (float) MinecraftBackend.vanillaScale()));
				GlStateManager.popMatrix();
			}

			boolean enabled = elementEnabled(element, state);
			int color = element == selected ? colors().accent() : enabled && hovered ? colors().text() : colors().faint();
			CANVAS.roundedOutline(x - 2, y - 2, elementWidth + 4, elementHeight + 4, 3.0F, 1.0F, color);
			CANVAS.text(element.name(), x - 2, y - 12, color, BODY);
			CANVAS.flush();
		}
	}

	private List<Component> options(HudElement element) {
		return options.computeIfAbsent(element, key -> {
			List<Component> list = new ObjectArrayList<>();
			if (element instanceof ModuleHudElement module) {
				for (Component component : ModuleComponent.options(module.module())) {
					if (component instanceof KeybindComponent) continue;
					if (component instanceof OptionComponent option && option.option().key.equals("showInOverlay")) continue;
					list.add(component);
				}
			}
			return list;
		});
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (editing) finishEditing();

		if (minimized) {
			if (inside(mouseX, mouseY, PAD, PAD, 64, 18)) minimized = false;
			else startDrag(mouseX, mouseY);
			return;
		}

		if (inside(mouseX, mouseY, panelRight() - 20, PAD + 6, 14, 14)) {
			minimized = true;
			dragging = null;
			return;
		}

		List<HudElement> elements = elements();
		int listTop = listTop();
		int listHeight = listHeight();
		if (inside(mouseX, mouseY, PAD + 6, listTop, PANEL - 12, listHeight)) {
			if (elementScroll.mouseClicked(mouseX, mouseY)) return;

			int index = (mouseY - listTop + elementScroll.offset()) / ROW;
			if (index < 0 || index >= elements.size()) return;
			HudElement element = elements.get(index);
			HudElementState state = state(element);
			if (mouseX >= panelRight() - 24) {
				if (element instanceof ModuleHudElement module) module.module().toggle();
				else state.enabled = !state.enabled;
				IllusionClient.HUD.save();
			} else {
				selected = element;
				optionScroll.reset();
			}
			return;
		}

		String[] themes = IllusionClient.HUD.themes();
		int themeWidth = PANEL - 16;
		int saveWidth = 54;
		if (inside(mouseX, mouseY, PAD + 6, themeY(), themeWidth - saveWidth - 4, SETTING)) {
			if (themes.length > 0) {
				themeIndex = (themeIndex + 1) % themes.length;
				IllusionClient.HUD.applyTheme(themes[themeIndex]);
			}
			return;
		}

		if (inside(mouseX, mouseY, PAD + 10 + themeWidth - saveWidth, themeY(), saveWidth, SETTING)) {
			IllusionClient.HUD.saveTheme("custom");
			return;
		}

		if (inside(mouseX, mouseY, PAD + 6, addButtonY(), (PANEL - 16) / 2, SETTING)) {
			addText();
			return;
		}

		if (inside(mouseX, mouseY, PAD + 10 + (PANEL - 16) / 2, addButtonY(), (PANEL - 16) / 2, SETTING)) {
			new CustomElementCreator().open();
			return;
		}

		if (inside(mouseX, mouseY, PAD + 6, reloadY(), PANEL - 12, SETTING)) {
			IllusionClient.HUD.reloadJson();
			selected = null;
			optionScroll.reset();
			return;
		}

		boolean overPanel = inside(mouseX, mouseY, PAD, PAD, PANEL, height - PAD * 2)
			|| inside(mouseX, mouseY, settingsLeft(), PAD, settingsWidth(), height - PAD * 2);
		if (!overPanel && startDrag(mouseX, mouseY)) return;

		if (selected == null) return;
		HudElementState state = state(selected);
		if (state == null) return;
		if (inside(mouseX, mouseY, settingsLeft() + 6, settingsTop(), settingsWidth() - 12, SETTING)) {
			if (mouseX >= settingsRight() - 60) state.scale = Math.clamp(state.scale + (mouseX >= settingsRight() - 36 ? 0.1F : -0.1F), 0.25F, 4.0F);
			IllusionClient.HUD.save();
			return;
		}

		TextElement text = selectedText();
		int y = settingsContentTop();
		if (text != null) {
			if (inside(mouseX, mouseY, settingsLeft() + 6, y, settingsWidth() - 12, SETTING)) {
				startEditing();
				return;
			}
			y += SETTING;
			if (inside(mouseX, mouseY, settingsLeft() + 6, y, settingsWidth() - 12, SETTING)) {
				text.color = nextColor(text.color);
				IllusionClient.HUD.save();
				return;
			}
			y += SETTING;
			if (inside(mouseX, mouseY, settingsLeft() + 6, y, settingsWidth() - 12, SETTING)) {
				text.font = text.font.equals("Inter") ? "Minecraft" : "Inter";
				IllusionClient.HUD.save();
				return;
			}
			y += SETTING;
			if (inside(mouseX, mouseY, settingsLeft() + 6, y, settingsWidth() - 12, SETTING)) {
				text.background = !text.background;
				IllusionClient.HUD.save();
				return;
			}
			y += SETTING;
			if (inside(mouseX, mouseY, settingsLeft() + 6, y, settingsWidth() - 12, SETTING)) {
				IllusionClient.HUD.remove(selected);
				selected = elements.isEmpty() ? null : elements.getFirst();
				return;
			}
			return;
		}

		if (selectedModule() == null) return;
		int top = settingsContentTop();
		int viewport = height - PAD - top;
		if (!inside(mouseX, mouseY, settingsLeft(), top, settingsWidth(), viewport)) return;
		if (optionScroll.mouseClicked(mouseX, mouseY)) return;
		for (Component component : visibleOptions) component.mouseClicked(mouseX, mouseY, button);
	}

	private boolean startDrag(int mouseX, int mouseY) {
		List<HudElement> elements = elements();
		for (int i = elements.size() - 1; i >= 0; i--) {
			HudElement element = elements.get(i);
			HudElementState state = state(element);
			if (!(element instanceof ModuleHudElement) && !state.enabled) continue;

			float x = elementX(element, state), y = elementY(element, state);
			if (!inside(mouseX, mouseY, Math.round(x), Math.round(y), Math.round(elementWidth(element, state)), Math.round(elementHeight(element, state)))) continue;

			selected = element;
			dragging = element;
			dragX = mouseX - x;
			dragY = mouseY - y;
			return true;
		}
		return false;
	}

	private static boolean inside(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private void addText() {
		TextElement element = new TextElement("text-" + System.currentTimeMillis(), "Custom text", "Text");
		IllusionClient.HUD.register(element);
		HudElementState state = state(element);
		state.x = 0.4F;
		state.y = 0.4F;
		selected = element;
		IllusionClient.HUD.save();
	}

	private void startEditing() {
		if (selectedText() == null) return;
		editing = true;
		editBuffer = selectedText().text;
	}

	private void finishEditing() {
		if (!editing) return;
		editing = false;
		if (selectedText() != null) selectedText().text = editBuffer;
		IllusionClient.HUD.save();
	}

	private void applyEdit(String text) {
		editBuffer = text;
		if (selectedText() != null) selectedText().text = text;
	}

	private static int nextColor(int color) {
		for (int i = 0; i < COLORS.length; i++) {
			if (COLORS[i] == color) return COLORS[(i + 1) % COLORS.length];
		}
		return COLORS[0];
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int button) {
		optionScroll.mouseReleased();
		for (Component component : visibleOptions) component.mouseReleased();
		if (dragging == null) return;

		dragging = null;
		IllusionClient.HUD.save();
	}

	@Override
	protected void scrolled(int mouseX, int direction) {
		if (!minimized && mouseX >= PAD + 6 && mouseX < panelRight() - 6) {
			elementScroll.scroll(-direction * ROW * 3);
			return;
		}
		if (!minimized && selectedModule() != null && mouseX >= settingsLeft() && mouseX < settingsRight()) {
			optionScroll.scroll(-direction * 20);
			return;
		}
		if (selected == null || minimized) return;

		HudElementState state = state(selected);
		state.scale = Math.clamp(state.scale + direction * 0.1F, 0.25F, 4.0F);
		IllusionClient.HUD.save();
	}

	@Override
	protected void keyPressed(char chr, int key) {
		if (editing) {
			if (key == Keyboard.KEY_ESCAPE || key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
				finishEditing();
				return;
			}
			if (key == Keyboard.KEY_BACK) {
				if (!editBuffer.isEmpty()) applyEdit(editBuffer.substring(0, editBuffer.length() - 1));
				return;
			}
			if (chr >= ' ' && chr <= '~' && editBuffer.length() < MAX_TEXT) applyEdit(editBuffer + chr);
			return;
		}

		for (Component component : visibleOptions) {
			if (component.keyPressed(key)) return;
		}
		if (key == Keyboard.KEY_ESCAPE) close();
	}

	@Override
	protected void removed() {
		finishEditing();
		dragging = null;
		IllusionClient.HUD.save();
	}
}
