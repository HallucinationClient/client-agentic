package org.codeberg.illusionclient.feature.module.player;

import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.PlayerHandActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerUseC2SPacket;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.network.PacketSendEvent;
import org.codeberg.illusionclient.event.player.PlayerTickEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.util.lag.LagManager;

@ModuleInfo(name = "Blink", category = Category.PLAYER)
@Description("Holds back packets so you look like you teleport to other players.")
public class Blink extends Module {
	private static final int USE_ITEM_FACE = 255;
	private final Minecraft minecraft = Minecraft.getInstance();
	private final LagManager.Lag outboundLag = IllusionClient.LAG.createOutbound();
	private final LagManager.Lag inboundLag = IllusionClient.LAG.create();

	@Description("Outbound makes you teleport for others, Inbound freezes everything on your screen.")
	@Combo(value = "Direction", options = {"Outbound", "Inbound", "Both"})
	public String direction = "Outbound";

	@Description("Turns Blink off after this long. You can still turn it off sooner.")
	@Slider(value = "Maximum duration (s)", min = 0.1F, max = 20.0F)
	public float maximumDuration = 5.0F;

	@Description("Turns off when you attack.")
	@Check("Disable on attack")
	public boolean disableOnAttack = true;

	@Description("Turns off when you right click a block.")
	@Check("Disable on block interact")
	public boolean disableOnBlockInteract = false;

	@Description("Turns off when you start breaking a block.")
	@Check("Disable on block dig")
	public boolean disableOnBlockDig = false;

	@Description("Releases held packets one at a time instead of all at once.")
	@Check("Gradual release")
	public boolean gradualRelease = false;

	@Description("Time between releasing each held packet.")
	@Requires("gradualRelease")
	@Slider(value = "Release interval (ms)", min = 1.0F, max = 100.0F, step = 1.0F)
	public float releaseInterval = 10.0F;

	private long endsAt;

	@Override
	public String details() {
		return direction;
	}

	@Override
	public void onEnable() {
		endsAt = secondsFromNow(maximumDuration);
		long interval = gradualRelease ? (long) releaseInterval : 0L;
		if (!direction.equals("Inbound")) outboundLag.hold(Long.MAX_VALUE, interval);
		if (!direction.equals("Outbound")) inboundLag.hold(Long.MAX_VALUE, interval);
	}

	@Override
	public void onDisable() {
		outboundLag.release();
		inboundLag.release();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		setEnabled(false);
	}

	@Listen
	public void onPlayerTick(PlayerTickEvent event) {
		if (minecraft.world == null || minecraft.player == null || System.currentTimeMillis() >= endsAt) setEnabled(false);
	}

	@Listen
	public void onPacketSend(PacketSendEvent event) {
		if (disables(event.packet())) setEnabled(false);
	}

	private boolean disables(Packet<?> packet) {
		if (packet instanceof PlayerInteractEntityC2SPacket interact) {
			return disableOnAttack && interact.getAction() == PlayerInteractEntityC2SPacket.Action.ATTACK;
		}
		if (packet instanceof PlayerUseC2SPacket use) return disableOnBlockInteract && use.getFace() != USE_ITEM_FACE;
		if (packet instanceof PlayerHandActionC2SPacket action) {
			return disableOnBlockDig && action.getAction() == PlayerHandActionC2SPacket.Action.START_DESTROY_BLOCK;
		}
		return false;
	}
}
