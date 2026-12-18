package org.codeberg.illusionclient.feature.module;

import org.codeberg.illusionclient.event.api.Listen;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.input.KeyPressEvent;
import org.codeberg.illusionclient.feature.module.api.Module;
import org.codeberg.illusionclient.feature.module.client.AntiBot;
import org.codeberg.illusionclient.feature.module.client.ClickGuiModule;
import org.codeberg.illusionclient.feature.module.client.KeybindMenuModule;
import org.codeberg.illusionclient.feature.module.client.GameDetector;
import org.codeberg.illusionclient.feature.module.client.ObsProof;
import org.codeberg.illusionclient.feature.module.client.PingFix;
import org.codeberg.illusionclient.feature.module.client.Tags;
import org.codeberg.illusionclient.feature.module.client.Teams;
import org.codeberg.illusionclient.feature.module.combat.AimAssist;
import org.codeberg.illusionclient.feature.module.combat.AutoArmor;
import org.codeberg.illusionclient.feature.module.combat.autoblock.AutoBlock;
import org.codeberg.illusionclient.feature.module.combat.AutoClicker;
import org.codeberg.illusionclient.feature.module.combat.AutoDodge;
import org.codeberg.illusionclient.feature.module.combat.AutoLava;
import org.codeberg.illusionclient.feature.module.combat.AutoProjectiles;
import org.codeberg.illusionclient.feature.module.combat.AutoWeapon;
import org.codeberg.illusionclient.feature.module.combat.Backtrack;
import org.codeberg.illusionclient.feature.module.combat.BowAimbot;
import org.codeberg.illusionclient.feature.module.combat.BowAimbot;
import org.codeberg.illusionclient.feature.module.combat.CombatJump;
import org.codeberg.illusionclient.feature.module.combat.criticals.Criticals;
import org.codeberg.illusionclient.feature.module.combat.hitselect.HitSelect;
import org.codeberg.illusionclient.feature.module.combat.KillAura;
import org.codeberg.illusionclient.feature.module.combat.KnockbackDelay;
import org.codeberg.illusionclient.feature.module.combat.KnockbackDisplace;
import org.codeberg.illusionclient.feature.module.combat.LagRange;
import org.codeberg.illusionclient.feature.module.combat.TickLag;
import org.codeberg.illusionclient.feature.module.combat.nohitdelay.NoHitDelay;
import org.codeberg.illusionclient.feature.module.combat.sprintreset.SprintReset;
import org.codeberg.illusionclient.feature.module.combat.timerrange.TimerRange;
import org.codeberg.illusionclient.feature.module.combat.velocity.Velocity;
import org.codeberg.illusionclient.feature.module.client.AttackDelay;
import org.codeberg.illusionclient.feature.module.client.Weapons;
import org.codeberg.illusionclient.feature.module.movement.fly.Fly;
import org.codeberg.illusionclient.feature.module.movement.InstantStop;
import org.codeberg.illusionclient.feature.module.movement.InventoryMove;
import org.codeberg.illusionclient.feature.module.movement.KeepSprint;
import org.codeberg.illusionclient.feature.module.movement.nojumpdelay.NoJumpDelay;
import org.codeberg.illusionclient.feature.module.movement.noslow.NoSlow;
import org.codeberg.illusionclient.feature.module.movement.NullMove;
import org.codeberg.illusionclient.feature.module.movement.speed.Speed;
import org.codeberg.illusionclient.feature.module.movement.Sprint;
import org.codeberg.illusionclient.feature.module.movement.Timer;
import org.codeberg.illusionclient.feature.module.player.AutoExtinguish;
import org.codeberg.illusionclient.feature.module.player.AutoHeal;
import org.codeberg.illusionclient.feature.module.player.AutoTool;
import org.codeberg.illusionclient.feature.module.player.bedaura.BedAura;
import org.codeberg.illusionclient.feature.module.player.BedWars;
import org.codeberg.illusionclient.feature.module.player.Blink;
import org.codeberg.illusionclient.feature.module.player.blockin.BlockIn;
import org.codeberg.illusionclient.feature.module.player.BridgeAssist;
import org.codeberg.illusionclient.feature.module.player.ChestAura;
import org.codeberg.illusionclient.feature.module.player.ChestStealer;
import org.codeberg.illusionclient.feature.module.player.Clutch;
import org.codeberg.illusionclient.feature.module.player.FastMine;
import org.codeberg.illusionclient.feature.module.player.fastplace.FastPlace;
import org.codeberg.illusionclient.feature.module.player.InventoryCleaner;
import org.codeberg.illusionclient.feature.module.player.LiquidSteal;
import org.codeberg.illusionclient.feature.module.player.nofall.NoFall;
import org.codeberg.illusionclient.feature.module.player.Refill;
import org.codeberg.illusionclient.feature.module.profiles.CreateProfile;
import org.codeberg.illusionclient.feature.module.profiles.GenerateProfile;
import org.codeberg.illusionclient.feature.module.visual.AntiDebuff;
import org.codeberg.illusionclient.feature.module.visual.AntiInvis;
import org.codeberg.illusionclient.feature.module.visual.bedesp.BedEsp;
import org.codeberg.illusionclient.feature.module.visual.Bedplates;
import org.codeberg.illusionclient.feature.module.visual.Chams;
import org.codeberg.illusionclient.feature.module.visual.containeresp.ContainerEsp;
import org.codeberg.illusionclient.feature.module.visual.esp.Esp;
import org.codeberg.illusionclient.feature.module.visual.Indicators;
import org.codeberg.illusionclient.feature.module.visual.itemesp.ItemEsp;
import org.codeberg.illusionclient.feature.module.visual.ModOverlay;
import org.codeberg.illusionclient.feature.module.visual.Nametags;
import org.codeberg.illusionclient.feature.module.visual.NoHurtCam;
import org.codeberg.illusionclient.feature.module.visual.Notifications;
import org.codeberg.illusionclient.feature.module.visual.Pointers;
import org.codeberg.illusionclient.feature.module.visual.TargetHud;
import org.codeberg.illusionclient.feature.module.visual.ViewClip;
import org.codeberg.illusionclient.util.SwapHook;

