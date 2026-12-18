package org.codeberg.illusionclient.feature.ui;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.feature.module.profiles.ProfileModule;
import org.codeberg.illusionclient.feature.module.tags.TagModule;
import org.codeberg.illusionclient.ui.Scroll;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.codeberg.illusionclient.feature.ui.Ui.BODY;
import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class KeybindMenu extends ClickGui {
	private static final int PAD = 12;
	private static final int TITLE = 34;
	private static final int GAP = 2;
	private static final int PICKER_ROW = 16;
	private static final int WIDTH = 520;
	private static final int HEIGHT = 330;
	private static KeybindMenu instance;

	private final List<Module> modules = new ArrayList<>();
	private final List<KeyHit> hits = new ArrayList<>();
	private final Scroll pickerScroll = new Scroll(CANVAS);
	private final Scroll bindScroll = new Scroll(CANVAS);
	private int version = -1;
	private int x, y;
	private Integer selectedKey;
	private boolean adding;
	private String search = "";
	private int addX, addY, addWidth, addHeight;

	private record Key(int code, String label, float weight) {
	}

	private record KeyHit(int x, int y, int width, int height, int code) {
	}

	private static final Key[][] ROWS = {
		{
			key(Keyboard.KEY_F1, "F1"), key(Keyboard.KEY_F2, "F2"), key(Keyboard.KEY_F3, "F3"), key(Keyboard.KEY_F4, "F4"),
			key(Keyboard.KEY_F5, "F5"), key(Keyboard.KEY_F6, "F6"), key(Keyboard.KEY_F7, "F7"), key(Keyboard.KEY_F8, "F8"),
			key(Keyboard.KEY_F9, "F9"), key(Keyboard.KEY_F10, "F10"), key(Keyboard.KEY_F11, "F11"), key(Keyboard.KEY_F12, "F12")
		},
		{
			key(Keyboard.KEY_1, "1"), key(Keyboard.KEY_2, "2"), key(Keyboard.KEY_3, "3"), key(Keyboard.KEY_4, "4"),
			key(Keyboard.KEY_5, "5"), key(Keyboard.KEY_6, "6"), key(Keyboard.KEY_7, "7"), key(Keyboard.KEY_8, "8"),
			key(Keyboard.KEY_9, "9"), key(Keyboard.KEY_0, "0"), key(Keyboard.KEY_MINUS, "-"), key(Keyboard.KEY_EQUALS, "="),
			key(Keyboard.KEY_BACK, "Bksp", 1.8F)
		},
		{
			key(Keyboard.KEY_TAB, "Tab", 1.5F), key(Keyboard.KEY_Q, "Q"), key(Keyboard.KEY_W, "W"), key(Keyboard.KEY_E, "E"),
			key(Keyboard.KEY_R, "R"), key(Keyboard.KEY_T, "T"), key(Keyboard.KEY_Y, "Y"), key(Keyboard.KEY_U, "U"),
			key(Keyboard.KEY_I, "I"), key(Keyboard.KEY_O, "O"), key(Keyboard.KEY_P, "P"), key(Keyboard.KEY_LBRACKET, "["),
			key(Keyboard.KEY_RBRACKET, "]"), key(Keyboard.KEY_BACKSLASH, "\\")
		},
		{
			key(Keyboard.KEY_CAPITAL, "Caps", 1.8F), key(Keyboard.KEY_A, "A"), key(Keyboard.KEY_S, "S"), key(Keyboard.KEY_D, "D"),
			key(Keyboard.KEY_F, "F"), key(Keyboard.KEY_G, "G"), key(Keyboard.KEY_H, "H"), key(Keyboard.KEY_J, "J"),
			key(Keyboard.KEY_K, "K"), key(Keyboard.KEY_L, "L"), key(Keyboard.KEY_SEMICOLON, ";"), key(Keyboard.KEY_APOSTROPHE, "'"),
			key(Keyboard.KEY_RETURN, "Enter", 2.0F)
		},
		{
			key(Keyboard.KEY_LSHIFT, "Shift", 2.0F), key(Keyboard.KEY_Z, "Z"), key(Keyboard.KEY_X, "X"), key(Keyboard.KEY_C, "C"),
			key(Keyboard.KEY_V, "V"), key(Keyboard.KEY_B, "B"), key(Keyboard.KEY_N, "N"), key(Keyboard.KEY_M, "M"),
			key(Keyboard.KEY_COMMA, ","), key(Keyboard.KEY_PERIOD, "."), key(Keyboard.KEY_SLASH, "/"),
			key(Keyboard.KEY_RSHIFT, "Shift", 2.2F)
		},
		{
			key(Keyboard.KEY_LCONTROL, "Ctrl", 1.5F), key(Keyboard.KEY_LMENU, "Alt", 1.2F),
			key(Keyboard.KEY_SPACE, "Space", 6.0F), key(Keyboard.KEY_RMENU, "Alt", 1.2F),
			key(Keyboard.KEY_RCONTROL, "Ctrl", 1.5F)
		},
		{
			key(Module.mouseBind(0), "M1"), key(Module.mouseBind(1), "M2"), key(Module.mouseBind(2), "M3"),
			key(Module.mouseBind(3), "M4"), key(Module.mouseBind(4), "M5")
		}
	};

	private static Key key(int code, String label) {
		return key(code, label, 1.0F);
	}

	private static Key key(int code, String label, float weight) {
		return new Key(code, label, weight);
	}

	public KeybindMenu() {
		instance = this;
	}

	public static boolean opened() {
		return instance != null && instance.isCurrent();
	}

	@Override
	protected void init() {
		x = (width - Math.min(WIDTH, width - PAD * 2)) / 2;
		y = (height - Math.min(HEIGHT, height - PAD * 2)) / 2;
	}

	private int panelWidth() {
		return Math.min(WIDTH, width - PAD * 2);
	}

	private int panelHeight() {
		return Math.min(HEIGHT, height - PAD * 2);
	}

	private int contentTop() {
		return y + TITLE;
	}

	private int contentHeight() {
		return panelHeight() - TITLE - PAD;
	}

	private List<Module> modules() {
		if (version == IllusionClient.MODULES.version) return modules;

		version = IllusionClient.MODULES.version;
		modules.clear();
		for (Module module : IllusionClient.MODULES.modules) {
			if (!module.bindable || module.hudOnly || module instanceof ProfileModule || module instanceof TagModule) continue;
			modules.add(module);
		}
		modules.sort(Comparator.comparing(module -> module.name));
		return modules;
	}

	private List<Module> filtered() {
		String query = search.toLowerCase().trim();
		if (query.isEmpty()) return modules();
		return modules().stream().filter(module -> module.label().toLowerCase().contains(query)).toList();
	}

	private List<Module> bound(int key) {
		return modules().stream().filter(module -> module.getBind() == key).toList();
	}

	@Override
	protected void renderScaled(int mouseX, int mouseY, float tickDelta) {
		CANVAS.shadow(x, y + 2, panelWidth(), panelHeight(), 8.0F, 8.0F, colors().shadow());
		CANVAS.rounded(x, y, panelWidth(), panelHeight(), 8.0F, colors().surface());
		CANVAS.text("Keybinds", x + PAD, CANVAS.textY(y, TITLE, LABEL), colors().text(), LABEL);
		CANVAS.text("Click a key to see its binds, right-click to clear it.", x + PAD + 70, CANVAS.textY(y, TITLE, BODY), colors().muted(), BODY);

		if (selectedKey == null) renderKeyboard(mouseX, mouseY);
		else if (adding) renderPicker(mouseX, mouseY);
		else renderDetail(mouseX, mouseY);
	}

	private void renderKeyboard(int mouseX, int mouseY) {
		hits.clear();
		int available = contentHeight();
		int keyHeight = Math.clamp((available - GAP * (ROWS.length - 1)) / ROWS.length, 16, 30);
		int keyboardHeight = keyHeight * ROWS.length + GAP * (ROWS.length - 1);
		int top = contentTop() + Math.max(0, (available - keyboardHeight) / 2);
		int availableWidth = panelWidth() - PAD * 2;

		float maxUnits = 0.0F;
		for (Key[] row : ROWS) {
			float units = 0.0F;
			for (Key key : row) units += key.weight;
			maxUnits = Math.max(maxUnits, units);
		}

		for (int r = 0; r < ROWS.length; r++) {
			Key[] row = ROWS[r];
			float units = 0.0F;
			for (Key key : row) units += key.weight;
			int gaps = GAP * (row.length - 1);
			float unitWidth = (availableWidth - gaps) / maxUnits;
			float rowWidth = units * unitWidth + gaps;
			float left = x + (panelWidth() - rowWidth) / 2.0F;
			int keyY = top + r * (keyHeight + GAP);

			for (Key key : row) {
				int keyWidth = Math.round(unitWidth * key.weight);
				boolean hovered = mouseX >= left && mouseX < left + keyWidth && mouseY >= keyY && mouseY < keyY + keyHeight;
				List<Module> bound = bound(key.code);
				int background = bound.isEmpty() ? hovered ? colors().containerHigh() : colors().container() : hovered ? colors().primaryContainerHover() : colors().accent();
				CANVAS.rounded(left, keyY, keyWidth, keyHeight, 3.0F, background);

				if (bound.isEmpty()) {
					CANVAS.text(CANVAS.ellipsize(key.label, keyWidth - 4, BODY), left + 2, CANVAS.textY(keyY, keyHeight, BODY), colors().faint(), BODY);
				} else {
					for (int i = 0; i < Math.min(2, bound.size()); i++) {
						Module module = bound.get(i);
						CANVAS.text(CANVAS.ellipsize(module.label(), keyWidth - 4, BODY), left + 2, keyY + 2 + i * 9, colors().onAccent(), BODY);
					}
					if (bound.size() > 2) CANVAS.textRight("+" + (bound.size() - 2), left + keyWidth - 2, keyY + keyHeight - 9, colors().onAccent(), BODY);
				}
				hits.add(new KeyHit(Math.round(left), keyY, keyWidth, keyHeight, key.code));
				left += keyWidth + GAP;
			}
		}
	}

	private void renderDetail(int mouseX, int mouseY) {
		int left = x + PAD;
		int top = contentTop();
		int width = panelWidth() - PAD * 2;
		int height = contentHeight();
		CANVAS.rounded(left, top, width, height, 5.0F, colors().container());

		CANVAS.text("Key " + keyName(selectedKey), left + 8, top + 7, colors().text(), LABEL);
		CANVAS.textRight("X", left + width - 12, top + 7, colors().muted(), LABEL);

		addX = left + 8;
		addY = top + 24;
		addWidth = 92;
		addHeight = 18;
		boolean addHovered = mouseX >= addX && mouseX < addX + addWidth && mouseY >= addY && mouseY < addY + addHeight;
		CANVAS.rounded(addX, addY, addWidth, addHeight, 3.0F, addHovered ? colors().primaryContainerHover() : colors().primaryContainer());
		CANVAS.text("+ Add module", addX + 7, CANVAS.textY(addY, addHeight, BODY), colors().onPrimaryContainer(), BODY);

		List<Module> bound = bound(selectedKey);
		int listTop = top + 48;
		int listHeight = height - 54;
		bindScroll.bounds(bound.size() * PICKER_ROW, listHeight);
		int offset = bindScroll.offset();
		CANVAS.push();
		CANVAS.clip(left + 8, listTop, width - 16, listHeight);
		if (bound.isEmpty()) {
			CANVAS.text("No modules bound to this key yet.", left + 12, listTop + 4, colors().faint(), BODY);
		}
		for (int i = 0; i < bound.size(); i++) {
			Module module = bound.get(i);
			int rowY = listTop - offset + i * PICKER_ROW;
			if (rowY + PICKER_ROW < listTop || rowY > listTop + listHeight) continue;
			boolean hovered = mouseX >= left + 8 && mouseX < left + width - 8 && mouseY >= rowY && mouseY < rowY + PICKER_ROW;
			if (hovered) CANVAS.rounded(left + 8, rowY, width - 16, PICKER_ROW - 2, 3.0F, colors().containerHigh());
			CANVAS.text(CANVAS.ellipsize(module.label(), width - 60, BODY), left + 12, CANVAS.textY(rowY, PICKER_ROW - 2, BODY), module.isEnabled() ? colors().text() : colors().muted(), BODY);
			CANVAS.textRight("x", left + width - 14, CANVAS.textY(rowY, PICKER_ROW - 2, BODY), colors().faint(), BODY);
		}
		CANVAS.flush();
		CANVAS.pop();
		bindScroll.render(left + width - 10, listTop, mouseX, mouseY);
	}

	private void renderPicker(int mouseX, int mouseY) {
		int left = x + PAD;
		int top = contentTop();
		int width = panelWidth() - PAD * 2;
		int height = contentHeight();
		CANVAS.rounded(left, top, width, height, 5.0F, colors().container());

		CANVAS.text("<", left + 8, top + 7, colors().muted(), LABEL);
		CANVAS.text("Add module to " + keyName(selectedKey), left + 24, top + 7, colors().text(), LABEL);
		CANVAS.textRight("X", left + width - 12, top + 7, colors().muted(), LABEL);

		CANVAS.rounded(left + 8, top + 22, width - 16, 18, 3.0F, colors().surface());
		CANVAS.text(search.isEmpty() ? "Type to search" : search + "_", left + 12, CANVAS.textY(top + 22, 18, BODY), search.isEmpty() ? colors().faint() : colors().text(), BODY);

		List<Module> filtered = filtered();
		int listTop = top + 46;
		int listHeight = height - 52;
		pickerScroll.bounds(filtered.size() * PICKER_ROW, listHeight);
		int offset = pickerScroll.offset();
		CANVAS.push();
		CANVAS.clip(left + 8, listTop, width - 16, listHeight);
		for (int i = 0; i < filtered.size(); i++) {
			Module module = filtered.get(i);
			int rowY = listTop - offset + i * PICKER_ROW;
			if (rowY + PICKER_ROW < listTop || rowY > listTop + listHeight) continue;

			boolean bound = module.getBind() == selectedKey;
			boolean hovered = mouseX >= left + 8 && mouseX < left + width - 8 && mouseY >= rowY && mouseY < rowY + PICKER_ROW;
			if (hovered || bound) CANVAS.rounded(left + 8, rowY, width - 16, PICKER_ROW - 2, 3.0F, bound ? colors().primaryContainer() : colors().containerHigh());
			CANVAS.text(CANVAS.ellipsize(module.label(), width - 100, BODY), left + 12, CANVAS.textY(rowY, PICKER_ROW - 2, BODY), module.isEnabled() ? colors().text() : colors().muted(), BODY);
			CANVAS.textRight(bound ? "bound" : module.bindName(), left + width - 14, CANVAS.textY(rowY, PICKER_ROW - 2, BODY), bound ? colors().accent() : colors().faint(), BODY);
		}
		CANVAS.flush();
		CANVAS.pop();
		pickerScroll.render(left + width - 10, listTop, mouseX, mouseY);
	}

	private static String keyName(int key) {
		if (key < 0) return "Mouse " + (key + 101);
		return switch (key) {
			case Keyboard.KEY_CAPITAL -> "Caps Lock";
			case Keyboard.KEY_LSHIFT -> "Left Shift";
			case Keyboard.KEY_RSHIFT -> "Right Shift";
			case Keyboard.KEY_LCONTROL -> "Left Ctrl";
			case Keyboard.KEY_RCONTROL -> "Right Ctrl";
			case Keyboard.KEY_LMENU -> "Left Alt";
			case Keyboard.KEY_RMENU -> "Right Alt";
			case Keyboard.KEY_RETURN -> "Enter";
			case Keyboard.KEY_BACK -> "Backspace";
			default -> Keyboard.getKeyName(key);
		};
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (selectedKey != null) {
			int left = x + PAD;
			int top = contentTop();
			int width = panelWidth() - PAD * 2;
			int height = contentHeight();
			if (adding) {
				if (pickerScroll.mouseClicked(mouseX, mouseY)) return;

				if (mouseX >= left + width - 24 && mouseX < left + width && mouseY >= top && mouseY < top + 22) {
					selectedKey = null;
					adding = false;
					return;
				}
				if (mouseX >= left + 4 && mouseX < left + 20 && mouseY >= top && mouseY < top + 22) {
					adding = false;
					search = "";
					return;
				}
				if (mouseX < left + 8 || mouseX >= left + width - 8 || mouseY < top + 46 || mouseY >= top + height) return;

				int index = (mouseY - (top + 46) + pickerScroll.offset()) / PICKER_ROW;
				List<Module> filtered = filtered();
				if (index < 0 || index >= filtered.size()) return;

				Module module = filtered.get(index);
				module.setBind(module.getBind() == selectedKey ? Keyboard.KEY_NONE : selectedKey);
				IllusionClient.CONFIG.edited(IllusionClient.MODULES.get(ClickGuiModule.class));
				adding = false;
				search = "";
				pickerScroll.reset();
				return;
			}

			if (mouseX >= left + width - 24 && mouseX < left + width && mouseY >= top && mouseY < top + 22) {
				selectedKey = null;
				return;
			}
			if (mouseX >= addX && mouseX < addX + addWidth && mouseY >= addY && mouseY < addY + addHeight) {
				adding = true;
				search = "";
				pickerScroll.reset();
				return;
			}

			List<Module> bound = bound(selectedKey);
			int listTop = top + 48;
			int listHeight = height - 54;
			if (bindScroll.mouseClicked(mouseX, mouseY)) return;
			if (mouseX >= left + 8 && mouseX < left + width - 8 && mouseY >= listTop && mouseY < listTop + listHeight) {
				int index = (mouseY - listTop + bindScroll.offset()) / PICKER_ROW;
				if (index < 0 || index >= bound.size()) return;
				if (mouseX >= left + width - 30) {
					Module module = bound.get(index);
					module.setBind(Keyboard.KEY_NONE);
					IllusionClient.CONFIG.edited(IllusionClient.MODULES.get(ClickGuiModule.class));
				}
			}
			return;
		}

		for (KeyHit hit : hits) {
			if (mouseX < hit.x || mouseX >= hit.x + hit.width || mouseY < hit.y || mouseY >= hit.y + hit.height) continue;
			if (button == 1) {
				for (Module module : bound(hit.code)) module.setBind(Keyboard.KEY_NONE);
				IllusionClient.CONFIG.edited(IllusionClient.MODULES.get(ClickGuiModule.class));
			} else {
				selectedKey = hit.code;
				adding = false;
				search = "";
				bindScroll.reset();
			}
			return;
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int button) {
		pickerScroll.mouseReleased();
	}

	@Override
	protected void scrolled(int mouseX, int direction) {
		if (selectedKey == null) return;
		if (adding) pickerScroll.scroll(-direction * PICKER_ROW * 3);
		else bindScroll.scroll(-direction * PICKER_ROW * 3);
	}

	@Override
	protected void keyPressed(char chr, int key) {
		if (selectedKey != null) {
			if (adding) {
				if (key == Keyboard.KEY_ESCAPE) {
					adding = false;
					search = "";
				} else if (key == Keyboard.KEY_BACK) search = search.isEmpty() ? "" : search.substring(0, search.length() - 1);
				else if (chr >= 32 && chr != 127) search += chr;
			} else if (key == Keyboard.KEY_ESCAPE) selectedKey = null;
			return;
		}
		if (key == Keyboard.KEY_ESCAPE) close();
	}

	@Override
	protected void removed() {
		selectedKey = null;
		adding = false;
		search = "";
	}
}
