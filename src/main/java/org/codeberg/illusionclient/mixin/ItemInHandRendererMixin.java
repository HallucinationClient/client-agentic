package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.render.ItemInHandRenderer;
import net.minecraft.item.ItemStack;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {
	@ModifyExpressionValue(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/player/PlayerInventory;getSelectedItem()Lnet/minecraft/item/ItemStack;")
	)
	private ItemStack illusion$silentItem(ItemStack stack) {
		return SlotSelector.shownItem(stack);
	}

	@ModifyExpressionValue(
		method = "tick",
		at = @At(value = "FIELD", target = "Lnet/minecraft/entity/living/player/PlayerInventory;selectedSlot:I")
	)
	private int illusion$silentSlot(int slot) {
		return SlotSelector.shownSlot(slot);
	}
}
