package org.codeberg.illusionclient.api;

public final class HudElementState {
	public final String id;
	public float x = 0.02F;
	public float y = 0.02F;
	public float scale = 1.0F;
	public boolean enabled = true;

	public HudElementState(String id) {
		this.id = id;
	}
}
