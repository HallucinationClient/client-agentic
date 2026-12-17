package org.codeberg.illusionclient.feature.module.api;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.feature.config.api.Advanced;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.util.ClickPattern;
import org.codeberg.illusionclient.util.ClickProfile;

public final class Clicker {
	private final ClickPattern pattern = new ClickPattern();

	@Section("Clicking")
	@Description("Jitter clicks evenly, Butterfly in bursts of two, Recorded replays your own clicks.")
	@Combo(value = "Click pattern", options = {"Jitter", "Butterfly", "Recorded"})
	public String clickPattern = "Jitter";

	@Description("Which recording to replay, from config/illusion/clicks.")
	@Requires(value = "clickPattern", is = "Recorded")
	@Combo(value = "Profile", source = "profiles")
	public String profile = "";

	@Description("How many clicks per second to aim for.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Slider(value = "Target CPS", min = 1.0F, max = 25.0F)
	public float targetCps = 13.2F;

	@Description("Varies click timing to avoid a fixed rhythm.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Check("Randomize")
	public boolean randomize = true;

	@Description("How much click timing varies. 1 is the default.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Requires("randomize")
	@Slider(value = "Timing variance", min = 0.0F, max = 2.0F)
	@Advanced
	public float timingVariance = 1.0F;

	@Description("How much the CPS wanders up and down over time. 1 is the default.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Requires("randomize")
	@Slider(value = "CPS drift", min = 0.0F, max = 2.0F)
	@Advanced
	public float cpsDrift = 1.0F;

	@Description("How much the time each click is held varies. 1 is the default.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Requires("randomize")
	@Slider(value = "Hold variance", min = 0.0F, max = 2.0F)
	@Advanced
	public float holdVariance = 1.0F;

	@Description("How much the gap between the two Butterfly clicks varies. 1 is the default.")
	@Requires(value = "clickPattern", is = "Butterfly")
	@Requires("randomize")
	@Slider(value = "Gap variance", min = 0.0F, max = 2.0F)
	@Advanced
	public float gapVariance = 1.0F;

	@Description("How often Butterfly clicks once instead of twice. 1 is the default.")
	@Requires(value = "clickPattern", is = "Butterfly")
	@Requires("randomize")
	@Slider(value = "Single clicks", min = 0.0F, max = 3.0F)
	@Advanced
	public float singleClicks = 1.0F;

	@Description("How long clicking takes to reach full speed. 1 is the default, 0 starts at full speed.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Slider(value = "Ramp up", min = 0.0F, max = 3.0F)
	@Advanced
	public float rampUp = 1.0F;

	@Description("Sometimes slows down briefly, like a tired hand.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Check("Simulate exhaust")
	@Advanced
	public boolean simulateExhaust = true;

	@Description("How often slowdowns happen. 1 is the default.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Requires("simulateExhaust")
	@Slider(value = "Drop frequency", min = 0.0F, max = 3.0F)
	@Advanced
	public float dropFrequency = 1.0F;

	@Description("How long each slowdown lasts. 1 is the default.")
	@Requires(value = "clickPattern", is = {"Jitter", "Butterfly"})
	@Requires("simulateExhaust")
	@Slider(value = "Drop length", min = 0.0F, max = 3.0F)
	@Advanced
	public float dropLength = 1.0F;

	private ClickProfile loaded;
	private String loadedName;

	public String[] profiles() {
		return ClickProfile.names();
	}

	public boolean recorded() {
		return clickPattern.equals("Recorded");
	}

	public boolean ready() {
		return !recorded() || profile() != null;
	}

	public int advance(float delta) {
		pattern.variance = timingVariance;
		pattern.dropFrequency = dropFrequency;
		pattern.dropLength = dropLength;
		pattern.drift = cpsDrift;
		pattern.holdVariance = holdVariance;
		pattern.gapVariance = gapVariance;
		pattern.singles = singleClicks;
		pattern.rampUp = rampUp;
		return pattern.advance(delta * 1000.0F, recorded() ? profile() : null, targetCps, randomize, simulateExhaust, clickPattern.equals("Butterfly"));
	}

	public int presses() {
		return pattern.presses();
	}

	public void stop() {
		pattern.stop();
	}

	public String details() {
		if (recorded()) return profile.isEmpty() ? "No profile" : profile;
		return clickPattern + " " + Module.number(targetCps) + "cps";
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		pattern.tick(IllusionClient.ROTATION.sentYaw(), IllusionClient.ROTATION.sentPitch());
	}

	private ClickProfile profile() {
		if (!profile.equals(loadedName)) {
			loadedName = profile;
			loaded = profile.isEmpty() ? null : ClickProfile.load(profile);
		}
		return loaded;
	}
}
