package org.codeberg.illusionclient.feature.ui.component;

import org.codeberg.illusionclient.feature.config.api.Option;
import org.codeberg.illusionclient.ui.Animation;
import org.codeberg.illusionclient.ui.Easing;
import org.codeberg.illusionclient.ui.Tones;

import java.util.LinkedHashSet;
import java.util.Set;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class MultiSelectComponent extends OptionComponent {
	private boolean open;
	private Animation[] rows = new Animation[0];

	public MultiSelectComponent(Option option) {
		super(option);
	}

	@Override
	public int height() {
		return open ? HEIGHT * (option.choices().length + 1) : HEIGHT;
	}

	@Override
	public void render(int mouseX, int mouseY) {
		row(option.name, mouseX, mouseY);
		Set<String> selected = option.get();
		value(open ? "-" : switch (selected.size()) {
			case 0 -> "None";
			case 1 -> selected.iterator().next();
			default -> selected.size() + " selected";
		});
		if (!open) return;

		String[] choices = option.choices();
		if (rows.length != choices.length * 2) {
			rows = new Animation[choices.length * 2];
			for (int i = 0; i < rows.length; i++) rows[i] = new Animation(i % 2 == 0 ? 100 : 120, Easing.OUT_CUBIC, i % 2 == 0 || !selected.contains(choices[i / 2]) ? 0.0F : 1.0F);
		}
		for (int i = 0; i < choices.length; i++) {
			int rowY = y + HEIGHT * (i + 1);
			boolean hovered = mouseX >= x && mouseX < x + width && mouseY >= rowY && mouseY < rowY + HEIGHT;
			int fill = Tones.mix(colors().container(), colors().containerHigh(), rows[i * 2].animate(hovered ? 1.0F : 0.0F));
			CANVAS.rounded(x, rowY, width, HEIGHT, 0.0F, bottom && i == choices.length - 1 ? RADIUS : 0.0F, fill);
			CANVAS.text(choices[i], left() + indent + PADDING, CANVAS.textY(rowY, HEIGHT, LABEL), colors().muted(), LABEL);
			float checked = rows[i * 2 + 1].animate(selected.contains(choices[i]) ? 1.0F : 0.0F);
			CheckComponent.drawSwitch(right() - CheckComponent.SWITCH_WIDTH, rowY + (HEIGHT - CheckComponent.SWITCH_HEIGHT) / 2, checked);
		}
	}

	@Override
	public void mouseClicked(int mouseX, int mouseY, int button) {
		if (button > 1 || mouseX < x || mouseX >= x + width || mouseY < y || mouseY >= y + height()) return;

		int index = (mouseY - y) / HEIGHT - 1;
		if (index < 0) {
			open = !open;
			return;
		}
		if (button != 0) return;

		String choice = option.choices()[index];
		Set<String> selected = new LinkedHashSet<>(option.<Set<String>>get());
		if (!selected.remove(choice)) selected.add(choice);
		option.set(selected);
	}
}
