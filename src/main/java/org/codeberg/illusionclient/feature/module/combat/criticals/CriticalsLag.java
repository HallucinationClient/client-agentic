package org.codeberg.illusionclient.feature.module.combat.criticals;

import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;

public class CriticalsLag extends Mode<Criticals> {
	@Description("The longest your packets are held back. Higher values land more critical hits but look laggier.")
	@Slider(value = "Maximum delay (ms)", min = 50.0F, max = 500.0F)
	public float maximumDelay = 300.0F;

	public CriticalsLag(Criticals module) {
		super(module, "Lag", "Lag holds your packets while you fall so the server sees you falling for longer.");
	}
}
