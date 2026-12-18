package org.codeberg.illusionclient.feature.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.AttackEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.module.combat.AimAssist;
import org.codeberg.illusionclient.feature.module.combat.KillAura;
import org.codeberg.illusionclient.util.CombatUtils;

public final class HudTargets {
	private static final long LINGER_MS = 1500L;
	private static PlayerEntity last;
	private static long lastSeen;

	public static PlayerEntity target() {
		PlayerEntity aimed = IllusionClient.MODULES.get(KillAura.class).target();
		if (aimed == null) aimed = IllusionClient.MODULES.get(AimAssist.class).target();
		long now = System.currentTimeMillis();
		if (aimed != null && aimed.isAlive()) {
			last = aimed;
			lastSeen = now;
			return aimed;
		}
		if (last != null && last.isAlive() && now - lastSeen < LINGER_MS) return last;
		return null;
	}

	@Listen
	public void onAttack(AttackEvent event) {
		Minecraft minecraft = Minecraft.getInstance();
		HitResult crosshair = minecraft.crosshairTarget;
		if (crosshair == null || !(crosshair.entity instanceof PlayerEntity player) || !CombatUtils.isTarget(player)) return;

		last = player;
		lastSeen = System.currentTimeMillis();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		last = null;
		lastSeen = 0L;
	}
}
