package org.codeberg.illusionclient.feature.module.api;

import it.unimi.dsi.fastutil.floats.FloatArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.InventoryMenuClickSlotC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.input.InputEvent;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.JumpEvent;
import org.codeberg.illusionclient.event.player.UseItemEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;

import java.util.Locale;

public final class Recorder {
	public interface Target {
		void applyRecording(Recorder recorder);
	}

	private static final float MAX_INTERVAL = 2000.0F;
	private final Module module;
	private final Minecraft minecraft = Minecraft.getInstance();

	@Section("Recording")
	@Description("Watches you perform the action manually, then copies the timing into this module.")
	@Check("Record")
	public boolean record = false;

	@Description("Copies the recorded values when recording stops.")
	@Check("Apply on stop")
	public boolean apply = true;

	@Description("How many samples are needed before applying.")
	@Slider(value = "Minimum samples", min = 2.0F, max = 20.0F, step = 1.0F)
	public float minimumSamples = 5.0F;

	private boolean recording;
	private long lastAction;
	private long conditionSince;
	private long lastTick;
	private float lastYaw;
	private float lastPitch;
	private final FloatArrayList intervals = new FloatArrayList();
	private final FloatArrayList activations = new FloatArrayList();
	private final FloatArrayList rotations = new FloatArrayList();
	private final FloatArrayList jumpDelays = new FloatArrayList();

	public Recorder(Module module) {
		this.module = module;
	}

	public boolean recording() {
		return recording;
	}

	public void observe(boolean condition) {
		if (!recording) return;
		if (!condition) {
			conditionSince = 0L;
			return;
		}
		if (conditionSince == 0L) conditionSince = System.currentTimeMillis();
	}

	public void action() {
		if (!recording) return;
		long now = System.currentTimeMillis();
		if (conditionSince != 0L) {
			activations.add(Math.min(MAX_INTERVAL, now - conditionSince));
			conditionSince = 0L;
		}
		if (lastAction != 0L) {
			float interval = now - lastAction;
			if (interval > 0.0F && interval < MAX_INTERVAL) intervals.add(interval);
		}
		lastAction = now;
	}

	public void finish() {
		if (!recording) return;
		recording = false;
		if (apply && samples() >= Math.max(1, Math.round(minimumSamples)) && module instanceof Target target) {
			target.applyRecording(this);
			if (IllusionClient.CONFIG != null) IllusionClient.CONFIG.edited(module);
		}
		record = false;
	}

	public boolean hasIntervals() {
		return intervals.size() >= minimum();
	}

	public boolean hasActivations() {
		return activations.size() >= minimum();
	}

	public boolean hasRotations() {
		return rotations.size() >= minimum();
	}

	public boolean hasJumpDelays() {
		return jumpDelays.size() >= minimum();
	}

	public float intervalLow() {
		return percentile(intervals, 0.25F, 50.0F);
	}

	public float intervalHigh() {
		return percentile(intervals, 0.75F, 150.0F);
	}

	public float averageInterval() {
		return average(intervals, 100.0F);
	}

	public float averageActivation() {
		return average(activations, 150.0F);
	}

	public float averageRotationSpeed() {
		return average(rotations, 0.0F);
	}

	public float averageJumpDelay() {
		return average(jumpDelays, 0.0F);
	}

	public float rotationJitter() {
		if (rotations.size() < 2) return 0.0F;
		float mean = average(rotations, 0.0F);
		float variance = 0.0F;
		for (int i = 0; i < rotations.size(); i++) {
			float diff = rotations.getFloat(i) - mean;
			variance += diff * diff;
		}
		return (float) Math.sqrt(variance / rotations.size());
	}

	public float cps() {
		return averageInterval() > 0.0F ? 1000.0F / averageInterval() : 0.0F;
	}

	public int samples() {
		return intervals.size() + activations.size() + rotations.size() + jumpDelays.size();
	}

	@Listen
	public void onInput(InputEvent event) {
		sync();
		if (!recording || minecraft.player == null) return;

		LocalClientPlayerEntity player = minecraft.player;
		long now = System.currentTimeMillis();
		if (lastTick != 0L) {
			float dt = Math.max(1.0F, now - lastTick);
			float delta = (float) (Math.abs(MathHelperWrap(player.yaw - lastYaw)) + Math.abs(player.pitch - lastPitch));
			if (delta > 0.05F) rotations.add(delta / dt * 1000.0F);
		}
		lastTick = now;
		lastYaw = player.yaw;
		lastPitch = player.pitch;
	}

	@Listen
	public void onAttack(PacketSendEvent event) {
		if (!recording) return;
		Object packet = event.packet();
		if (packet instanceof PlayerInteractEntityC2SPacket interact && interact.getAction() == PlayerInteractEntityC2SPacket.Action.ATTACK) action();
		else if (packet instanceof InventoryMenuClickSlotC2SPacket) action();
	}

	@Listen
	public void onUse(UseItemEvent event) {
		if (recording && event.click) action();
	}

	@Listen
	public void onJump(JumpEvent event) {
		if (!recording) return;
		long now = System.currentTimeMillis();
		if (lastAction != 0L && now - lastAction < MAX_INTERVAL) jumpDelays.add((float) (now - lastAction));
	}

	private void sync() {
		boolean active = module.isEnabled() && record;
		if (active == recording) return;
		if (active) {
			recording = true;
			reset();
			if (minecraft.player != null) {
				lastYaw = minecraft.player.yaw;
				lastPitch = minecraft.player.pitch;
			}
		} else {
			finish();
		}
	}

	private void reset() {
		intervals.clear();
		activations.clear();
		rotations.clear();
		jumpDelays.clear();
		lastAction = 0L;
		conditionSince = 0L;
		lastTick = 0L;
	}

	private int minimum() {
		return Math.max(1, Math.round(minimumSamples));
	}

	private static float average(FloatArrayList values, float fallback) {
		if (values.isEmpty()) return fallback;
		float total = 0.0F;
		for (int i = 0; i < values.size(); i++) total += values.getFloat(i);
		return total / values.size();
	}

	private static float percentile(FloatArrayList values, float percentile, float fallback) {
		if (values.isEmpty()) return fallback;
		FloatArrayList sorted = new FloatArrayList(values);
		sorted.sort(null);
		int index = Math.clamp(Math.round((sorted.size() - 1) * percentile), 0, sorted.size() - 1);
		return sorted.getFloat(index);
	}

	private static float MathHelperWrap(float degrees) {
		degrees %= 360.0F;
		if (degrees >= 180.0F) degrees -= 360.0F;
		if (degrees < -180.0F) degrees += 360.0F;
		return degrees;
	}
}
