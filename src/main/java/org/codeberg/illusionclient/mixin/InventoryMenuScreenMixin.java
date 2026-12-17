package org.codeberg.illusionclient.mixin;

import net.minecraft.client.gui.screen.game.inventory.InventoryMenuScreen;
import org.codeberg.illusionclient.util.inventory.InventoryHider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryMenuScreen.class)
public class InventoryMenuScreenMixin {
	@Inject(method = "render(IIF)V", at = @At("HEAD"), cancellable = true)
	private void illusion$hideInventory(int mouseX, int mouseY, float tickDelta, CallbackInfo ci) {
		if (InventoryHider.hidden()) ci.cancel();
	}
}
