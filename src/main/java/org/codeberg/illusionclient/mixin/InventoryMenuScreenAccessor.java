package org.codeberg.illusionclient.mixin;

import net.minecraft.client.gui.screen.game.inventory.InventoryMenuScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(InventoryMenuScreen.class)
public interface InventoryMenuScreenAccessor {
	@Accessor("x")
	int illusion$x();

	@Accessor("y")
	int illusion$y();
}
