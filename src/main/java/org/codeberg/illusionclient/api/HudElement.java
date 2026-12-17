package org.codeberg.illusionclient.api;

import com.google.gson.JsonObject;

public interface HudElement {
	String id();

	String name();

	float width(HudElementState state);

	float height(HudElementState state);

	void render(HudElementState state, float x, float y);

	default void load(JsonObject json) {
	}

	default void save(JsonObject json) {
	}
}
