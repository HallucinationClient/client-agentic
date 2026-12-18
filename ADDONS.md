# Illusion addons

An addon is a separate Fabric mod that depends on Illusion. Addons can register modules, HUD elements and ClickGUI palettes.

## Loading

Implement `org.codeberg.illusionclient.api.IllusionAddon` and list it in `META-INF/services/org.codeberg.illusionclient.api.IllusionAddon`. Illusion loads every service on start, after the built-in modules and before the config is read, so addon modules get configs like any other module.

```java
public final class ExampleAddon implements IllusionAddon {
	@Override
	public String id() {
		return "example";
	}

	@Override
	public String name() {
		return "Example Addon";
	}

	@Override
	public void onInitialize(AddonContext context) {
		context.registerHudElement(new ClockElement());
		context.registerTheme("Example", accent -> Palette.dark(accent));
	}
}
```

## Modules

`context.registerModule(new Module())` adds a normal module. Its `@ModuleInfo` decides the category and name. It shows up in the ClickGUI, configs and profiles immediately. Module classes belong to the addon.

## HUD elements

Implement `org.codeberg.illusionclient.api.HudElement`:

```java
public final class ClockElement implements HudElement {
	@Override
	public String id() {
		return "example-clock";
	}

	@Override
	public String name() {
		return "Clock";
	}

	@Override
	public float width(HudElementState state) {
		return 40.0F * state.scale;
	}

	@Override
	public float height(HudElementState state) {
		return 10.0F * state.scale;
	}

	@Override
	public void render(HudElementState state, float x, float y) {
		Canvas canvas = Ui.CANVAS;
		canvas.push();
		canvas.translate(x, y);
		canvas.scale(state.scale);
		canvas.text(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), 0, 0, 0xFFFFFFFF, Ui.LABEL);
		canvas.flush();
		canvas.pop();
	}

	@Override
	public void save(JsonObject json) {
	}

	@Override
	public void load(JsonObject json) {
	}
}
```

Position, scale and enabled state are managed by Illusion and stored in `config/illusion/hud.json`. The HUD editor module opens the editor, where elements can be dragged, scaled with the scroll wheel and toggled. Text elements created in the editor support `{fps}`, `{ping}`, `{name}`, `{health}`, `{food}`, `{armor}`, `{x}`, `{y}`, `{z}`, `{playtime}`, `{clicks}`, `{modules}` and `{time}`.

`save` and `load` receive the element's own settings object, so addons can persist extra fields there.

## HUD themes

HUD themes are complete HUD profiles stored in `config/illusion/themes/<name>.json`. Each file uses the same shape as `config/illusion/hud.json`: element ids mapped to `x`, `y`, `scale`, `enabled` and `settings`. The HUD editor's Theme button cycles through them and applies the selected profile; Save writes the current layout to `custom.json`.

## ClickGUI palettes

`context.registerTheme(name, factory)` adds a name to the ClickGUI palette list. The factory receives the accent color picked in the ClickGUI and returns a `org.codeberg.illusionclient.ui.Palette`. Returning `null` falls back to the default dark palette. Files in `config/illusion/palettes/<name>.json` override the built-in dark palette without an addon; fields match the `Palette` record, in hex or decimal.

## JSON HUD elements

Drop `.json` files into `config/illusion/addons`. Illusion loads them on start and whenever the HUD editor opens or its Reload addons button is pressed. No compiler needed. The Custom button in the HUD editor opens a visual element creator; its Save button writes a JSON element into the same folder.

A file contains one element, an array of elements, or `{"elements":[...]}`.

```json
{
  "id": "json-target-hud",
  "name": "JSON Target HUD",
  "width": 150,
  "height": 46,
  "requires": "target",
  "background": {
    "color": "#A0181818",
    "radius": 4,
    "outline": "#5529E38F",
    "outline_width": 1
  },
  "parts": [
    { "type": "head", "x": 5, "y": 5, "size": 36, "radius": 4, "hat": true },
    { "type": "text", "text": "{target_name}", "x": 46, "y": 6, "size": 10, "weight": "medium", "color": "#FFFFFFFF" },
    { "type": "bar", "x": 46, "y": 23, "width": 99, "height": 4, "value": "{target_health}", "max": "{target_max_health}", "color": "health", "background": "#40000000" },
    { "type": "bar", "x": 46, "y": 30, "width": 99, "height": 3, "value": "{target_armor}", "max": 20, "color": "#FF74C3FF", "background": "#40000000" },
    { "type": "text", "text": "{target_health} HP  |  {target_distance}m", "x": 46, "y": 35, "size": 8, "color": "#FFAAAAAA" }
  ]
}
```

