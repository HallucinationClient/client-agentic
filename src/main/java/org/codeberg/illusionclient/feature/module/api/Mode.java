package org.codeberg.illusionclient.feature.module.api;

public class Mode<M extends Module> {
	public final String name;
	public final String description;
	protected final M module;

	public Mode(M module, String name, String description) {
		this.module = module;
		this.name = name;
		this.description = description;
	}

	public void onEnable() {
	}

	public void onDisable() {
	}
}
