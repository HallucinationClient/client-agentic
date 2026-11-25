# Unreleased - 2026-??-??

- Added Auto Block, Lag Range, Combat Jump, Hit Select, Sprint Reset, Kill Aura, Criticals, Knockback Delay, Knockback Displace, Auto Projectiles, Auto Lava, Auto Dodge, Instant Stop, Tick Lag, Ping Fix and Attack Delay modules. Ping Fix replaces Backtrack's Ping Fix option.
- Added Blink, Timer, No Slow, Fast Mine, Speed, Clutch, Block In and Bed Aura modules.
- Added Auto Armor, Inventory Cleaner, Chest Stealer, Refill, Auto Heal, Auto Extinguish, Liquid Steal and Bed Wars modules.
- Added Chams, Item ESP, Name Tags, Indicators, Pointers, Target HUD, Notifications and No Hurt Cam modules.
- Added config profiles and Tags. Tag players with `.tag <player> <tags>` or middle-click.
- Modules that rotate can now rotate silently and show their aim point.
- Modules that switch slots share Silent, Swap back and Swap back time options. Auto Tool's Switch back and Block In's Swap back moved there.
- Target HUD has an Expire time setting, and Kill Aura and Aim Assist targets now expire too.
- ESP can give players with a chosen tag their own box color.
- Bridge Assist no longer sneaks twice for one block while you strafe or drift off the diagonal.
- Aim Assist's Regular and Linear modes are now one Smooth mode with an Acceleration slider.
- Added an Outline option to ESP's 3D mode.
- Inventory Move has Sneak and Sneak Alternating modes, which sneak while the inventory is open.
- Auto Tool picks tools by real break time, counting Efficiency and Haste, and no longer swaps to a tool that breaks the block no sooner. Swap on Equal Speed brings the old behavior back.
- Added multi-select settings, used by Weapons' Items and Enchantments, and collapsible setting sections.
- ClickGUI opens on any screen, and its search matches aliases and fuzzy input.
- Added an Open button for the config folder.
- ClickGui and Mod Overlay can change name casing, replacing Mod Overlay's Lowercase option.
- Auto Clicker can play back recorded click profiles, and Chest Stealer can record looting and show its click path.
- Rewrote Bridge Assist and added Skip Sneak, Yaw Correction and bridge recording.
- Fast Place has a Bed Defense Guard option, and its Smart mode falls back to Regular while bridging.
- Backtrack can show the target's real position, and its ghost no longer disappears before the target catches up.
- AxolotlClient's Freelook now works on every server.
- Fixed Fast Place and No Jump Delay not registering while the key was already held.
- Fixed module card and header text not being centered vertically.
- The click GUI fades in and out, and hover, toggle, switch, page and sidebar changes animate.
- The Panel's module list scrolls smoothly and has a scroll bar you can drag.
- The Frames style is deprecated and will be removed in a future release.
- Menu rendering moved into the separate `ui` library.

# v0.3.0 - 2026-10-21

- Redesigned the click GUI and added a panel style.
- Added a button to the ClickGui module that resets the menu's positions.
- Click GUI frames no longer overlap: a dropped frame moves to the nearest free spot, and frames move out of the way when another one grows.
- Keybinds can now use mouse buttons, and modules can be set to only stay on while their key is held.
- Added Timer Range, which skips ahead toward your target when it would put you in reach.
- Added Auto Tool.
- Added Bed Plates.
- Added Chest ESP, a 3D mode for ESP, and an option to color ESP by team.
- Added Pre-Sneak and Strafe Align to Bridge Assist.
- Bridge Assist's sneaking and alignment are more reliable and no longer overshoot.
- Null Move and Bridge Assist now press and release the movement and sneak keys, so they show up on keystrokes overlays.
- Avoid Double-Sneaking now only places near block corners while sneaking diagonally backwards.
- Aim Assist is more human-like: it stays on the hovered target, holds steady when idle, and can be resisted by moving your mouse against it.
- Auto Clicker now randomizes press and release timing separately.
- Fixed a crash when Backtrack released a packet the game couldn't handle.
- Added a mod icon and updated the accent color.
- The dialog shown when Illusion is opened directly now links to Discord instead of Codeberg.

# v0.2.1 - 2026-10-16

- Added a documentation page listing every module and option.
- Auto Clicker's CPS now varies on a bell curve, so it stays near the set value more often and makes fewer big jumps.
- Illusion now requires Java 25.

# v0.2.0 - 2026-10-15

- Added Anti Debuff, which hides the negative visual effects.
- Added Backtrack, which lags other players as they move out of range.
- Added a Smart mode to No Jump Delay, which times jumps right before slabs and stairs so you step up them with the jump boost.
- Added a Stop When Resisting option to Aim Assist, which drops the target when you pull your mouse away from it.
- Added descriptions to all modules and options
- Module descriptions now show as a tooltip when you hover the module, instead of taking up a row in its settings.
- Made Freelook always work on multiplayer.
- Aim Assist's Mouse Pressed check now keeps aiming between clicks instead of cutting out each time the button is released.
- Fixed Auto Clicker not following Weapons module
- Fixed Aim Assist randomization getting cut off at the edge of the hitbox when multipoint is high.
- Fixed Aim Assist randomization changing speed with frame rate.

# v0.1.0 - 2026-10-10
Over a year in the making...

- Added Aim Assist module
- Added Auto Clicker module
- Added No Hit Delay module
- Added Weapons module
- Added Sprint module
- Added Null Move module
- Added No Jump Delay module
- Added Bridge Assist module
- Added Fast Place module
- Added ESP module
- Added Mod Overlay module
- Added ClickGui module
- Added Teams module
- Added Anti Bot module
