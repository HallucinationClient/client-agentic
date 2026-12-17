package org.codeberg.illusionclient.feature.module.visual;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.living.player.ClientPlayerEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.Window;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.model.PlayerModelPart;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.world.HitResult;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.player.AttackEvent;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.HudOnly;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.feature.module.combat.AimAssist;
import org.codeberg.illusionclient.feature.module.combat.KillAura;
import org.codeberg.illusionclient.feature.ui.ClickGui;
import org.codeberg.illusionclient.util.CombatUtils;
import org.codeberg.illusionclient.util.HiddenLayer;
import org.codeberg.illusionclient.util.render.EspRenderer;
import org.codeberg.illusionclient.util.render.Smoothed;
import org.codeberg.illusionclient.ui.Texture;
import org.codeberg.illusionclient.ui.ornithe.MinecraftBackend;

import java.awt.*;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.HUD_BACKGROUND;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

@Description("Shows the player you're fighting and their health, on screen or above their head.")
@ObsHidden
@HudOnly
@ModuleInfo(name = "Target HUD", category = Category.VISUAL)
public class TargetHud extends Module {
	private static final double HEAD_CLEARANCE = 0.8D;
	private static final int HEAD = 24;
	private static final int PADDING = 6;
	private static final float TEXT_SIZE = 8.0F;
	private static final int BAR_HEIGHT = 4;
	private static final int BAR_GAP = 4;
	private static final int ARMOR = 0xFF4C9BFF;
	private static final int MIN_WIDTH = 100;
	private static final float RADIUS = 4.0F;
	private static final float HEAD_RADIUS = 3.0F;
	private static final float HEALTH_SPEED = 12.0F;
	private static final float SKIN_SIZE = 64.0F;

	private final Minecraft minecraft = Minecraft.getInstance();
	private final float[] screen = new float[2];
	private PlayerEntity lastTarget;
	private long lastSeenAt;
	private final Smoothed bar = new Smoothed();
	private final Smoothed armor = new Smoothed();
	private PlayerEntity shown, barOwner;
	private int hudWidth = MIN_WIDTH;

	@Description("Screen stays where you put it, Follow Target floats above the target in the world. Drag the Screen one in the HUD editor.")
	@Combo(value = "Position", options = {"Screen", "Follow Target"})
	public String position = "Screen";

	@Description("How long it stays after you stop targeting or hitting a player.")
	@Slider(value = "Expire time (ms)", min = 0.0F, max = 5000.0F, step = 50.0F)
	public float expireTime = 1000.0F;

	@Description("Only shows the HUD while Kill aura has a target.")
	@Check("Kill aura targets only")
	public boolean killAuraOnly = false;

	public float hudWidth() {
		return hudWidth;
	}

	public float hudHeight() {
		return HEAD + PADDING * 2;
	}

	@Override
	public void onDisable() {
		reset();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		reset();
	}

	@Listen
	public void onAttack(AttackEvent event) {
		HitResult crosshair = minecraft.crosshairTarget;
		if (crosshair == null || !CombatUtils.isTarget(crosshair.entity)) return;

		lastTarget = (PlayerEntity) crosshair.entity;
		lastSeenAt = System.currentTimeMillis();
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		shown = minecraft.world == null || minecraft.player == null ? null : target();
		if (shown == null || !following()) return;

		EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
		float tickDelta = event.partialTicks();
		float x = (float) (shown.prevX + (shown.x - shown.prevX) * tickDelta - dispatcher.cameraX);
		float y = (float) (shown.prevY + (shown.y - shown.prevY) * tickDelta + shown.height + HEAD_CLEARANCE - dispatcher.cameraY);
		float z = (float) (shown.prevZ + (shown.z - shown.prevZ) * tickDelta - dispatcher.cameraZ);
		if (!EspRenderer.project(Frustum.getInstance().clipMatrix, x, y, z, minecraft.width / 2.0F, minecraft.height / 2.0F, screen)) shown = null;
	}

