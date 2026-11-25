package org.codeberg.illusionclient.feature.ui.component;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.config.api.*;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.api.ObsHidden;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.feature.module.client.ObsProof;
import org.codeberg.illusionclient.feature.config.ConfigManager;
import org.codeberg.illusionclient.feature.module.profiles.CreateProfile;
import org.codeberg.illusionclient.feature.module.profiles.GenerateProfile;
import org.codeberg.illusionclient.feature.module.profiles.ProfileModule;
import org.codeberg.illusionclient.util.SwapHook;
import org.codeberg.illusionclient.ui.Tones;
import org.lwjgl.input.Keyboard;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.codeberg.illusionclient.feature.ui.Ui.CANVAS;
import static org.codeberg.illusionclient.feature.ui.Ui.TOOLTIP;
import static org.codeberg.illusionclient.feature.ui.Ui.LABEL;
import static org.codeberg.illusionclient.feature.ui.Ui.colors;

public class ModuleComponent extends Group {
	public static final int KEY_HEIGHT = 14;
	public static final String HOLD = "Hold";
	private static final String OBS = "OBS";
	private static final int OBS_HIDDEN = 0xFF2E7D4F, OBS_PARTIAL = 0xFFB58B1E, OBS_VISIBLE = 0xFFB3453C;
	private static final int OBS_TEXT = 0xFFFFFFFF, OBS_PARTIAL_TEXT = 0xFF2B1D00;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault());

	final Module module;
	private int keyLeft, keyRight, holdLeft, holdRight;

	public ModuleComponent(Module module) {
		this.module = module;
		this.description = module.description;
		children.addAll(options(module).stream().filter(option -> !(option instanceof KeybindComponent)).toList());
	}

	public static boolean showHold(Module module, boolean hovered) {
		return module.getBind() != Keyboard.KEY_NONE && !(module instanceof ClickGuiModule) && !KeybindComponent.listening(module) && (module.isHold() || hovered);
	}

	public static String keyLabel(Module module, boolean hovered, boolean listening) {
		if (!module.bindable) return null;
		if (listening) return "Press a key...";
		if (module.getBind() != Keyboard.KEY_NONE) return module.bindName();
		return hovered ? "None" : null;
	}

	public static int fill(float hover, float enabled) {
		int off = Tones.mix(colors().containerHigh(), colors().containerHighest(), hover);
		int on = Tones.mix(colors().primaryContainer(), colors().primaryContainerHover(), hover);
		return Tones.mix(off, on, enabled);
	}

	public static int label(float enabled) {
		return Tones.mix(colors().text(), colors().onPrimaryContainer(), enabled);
	}

	public static int keyWidth(String label) {
		return CANVAS.width(label, LABEL) + 10;
	}

	public static void drawKey(int x, int y, String label, boolean listening, boolean bound, boolean hovered) {
		int fill, color;
		if (listening) {
			fill = colors().primaryContainer();
			color = colors().onPrimaryContainer();
		} else if (bound) {
			fill = colors().tertiaryContainer();
			color = colors().onTertiaryContainer();
		} else {
			fill = hovered ? colors().containerHigh() : colors().container();
			color = hovered ? colors().text() : colors().faint();
		}
		CANVAS.rounded(x, y, keyWidth(label), KEY_HEIGHT, 4.0F, fill);
		CANVAS.text(label, x + 5, CANVAS.textY(y, KEY_HEIGHT, LABEL), color, LABEL);
	}

	public static void drawTag(int x, int y, String tag) {
		boolean partial = tag.equals("Semi");
		CANVAS.rounded(x, y, keyWidth(tag), KEY_HEIGHT, 4.0F, switch (tag) {
			case "Closet" -> OBS_HIDDEN;
			case "Semi" -> OBS_PARTIAL;
			default -> OBS_VISIBLE;
		});
		CANVAS.text(tag, x + 5, CANVAS.textY(y, KEY_HEIGHT, LABEL), partial ? OBS_PARTIAL_TEXT : OBS_TEXT, LABEL);
	}

	public static int obsMarkerSpace(Module module, int gap) {
		return module.obsHidden == null || !SwapHook.SUPPORTED || !IllusionClient.MODULES.get(ObsProof.class).isEnabled() ? 0 : keyWidth(OBS) + gap;
	}

	public static int drawObsMarker(Module module, int right, int y, int mouseX, int mouseY, int gap) {
		if (obsMarkerSpace(module, gap) == 0) return right;

		ObsHidden info = module.obsHidden;
		int width = keyWidth(OBS);
		int left = right - width;
		CANVAS.rounded(left, y, width, KEY_HEIGHT, 4.0F, switch (info.value()) {
			case YES -> OBS_HIDDEN;
			case PARTIAL -> OBS_PARTIAL;
			case NO -> OBS_VISIBLE;
		});
		CANVAS.text(OBS, left + 5, CANVAS.textY(y, KEY_HEIGHT, LABEL), info.value() == ObsHidden.Level.PARTIAL ? OBS_PARTIAL_TEXT : OBS_TEXT, LABEL);
		if (mouseX >= left && mouseX < right && mouseY >= y && mouseY < y + KEY_HEIGHT) {
			TOOLTIP.pin(switch (info.value()) {
				case YES -> "Hidden from OBS while OBS Proof is on.";
				case PARTIAL -> "Hidden from OBS while OBS Proof is on, unless " + IllusionClient.MODULES.get(ClickGuiModule.class).settingLabel(info.unless()) + " is enabled.";
				case NO -> "OBS Proof can't hide this module. It still shows up on stream.";
			});
		}
		return left - gap;
	}

	private static String date(long millis) {
		return millis == 0 ? "Unknown" : DATE.format(Instant.ofEpochMilli(millis));
	}

	public static List<Component> options(Module module) {
		List<Component> components = new ObjectArrayList<>();
		SectionComponent section = null;
		for (Option option : module.options()) {
			Component component = switch (option.info) {
				case Check _ -> new CheckComponent(option);
				case Slider _ -> new SliderComponent(option);
				case RangeSlider _ -> new RangeSliderComponent(option);
				case Combo _ -> new ComboComponent(option);
				case MultiSelect _ -> new MultiSelectComponent(option);
				case null, default -> new ColorComponent(option);
			};
			if (option.section() == null) {
				components.add(component);
				continue;
			}
			if (section == null || !section.name.equals(option.section())) components.add(section = new SectionComponent(option.section()));
			section.children.add(component);
		}
		if (module instanceof ClickGuiModule gui) {
			components.add(new ButtonComponent("Positions", "Reset", gui::resetPositions));
			components.add(new ButtonComponent("Config folder", "Open", IllusionClient.CONFIG::openFolder));
		}
		if (module instanceof CreateProfile) {
			TextInputComponent name = new TextInputComponent("Name", "Optional", IllusionClient.CONFIG::createNamedProfile);
			components.add(name);
			components.add(new ButtonComponent("Profile", "Create", name::submit));
		}
		if (module instanceof GenerateProfile generator) {
			TextInputComponent name = new TextInputComponent("Name", "Optional", generator::generate);
			components.add(name);
			components.add(new ButtonComponent("Profile", "Generate", name::submit));
		}
		if (module instanceof ProfileModule profile && !profile.profile.equals(ConfigManager.DEFAULT_PROFILE)) {
			components.add(new TextInputComponent("Rename", profile.profile, name -> IllusionClient.CONFIG.renameProfile(profile.profile, name)));
			components.add(new InfoComponent("Created", () -> date(profile.created)));
			components.add(new InfoComponent("Updated", () -> date(profile.updated)));
			components.add(new ButtonComponent("Current settings", "Save", () -> IllusionClient.CONFIG.saveProfile(profile.profile)));
			components.add(new ButtonComponent("Profile", "Delete", () -> IllusionClient.CONFIG.deleteProfile(profile.profile)));
		}
		if (module.bindable) components.add(new KeybindComponent(module));
		return components;
	}

	@Override
	protected void renderHeader(int mouseX, int mouseY) {
		boolean hovered = hovered(mouseX, mouseY);
		if (hovered) showTooltip(description);

		CANVAS.rounded(x, y, width, HEIGHT, RADIUS, headerRadius(), fill(hover.animate(hovered ? 1.0F : 0.0F), module.isEnabled() ? 1.0F : 0.0F));

		int textRight = drawObsMarker(module, right(), y + (HEIGHT - KEY_HEIGHT) / 2, mouseX, mouseY, 6);
		boolean listening = KeybindComponent.listening(module);
		String key = keyLabel(module, hovered, listening);
		keyLeft = keyRight = textRight;
		if (key != null) {
			keyLeft = keyRight - keyWidth(key);
			boolean keyHovered = hovered && mouseX >= keyLeft && mouseX < keyRight;
			drawKey(keyLeft, y + (HEIGHT - KEY_HEIGHT) / 2, key, listening, module.getBind() != Keyboard.KEY_NONE, keyHovered);
			textRight = keyLeft - 6;
		}

		holdLeft = holdRight = textRight;
		if (showHold(module, hovered)) {
			holdLeft = holdRight - keyWidth(HOLD);
			boolean holdHovered = hovered && mouseX >= holdLeft && mouseX < holdRight;
			drawKey(holdLeft, y + (HEIGHT - KEY_HEIGHT) / 2, HOLD, false, module.isHold(), holdHovered);
			textRight = holdLeft - 6;
		}

		String name = CANVAS.ellipsize(module.label(), textRight - x - PADDING, LABEL);
		CANVAS.text(name, x + PADDING, CANVAS.textY(y, HEIGHT, LABEL), module.isEnabled() ? colors().onPrimaryContainer() : colors().text(), LABEL);
	}

	@Override
	protected void headerClicked(int mouseX, int mouseY, int button) {
		if (button == 2 || button == 0 && mouseX >= keyLeft && mouseX < keyRight) KeybindComponent.listen(module);
		else if (button == 0 && mouseX >= holdLeft && mouseX < holdRight) module.setHold(!module.isHold());
		else if (button == 0 && module.toggleable) module.toggle();
		else if (button == 1 || button == 0) open = !open;
	}
}
