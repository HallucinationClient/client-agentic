package org.codeberg.illusionclient.event.player;

public final class MoveEvent {
	private static final MoveEvent INSTANCE = new MoveEvent();
	public double x;
	public double y;
	public double z;

	private MoveEvent() {
	}

	public static MoveEvent of(double x, double y, double z) {
		INSTANCE.x = x;
		INSTANCE.y = y;
		INSTANCE.z = z;
		return INSTANCE;
	}
}