	@Listen
	public void onRender2D(Render2DEvent.Post event) {
		if (shown == null) return;

		String name = shown.getName().replaceAll("§.", "");
		int width = Math.max(MIN_WIDTH, HEAD + PADDING * 3 + CANVAS.width(name, LABEL.withSize(TEXT_SIZE)));
		int height = HEAD + PADDING * 2;
		hudWidth = width;
		Window window = event.window();
		HudElementState state = following() ? null : IllusionClient.HUD.moduleState(this);
		float scale = state == null ? 1.0F : state.scale;
		int left, top;
		if (following()) {
			left = Math.round(screen[0] / window.getScale()) - width / 2;
			top = Math.round(screen[1] / window.getScale()) - height;
		} else if (state != null) {
			left = Math.round(state.x * window.getWidth());
			top = Math.round(state.y * window.getHeight());
		} else {
			left = (window.getWidth() - width) / 2;
			top = window.getHeight() - height * 2;
		}
		int contentLeft = HEAD + PADDING * 2;
		int right = width - PADDING;
		int barBottom = height - PADDING;
		float target = Math.clamp(shown.getHealth() / shown.getMaxHealth(), 0.0F, 1.0F);
		if (barOwner != shown) {
			barOwner = shown;
			bar.snap();
			armor.snap();
		}
		float fraction = bar.update(target, HEALTH_SPEED);

		HiddenLayer.begin();
		GlStateManager.pushMatrix();
		GlStateManager.translatef(left, top, 0.0F);
		GlStateManager.scalef(scale, scale, 1.0F);
		CANVAS.rounded(0, 0, width, height, RADIUS, HUD_BACKGROUND);
		int healthTop = barBottom - BAR_HEIGHT * 2 - BAR_GAP;
		CANVAS.text(name, contentLeft, PADDING, colors().text(), LABEL.withSize(TEXT_SIZE));
		bar(contentLeft, right, healthTop, fraction, Color.HSBtoRGB(fraction / 3.0F, 0.9F, 0.9F));
		bar(contentLeft, right, barBottom - BAR_HEIGHT, armor.update(Math.clamp(shown.getArmorProtection() / 20.0F, 0.0F, 1.0F), HEALTH_SPEED), ARMOR);
		Texture skin = MinecraftBackend.texture(((ClientPlayerEntity) shown).getSkinTextureLocation());
		CANVAS.roundedTexture(skin, PADDING, PADDING, HEAD, HEAD_RADIUS, 8 / SKIN_SIZE, 8 / SKIN_SIZE, 16 / SKIN_SIZE, 16 / SKIN_SIZE, 0xFFFFFFFF);
		if (shown.isModelPartVisible(PlayerModelPart.HAT)) {
			CANVAS.roundedTexture(skin, PADDING, PADDING, HEAD, HEAD_RADIUS, 40 / SKIN_SIZE, 8 / SKIN_SIZE, 48 / SKIN_SIZE, 16 / SKIN_SIZE, 0xFFFFFFFF);
		}
		CANVAS.flush();
		GlStateManager.popMatrix();
		HiddenLayer.end();
	}

	private static void bar(int left, int right, int top, float fraction, int color) {
		float radius = BAR_HEIGHT / 2.0F;
		CANVAS.rounded(left, top, right - left, BAR_HEIGHT, radius, EspRenderer.OUTLINE);
		int filled = Math.round((right - left) * fraction);
		if (filled > 0) CANVAS.rounded(left, top, filled, BAR_HEIGHT, radius, color);
	}

	private PlayerEntity target() {
		long now = System.currentTimeMillis();
		PlayerEntity aimed = IllusionClient.MODULES.get(KillAura.class).target();
		if (killAuraOnly) {
			if (aimed != null) {
				lastTarget = aimed;
				lastSeenAt = now;
			}
			return aimed;
		}
		if (aimed == null) aimed = IllusionClient.MODULES.get(AimAssist.class).target();
		if (aimed != null) {
			lastTarget = aimed;
			lastSeenAt = now;
			return aimed;
		}
		if (lastTarget != null && lastTarget.isAlive() && now - lastSeenAt < expireTime) return lastTarget;
		return ClickGui.isOpen() && !following() ? minecraft.player : null;
	}

	private boolean following() {
		return position.equals("Follow Target");
	}

	private void reset() {
		lastTarget = null;
		shown = barOwner = null;
	}
}
