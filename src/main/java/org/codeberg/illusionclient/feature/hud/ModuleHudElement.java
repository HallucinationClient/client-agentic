package org.codeberg.illusionclient.feature.hud;

import org.codeberg.illusionclient.api.HudElement;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.feature.module.api.Module;

import java.util.function.DoubleSupplier;

public final class ModuleHudElement implements HudElement {
	private final Module module;
	private final DoubleSupplier width;
	private final DoubleSupplier height;
	private DoubleSupplier offsetX = () -> 0.0D;
	private DoubleSupplier offsetY = () -> 0.0D;

	public ModuleHudElement(Module module, DoubleSupplier width, DoubleSupplier height) {
		this.module = module;
		this.width = width;
		this.height = height;
	}

	public Module module() {
		return module;
	}

	public void offsets(DoubleSupplier x, DoubleSupplier y) {
		offsetX = x;
		offsetY = y;
	}

	public float offsetX() {
		return (float) offsetX.getAsDouble();
	}

	public float offsetY() {
		return (float) offsetY.getAsDouble();
	}

	@Override
	public String id() {
		return "module:" + module.key;
	}

	@Override
	public String name() {
		return module.label();
	}

	@Override
	public float width(HudElementState state) {
		return (float) width.getAsDouble() * state.scale;
	}

	@Override
	public float height(HudElementState state) {
		return (float) height.getAsDouble() * state.scale;
	}

	@Override
	public void render(HudElementState state, float x, float y) {
	}
}
