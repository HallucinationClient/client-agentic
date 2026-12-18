package org.codeberg.illusionclient.feature.ui;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.ui.Canvas;
import org.codeberg.illusionclient.ui.Font;
import org.codeberg.illusionclient.ui.Palette;
import org.codeberg.illusionclient.ui.TextStyle;
import org.codeberg.illusionclient.ui.Theme;
import org.codeberg.illusionclient.ui.Tooltip;
import org.codeberg.illusionclient.ui.ornithe.MinecraftBackend;

public final class Ui {
	public static final TextStyle LABEL = new TextStyle(9.5F, Font.Weight.MEDIUM);
	public static final TextStyle BODY = new TextStyle(9.5F, Font.Weight.REGULAR);
	public static final TextStyle HEADING = new TextStyle(11.5F, Font.Weight.SEMIBOLD);
	public static final int HUD_BACKGROUND = 0xA0181818;
	public static final Canvas CANVAS = new Canvas(new MinecraftBackend(), new Theme(ThemeManager::seed, ThemeManager::palette), () -> gui().font());
	public static final Tooltip TOOLTIP = new Tooltip(CANVAS, BODY);

	private static ClickGuiModule gui;

	private Ui() {
	}

	public static Palette colors() {
		return CANVAS.palette();
	}

	private static ClickGuiModule gui() {
		if (gui == null) gui = IllusionClient.MODULES.get(ClickGuiModule.class);
		return gui;
	}
}
