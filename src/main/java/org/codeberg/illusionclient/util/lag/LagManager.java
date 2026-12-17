package org.codeberg.illusionclient.util.lag;

import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.handler.PacketHandler;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.KeepAliveC2SPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.module.client.PingFix;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;

public final class LagManager {
	private final Minecraft minecraft = Minecraft.getInstance();
	private final Queue<Held> inbound = new ArrayDeque<>();
	private final Queue<Held> outbound = new ConcurrentLinkedQueue<>();
	private final List<Lag> lags = new CopyOnWriteArrayList<>();
	private long lastInboundRelease, lastOutboundRelease;

	public LagManager() {
		IllusionClient.BUS.subscribe(this);
	}

	public Lag create() {
		return add(new Lag(false));
	}

	public Lag createOutbound() {
		return add(new Lag(true));
	}

	private Lag add(Lag lag) {
		lags.add(lag);
		return lag;
	}

	public boolean holdsKeepAlives() {
		return wanted(false) && !pingFix();
	}

	public boolean isHeld(Packet<?> packet) {
		for (Held held : inbound) {
			if (held.packet == packet) return true;
		}
		return false;
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		if (event.cancelled || inbound.isEmpty() && !wanted(false)) return;

		Packet<PacketHandler> packet = event.packet();
		PacketHandler listener = event.listener();
		event.cancelled = true;
		inbound.add(new Held(packet, false, () -> packet.handle(listener), System.currentTimeMillis()));
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (event.cancelled || outbound.isEmpty() && !wanted(true)) return;
		if (event.packet() instanceof KeepAliveC2SPacket && pingFix()) return;

		event.cancelled = true;
		outbound.add(new Held(event.packet(), true, () -> event.connection().send(event.packet()), System.currentTimeMillis()));
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		flush();
	}

	private static boolean pingFix() {
		return IllusionClient.MODULES.get(PingFix.class).isEnabled();
	}

	private boolean wanted(boolean outbound) {
		for (Lag lag : lags) {
			if (lag.active && lag.outbound == outbound) return true;
		}
		return false;
	}

	private boolean holds(Held held, long now) {
		for (Lag lag : lags) {
			if (lag.active && lag.outbound == held.outbound && now - held.time < lag.delay) return true;
		}
		return false;
	}

	private void flush() {
		if (minecraft.world == null || minecraft.player == null) {
			inbound.clear();
			outbound.clear();
			return;
		}

		long now = System.currentTimeMillis();
		flush(inbound, false, now);
		flush(outbound, true, now);
	}

	private long interval(boolean outbound) {
		long min = Long.MAX_VALUE;
		for (Lag lag : lags) {
			if (lag.outbound == outbound && lag.interval > 0L) min = Math.min(min, lag.interval);
		}
		return min == Long.MAX_VALUE ? 0L : min;
	}

	private void flush(Queue<Held> packets, boolean outbound, long now) {
		long interval = interval(outbound);
		long last = outbound ? lastOutboundRelease : lastInboundRelease;
		while (!packets.isEmpty() && !holds(packets.peek(), now)) {
			if (interval > 0L && now - last < interval) break;

			Held held = packets.poll();
			try {
				held.release.run();
			} catch (RuntimeException e) {
				IllusionClient.LOGGER.error("Failed to release held {}", held.packet.getClass().getSimpleName(), e);
			}
			if (interval > 0L) last = now;
		}
		if (outbound) lastOutboundRelease = last;
		else lastInboundRelease = last;
	}

	private record Held(Packet<?> packet, boolean outbound, Runnable release, long time) {
	}

	public final class Lag {
		private final boolean outbound;
		private volatile boolean active;
		private long delay;
		private long interval;

		private Lag(boolean outbound) {
			this.outbound = outbound;
		}

		public void hold(long delay) {
			hold(delay, 0L);
		}

		public void hold(long delay, long interval) {
			this.delay = delay;
			this.interval = Math.max(0L, interval);
			active = true;
		}

		public void release() {
			if (!active) return;
			active = false;
			flush();
		}
	}
}
