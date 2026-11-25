package org.codeberg.illusionclient.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface MinecraftAccessor {
	@Accessor("useKeyCooldown")
	int illusion$useKeyCooldown();

	@Invoker("doAttack")
	void illusion$doAttack();
}
