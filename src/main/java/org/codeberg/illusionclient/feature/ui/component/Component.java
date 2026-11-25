package org.codeberg.illusionclient.feature.ui.component;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.ui.Animation;
import org.codeberg.illusionclient.ui.Easing;
import org.codeberg.illusionclient.ui.Tones;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.TOOLTIP;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public abstract class Component {
	public static final int WIDTH = 176;
	public static final int HEIGHT = 24;
	public static final int PADDING = 8;
	public static final float RADIUS = 6.0F;

	protected int x, y, width = WIDTH;
	protected boolean bottom;
	protected int indent;
	protected Description description;
	protected final Animation hover = new Animation(100, Easing.OUT_CUBIC);

	public int height() {
		return HEIGHT;
	}

	public boolean visible() {
		return true;
	}

	public final void place(int x, int y, int width, boolean bottom) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.bottom = bottom;
	}

	public abstract void render(int mouseX, int mouseY);

	public void mouseClicked(int mouseX, int mouseY, int button) {
	}

	public void mouseReleased() {
	}

	public boolean keyPressed(int key) {
		return false;
	}

	protected boolean hovered(int mouseX, int mouseY) {
		return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
	}

	protected final int left() {
		return x + PADDING;
	}

	protected final int right() {
		return x + width - PADDING;
	}

	protected final void row(String label, int mouseX, int mouseY) {
		boolean hovered = hovered(mouseX, mouseY);
		if (hovered) showTooltip(description);

		CANVAS.rounded(x, y, width, height(), 0.0F, bottom ? RADIUS : 0.0F, Tones.mix(colors().container(), colors().containerHigh(), hover.animate(hovered ? 1.0F : 0.0F)));
		CANVAS.rect(left(), y, right() - left(), 2, colors().divider());
		CANVAS.text(IllusionClient.MODULES.get(ClickGuiModule.class).settingLabel(label), left() + indent, CANVAS.textY(y, HEIGHT, LABEL), colors().text(), LABEL);
	}

	public static void focusRing(float x, float y, float width, float height, float radius, float focus) {
		if (focus <= 0.0F) return;
		float grow = (1.0F - focus) * 3.0F;
		CANVAS.roundedOutline(x - grow, y - grow, width + grow * 2.0F, height + grow * 2.0F, radius + grow, 1.0F, Tones.alpha(colors().accent(), focus));
	}

	public static void showTooltip(Description description) {
		if (description != null) TOOLTIP.show(description.value());
	}

	protected final void value(String text) {
		CANVAS.textRight(text, right(), CANVAS.textY(y, HEIGHT, LABEL), colors().muted(), LABEL);
	}
}
