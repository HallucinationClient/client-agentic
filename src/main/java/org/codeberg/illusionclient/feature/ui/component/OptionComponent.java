package org.codeberg.illusionclient.feature.ui.component;

import org.codeberg.illusionclient.feature.config.api.Option;

public abstract class OptionComponent extends Component {
	protected final Option option;

	protected OptionComponent(Option option) {
		this.option = option;
		this.description = option.description;
		this.indent = option.depth() * PADDING;
	}

	public Option option() {
		return option;
	}

	@Override
	public boolean visible() {
		return option.visible();
	}
}
