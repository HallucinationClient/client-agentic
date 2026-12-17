package org.codeberg.illusionclient.feature.module.visual.esp;

import net.minecraft.entity.living.player.PlayerEntity;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.util.render.EspRenderer;

import java.awt.*;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;

public class Esp2D extends Mode<Esp> {
	private float pulseFactor;

	@Description("Draws an armor bar below the box.")
	@Check("Armor bar")
	public boolean armorBar = true;

	@Description("The color of the armor bar.")
	@Requires("armorBar")
	@ColorPicker("Armor color")
	public Color armorColor = new Color(0, 255, 255);

	@Description("Draws a health bar beside the box.")
	@Check("HP bar")
	public boolean healthBar = true;

	@Description("Solid color, green to red by health, or a gradient.")
	@Requires("healthBar")
	@Combo(value = "HP color mode", options = {"Solid", "Health", "Gradient"})
	public String healthMode = "Solid";

	@Description("Health bar color, or the gradient's top.")
	@Requires(value = "healthMode", is = {"Solid", "Gradient"})
	@ColorPicker("HP color")
	public Color healthColor = new Color(0, 255, 89);

	@Description("The bottom color of the gradient.")
	@Requires(value = "healthMode", is = "Gradient")
	@ColorPicker("HP end")
	public Color healthEndColor = new Color(0xF44336);

	@Description("Absorption color on the health bar.")
	@Requires("healthBar")
	@ColorPicker("Absorption")
	public Color absorptionColor = new Color(0xDD00FF);

	@Description("Makes the health bar slowly pulse.")
	@Requires("healthBar")
	@Check("Pulsing HP")
	public boolean pulsing = true;

	public Esp2D(Esp module) {
		super(module, "2D", "2D draws flat boxes and bars on screen.");
	}

	@Listen
	public void onRender2D(Render2DEvent.Pre event) {
		float progress = System.currentTimeMillis() % 2000L / 1000.0F;
		pulseFactor = pulsing ? 1.0F - 0.4F * (progress > 1.0F ? 2.0F - progress : progress) : 1.0F;

		module.renderer.render2D(event, (player, left, top, right, bottom) -> {
			if (armorBar) renderArmorBar(player, left, right, bottom);
			if (healthBar) renderHealthBar(player, left, top, bottom);
			if (module.box) EspRenderer.box(left, top, right, bottom, module.boxColor(player));
		});
	}

	private void renderArmorBar(PlayerEntity player, int left, int right, int bottom) {
		float armor = Math.min(1.0F, player.getArmorProtection() / 20.0F);

		CANVAS.fill(left, bottom + 1, right, bottom + 5, EspRenderer.OUTLINE);

		int fillRight = left + Math.round((right - left) * armor) - 1;
		if (fillRight > left + 1) CANVAS.fill(left + 1, bottom + 2, fillRight, bottom + 4, armorColor.getRGB());
	}

	private void renderHealthBar(PlayerEntity player, int boxLeft, int top, int bottom) {
		int left = boxLeft - 4;
		int right = boxLeft - 2;
		int barBottom = bottom - 1;
		int height = bottom - top;
		float health = Math.clamp(player.getHealth() / player.getMaxHealth(), 0.0F, 1.0F);

		CANVAS.fill(left - 1, top, right + 1, bottom, EspRenderer.OUTLINE);

		int healthTop = bottom + 1 - Math.round(height * health);
		if (healthTop < barBottom) {
			if (healthMode.equals("Gradient")) {
				CANVAS.fill(left, healthTop, right, barBottom, pulse(healthColor.getRGB()), pulse(healthEndColor.getRGB()));
			} else {
				int color = healthMode.equals("Health") ? Color.HSBtoRGB(health / 3.0F, 0.9F, 0.9F) : healthColor.getRGB();
				CANVAS.fill(left, healthTop, right, barBottom, pulse(color));
			}
		}

		float absorption = Math.min(1.0F, player.getAbsorption() / 20.0F);
		int absorptionTop = bottom + 1 - Math.round(height * absorption);
		if (absorptionTop < barBottom)
			CANVAS.fill(left, absorptionTop, right, barBottom, pulse(absorptionColor.getRGB()));
	}

	private int pulse(int color) {
		if (pulseFactor == 1.0F) return color;

		return color & 0xFF000000
			| (int) ((color >> 16 & 255) * pulseFactor) << 16
			| (int) ((color >> 8 & 255) * pulseFactor) << 8
			| (int) ((color & 255) * pulseFactor);
	}
}
