package org.codeberg.illusionclient.feature.module.api;

import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.MultiSelect;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.module.client.GameDetector;
import org.codeberg.illusionclient.feature.module.api.Description;

import java.util.Set;

public final class GameFilter {
	@Section("Game detector")
	@Description("Applies the game detector rules to this module.")
	@Check("Use game filter")
	public boolean enabled = false;

	@Description("Which game state should stop this module from running.")
	@Combo(value = "Mode", options = {"Disable in lobby", "Disable in game", "Disable outside game", "Disable in selected games", "Only in selected games", "Disable outside selected games"})
	public String mode = "Disable in selected games";

	@Description("Games used by the selected-games modes.")
	@MultiSelect(value = "Games", source = "gameNames")
	public Set<String> games = Set.of();

	@Description("Whether to block the module before a game has been detected.")
	@Combo(value = "Unknown game", options = {"Allow", "Block"})
	public String unknownGame = "Allow";

	@Description("Turns the module back on when the rule no longer applies.")
	@Check("Restore when allowed")
	public boolean restore = true;

	public String[] gameNames() {
		return GameDetector.gameNames();
	}

	public boolean allows(String game, boolean playing) {
		if (!enabled) return true;
		boolean selected = games.contains(game);
		if (game.isEmpty() && unknownGame.equals("Block")) return false;

		return switch (mode) {
			case "Disable in lobby" -> playing;
			case "Disable in game" -> !playing;
			case "Disable outside game" -> playing;
			case "Only in selected games" -> playing && selected;
			case "Disable outside selected games" -> selected;
			default -> !selected;
		};
	}
}
