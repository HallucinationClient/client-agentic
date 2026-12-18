package org.codeberg.illusionclient.feature.module.api;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.feature.config.api.Check;
import org.codeberg.illusionclient.feature.config.api.Option;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.feature.module.visual.Notifications;
import org.lwjgl.input.Keyboard;

import java.lang.reflect.Field;
import java.util.List;

public abstract class Module {
	protected static final float MS_PER_TICK = 50.0F;

	@Description("Shows this module in the Mod overlay list.")
	@Check("Show in overlay")
	public boolean showInOverlay = true;

	public final GameFilter gameFilter = new GameFilter();
	public final String name;
	public final String key;
	public final Category category;
	public final List<String> aliases;
	public final boolean bindable;
	public final boolean toggleable;
	public final boolean hudOnly;
	public final Description description;
	public final ObsHidden obsHidden = getClass().getAnnotation(ObsHidden.class);
	private final boolean customName;

	private int bind;
	private int namedBind;
	private String bindName;
	private boolean hold;
	private boolean enabled;
	private int detailsVersion;
	private List<Option> options;
	private List<Object> parts;
	private Modes modes;
	private Mode<?> active;

	public Module() {
		this(null, null);
	}

	protected Module(String name, String key) {
		ModuleInfo info = getClass().getAnnotation(ModuleInfo.class);
		if (info == null) throw new IllegalStateException(getClass().getName() + " is missing @ModuleInfo");

		this.name = name == null ? info.name() : name;
		this.customName = name != null;
		this.key = key == null ? getClass().getSimpleName() : key;
		this.category = info.category();
		this.aliases = List.of(info.aliases());
		this.description = getClass().getAnnotation(Description.class);
		this.bindable = info.bindable();
		this.toggleable = info.toggleable();
		this.hudOnly = getClass().isAnnotationPresent(HudOnly.class);
		this.bind = info.bind();
	}

	public final List<Option> options() {
		if (options == null) {
			List<Option> found = new ObjectArrayList<>();
			if (modes != null) {
				link(found, modes, null);
				for (Mode<?> each : modes.list) link(found, each, each);
			}
			link(found, this, null);
			link(found, gameFilter, null);
			options = found;
		}
		return options;
	}

	private void link(List<Option> found, Object owner, Mode<?> mode) {
		Option previous = modes == null || found.isEmpty() ? null : found.getFirst();
		for (Option option : collect(owner, new ObjectArrayList<>())) {
			if (mode != null) option.require(found.getFirst(), mode.name);
			option.link(found, previous);
			found.add(option);
			previous = option;
		}
	}

	private List<Option> collect(Object owner, List<Option> out) {
		for (Class<?> type = owner.getClass(); type != Object.class; type = type.getSuperclass()) {
			for (Field field : type.getDeclaredFields()) {
				Object part = part(owner, field);
				if (part != null) {
					collect(part, out);
					continue;
				}

				Option option = Option.of(this, owner, field);
				if (option != null) out.add(option);
			}
		}
		return out;
	}

	private static Object part(Object owner, Field field) {
		if (field.getType() != Rotation.class && field.getType() != Clicker.class && field.getType() != SlotSelector.class) return null;
		try {
			field.setAccessible(true);
			return field.get(owner);
		} catch (IllegalAccessException e) {
			throw new IllegalStateException(e);
		}
	}

	private List<Object> parts() {
		if (parts == null) {
			List<Object> found = new ObjectArrayList<>();
			for (Class<?> type = getClass(); type != Module.class; type = type.getSuperclass()) {
				for (Field field : type.getDeclaredFields()) {
					Object part = part(this, field);
					if (part != null && !(part instanceof SlotSelector)) found.add(part);
				}
			}
			parts = found;
		}
		return parts;
	}

	protected final void modes(Mode<?>... modes) {
		this.modes = new Modes(modes);
	}

	protected final Mode<?> mode() {
		return modes.active();
	}

	public final void syncMode() {
		if (enabled && active != modes.active()) {
			disableMode();
			enableMode();
		}
	}

	private void enableMode() {
		if (modes == null) return;
		active = modes.active();
		IllusionClient.BUS.subscribe(active);
		active.onEnable();
	}

	private void disableMode() {
		if (active == null) return;
		IllusionClient.BUS.unsubscribe(active);
		active.onDisable();
		active = null;
	}

	protected static int ticks(float ms) {
		return Math.round(ms / MS_PER_TICK);
	}

	protected static long secondsFromNow(float seconds) {
		return System.currentTimeMillis() + (long) (seconds * 1000.0F);
	}

	protected static String number(float value) {
		return value == (int) value ? String.valueOf((int) value) : String.valueOf(value);
	}

	public static int mouseBind(int button) {
		return button - 100;
	}

	public final String label() {
		return customName ? name : IllusionClient.MODULES.get(ClickGuiModule.class).moduleLabel(name);
	}

	public final int getBind() {
		return bind;
	}

	public void setBind(int bind) {
		if (!bindable) return;
		this.bind = bind;
		if (IllusionClient.CONFIG != null) IllusionClient.CONFIG.edited(this);
	}

	public final String bindName() {
		if (bind != namedBind || bindName == null) {
			namedBind = bind;
			bindName = bind < 0 ? "Mouse " + (bind + 101) : Keyboard.getKeyName(bind);
		}
		return bindName;
	}

	public final boolean isHold() {
		return hold;
	}

	public final void setHold(boolean hold) {
		this.hold = hold;
		if (IllusionClient.CONFIG != null) IllusionClient.CONFIG.edited(this);
	}

	public final boolean isEnabled() {
		return enabled;
	}

	public final void setEnabled(boolean enabled) {
		if (!toggleable || this.enabled == enabled) return;
		this.enabled = enabled;

		if (enabled) {
			IllusionClient.BUS.subscribe(this);
			parts().forEach(IllusionClient.BUS::subscribe);
			onEnable();
			enableMode();
		} else {
			IllusionClient.BUS.unsubscribe(this);
			parts().forEach(IllusionClient.BUS::unsubscribe);
			disableMode();
			onDisable();
		}
	}

	public final void toggle() {
		if (!toggleable) return;
		IllusionClient.STATS.toggled(this);
		boolean was = enabled;
		setEnabled(!was);
		if (enabled != was) IllusionClient.CONFIG.edited(this);
		Notifications.toggled(this);
	}

	public String details() {
		return modes == null ? null : modes.mode;
	}

	public final int detailsVersion() {
		return detailsVersion;
	}

	public final void detailsChanged() {
		detailsVersion++;
	}

	public void onEnable() {
	}

	public void onDisable() {
	}
}
