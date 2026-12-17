package org.codeberg.illusionclient.feature.ui.component;

import org.lwjgl.input.Keyboard;
import org.codeberg.illusionclient.ui.Animation;
import org.codeberg.illusionclient.ui.Easing;
import org.codeberg.illusionclient.ui.TextField;
import org.codeberg.illusionclient.ui.ornithe.MinecraftBackend;

import java.util.function.Predicate;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class TextInputComponent extends Component {
	private static final int MAX_LENGTH = 32;
	private static final int BOX_HEIGHT = 16;
	private static TextInputComponent focused;

	private final TextField field = new TextField(CANVAS, LABEL, MAX_LENGTH);
	private final Animation focus = new Animation(160, Easing.OUT_CUBIC);
	private final String label;
	private final String placeholder;
	private final Predicate<String> onSubmit;

	public TextInputComponent(String label, String placeholder, Predicate<String> onSubmit) {
		this.label = label;
		this.placeholder = placeholder;
		this.onSubmit = onSubmit;
	}

	public static void blur() {
		if (focused != null) focused.field.blur();
		focused = null;
	}

	public static boolean typed(char chr, int key) {
		if (focused == null) return false;

		TextInputComponent input = focused;
		if (key == Keyboard.KEY_ESCAPE) blur();
		else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) input.submit();
		else input.field.keyPressed(chr, MinecraftBackend.key(key));
		return true;
	}

	public void submit() {
		if (!onSubmit.test(field.text())) return;
		field.clear();
		if (focused == this) focused = null;
	}

	private int boxLeft() {
		return left() + CANVAS.width(label, LABEL) + PADDING;
	}

	@Override
	public void render(int mouseX, int mouseY) {
		row(label, mouseX, mouseY);
		int boxLeft = boxLeft();
		int boxY = y + (HEIGHT - BOX_HEIGHT) / 2;
		CANVAS.rounded(boxLeft, boxY, right() - boxLeft, BOX_HEIGHT, 4.0F, colors().containerHighest());
		focusRing(boxLeft, boxY, right() - boxLeft, BOX_HEIGHT, 4.0F, focus.animate(focused == this ? 1.0F : 0.0F));
		field.render(boxLeft + 5, CANVAS.textY(y, HEIGHT, LABEL), right() - boxLeft - 10, placeholder, mouseX);
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int button) {
		if (button != 0 || !hovered(mouseX, mouseY) || mouseX < boxLeft()) return;
		focused = this;
		field.mouseClicked(mouseX, boxLeft() + 5);
	}

	@Override
	public void mouseReleased() {
		field.mouseReleased();
	}
}
