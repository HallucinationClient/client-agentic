package org.codeberg.illusionclient.feature.module.client;

import net.minecraft.client.Minecraft;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.visual.Notifications;

@ModuleInfo(name = "Game detector", category = Category.CLIENT)
@Description("Reads the scoreboard to tell which minigame you're playing and lets modules react to it.")
public class GameDetector extends Module {
	private static final String[][] GAMES = {
		{"BED WARS", "Bed Wars"},
		{"BEDWARS", "Bed Wars"},
		{"SKY WARS", "Sky Wars"},
		{"SKYWARS", "Sky Wars"},
		{"SKYBLOCK", "SkyBlock"},
		{"MEGA WALLS", "Mega Walls"},
		{"BLITZ", "Blitz Survival Games"},
		{"DUELS", "Duels"},
		{"THE PIT", "The Pit"},
		{"MURDER MYSTERY", "Murder Mystery"},
		{"BUILD BATTLE", "Build Battle"},
		{"CAPTURE THE WOOL", "Capture the Wool"},
		{"WOOL WARS", "Wool Wars"},
		{"TNT GAMES", "TNT Games"},
		{"TURBO KART", "Turbo Kart Racers"},
		{"SMASH HEROES", "Smash Heroes"},
		{"WARLORDS", "Warlords"},
		{"COPS AND CRIMS", "Cops and Crims"},
		{"ZOMBIE", "Zombies"},
		{"PARTY GAMES", "Party Games"},
		{"ARCADE", "Arcade Games"},
		{"UHC", "UHC"},
		{"QUAKE", "Quakecraft"}
	};
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Stops Chest stealer from taking items in Bed Wars.")
	@Check("Chest stealer waits in Bed Wars")
	public boolean chestStealerBedWars = false;

	@Description("Shows a notification when the detected game changes.")
	@Check("Notify on change")
	public boolean notify = true;

	private String game = "";

	public static String current() {
		return IllusionClient.MODULES.get(GameDetector.class).game;
	}

	public static boolean blocksChestStealer() {
		GameDetector detector = IllusionClient.MODULES.get(GameDetector.class);
		return detector.isEnabled() && detector.chestStealerBedWars && detector.game.equals("Bed Wars");
	}

	@Override
	public String details() {
		return game.isEmpty() ? null : game;
	}

	@Override
	public void onDisable() {
		game = "";
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		game = "";
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		if (minecraft.world == null || minecraft.player == null) {
			game = "";
			return;
		}

		String detected = detect();
		if (detected.equals(game)) return;
		game = detected;
		if (notify && !detected.isEmpty()) Notifications.post("Detected " + detected);
	}

	private String detect() {
		Scoreboard scoreboard = minecraft.world.getScoreboard();
		if (scoreboard == null) return "";
		ScoreboardObjective objective = scoreboard.getDisplayObjective(1);
		if (objective == null) return "";

		String title = objective.getDisplayName() != null ? objective.getDisplayName() : objective.getName();
		if (title == null) return "";
		String plain = title.replaceAll("§.", "").toUpperCase();
		for (String[] entry : GAMES) {
			if (plain.contains(entry[0])) return entry[1];
		}
		return "";
	}
}
