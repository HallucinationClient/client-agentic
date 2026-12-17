package org.codeberg.illusionclient.feature.module.visual;

import org.codeberg.illusionclient.event.api.Listen;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.render.platform.GlStateManager;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.ColorPicker;
import org.codeberg.illusionclient.feature.config.api.Combo;
import org.codeberg.illusionclient.feature.config.api.MultiSelect;
import org.codeberg.illusionclient.feature.config.api.Requires;
import org.codeberg.illusionclient.feature.config.api.Section;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.profiles.ProfileModule;
import org.codeberg.illusionclient.feature.module.tags.TagModule;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.feature.ui.Casing;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.util.HiddenLayer;
import org.codeberg.illusionclient.ui.Font;

import java.awt.*;
import java.util.List;
import java.util.Set;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.HUD_BACKGROUND;

@ModuleInfo(name = "Mod overlay", category = Category.VISUAL, aliases = {"Arraylist"})
@Description("Lists enabled modules in the corner.")
@ObsHidden
public class ModOverlay extends Module {
	private final List<Row> rows = new ObjectArrayList<>();
	private Row[] all;

	@Section("Text")
	@Description("The font of the list.")
	@Combo(value = "Font", options = {"Minecraft", "Inter"})
	public String font = "Inter";

	@Description("How large the text is.")
	@Slider(value = "Text size", min = 0.5F, max = 3.0F)
	public float textSize = 1.0F;

	@Description("The color of module names.")
	@ColorPicker("Text color")
	public Color textColor = new Color(41, 227, 143);

	@Description("Shows mode or main setting beside each name.")
	@Check("Show details")
	public boolean showDetails = true;

	@Description("The color of the details.")
	@Requires("showDetails")
	@ColorPicker("Details color")
	public Color detailsColor = new Color(0xAAAAAA);

	@Description("How module names are capitalized.")
	@Combo(value = "Name case", options = {"Headline", "Sentence", "Lowercase", "Uppercase"})
	public String nameCase = "Lowercase";

	@Description("How the details are capitalized. Sentence leaves them as they are.")
	@Requires("showDetails")
	@Combo(value = "Details case", options = {"Headline", "Sentence", "Lowercase", "Uppercase"})
	public String detailsCase = "Lowercase";

	@Description("Writes these without spaces, like KillAura.")
	@MultiSelect(value = "Remove spaces", options = {"Names", "Details"})
	public Set<String> removeSpaces = Set.of();

	@Section("Background")
	@Description("The color behind the list.")
	@ColorPicker(value = "Background color", alpha = true)
	public Color backgroundColor = new Color(HUD_BACKGROUND, true);

	@Description("Space to the left and right of each name.")
	@Slider(value = "Padding X", min = 0.0F, max = 10.0F)
	public float paddingX = 3.0F;

	@Description("Space above and below each name.")
	@Slider(value = "Padding Y", min = 0.0F, max = 10.0F)
	public float paddingY = 2.0F;

	@Description("How rounded the background corners are.")
	@Slider(value = "Rounding", min = 0.0F, max = 10.0F)
	public float rounding = 3.0F;

	@Section("Filter")
	@Description("Only lists modules that have a keybind.")
	@Check("Only bound modules")
	public boolean onlyBoundModules = false;

	@Listen
	public void onRender2D(Render2DEvent.Post event) {
		Font font = ClickGuiModule.font(this.font);
		int gap = CANVAS.width(" ", LABEL, font);

		if (all == null) {
			all = IllusionClient.MODULES.modules.stream()
				.filter(module -> module != this && !(module instanceof ProfileModule || module instanceof TagModule))
				.map(Row::new)
				.toArray(Row[]::new);
		}

		rows.clear();
		for (Row row : all) {
			Module module = row.module;
			if (!module.isEnabled()) continue;
			if (onlyBoundModules && module.getBind() == 0) continue;

			boolean restyled = row.style != detailsVersion();
			if (restyled) {
				row.style = detailsVersion();
				row.name = Casing.apply(module.name, nameCase, removeSpaces.contains("Names"));
				row.nameWidth = CANVAS.width(row.name, LABEL, font);
			}
			if (restyled || row.detailsVersion != module.detailsVersion()) {
				row.detailsVersion = module.detailsVersion();
				String details = showDetails ? module.details() : null;
				row.details = details == null ? null : Casing.apply(details, detailsCase, removeSpaces.contains("Details"));
				row.detailsWidth = details == null ? 0 : CANVAS.width(row.details, LABEL, font);
			}
			float textWidth = row.nameWidth + (row.details == null ? 0 : gap + row.detailsWidth);
			row.width = Math.round(textWidth * textSize + paddingX * 2.0F);
			rows.add(row);
		}
		if (rows.isEmpty()) return;
		rows.sort((a, b) -> b.width - a.width);
		HiddenLayer.begin();

		int right = event.window().getWidth();
		int height = Math.round(9 * textSize + paddingY * 2.0F);

		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			float radius = i + 1 < rows.size() ? Math.min(rounding, row.width - rows.get(i + 1).width) : rounding;
			int overhang = (int) Math.ceil(radius);
			CANVAS.rounded(right - row.width, i * height, row.width + overhang, height, 0.0F, radius, backgroundColor.getRGB());
		}
		CANVAS.flush();

		GlStateManager.pushMatrix();
		GlStateManager.scalef(textSize, textSize, 1.0F);
		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			float x = (right - row.width + paddingX) / textSize;
			float y = (i * height + paddingY) / textSize + 0.5F;

			CANVAS.text(row.name, x, y, textColor.getRGB(), LABEL, font);
			if (row.details != null) CANVAS.text(row.details, x + row.nameWidth + gap, y, detailsColor.getRGB(), LABEL, font);
		}
		CANVAS.flush();
		GlStateManager.popMatrix();

		GlStateManager.enableBlend();
		HiddenLayer.end();
	}

	private static final class Row {
		final Module module;
		int style = -1;
		String name;
		int detailsVersion = -1;
		String details;
		int nameWidth;
		int detailsWidth;
		int width;

		Row(Module module) {
			this.module = module;
		}
	}
}
