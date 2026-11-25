package org.codeberg.illusionclient.feature.ui.component;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.ui.Tones;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class SectionComponent extends Group {
	final String name;

	public SectionComponent(String name) {
		this.name = name;
		this.open = true;
	}

	@Override
	public boolean visible() {
		for (Component child : children) {
			if (child.visible()) return true;
		}
		return false;
	}

	@Override
	protected void renderHeader(int mouseX, int mouseY) {
		CANVAS.rounded(x, y, width, HEIGHT, 0.0F, headerRadius(), Tones.mix(colors().container(), colors().containerHigh(), hover.animate(hovered(mouseX, mouseY) ? 1.0F : 0.0F)));
		CANVAS.rect(left(), y, right() - left(), 2, colors().divider());
		CANVAS.text(IllusionClient.MODULES.get(ClickGuiModule.class).settingLabel(name), left(), CANVAS.textY(y, HEIGHT, LABEL), colors().primary(), LABEL);
		if (!open) value("+");
	}

	@Override
	protected void headerClicked(int mouseX, int mouseY, int button) {
		if (button <= 1) open = !open;
	}
}
