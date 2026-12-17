package org.codeberg.illusionclient.feature.module.visual;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.render.platform.GlStateManager;
import net.minecraft.text.LiteralText;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.event.api.Listen;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Slider;
import org.codeberg.illusionclient.feature.module.api.Category;
import org.codeberg.illusionclient.feature.module.api.Description;
import org.codeberg.illusionclient.feature.module.api.HudOnly;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ModuleInfo;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.feature.module.profiles.CreateProfile;
import org.codeberg.illusionclient.feature.module.profiles.ProfileModule;
import org.codeberg.illusionclient.feature.module.tags.TagModule;
import org.codeberg.illusionclient.util.HiddenLayer;

import java.util.List;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

@HudOnly
@ModuleInfo(name = "Notifications", category = Category.VISUAL)
@Description("Shows a popup in the corner when something happens, like a module being toggled or a profile being loaded.")
@ObsHidden
public class Notifications extends Module {
	private static final int MAX_SHOWN = 5;
	private static final long SLIDE_MS = 200L;
	private static final int PADDING = 4;
	private static final int GAP = 3;
	private static final int DOT = 4;
	private static final float RADIUS = 4.0F;

	private final List<Entry> entries = new ObjectArrayList<>();

	@Description("Notifies when a module is turned on or off.")
	@Check("Module toggles")
	public boolean moduleToggles = true;

	@Description("Notifies when a profile is loaded.")
	@Check("Profile loads")
	public boolean profileLoads = true;

	@Description("How long each notification stays, in seconds.")
	@Slider(value = "Duration", min = 0.5F, max = 10.0F)
	public float duration = 2.0F;

	@Description("Also writes notifications in chat.")
	@Check("Chat alerts")
	public boolean chatAlerts = false;

	private int hudWidth = 120, hudHeight = 18;

	public float hudWidth() {
		return hudWidth;
	}

	public float hudHeight() {
		return hudHeight;
	}

	public static void post(String text) {
		Notifications notifications = IllusionClient.MODULES.get(Notifications.class);
		if (!notifications.isEnabled()) return;

		List<Entry> entries = notifications.entries;
		entries.add(new Entry(text, System.currentTimeMillis()));
		if (entries.size() > MAX_SHOWN) entries.removeFirst();
		if (notifications.chatAlerts) Minecraft.getInstance().gui.getChat().addMessage(new LiteralText("[Illusion] " + text));
	}

	public static void toggled(Module module) {
		if (module instanceof ClickGuiModule || module instanceof CreateProfile || module instanceof ProfileModule || module instanceof TagModule || !IllusionClient.MODULES.get(Notifications.class).moduleToggles) return;
		post(module.label() + (module.isEnabled() ? " enabled" : " disabled"));
	}

	public static void profileLoaded(String name) {
		if (IllusionClient.MODULES.get(Notifications.class).profileLoads) post("Loaded profile " + name);
	}

	@Override
	public void onDisable() {
		entries.clear();
	}

	@Listen
	public void onRender2D(Render2DEvent.Post event) {
		long now = System.currentTimeMillis();
		long lifetime = (long) (duration * 1000.0F);
		entries.removeIf(entry -> now - entry.posted >= lifetime);
		if (entries.isEmpty()) return;

		HudElementState state = IllusionClient.HUD.moduleState(this);
		if (state == null) return;

		HiddenLayer.begin();
		GlStateManager.pushMatrix();
		GlStateManager.translatef(state.x * event.window().getWidth(), state.y * event.window().getHeight(), 0.0F);
		GlStateManager.scalef(state.scale, state.scale, 1.0F);

		boolean left = state.x >= 0.5F;
		boolean top = state.y < 0.5F;
		int height = Math.round(CANVAS.textHeight(LABEL)) + PADDING * 2;
		float offset = 0.0F;
		int widest = 0;

		for (int i = entries.size() - 1; i >= 0; i--) {
			Entry entry = entries.get(i);
			int width = PADDING * 3 + DOT + CANVAS.width(entry.text, LABEL);
			long age = now - entry.posted;
			float progress = Math.clamp(Math.min(age, lifetime - age) / (float) SLIDE_MS, 0.0F, 1.0F);
			float shown = 1.0F - (1.0F - progress) * (1.0F - progress) * (1.0F - progress);
			int slide = Math.round((width + GAP) * shown);
			int x = left ? slide - width : -slide;
			int y = Math.round(top ? offset : -height - offset);

			CANVAS.rounded(x, y, width, height, RADIUS, colors().tooltip());
			CANVAS.rounded(x + PADDING, y + (height - DOT) / 2, DOT, DOT, DOT / 2.0F, colors().primary());
			CANVAS.text(entry.text, x + PADDING * 2 + DOT, CANVAS.textY(y, height, LABEL), colors().text(), LABEL);
			offset += (height + GAP) * shown;
			widest = Math.max(widest, width);
		}
		CANVAS.flush();
		GlStateManager.popMatrix();
		hudWidth = widest;
		hudHeight = Math.max(height, Math.round(offset));

		GlStateManager.enableBlend();
		HiddenLayer.end();
	}

	private record Entry(String text, long posted) {
	}
}
