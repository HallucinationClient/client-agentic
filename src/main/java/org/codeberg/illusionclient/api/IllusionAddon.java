package org.codeberg.illusionclient.api;

public interface IllusionAddon {
	String id();

	String name();

	default String version() {
		return "1.0";
	}

	void onInitialize(AddonContext context);
}
