package org.codeberg.illusionclient.feature.ui.component;

import org.codeberg.illusionclient.feature.config.api.Option;
import org.codeberg.illusionclient.ui.Animation;
import org.codeberg.illusionclient.ui.Easing;
import org.codeberg.illusionclient.ui.Tones;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class CheckComponent extends OptionComponent {
	public static final int SWITCH_WIDTH = 24;
	public static final int SWITCH_HEIGHT = 12;
	private static final int KNOB = SWITCH_HEIGHT - 4;

	private final Animation checked = new Animation(120, Easing.OUT_CUBIC);

	public CheckComponent(Option option) {
		super(option);
		checked.set(option.getBoolean() ? 1.0F : 0.0F);
	}

	@Override
	public void render(int mouseX, int mouseY) {
		row(option.name, mouseX, mouseY);

		drawSwitch(right() - SWITCH_WIDTH, y + (HEIGHT - SWITCH_HEIGHT) / 2, checked.animate(option.getBoolean() ? 1.0F : 0.0F));
	}

	public static void drawSwitch(int x, int y, float checked) {
		float knobX = x + 2 + (SWITCH_WIDTH - KNOB - 4) * checked;
		if (checked < 1.0F) {
			CANVAS.rounded(x, y, SWITCH_WIDTH, SWITCH_HEIGHT, SWITCH_HEIGHT / 2.0F, colors().faint());
			CANVAS.rounded(x + 1, y + 1, SWITCH_WIDTH - 2, SWITCH_HEIGHT - 2, SWITCH_HEIGHT / 2.0F - 1, colors().containerHighest());
		}
		if (checked > 0.0F) CANVAS.rounded(x, y, SWITCH_WIDTH, SWITCH_HEIGHT, SWITCH_HEIGHT / 2.0F, Tones.alpha(colors().accent(), checked));
		CANVAS.rounded(knobX, y + 2, KNOB, KNOB, KNOB / 2.0F, Tones.mix(colors().faint(), colors().onAccent(), checked));
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int button) {
		if (button == 0 && hovered(mouseX, mouseY)) option.set(!option.getBoolean());
	}
}
