package org.codeberg.illusionclient.feature.module.visual.esp;

import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.api.Listen;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.living.player.PlayerEntity;
import net.minecraft.text.Formatting;
import net.minecraft.util.math.Box;
import org.codeberg.illusionclient.event.render.Render3DEvent;
import org.codeberg.illusionclient.event.world.WorldLoadEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.Mode;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.feature.module.client.Tags;
import org.codeberg.illusionclient.util.render.EspRenderer;
import org.codeberg.illusionclient.util.PlayerUtils;

import java.awt.*;

@Description("Draws boxes and bars around players.")
@ObsHidden
@ModuleInfo(name = "ESP", category = Category.VISUAL)
public class Esp extends Module {
	final EspRenderer<PlayerEntity> renderer = new EspRenderer<>();

	@Description("Draws a box around players.")
	@Check("Box")
	public boolean box = true;

	@Description("The color of the box.")
	@Requires("box")
	@ColorPicker("Box color")
	public Color boxColor = new Color(0x74C3FF);

	@Description("Colors the box with the player's nametag color.")
	@Requires("box")
	@Check("Team color")
	public boolean teamColor = false;

	@Description("Players with this tag get their own box color.")
	@Requires("box")
	@Combo(value = "Highlight tag", source = "tagNames")
	public String highlightTag = "None";

	@Description("The box color for players with the highlight tag.")
	@Requires("box")
	@ColorPicker("Tag color")
	public Color tagColor = new Color(0x55FF55);

	@Description("Draws the faces of the 3D box.")
	@Requires("box")
	@Requires(value = "mode", is = "3D")
	@Check("Faces")
	public boolean faces = true;

	@Description("Draws the edges of the 3D box.")
	@Requires("box")
	@Requires(value = "mode", is = "3D")
	@Check("Outline")
	public boolean outline = false;

	@Description("Thickness of the edges of the 3D box.")
	@Requires("box")
	@Requires(value = "mode", is = "3D")
	@Slider(value = "Outline width", min = 1.0F, max = 10.0F)
	public float outlineWidth = 2.0F;

	@Description("Also draws invisible players.")
	@Check("Invisibles")
	public boolean invisibles = false;

	@Description("Also draws you in third person.")
	@Check("Self")
	public boolean self = true;

	public Esp() {
		modes(new Esp2D(this), new Mode<>(this, "3D", "3D draws boxes in the world."));
	}

	@Override
	public void onDisable() {
		renderer.clear();
	}

	@Listen
	public void onWorldLoad(WorldLoadEvent event) {
		renderer.clear();
	}

	@Listen
	public void onRender3D(Render3DEvent event) {
		renderer.clear();

		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.world == null || minecraft.player == null) return;

		renderer.begin();
		boolean flat = mode() instanceof Esp2D;
		float tickDelta = event.partialTicks();
		for (PlayerEntity player : minecraft.world.players) {
			if (!valid(minecraft, player)) continue;

			double x = player.prevX + (player.x - player.prevX) * tickDelta;
			double y = player.prevY + (player.y - player.prevY) * tickDelta;
			double z = player.prevZ + (player.z - player.prevZ) * tickDelta;
			double radius = player.width / 2.0D + 0.1D;
			double top = y + player.height + (player.isSneaking() ? -0.2D : 0.1D) + 0.1D;
			Box box = new Box(x - radius, y - 0.1D, z - radius, x + radius, top, z + radius);

			if (flat) renderer.add(player, box);
			else if (this.box) {
				int color = boxColor(player);
				if (faces) renderer.box3D(box, color);
				if (outline) renderer.outline3D(box, color, outlineWidth);
			}
		}
		renderer.end3D();
	}

	public String[] tagNames() {
		return IllusionClient.MODULES.get(Tags.class).tagNames();
	}

	int boxColor(PlayerEntity player) {
		if (Tags.has(player, highlightTag)) return tagColor.getRGB();
		return teamColor ? teamColor(player, boxColor.getRGB()) : boxColor.getRGB();
	}

	private boolean valid(Minecraft minecraft, PlayerEntity player) {
		if (!player.isAlive()) return false;
		if (player.isInvisible() && !invisibles) return false;

		boolean firstPerson = minecraft.options.perspective == 0;
		if (player == minecraft.player) return self && !firstPerson;
		return !firstPerson || player.distanceTo(minecraft.player) >= 1.0F;
	}

	public static int teamColor(PlayerEntity player, int fallback) {
		Formatting color = PlayerUtils.nametagColor(player);
		if (color == null) return fallback;

		int id = color.getId();
		int light = (id >> 3 & 1) * 85;
		int red = (id >> 2 & 1) * 170 + light + (id == 6 ? 85 : 0);
		int green = (id >> 1 & 1) * 170 + light;
		int blue = (id & 1) * 170 + light;
		return 0xFF000000 | red << 16 | green << 8 | blue;
	}
}
