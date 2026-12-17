package org.codeberg.illusionclient.feature.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.LocalClientPlayerEntity;
import net.minecraft.client.gui.screen.game.inventory.InventoryMenuScreen;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.SwordItem;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;
import org.codeberg.illusionclient.feature.module.movement.Timer;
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
		float timerBalance = IllusionClient.MODULES.get(Timer.class).speed;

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
		out = out.replace("{xint}", String.valueOf((int) player.x));
		out = out.replace("{yint}", String.valueOf((int) player.y));
		out = out.replace("{zint}", String.valueOf((int) player.z));
		out = out.replace("{xdp}", String.valueOf(player.x));
		out = out.replace("{ydp}", String.valueOf(player.y));
		out = out.replace("{zdp}", String.valueOf(player.z));
		out = out.replace("{velocity}", format(Math.hypot(player.velocityX, player.velocityZ) * 20.0D, 2));
		out = out.replace("{bps}", format(Math.hypot(player.velocityX, player.velocityZ) * 20.0D, 2));
		out = out.replace("{blockpersecond}", format(Math.hypot(player.velocityX, player.velocityZ) * 20.0D, 2));
		out = out.replace("{lasttarget}", target == null ? "None" : target.getName());
		out = out.replace("{predictedhurtdelay}", target == null ? "0" : String.valueOf(IllusionClient.COMBAT.ticksUntilDamageable(target) * 50));
		out = out.replace("{combo}", String.valueOf(IllusionClient.COMBAT.combo()));
		out = out.replace("{hurttime}", String.valueOf(player.damagedTimer));
		out = out.replace("{yaw}", format(player.yaw, 1));
		out = out.replace("{pitch}", format(player.pitch, 1));
		out = out.replace("{yawint}", String.valueOf((int) player.yaw));
		out = out.replace("{pitchint}", String.valueOf((int) player.pitch));
		out = out.replace("{onground}", String.valueOf(player.onGround));
		out = out.replace("{moving}", String.valueOf(moving));
		out = out.replace("{block}", String.valueOf(blocking));
		out = out.replace("{blocking}", String.valueOf(blocking));
		out = out.replace("{sneak}", String.valueOf(sneaking));
		out = out.replace("{sneaking}", String.valueOf(sneaking));
		out = out.replace("{sprint}", String.valueOf(sprinting));
		out = out.replace("{sprinting}", String.valueOf(sprinting));
		out = out.replace("{inventory}", String.valueOf(minecraft.screen instanceof InventoryMenuScreen));
		out = out.replace("{inv}", String.valueOf(minecraft.screen instanceof InventoryMenuScreen));
		out = out.replace("{serverslot}", String.valueOf(player.inventory.selectedSlot));
		out = out.replace("{clientslot}", String.valueOf(SlotSelector.shownSlot(player.inventory.selectedSlot)));
		out = out.replace("{blockamount}", String.valueOf(blocks));
		out = out.replace("{blockcount}", String.valueOf(blocks));
		out = out.replace("{blocks}", String.valueOf(blocks));
		out = out.replace("{tbalance}", format(timerBalance, 2));
		out = out.replace("{timerbalance}", format(timerBalance, 2));
		out = out.replace("{flags}", "0");
		out = out.replace("{flagamount}", "0");
		out = out.replace("{flagcount}", "0");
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
