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

	@Description("Stops this module while you are in a lobby or outside a game.")
	@Check("Disable in lobby")
	public boolean disableInLobby = false;

	@Description("Stops this module while you are actually playing.")
	@Check("Disable in game")
	public boolean disableInGame = false;

	@Description("Stops this module in the selected games while you are playing.")
	@Check("Disable in selected games")
	public boolean disableInSelectedGames = false;

	@Description("Only runs this module in the selected games while you are playing.")
	@Check("Only in selected games")
	public boolean onlyInSelectedGames = false;

	@Description("Stops this module in other games while you are playing.")
	@Check("Disable in other games")
	public boolean disableInOtherGames = false;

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
		if (disableInLobby && !playing) return false;
		if (disableInGame && playing) return false;
		if (onlyInSelectedGames && (!playing || !selected)) return false;
		if (playing && disableInSelectedGames && selected) return false;
		return !(playing && disableInOtherGames && !selected);
	}
}
