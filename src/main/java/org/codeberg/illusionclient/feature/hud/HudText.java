package org.codeberg.illusionclient.feature.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.api.Module;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

public final class HudText {
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

	private HudText() {
	}

	public static String resolve(String text) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalClientPlayerEntity player = minecraft.player;
		if (player == null) return text;

		int ping = IllusionClient.STATS.ping();
		int modules = 0;
		for (Module module : IllusionClient.MODULES.modules) {
			if (module.isEnabled()) modules++;
		}

		String out = text;
		out = out.replace("{fps}", String.valueOf(Minecraft.getCurrentFps()));
		out = out.replace("{ping}", ping < 0 ? "Offline" : ping + "ms");
		out = out.replace("{name}", player.getName());
		out = out.replace("{health}", String.valueOf(Math.round(player.getHealth())));
		out = out.replace("{food}", String.valueOf(player.getHungerManager().getFoodLevel()));
		out = out.replace("{armor}", String.valueOf(player.getArmorProtection()));
		out = out.replace("{x}", String.valueOf(Math.round(player.x)));
		out = out.replace("{y}", String.valueOf(Math.round(player.y)));
		out = out.replace("{z}", String.valueOf(Math.round(player.z)));
		out = out.replace("{playtime}", duration(IllusionClient.STATS.playtime()));
		out = out.replace("{clicks}", String.valueOf(IllusionClient.STATS.autoClicks));
		out = out.replace("{modules}", String.valueOf(modules));
		out = out.replace("{time}", LocalTime.now().format(CLOCK));
		return out;
	}

	private static String duration(long millis) {
		long minutes = millis / 60000L;
		return minutes < 60L ? minutes + "m" : minutes / 60L + "h " + minutes % 60L + "m";
	}
}