import java.util.Arrays;
import java.util.List;

public final class ModuleManager {
	public final List<Module> modules = builtIn();
	private final Reference2ObjectMap<Class<?>, Module> byType = new Reference2ObjectOpenHashMap<>();
	public int version;

	public ModuleManager() {
		if (SwapHook.SUPPORTED) modules.add(new ObsProof());
		for (Module module : modules) byType.put(module.getClass(), module);
		IllusionClient.BUS.subscribe(this);
	}

	public static List<Module> builtIn() {
		return new ObjectArrayList<>(Arrays.asList(
			new AntiBot(),
			new ClickGuiModule(),
			new KeybindMenuModule(),
			new GameDetector(),
			new PingFix(),
			new Tags(),
			new Teams(),
			new AimAssist(),
			new AutoArmor(),
			new AutoBlock(),
			new AutoClicker(),
			new AutoDodge(),
			new AutoLava(),
			new AutoProjectiles(),
			new AutoWeapon(),
			new Backtrack(),
			new BowAimbot(),
			new CombatJump(),
			new Criticals(),
			new HitSelect(),
			new KillAura(),
			new KnockbackDelay(),
			new KnockbackDisplace(),
			new LagRange(),
			new NoHitDelay(),
			new SprintReset(),
			new TickLag(),
			new TimerRange(),
			new Velocity(),
			new Weapons(),
			new AttackDelay(),
			new Fly(),
			new InstantStop(),
			new InventoryMove(),
			new KeepSprint(),
			new NoJumpDelay(),
			new NoSlow(),
			new NullMove(),
			new Speed(),
			new Sprint(),
			new Timer(),
			new AutoExtinguish(),
			new AutoHeal(),
			new AutoTool(),
			new BedAura(),
			new BedWars(),
			new Blink(),
			new BlockIn(),
			new BridgeAssist(),
			new ChestAura(),
			new ChestStealer(),
			new Clutch(),
			new FastMine(),
			new FastPlace(),
			new InventoryCleaner(),
			new LiquidSteal(),
			new NoFall(),
			new Refill(),
			new AntiDebuff(),
			new AntiInvis(),
			new BedEsp(),
			new Bedplates(),
			new Chams(),
			new ContainerEsp(),
			new Esp(),
			new Indicators(),
			new ItemEsp(),
			new ModOverlay(),
			new Nametags(),
			new NoHurtCam(),
			new Pointers(),
			new TargetHud(),
			new ViewClip(),
			new CreateProfile(),
			new GenerateProfile(),
			new Notifications()
		));
	}

	public <T extends Module> T get(Class<T> type) {
		Module module = byType.get(type);
		if (module == null) throw new IllegalArgumentException("Unregistered module " + type.getName());
		return type.cast(module);
	}

	public void register(Module module) {
		if (byType.containsKey(module.getClass())) return;

		modules.add(module);
		byType.put(module.getClass(), module);
		version++;
	}

	@Listen
	public void onKeyPress(KeyPressEvent event) {
		if (event.key() == 0) return;

		if (Minecraft.getInstance().screen != null && event.down()) return;

		for (Module module : List.copyOf(modules)) {
			if (module.hudOnly || module.getBind() != event.key()) continue;

			if (module.isHold()) {
				if (module.isEnabled() != event.down()) module.toggle();
			} else if (event.down()) {
				module.toggle();
			}
		}
	}
}
