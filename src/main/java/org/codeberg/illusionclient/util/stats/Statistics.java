package org.codeberg.illusionclient.util.stats;

import org.codeberg.illusionclient.event.api.Listen;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.PlayerInfo;
import net.minecraft.client.network.handler.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.EntityEventS2CPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.network.PacketReceiveEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;

public final class Statistics {
	private static final byte DEATH_EVENT = 3;
	private final long start = System.nanoTime();
	private long worldStartedAt = -1L;
	public final Object2LongMap<String> toggles = new Object2LongOpenHashMap<>();
	public long previousPlaytime;
	public long autoClicks;
	public long bestCombo;
	public int kills;
	public int deaths;

	public long playtime() {
		return previousPlaytime + (System.nanoTime() - start) / 1_000_000L;
	}

	public long sessionPlaytime() {
		return worldStartedAt < 0L ? 0L : (System.nanoTime() - worldStartedAt) / 1_000_000L;
	}

	public void toggled(Module module) {
		if (!(module instanceof ClickGuiModule)) toggles.mergeLong(module.key, 1, Long::sum);
	}

	public Module mostToggled() {
		Module best = null;
		long max = 0;
		for (Module module : IllusionClient.MODULES.modules) {
			long count = toggles.getLong(module.key);
			if (count > max) {
				max = count;
				best = module;
			}
		}
		return best;
	}

	public int ping() {
		Minecraft minecraft = Minecraft.getInstance();
		ClientPlayNetworkHandler handler = minecraft.getNetworkHandler();
		if (handler == null || minecraft.player == null) return -1;

		PlayerInfo info = handler.getOnlinePlayer(minecraft.player.getUuid());
		return info == null ? -1 : info.getPing();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		worldStartedAt = System.nanoTime();
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		bestCombo = Math.max(bestCombo, IllusionClient.COMBAT.combo());
	}

	@Listen
	public void onPacketReceive(PacketReceiveEvent event) {
		Packet<?> packet = event.packet();
		if (!(packet instanceof EntityEventS2CPacket status) || status.getEvent() != DEATH_EVENT) return;

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.world == null) return;
		Entity entity = status.getEntity(minecraft.world);
		if (entity == minecraft.player) deaths++;
		else if (entity instanceof PlayerEntity) kills++;
	}
}