Element fields:

- `id`, `name`: identification. The id must be unique; `name` is what the HUD editor lists.
- `width`, `height`: base size in GUI pixels. `width` may be `auto` to grow with text, with `min_width` as the floor.
- `default_x`, `default_y`: optional screen fractions used the first time the element is loaded.
- `padding_right`: extra room added to an automatic width.
- `requires`: `target` hides the element while no target is tracked. Omit it to always show.
- `background`: `color`, `radius`, `outline`, `outline_width`. Colors accept `#RRGGBB`, `#AARRGGBB`, `accent` for the ClickGUI accent or a decimal integer. Alpha `FF` is assumed for six digit colors.
- `parts`: drawn in order.

Numeric part fields accept numbers, placeholders, or simple expressions such as `"width - 2"` with `width`, `height`, `+`, `-`, `*`, `/` and parentheses. Bar `width` may be `fill` to span the element.

Part types:

- `text`: `text`, `x`, `y`, `size`, `weight` (`regular`, `medium`, `semibold`), `font` (`Inter`, `Minecraft`), `color`, `align` (`left`, `center`, `right`), `margin_right`.
- `bar`: `x`, `y`, `width`, `height`, `value`, `max`, `min`, `color`, `background`, `radius`, `trail`, `trail_color`, `absorption`, `absorption_color`, `margin_right`. `color` may be `health` to shade green to red or `accent` for the ClickGUI accent. `trail` keeps a darker delayed bar, `absorption` overlays the target's absorption.
- `rect`: `x`, `y`, `width`, `height`, `radius`, `color`.
- `head`: `x`, `y`, `size`, `radius`, `hat`, `hurt_tint`, `source` (`target` or `self`). Uses the target or your own skin head.
- `model`: `x`, `y`, `scale`, `yaw`, `pitch`, `source` (`target` or `self`). Renders a full player model using the vanilla inventory entity renderer.
- `items`: `x`, `y`, `size`, `spacing`. Draws the target's held item and armor in a row.
- `tabgui`: `x`, `y`, `width`, `row_height`, `background`, `accent`, `gradient`, `auto_close`, `settings`, `text_color`, `active_color`, `selected_color`, `categories`. Builds a keyboard-driven category/module/settings menu from the live module list. Up/Down moves, Right/Enter opens, Left backs out, Enter toggles a module or changes an option. `categories` is an optional list of category names; the default is Client, Combat, Movement, Player and Visual. The `active_color` is used for enabled modules and `selected_color` for the focused row.

Placeholders in text and bar values: `{target_name}`, `{target_health}`, `{target_max_health}`, `{target_health_percent}`, `{target_absorption}`, `{target_health_change}`, `{target_armor}`, `{target_distance}`, plus the generic ones from text elements: `{fps}`, `{ping}`, `{name}`, `{health}`, `{maxhealth}`, `{session_playtime}`, `{session_kills}`, `{session_deaths}`, `{session_total}`, `{session_kdr}`, `{food}`, `{armor}`, `{x}`, `{y}`, `{z}`, `{xdp}`, `{ydp}`, `{zdp}`, `{bps}`, `{lasttarget}`, `{combo}`, `{yaw}`, `{pitch}`, `{moving}`, `{blocking}`, `{sneaking}`, `{sprinting}`, `{blocks}`, `{playtime}`, `{clicks}`, `{modules}` and `{time}`.

Examples are `examples/target-hud.json`, `examples/openadjust-target-hud.json`, `examples/openadjust-tabgui.json` and `examples/openadjust-session-info.json`. The OpenAdjust TargetHUD reproduces the 24 px head/name/items/health bar box; the TabGUI reproduces the category/module/settings columns with the dark 49 px panels, 8 px rows and accent selection bar; the Session Information example is built entirely from generic rect, text, head and bar parts with session placeholders.


