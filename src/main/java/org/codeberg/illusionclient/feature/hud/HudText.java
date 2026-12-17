package org.codeberg.illusionclient.feature.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.util.ItemUtils;
import org.codeberg.illusionclient.util.input.InputManager;
import org.codeberg.illusionclient.util.input.InputState;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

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

		InputState input = IllusionClient.INPUT.player;
		boolean moving = input.forwardAxis() != 0.0F || input.sidewaysAxis() != 0.0F || input.jump
			|| Math.hypot(player.velocityX, player.velocityZ) > 0.02D;
		boolean sneaking = player.isSneaking() || input.sneak || InputManager.down(minecraft.options.sneakKey);
		boolean sprinting = player.isSprinting() || InputManager.down(minecraft.options.sprintKey);
		ItemStack held = player.inventory.getSelectedItem();
		boolean blocking = held != null && held.getItem() instanceof SwordItem && (player.isUsingItem() || player.getItemInUse() != null);
		int blocks = 0;
		for (ItemStack stack : player.inventory.items) {
			if (ItemUtils.isBlock(stack)) blocks += stack.size;
		}
		PlayerEntity target = HudTargets.target();

		String out = text;
		out = out.replace("{fps}", String.valueOf(Minecraft.getCurrentFps()));
		out = out.replace("{ping}", ping < 0 ? "Offline" : ping + "ms");
		out = out.replace("{name}", player.getName());
		out = out.replace("{health}", String.valueOf(Math.round(player.getHealth())));
		out = out.replace("{maxhealth}", String.valueOf(Math.round(player.getMaxHealth())));
		out = out.replace("{food}", String.valueOf(player.getHungerManager().getFoodLevel()));
		out = out.replace("{armor}", String.valueOf(player.getArmorProtection()));
		out = out.replace("{x}", String.valueOf(Math.round(player.x)));
		out = out.replace("{y}", String.valueOf(Math.round(player.y)));
		out = out.replace("{z}", String.valueOf(Math.round(player.z)));
		out = out.replace("{xdp}", String.valueOf(player.x));
		out = out.replace("{ydp}", String.valueOf(player.y));
		out = out.replace("{zdp}", String.valueOf(player.z));
		out = out.replace("{bps}", format(Math.hypot(player.velocityX, player.velocityZ) * 20.0D, 2));
		out = out.replace("{lasttarget}", target == null ? "None" : target.getName());
		out = out.replace("{combo}", String.valueOf(IllusionClient.COMBAT.combo()));
		out = out.replace("{yaw}", format(player.yaw, 1));
		out = out.replace("{pitch}", format(player.pitch, 1));
		out = out.replace("{moving}", String.valueOf(moving));
		out = out.replace("{blocking}", String.valueOf(blocking));
		out = out.replace("{sneaking}", String.valueOf(sneaking));
		out = out.replace("{sprinting}", String.valueOf(sprinting));
		out = out.replace("{blocks}", String.valueOf(blocks));
		out = out.replace("{playtime}", duration(IllusionClient.STATS.playtime()));
		out = out.replace("{clicks}", String.valueOf(IllusionClient.STATS.autoClicks));
		out = out.replace("{modules}", String.valueOf(modules));
		out = out.replace("{time}", LocalTime.now().format(CLOCK));
		return out;
	}

	private static String format(double value, int places) {
		return String.format(Locale.ROOT, "%." + places + "f", value);
	}

	private static String duration(long millis) {
		long minutes = millis / 60000L;
		return minutes < 60L ? minutes + "m" : minutes / 60L + "h " + minutes % 60L + "m";
	}
}
