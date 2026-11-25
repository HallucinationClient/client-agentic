package org.codeberg.illusionclient.event.render;


public final class Render3DEvent {
	private static final Render3DEvent INSTANCE = new Render3DEvent();
	private static long lastFrame;
	private float partialTicks;
	private float delta;

	private Render3DEvent() {
	}

	public static Render3DEvent of(float partialTicks) {
		long now = System.nanoTime();
		INSTANCE.partialTicks = partialTicks;
		INSTANCE.delta = Math.min(0.1F, (now - lastFrame) / 1.0E9F);
		lastFrame = now;
		return INSTANCE;
	}

	public float delta() {
		return delta;
	}

	public float partialTicks() {
		return partialTicks;
	}
}
