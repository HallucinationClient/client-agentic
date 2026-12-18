package org.codeberg.illusionclient.feature.module.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.ArmorStandEntity;
import net.minecraft.entity.living.effect.StatusEffect;
import net.minecraft.entity.living.effect.StatusEffectInstance;
import net.minecraft.entity.living.player.PlayerAbilities;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.scoreboard.team.AbstractTeam;
import net.minecraft.scoreboard.team.Team;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.GameFilter;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.visual.Notifications;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@ModuleInfo(name = "Game detector", category = Category.CLIENT)
@Description("Reads the scoreboard to tell which minigame you're playing and whether you're actually in a game.")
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
	private static final String[] LOBBY_WORDS = {"lobby", "hub", "waiting", "loading", "starting"};
	private static final String[] ENTITY_WHITELIST = {":", "Vazio!", "Rumble Box", "Divine Drop"};
	private final Minecraft minecraft = Minecraft.getInstance();

	@Description("Shows a notification when the detected game changes.")
	@Check("Notify on change")
	public boolean notify = true;

	@Section("In-game detection")
	@Description("Requires survival or adventure mode. Creative and spectator count as a lobby.")
	@Check("Game mode")
	public boolean gameModeCheck = true;

	@Description("Rejects flying, invulnerable or non-editing players.")
	@Check("Capabilities")
	public boolean capabilitiesCheck = true;

	@Description("Requires more than one player in the tab list.")
	@Check("Tab list")
	public boolean tabListCheck = true;

	@Description("Rejects a single team with friendly fire disabled.")
	@Check("Teams")
	public boolean teamsCheck = true;

	@Description("Rejects infinite invisibility effects.")
	@Check("Invisibility")
	public boolean invisibilityCheck = true;

	@Description("Rejects lobby, hub, waiting, loading and starting text in the scoreboard.")
	@Check("Lobby scoreboard")
	public boolean scoreboardCheck = true;

	@Description("Rejects a compass in the inventory.")
	@Check("Compass")
	public boolean compassCheck = false;

	@Description("Rejects armor stands with lobby-like custom names.")
	@Check("Armor stands")
	public boolean entityCheck = false;

	private String game = "";
	private boolean playing;
	private final Set<Module> suppressed = new HashSet<>();

	public static String current() {
		return IllusionClient.MODULES.get(GameDetector.class).game;
	}

	public static String[] gameNames() {
		String[] names = new String[GAMES.length];
		for (int i = 0; i < GAMES.length; i++) names[i] = GAMES[i][1];
		return names;
	}

	public static boolean isInGame() {
		GameDetector detector = IllusionClient.MODULES.get(GameDetector.class);
		return !detector.isEnabled() || detector.playing;
	}

	@Override
	public String details() {
		if (game.isEmpty()) return null;
		return playing ? game : game + " (lobby)";
	}

	@Override
	public void onDisable() {
		game = "";
		playing = false;
		restoreSuppressed();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		game = "";
		playing = false;
		restoreSuppressed();
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		if (minecraft.world == null || minecraft.player == null) {
			game = "";
			playing = false;
			return;
		}

		String detected = detect();
		if (!detected.equals(game)) {
			game = detected;
			if (notify && !detected.isEmpty()) Notifications.post("Detected " + detected);
		}
		playing = inGame();
		applyFilters();
	}

	private void restoreSuppressed() {
		for (Module module : suppressed) {
			if (module.gameFilter.restore) module.setEnabled(true);
		}
		suppressed.clear();
	}

	private void applyFilters() {
		for (Module module : IllusionClient.MODULES.modules) {
			if (module == this || !module.toggleable) continue;

			GameFilter filter = module.gameFilter;
			boolean allowed = filter.allows(game, playing);
			if (!allowed && module.isEnabled()) {
				suppressed.add(module);
				module.setEnabled(false);
			} else if (allowed && suppressed.contains(module)) {
				suppressed.remove(module);
				if (filter.restore) module.setEnabled(true);
			}
		}
	}

	private String detect() {
		Scoreboard scoreboard = minecraft.world.getScoreboard();
		if (scoreboard == null) return "";
		ScoreboardObjective objective = scoreboard.getDisplayObjective(1);
		if (objective == null) return "";

		String title = objective.getDisplayName() != null ? objective.getDisplayName() : objective.getName();
		if (title == null) return "";
		String plain = title.replaceAll("§.", "").toUpperCase(Locale.ROOT);
		for (String[] entry : GAMES) {
			if (plain.contains(entry[0])) return entry[1];
		}
		return "";
	}

	private boolean inGame() {
		PlayerEntity player = minecraft.player;
		if (player == null) return false;

		if (gameModeCheck && (minecraft.interactionManager.hasCreativeInventory() || player.isSpectator())) return false;

		PlayerAbilities abilities = player.abilities;
		if (capabilitiesCheck && abilities != null
			&& (!abilities.canModifyWorld || abilities.canFly || abilities.flying || abilities.invulnerable)) return false;

		ClientPlayNetworkHandler handler = minecraft.getNetworkHandler();
		if (tabListCheck && handler != null && handler.getOnlinePlayers().size() <= 1) return false;

		AbstractTeam team = player.getScoreboardTeam();
		if (teamsCheck && team != null && !team.allowFriendlyFire() && minecraft.world.getScoreboard().getTeams().size() == 1) return false;

		if (invisibilityCheck) {
			StatusEffectInstance invisibility = player.getEffectInstance(StatusEffect.INVISIBILITY);
			if (invisibility != null && (invisibility.isPermanent() || invisibility.getDuration() >= 32767)) return false;
		}

		if (compassCheck && hasCompass(player)) return false;
		if (scoreboardCheck && lobbyScoreboard(minecraft.world.getScoreboard())) return false;
		if (entityCheck && lobbyEntities(minecraft.world.entities)) return false;
		return true;
	}

	private static boolean hasCompass(PlayerEntity player) {
		for (ItemStack stack : player.inventory.items) {
			if (stack != null && stack.getItem() == Items.COMPASS) return true;
		}
		ItemStack held = player.inventory.getSelectedItem();
		return held != null && held.getItem() == Items.COMPASS;
	}

	private static boolean lobbyScoreboard(Scoreboard scoreboard) {
		ScoreboardObjective sidebar = scoreboard.getDisplayObjective(1);
		if (sidebar != null && containsLobbyWord(sidebar.getDisplayName())) return true;

		for (ScoreboardObjective objective : scoreboard.getObjectives()) {
			if (containsLobbyWord(objective.getName())) return true;
		}
		for (Team team : scoreboard.getTeams()) {
			if (containsLobbyWord(team.getPrefix()) || containsLobbyWord(team.getDisplayName())) return true;
		}
		return false;
	}

	private static boolean lobbyEntities(Iterable<Entity> entities) {
		for (Entity entity : entities) {
			if (!(entity instanceof ArmorStandEntity) || entity.getCustomName() == null) continue;

			String name = entity.getCustomName().replaceAll("§.", "");
			boolean whitelisted = false;
			for (String allowed : ENTITY_WHITELIST) {
				if (name.contains(allowed)) {
					whitelisted = true;
					break;
				}
			}
			if (!whitelisted && containsLobbyWord(name)) return true;
		}
		return false;
	}

	private static boolean containsLobbyWord(String text) {
		if (text == null) return false;
		String plain = text.replaceAll("§.", "").toLowerCase(Locale.ROOT);
		for (String word : LOBBY_WORDS) {
			if (plain.contains(word)) return true;
		}
		return false;
	}
}
