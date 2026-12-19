package org.codeberg.illusionclient.feature.ui;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.feature.module.profiles.ProfileModule;
import org.codeberg.illusionclient.feature.ui.component.Component;
import org.codeberg.illusionclient.feature.ui.component.KeybindComponent;
import org.codeberg.illusionclient.feature.ui.component.ModuleComponent;
import org.codeberg.illusionclient.util.stats.Statistics;
import org.codeberg.illusionclient.ui.Animation;
import org.codeberg.illusionclient.ui.Easing;
import org.codeberg.illusionclient.ui.Scroll;
import org.codeberg.illusionclient.ui.TextField;
import org.codeberg.illusionclient.ui.Tones;
import org.codeberg.illusionclient.ui.ornithe.MinecraftBackend;
import org.lwjgl.input.Keyboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.TOOLTIP;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.BODY;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class PanelGui extends ClickGui {
	private static final Logger LOGGER = LoggerFactory.getLogger(PanelGui.class);
	private static final String STATE = "panel";
	private static final int MAX_WIDTH = 460;
	private static final int MAX_HEIGHT = 290;
	private static final int SIDEBAR = 124;
	private static final int TITLE = 30;
	private static final int SEARCH = 18;
	private static final int ENTRY = 20;
	private static final int PADDING = 10;
	private static final int HEADER = 40;
	private static final int CARD = 38;
	private static final int CARD_GAP = 4;
	private static final int KEY_Y = (CARD - ModuleComponent.KEY_HEIGHT) / 2;
	private static final int LINE_GAP = 4;
	private static final int STAT = 20;
	private static final int STAT_GAP = 2;
	private static final int CHIP_HEIGHT = 16;
	private static final int SCROLL_STEP = 16;
	private static final int MAX_QUERY = 24;
	private static final int BACK_BUTTON = 3;
	private static final int FORWARD_BUTTON = 4;
	private static final float RADIUS = 8.0F;
	private static final int STAGGER = 20;
	private static final int MAX_STAGGER = 6;
	private static final float SLIDE = 14.0F;
	private static final Category[] CATEGORIES = Category.values();
	private static final int BOTTOM_FROM = Category.PROFILES.ordinal();
	private static final String[] STAT_NAMES = {"Playtime", "Auto clicks", "Best combo", "Most toggled", "Modules on", "FPS", "Ping"};

	private final Reference2ObjectMap<Module, List<Component>> components = new Reference2ObjectOpenHashMap<>();
	private final Reference2ObjectMap<Module, Motion> motions = new Reference2ObjectOpenHashMap<>();
	private final Animation[] entryHover = new Animation[CATEGORIES.length + 1];
	private final Animation pillY = new Animation(160, Easing.OUT_CUBIC, Float.NaN);
	private final Animation pillAlpha = new Animation(120, Easing.OUT_CUBIC);
	private final Animation pageIn = new Animation(220, Easing.OUT_CUBIC, 1.0F);
	private final Animation searchHover = new Animation(100, Easing.OUT_CUBIC);
	private final Animation searchFocus = new Animation(160, Easing.OUT_CUBIC);
	private float slideX, slideY;
	private final Scroll scroll = new Scroll(CANVAS);
	private boolean searching;
	private final List<Card> cards = new ObjectArrayList<>();
	private final List<Chip> chips = new ObjectArrayList<>();
	private final List<Page> history = new ObjectArrayList<>();
	private final List<Component> visibleOptions = new ObjectArrayList<>();
	private String matchedQuery;
	private List<Module> matched = List.of();
	private int matchedVersion;
	private Category listedCategory;
	private List<Module> listed = List.of();
	private int listedVersion;
	private final TextField search = new TextField(CANVAS, LABEL, MAX_QUERY);
	private int x = Integer.MIN_VALUE, y, panelWidth, panelHeight;
	private int dragX, dragY;
	private boolean dragging;
	private int page;
	private Category category;
	private Module module;
	private int contentHeight;
	private final long[] statKeys = new long[STAT_NAMES.length];
	private final String[] statValues = new String[STAT_NAMES.length];
	private Module statModule;
	private String statLabel;
	private String username, welcome;
	private int headerCount = -1, headerOn = -1, headerSize = -1;
	private String headerLabel;
	private HudEditor hud;
	private int hudButtonX, hudButtonY, hudButtonWidth, hudButtonHeight;

	public PanelGui() {
		for (int i = 0; i < entryHover.length; i++) entryHover[i] = new Animation(100, Easing.OUT_CUBIC);
		history.add(new Page(null, null));
		load();
	}

	private void openHudEditor() {
		if (hud == null) hud = new HudEditor();
		hud.open();
	}

	private static boolean within(int mouseX, int mouseY, int x, int y, int width, int height) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
	}

	private boolean changed(int index, long key) {
		if (statValues[index] != null && statKeys[index] == key) return false;
		statKeys[index] = key;
		return true;
	}

	private static String duration(long millis) {
		long minutes = millis / 60000;
		return minutes < 60 ? minutes + "m " + millis / 1000 % 60 + "s" : minutes / 60 + "h " + minutes % 60 + "m";
	}

	private static String normalize(String text) {
		return text.replace(" ", "").toLowerCase(Locale.ROOT);
	}

	@Override
	protected void init() {
		panelWidth = Math.min(MAX_WIDTH, width - PADDING * 2);
		panelHeight = Math.min(MAX_HEIGHT, height - PADDING * 2);
		if (x == Integer.MIN_VALUE) {
			x = (width - panelWidth) / 2;
			y = (height - panelHeight) / 2;
		}
		clampPosition();
	}

	private void load() {
		JsonElement saved = IllusionClient.CONFIG.gui.get(STATE);
		if (saved == null) return;

		try {
			JsonObject state = saved.getAsJsonObject();
			Category savedCategory = state.has("category") ? Category.valueOf(state.get("category").getAsString()) : null;
			String moduleKey = state.has("module") ? state.get("module").getAsString() : null;
			Module savedModule = moduleKey == null ? null
				: IllusionClient.MODULES.modules.stream().filter(entry -> entry.key.equals(moduleKey) && !entry.hudOnly).findFirst().orElse(null);

			if (state.has("x")) {
				x = state.get("x").getAsInt();
				y = state.get("y").getAsInt();
			}
			if (savedCategory != null) {
				history.add(new Page(savedCategory, savedModule != null && savedModule.category == savedCategory ? savedModule : null));
				page = 1;
				category = history.get(page).category;
				module = history.get(page).module;
			}
		} catch (RuntimeException e) {
			LOGGER.warn("Ignoring invalid saved layout for the panel: {}", e.toString());
		}
	}

	@Override
	protected void renderScaled(int mouseX, int mouseY, float tickDelta) {
		if (module != null && !IllusionClient.MODULES.modules.contains(module)) navigate(new Page(module.category, null));
		if (dragging) {
			x = mouseX - dragX;
			y = mouseY - dragY;
			clampPosition();
		}

		if (searching != !search.isEmpty()) {
			searching = !searching;
			transition(0.0F, SLIDE / 2.0F);
		}

		CANVAS.shadow(x, y + 2, panelWidth, panelHeight, RADIUS, 10.0F, colors().shadow());
		CANVAS.rounded(x, y, panelWidth, panelHeight, RADIUS, colors().surface());

		renderSidebar(mouseX, mouseY);
		enter(0);
		renderHeader(mouseX, mouseY);
		exit();
		renderContent(mouseX, mouseY);

		TOOLTIP.render(mouseX, mouseY, width, height);
	}

	private void renderSidebar(int mouseX, int mouseY) {
		CANVAS.rounded(x, y, SIDEBAR, panelHeight, RADIUS, colors().surfaceLow());
		CANVAS.rect(x + SIDEBAR - (int) RADIUS, y, (int) RADIUS, panelHeight, colors().surfaceLow());

		Icon.LOGO.draw(x + PADDING, y + (TITLE - Icon.LOGO.height) / 2, colors().accent());
		CANVAS.text(IllusionClient.NAME, x + PADDING + 14, CANVAS.textY(y, TITLE, LABEL), colors().text(), LABEL);
		CANVAS.rect(x + PADDING, y + TITLE - 1, SIDEBAR - PADDING * 2, 1, colors().divider());

		renderSearch(mouseX, mouseY);

		int active = search.isEmpty() ? category == null ? 0 : category.ordinal() + 1 : -1;
		float shown = pillAlpha.animate(active >= 0 ? 1.0F : 0.0F);
		if (active >= 0) {
			if (Float.isNaN(pillY.target())) pillY.set(entryTop(active) - y);
			pillY.target(entryTop(active) - y);
		}
		if (shown > 0.0F) {
			CANVAS.rounded(x + 6, y + pillY.value() + 1, SIDEBAR - 12, ENTRY - 2, (ENTRY - 2) / 2.0F, Tones.alpha(colors().secondaryContainer(), shown));
		}

		entry(0, Icon.HOME, "Home", active == 0, mouseX, mouseY);
		for (int i = 0; i < CATEGORIES.length; i++) {
			Category entry = CATEGORIES[i];
			entry(i + 1, Icon.of(entry), entry.title(), active == i + 1, mouseX, mouseY);
		}
	}

	private int entryTop(int index) {
		if (index <= BOTTOM_FROM) return listTop() + index * ENTRY;
		int bottom = y + panelHeight - 6 - (CATEGORIES.length + 1 - index) * ENTRY;
		return Math.max(bottom, listTop() + index * ENTRY);
	}

	private void renderSearch(int mouseX, int mouseY) {
		int boxX = searchLeft();
		int boxY = searchTop();
		int boxWidth = searchWidth();
		boolean focused = search.focused();
		boolean hovered = within(mouseX, mouseY, boxX, boxY, boxWidth, SEARCH);

		float focus = searchFocus.animate(focused ? 1.0F : 0.0F);
		float hover = searchHover.animate(hovered && !focused ? 1.0F : 0.0F);
		CANVAS.rounded(boxX, boxY, boxWidth, SEARCH, SEARCH / 2.0F, Tones.mix(colors().containerHigh(), colors().containerHighest(), hover));
		Component.focusRing(boxX, boxY, boxWidth, SEARCH, SEARCH / 2.0F, focus);

		int iconX = searchIconLeft();
		Icon.SEARCH.draw(iconX, boxY + (SEARCH - Icon.SEARCH.height) / 2, Tones.mix(colors().faint(), colors().muted(), focus));
		search.render(searchTextLeft(), CANVAS.textY(boxY, SEARCH, LABEL), iconX - 6 - searchTextLeft(), "Find a module", mouseX);
	}

	private void entry(int index, Icon icon, String name, boolean active, int mouseX, int mouseY) {
		int left = x + 6;
		int width = SIDEBAR - 12;
		int rowY = entryTop(index);
		boolean hovered = within(mouseX, mouseY, left, rowY, width, ENTRY);
		float hover = entryHover[index].animate(hovered && !active ? 1.0F : 0.0F);

		if (hover > 0.0F) CANVAS.rounded(left, rowY + 1, width, ENTRY - 2, (ENTRY - 2) / 2.0F, Tones.alpha(colors().containerHigh(), hover));

		int color = active ? colors().onSecondaryContainer() : Tones.mix(colors().muted(), colors().text(), hover);
		icon.draw(left + 8, rowY + (ENTRY - icon.height) / 2, color);
		CANVAS.text(name, left + 8 + icon.width + 7, CANVAS.textY(rowY, ENTRY, LABEL), color, LABEL);
	}

	private void renderHeader(int mouseX, int mouseY) {
		int left = contentLeft();
		int right = left + contentWidth();
		float textY = CANVAS.textY(y, TITLE, LABEL);

		if (!search.isEmpty()) {
			int count = matches().size();
			CANVAS.text("Search", left, textY, colors().text(), LABEL);
			if (count != headerCount || headerOn != -1) {
				headerCount = count;
				headerOn = -1;
				headerLabel = count + (count == 1 ? " result" : " results");
			}
			CANVAS.textRight(headerLabel, right, textY, colors().faint(), BODY);
		} else if (module != null) {
			String parent = module.category.title();
			int parentWidth = CANVAS.width(parent, LABEL);
			CANVAS.text(parent, left, textY, crumbHovered(mouseX, mouseY) ? colors().text() : colors().muted(), LABEL);
			Icon.CHEVRON.draw(left + parentWidth + 6, y + (TITLE - Icon.CHEVRON.height) / 2, colors().faint());
			CANVAS.text(module.label(), left + parentWidth + 6 + Icon.CHEVRON.width + 6, textY, colors().text(), LABEL);
		} else if (category != null) {
			List<Module> list = modules(category);
			int on = enabledCount(list);
			CANVAS.text(category.title(), left, textY, colors().text(), LABEL);
			if (on != headerOn || list.size() != headerSize) {
				headerOn = on;
				headerSize = list.size();
				headerCount = -1;
				headerLabel = on + " of " + list.size() + " on";
			}
			CANVAS.textRight(headerLabel, right, textY, colors().faint(), BODY);
		} else {
			CANVAS.text("Home", left, textY, colors().text(), LABEL);
		}
	}

	private void renderContent(int mouseX, int mouseY) {
		int left = contentLeft();
		int top = contentTop();
		int width = contentWidth();
		int viewport = contentViewport();
		boolean inside = within(mouseX, mouseY, left, top, width, viewport);

		cards.clear();
		chips.clear();
		CANVAS.push();
		CANVAS.clip(left, top, width, viewport);
		int scrolled = top - scroll.offset();
		if (!search.isEmpty()) contentHeight = renderSearchResults(scrolled, inside, mouseX, mouseY);
		else if (module != null) contentHeight = renderModule(module, scrolled, mouseX, mouseY);
		else if (category != null) contentHeight = renderCards(modules(category), scrolled, inside, mouseX, mouseY);
		else contentHeight = renderHome(scrolled, inside, mouseX, mouseY);
		CANVAS.pop();
		scroll.bounds(contentHeight, viewport);
		if (!scroll.atTop()) {
			CANVAS.corner(left + width, top, Component.RADIUS, 0, colors().surface());
			CANVAS.corner(left, top, Component.RADIUS, 1, colors().surface());
		}
		if (!scroll.atBottom()) {
			CANVAS.corner(left, top + viewport, Component.RADIUS, 2, colors().surface());
			CANVAS.corner(left + width, top + viewport, Component.RADIUS, 3, colors().surface());
		}
		scroll.render(left + width + (PADDING - Scroll.WIDTH) / 2, top, mouseX, mouseY);

		if (!inside) TOOLTIP.hide();
	}

	private int renderSearchResults(int top, boolean inside, int mouseX, int mouseY) {
		List<Module> matches = matches();
		if (!matches.isEmpty()) return renderCards(matches, top, inside, mouseX, mouseY);

		int left = contentLeft();
		enter(1);
		CANVAS.text("No modules match \"" + search.text() + "\".", left, top + 2, colors().text(), LABEL);
		CANVAS.text("Check the spelling, or try a few letters of the name.", left, top + 14, colors().muted(), BODY);
		exit();
		return 22;
	}

	private int renderCards(List<Module> list, int top, boolean inside, int mouseX, int mouseY) {
		int left = contentLeft();
		int width = contentWidth();
		int cardY = top;
		for (int i = 0; i < list.size(); i++) {
			Module entry = list.get(i);
			enter(i + 1);
			card(entry, left, cardY, width, inside && within(mouseX, mouseY, left, cardY, width, CARD), mouseX, mouseY);
			exit();
			cards.add(new Card(entry, cardY));
			cardY += CARD + CARD_GAP;
		}
		return cardY - CARD_GAP - top;
	}

	private void card(Module entry, int left, int top, int width, boolean hovered, int mouseX, int mouseY) {
		Motion motion = motion(entry);
		float enabled = motion.enabled.animate(entry.isEnabled() ? 1.0F : 0.0F);
		CANVAS.rounded(left, top, width, CARD, Component.RADIUS, ModuleComponent.fill(motion.hover.animate(hovered ? 1.0F : 0.0F), enabled));

		int chevronX = chevronLeft(left, width);
		boolean chevronHovered = hovered && mouseX >= chevronX - PADDING;
		Icon.CHEVRON.draw(chevronX, top + (CARD - Icon.CHEVRON.height) / 2, chevronHovered ? colors().text() : hovered ? colors().muted() : colors().faint());

		ModuleComponent.drawObsMarker(entry, chevronLeft(left, width) - PADDING, top + KEY_Y, mouseX, mouseY, PADDING);
		int textRight = keyRight(entry, left, width) - PADDING + 6;
		boolean listening = KeybindComponent.listening(entry);
		String key = ModuleComponent.keyLabel(entry, hovered, listening);
		if (key != null) {
			int keyX = keyLeft(entry, key, left, width);
			int keyWidth = keyRight(entry, left, width) - keyX;
			boolean keyHovered = hovered && within(mouseX, mouseY, keyX, top + KEY_Y, keyWidth, ModuleComponent.KEY_HEIGHT);
			ModuleComponent.drawKey(keyX, top + KEY_Y, key, listening, entry.getBind() != Keyboard.KEY_NONE, keyHovered);
			textRight = keyX - PADDING;

			if (ModuleComponent.showHold(entry, hovered)) {
				int holdX = holdLeft(keyX);
				boolean holdHovered = hovered && within(mouseX, mouseY, holdX, top + KEY_Y, keyX - 6 - holdX, ModuleComponent.KEY_HEIGHT);
				ModuleComponent.drawKey(holdX, top + KEY_Y, ModuleComponent.HOLD, false, entry.isHold(), holdHovered);
				textRight = holdX - PADDING;
			}
		}
		if (entry instanceof ProfileModule profile && !profile.tag.equals(ProfileModule.NO_TAG)) {
			int tagX = textRight + PADDING - 6 - ModuleComponent.keyWidth(profile.tag);
			ModuleComponent.drawTag(tagX, top + KEY_Y, profile.tag);
			textRight = tagX - PADDING;
		}

		int textX = left + PADDING;
		int nameColor = ModuleComponent.label(enabled);
		if (entry.description == null) {
			CANVAS.text(entry.label(), textX, CANVAS.textY(top, CARD, LABEL), nameColor, LABEL);
			return;
		}

		String text = entry.description.value();
		String trimmed = CANVAS.ellipsize(text, textRight - textX, BODY);
		float nameY = twoLineY(top, CARD);
		CANVAS.text(entry.label(), textX, nameY, nameColor, LABEL);
		CANVAS.text(trimmed, textX, nameY + CANVAS.textHeight(LABEL) + LINE_GAP, colors().muted(), BODY);
		if (hovered && !trimmed.equals(text)) Component.showTooltip(entry.description);
	}

	private int renderModule(Module module, int top, int mouseX, int mouseY) {
		int left = contentLeft();
		int width = contentWidth();
		boolean hovered = within(mouseX, mouseY, left, top, width, HEADER);
		enter(1);
		Motion motion = motion(module);
		float enabled = motion.enabled.animate(module.isEnabled() ? 1.0F : 0.0F);
		CANVAS.rounded(left, top, width, HEADER, Component.RADIUS, 0.0F, ModuleComponent.fill(motion.hover.animate(hovered ? 1.0F : 0.0F), enabled));
		float nameY = module.description == null ? CANVAS.textY(top, HEADER, LABEL) : twoLineY(top, HEADER);
		CANVAS.text(module.label(), left + PADDING, nameY, ModuleComponent.label(enabled), LABEL);

		int textRight = ModuleComponent.drawObsMarker(module, left + width - PADDING, top + (HEADER - ModuleComponent.KEY_HEIGHT) / 2, mouseX, mouseY, PADDING);

		if (module.description != null) {
			String text = module.description.value();
			String trimmed = CANVAS.ellipsize(text, textRight - left - PADDING, BODY);
			CANVAS.text(trimmed, left + PADDING, nameY + CANVAS.textHeight(LABEL) + LINE_GAP, Tones.mix(colors().muted(), colors().onPrimaryContainer(), enabled), BODY);
			if (hovered && !trimmed.equals(text)) Component.showTooltip(module.description);
		}

		exit();

		int rowY = top + HEADER;
		List<Component> visible = visibleOptions(module);
		for (int i = 0; i < visible.size(); i++) {
			Component component = visible.get(i);
			component.place(left, rowY, width, i == visible.size() - 1);
			enter(i + 2);
			component.render(mouseX, mouseY);
			exit();
			rowY += component.height();
		}
		return rowY - top;
	}

	private int renderHome(int top, boolean inside, int mouseX, int mouseY) {
		int left = contentLeft();
		int width = contentWidth();
		String name = minecraft.getSession().getUsername();
		if (!name.equals(username)) {
			username = name;
			welcome = "Welcome back, " + name;
		}
		enter(1);
		CANVAS.text(welcome, left, top + 2, colors().text(), LABEL);
		CANVAS.text("Left-click toggles a module, right-click opens its settings.", left, top + 14, colors().muted(), BODY);

		String hudLabel = "HUD editor";
		hudButtonWidth = CANVAS.width(hudLabel, LABEL) + 16;
		hudButtonHeight = 18;
		hudButtonX = left + width - hudButtonWidth;
		hudButtonY = top + 24;
		CANVAS.rounded(hudButtonX, hudButtonY, hudButtonWidth, hudButtonHeight, 9.0F, colors().primaryContainer());
		CANVAS.text(hudLabel, hudButtonX + 8, CANVAS.textY(hudButtonY, hudButtonHeight, LABEL), colors().onPrimaryContainer(), LABEL);
		exit();

		List<Module> all = IllusionClient.MODULES.modules.stream().filter(module -> !module.hudOnly).toList();
		int enabled = enabledCount(all);
		Statistics statistics = IllusionClient.STATS;
		int ping = statistics.ping();
		Module mostToggled = statistics.mostToggled();
		long playtime = statistics.playtime();
		long toggles = mostToggled == null ? -1 : statistics.toggles.getLong(mostToggled.key);
		int fps = Minecraft.getCurrentFps();
		String[] stats = statValues;
		if (changed(0, playtime / 1000)) stats[0] = duration(playtime);
		if (changed(1, statistics.autoClicks)) stats[1] = String.format("%,d", statistics.autoClicks);
		if (changed(2, statistics.bestCombo)) stats[2] = String.format("%,d", statistics.bestCombo);
		String toggled = mostToggled == null ? null : mostToggled.label();
		if (changed(3, toggles) | mostToggled != statModule | toggled != statLabel) {
			statModule = mostToggled;
			statLabel = toggled;
			stats[3] = toggled == null ? "None" : toggled + " (" + String.format("%,d", toggles) + ")";
		}
		if (changed(4, enabled)) stats[4] = enabled + " of " + all.size();
		if (changed(5, fps)) stats[5] = String.valueOf(fps);
		if (changed(6, ping)) stats[6] = ping < 0 ? "Offline" : ping + " ms";

		enter(2);
		CANVAS.text("Session", left, top + 52, colors().text(), LABEL);
		exit();
		int rowY = top + 66;
		for (int i = 0; i < stats.length; i++) {
			enter(i + 3);
			float topRadius = i == 0 ? Component.RADIUS : 0.0F;
			float bottomRadius = i == stats.length - 1 ? Component.RADIUS : 0.0F;
			CANVAS.rounded(left, rowY, width, STAT, topRadius, bottomRadius, colors().containerHigh());
			float textY = CANVAS.textY(rowY, STAT, LABEL);
			CANVAS.text(STAT_NAMES[i], left + PADDING, textY, colors().muted(), BODY);
			CANVAS.textRight(stats[i], left + width - PADDING, textY, colors().text(), LABEL);
			exit();
			rowY += STAT + STAT_GAP;
		}

		enter(stats.length + 3);
		int labelY = rowY + 16;
		CANVAS.text("Active modules", left, labelY, colors().text(), LABEL);

		int accent = colors().accent();
		int chipX = left;
		int chipY = labelY + 14;
		for (Module entry : all) {
			if (!entry.isEnabled() || entry.hudOnly) continue;

			String label = entry.label();
			int chipWidth = CANVAS.width(label, LABEL) + 22;
			if (chipX + chipWidth > left + width && chipX > left) {
				chipX = left;
				chipY += CHIP_HEIGHT + 4;
			}

			boolean hovered = inside && within(mouseX, mouseY, chipX, chipY, chipWidth, CHIP_HEIGHT);
			float hover = motion(entry).hover.animate(hovered ? 1.0F : 0.0F);
			CANVAS.rounded(chipX, chipY, chipWidth, CHIP_HEIGHT, CHIP_HEIGHT / 2.0F, Tones.mix(colors().secondaryContainer(), colors().primaryContainer(), hover));
			CANVAS.rounded(chipX + 7, chipY + CHIP_HEIGHT / 2 - 2, 4, 4, 2.0F, accent);
			CANVAS.text(label, chipX + 15, CANVAS.textY(chipY, CHIP_HEIGHT, LABEL), Tones.mix(colors().onSecondaryContainer(), colors().onPrimaryContainer(), hover), LABEL);
			chips.add(new Chip(entry, chipX, chipY, chipWidth));
			chipX += chipWidth + 4;
		}
		if (chips.isEmpty()) CANVAS.text("Nothing is on. Turn modules on from their category.", left, CANVAS.textY(chipY, CHIP_HEIGHT, LABEL), colors().muted(), BODY);
		exit();

		return chipY + CHIP_HEIGHT - top;
	}

	@Override
	protected void mouseClicked(int mouseX, int mouseY, int button) {
		if (KeybindComponent.mouseBound(button)) return;
		if (button == BACK_BUTTON) {
			back();
			return;
		}
		if (button == FORWARD_BUTTON) {
			forward();
			return;
		}

		if (within(mouseX, mouseY, searchLeft(), searchTop(), searchWidth(), SEARCH)) {
			if (button == 0) search.mouseClicked(mouseX, searchTextLeft());
			else search.focus();
			return;
		}
		search.blur();

		if (module != null && search.isEmpty() && crumbHovered(mouseX, mouseY)) {
			show(module.category);
			return;
		}

		if (within(mouseX, mouseY, x, y, panelWidth, TITLE)) {
			if (button == 0) {
				dragging = true;
				dragX = mouseX - x;
				dragY = mouseY - y;
			}
			return;
		}

		for (int i = 0; i <= CATEGORIES.length; i++) {
			if (within(mouseX, mouseY, x, entryTop(i), SIDEBAR, ENTRY)) {
				show(i == 0 ? null : CATEGORIES[i - 1]);
				return;
			}
		}

		if (scroll.mouseClicked(mouseX, mouseY)) return;
		if (!within(mouseX, mouseY, contentLeft(), contentTop(), contentWidth(), contentViewport())) return;

		if (search.isEmpty() && module == null && category == null && within(mouseX, mouseY, hudButtonX, hudButtonY, hudButtonWidth, hudButtonHeight)) {
			openHudEditor();
			return;
		}

		if (!search.isEmpty() || module == null && category != null) {
			for (Card card : cards) {
				if (!within(mouseX, mouseY, contentLeft(), card.y, contentWidth(), CARD)) continue;

				String key = ModuleComponent.keyLabel(card.module, true, false);
				int keyX = key == null ? keyRight(card.module, contentLeft(), contentWidth()) : keyLeft(card.module, key, contentLeft(), contentWidth());
				boolean onKey = within(mouseX, mouseY, keyX, card.y + KEY_Y, keyRight(card.module, contentLeft(), contentWidth()) - keyX, ModuleComponent.KEY_HEIGHT);
				int holdX = holdLeft(keyX);
				boolean onHold = ModuleComponent.showHold(card.module, true) && within(mouseX, mouseY, holdX, card.y + KEY_Y, keyX - 6 - holdX, ModuleComponent.KEY_HEIGHT);
				boolean onChevron = mouseX >= chevronLeft(contentLeft(), contentWidth()) - PADDING;
				if (button == 2 || button == 0 && onKey) KeybindComponent.listen(card.module);
				else if (button == 0 && onHold) card.module.setHold(!card.module.isHold());
				else if (button == 1 || button == 0 && (onChevron || !card.module.toggleable || card.module instanceof ClickGuiModule)) open(card.module);
				else if (button == 0) card.module.toggle();
				return;
			}
		} else if (module == null) {
			for (Chip chip : chips) {
				if (within(mouseX, mouseY, chip.x, chip.y, chip.width, CHIP_HEIGHT)) {
					open(chip.module);
					return;
				}
			}
		} else if (within(mouseX, mouseY, contentLeft(), contentTop() - scroll.offset(), contentWidth(), HEADER)) {
			if (button == 0 && !(module instanceof ClickGuiModule)) module.toggle();
		} else {
			for (Component component : visibleOptions(module)) component.mouseClicked(mouseX, mouseY, button);
		}
	}

	@Override
	protected void mouseReleased(int mouseX, int mouseY, int button) {
		release();
	}

	@Override
	protected void scrolled(int mouseX, int direction) {
		if (mouseX >= x + SIDEBAR) scroll.scroll(-direction * SCROLL_STEP);
	}

	@Override
	protected void keyPressed(char chr, int key) {
		if (KeybindComponent.keyBound(key)) return;

		if (module != null && search.isEmpty()) {
			for (Component component : visibleOptions(module)) {
				if (component.keyPressed(key)) return;
			}
		}

		if (key == Keyboard.KEY_ESCAPE) {
			if (search.focused() || !search.isEmpty()) clearSearch();
			else super.keyPressed(chr, key);
			return;
		}

		if (search.focused()) {
			if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
				List<Module> matches = search.isEmpty() ? List.of() : matches();
				if (!matches.isEmpty()) open(matches.getFirst());
				return;
			}

			String before = search.text();
			if (search.keyPressed(chr, MinecraftBackend.key(key))) {
				if (!before.equals(search.text())) scroll.reset();
				return;
			}
		}

		if (Screen.isControlDown() && (key == Keyboard.KEY_F || key == Keyboard.KEY_E)) {
			search.focus();
			search.keyPressed('\0', TextField.Key.SELECT_ALL);
		} else if (Screen.isAltDown() && key == Keyboard.KEY_LEFT || key == Keyboard.KEY_BACK) {
			back();
		} else if (Screen.isAltDown() && key == Keyboard.KEY_RIGHT) {
			forward();
		} else if (chr > ' ' && chr <= '~' && !Screen.isControlDown()) {
			search.focus();
			search.keyPressed(chr, TextField.Key.CHARACTER);
			scroll.reset();
		} else {
			super.keyPressed(chr, key);
		}
	}

	@Override
	protected boolean capturesBind() {
		return search.focused();
	}

	@Override
	protected void removed() {
		release();
		save();
	}

	public void resetPosition() {
		x = Integer.MIN_VALUE;
		if (isCurrent()) init();
		save();
	}

	private void save() {
		JsonObject state = new JsonObject();
		if (x != Integer.MIN_VALUE) {
			state.addProperty("x", x);
			state.addProperty("y", y);
		}
		if (category != null) state.addProperty("category", category.name());
		if (module != null) state.addProperty("module", module.key);
		IllusionClient.CONFIG.gui.add(STATE, state);
		IllusionClient.CONFIG.save();
	}

	private void show(Category category) {
		navigate(new Page(category, null));
	}

	private void open(Module module) {
		navigate(new Page(module.category, module));
	}

	private void navigate(Page target) {
		clearSearch();
		if (target.equals(history.get(page))) return;

		history.subList(page + 1, history.size()).clear();
		history.add(target);
		page++;
		apply();
	}

	private void back() {
		if (!search.isEmpty()) {
			clearSearch();
		} else if (page > 0) {
			page--;
			apply();
		}
	}

	private void forward() {
		if (page >= history.size() - 1) return;

		clearSearch();
		page++;
		apply();
	}

	private void apply() {
		release();
		KeybindComponent.stopListening();
		Category fromCategory = category;
		Module fromModule = module;
		category = history.get(page).category;
		module = history.get(page).module;
		scroll.reset();

		if (module != null) transition(SLIDE, 0.0F);
		else if (fromModule != null && fromModule.category == category) transition(-SLIDE, 0.0F);
		else transition(0.0F, Math.signum(sidebarIndex(category) - sidebarIndex(fromCategory)) * SLIDE);
	}

	private static int sidebarIndex(Category category) {
		return category == null ? 0 : category.ordinal() + 1;
	}

	private void transition(float slideX, float slideY) {
		this.slideX = slideX;
		this.slideY = slideY;
		pageIn.set(0.0F);
		pageIn.target(1.0F);
	}

	private void enter(int index) {
		float progress = pageIn.value(Math.min(index, MAX_STAGGER) * STAGGER), rest = 1.0F - progress;
		CANVAS.push();
		CANVAS.alpha(progress);
		CANVAS.translate(slideX * rest, slideY * rest);
	}

	private void exit() {
		CANVAS.pop();
	}

	private void clearSearch() {
		if (!search.isEmpty()) scroll.reset();
		search.clear();
	}

	private void release() {
		dragging = false;
		scroll.mouseReleased();
		search.mouseReleased();
		if (module == null) return;

		for (Component component : options(module)) component.mouseReleased();
	}

	private static int enabledCount(List<Module> modules) {
		int count = 0;
		for (Module module : modules) {
			if (module.isEnabled()) count++;
		}
		return count;
	}

	private List<Module> modules(Category category) {
		if (category != listedCategory || listedVersion != IllusionClient.MODULES.version) {
			listedCategory = category;
			listedVersion = IllusionClient.MODULES.version;
			listed = IllusionClient.MODULES.modules.stream().filter(module -> module.category == category && !module.hudOnly).toList();
		}
		return listed;
	}

	private List<Module> matches() {
		if (search.text().equals(matchedQuery) && matchedVersion == IllusionClient.MODULES.version) return matched;

		matchedQuery = search.text();
		matchedVersion = IllusionClient.MODULES.version;
		String needle = normalize(matchedQuery);
		matched = IllusionClient.MODULES.modules.stream()
			.filter(entry -> !entry.hudOnly && rank(entry, needle) < 5)
			.sorted(Comparator.comparingInt(entry -> rank(entry, needle)))
			.toList();
		return matched;
	}

	private int rank(Module entry, String needle) {
		String name = normalize(entry.name);
		if (name.startsWith(needle)) return 0;
		if (name.contains(needle)) return 1;
		if (entry.aliases.stream().anyMatch(alias -> normalize(alias).contains(needle))) return 2;
		if (entry.description != null && normalize(entry.description.value()).contains(needle)) return 3;
		if (subsequence(needle, name)) return 4;
		return 5;
	}

	private static boolean subsequence(String needle, String text) {
		int found = 0;
		for (int i = 0; i < text.length() && found < needle.length(); i++) {
			if (text.charAt(i) == needle.charAt(found)) found++;
		}
		return found == needle.length();
	}

	private Motion motion(Module module) {
		Motion motion = motions.get(module);
		if (motion == null) motions.put(module, motion = new Motion(module.isEnabled()));
		return motion;
	}

	private List<Component> options(Module module) {
		return components.computeIfAbsent(module, ModuleComponent::options);
	}

	private List<Component> visibleOptions(Module module) {
		visibleOptions.clear();
		for (Component component : options(module)) {
			if (component.visible()) visibleOptions.add(component);
		}
		return visibleOptions;
	}

	private boolean crumbHovered(int mouseX, int mouseY) {
		return within(mouseX, mouseY, contentLeft(), y + 6, CANVAS.width(module.category.title(), LABEL), TITLE - 12);
	}

	private void clampPosition() {
		x = Math.clamp(x, 0, width - panelWidth);
		y = Math.clamp(y, 0, height - panelHeight);
	}

	private static float twoLineY(int top, int height) {
		return CANVAS.textY(top, height, LABEL) - (CANVAS.textHeight(LABEL) + LINE_GAP) / 2.0F;
	}

	private int keyRight(Module module, int left, int width) {
		return chevronLeft(left, width) - PADDING - ModuleComponent.obsMarkerSpace(module, PADDING);
	}

	private int keyLeft(Module module, String label, int left, int width) {
		return keyRight(module, left, width) - CANVAS.width(label, LABEL) - 10;
	}

	private int holdLeft(int keyLeft) {
		return keyLeft - 6 - CANVAS.width(ModuleComponent.HOLD, LABEL) - 10;
	}

	private int chevronLeft(int left, int width) {
		return left + width - PADDING - Icon.CHEVRON.width;
	}

	private int searchLeft() {
		return x + 6;
	}

	private int searchTop() {
		return y + TITLE + 6;
	}

	private int searchWidth() {
		return SIDEBAR - 12;
	}

	private int searchTextLeft() {
		return searchLeft() + 6;
	}

	private int searchIconLeft() {
		return searchLeft() + searchWidth() - 6 - Icon.SEARCH.width;
	}

	private int listTop() {
		return searchTop() + SEARCH + 6;
	}

	private int contentLeft() {
		return x + SIDEBAR + PADDING;
	}

	private int contentTop() {
		return y + TITLE;
	}

	private int contentWidth() {
		return panelWidth - SIDEBAR - PADDING * 2;
	}

	private int contentViewport() {
		return panelHeight - TITLE - PADDING;
	}

	private record Page(Category category, Module module) {
	}

	private static final class Motion {
		final Animation hover = new Animation(100, Easing.OUT_CUBIC);
		final Animation enabled;

		Motion(boolean enabled) {
			this.enabled = new Animation(140, Easing.OUT_CUBIC, enabled ? 1.0F : 0.0F);
		}
	}

	private record Card(Module module, int y) {
	}

	private record Chip(Module module, int x, int y, int width) {
	}
}
