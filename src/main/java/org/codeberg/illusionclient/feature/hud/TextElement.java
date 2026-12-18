package org.codeberg.illusionclient.feature.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.render.platform.GlStateManager;
import org.codeberg.illusionclient.api.HudElement;
import org.codeberg.illusionclient.api.HudElementState;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.ui.Font;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;

public final class TextElement implements HudElement {
	private static final int BACKGROUND = 0x80000000;
	private final String id;
	private final String name;
	public String text;
	public String font = "Inter";
	public int color = 0xFFFFFFFF;
	public boolean background = false;

	public TextElement(String id, String name, String text) {
		this.id = id;
		this.name = name;
		this.text = text;
	}

	@Override
	public String id() {
		return id;
	}

	@Override
	public String name() {
		return name;
	}

	public Font font() {
		return ClickGuiModule.font(font);
	}

	@Override
	public float width(HudElementState state) {
		return CANVAS.width(HudText.resolve(text), LABEL, font()) * state.scale;
	}

	@Override
	public float height(HudElementState state) {
		return CANVAS.textHeight(LABEL) * state.scale;
	}

	@Override
	public void render(HudElementState state, float x, float y) {
		Font face = font();
		String label = HudText.resolve(text);
		GlStateManager.pushMatrix();
		GlStateManager.translatef(x, y, 0.0F);
		GlStateManager.scalef(state.scale, state.scale, 1.0F);
		if (background) CANVAS.rounded(-3.0F, -2.0F, CANVAS.width(label, LABEL, face) + 6.0F, CANVAS.textHeight(LABEL) + 4.0F, 3.0F, BACKGROUND);
		CANVAS.text(label, 0.0F, 0.0F, color, LABEL, face);
		CANVAS.flush();
		GlStateManager.popMatrix();
	}

	@Override
	public void load(JsonObject json) {
		if (json.get("text") instanceof JsonElement value) text = value.getAsString();
		if (json.get("font") instanceof JsonElement value) font = value.getAsString();
		if (json.get("color") instanceof JsonElement value) color = value.getAsInt();
		if (json.get("background") instanceof JsonElement value) background = value.getAsBoolean();
	}

	@Override
	public void save(JsonObject json) {
		json.addProperty("text", text);
		json.addProperty("font", font);
		json.addProperty("color", color);
		json.addProperty("background", background);
	}
}
