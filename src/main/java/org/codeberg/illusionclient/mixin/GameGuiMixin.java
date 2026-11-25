package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GameGui;
import net.minecraft.client.render.Window;
import net.minecraft.item.ItemStack;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.render.Render2DEvent;
import org.codeberg.illusionclient.feature.module.api.SlotSelector;
import org.codeberg.illusionclient.feature.ui.ClickGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameGui.class)
public class GameGuiMixin {
	@Unique
	private Window illusion$window;

	@Inject(
		method = "render",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/render/platform/GlStateManager;enableBlend()V",
			shift = At.Shift.AFTER,
			ordinal = 0
		)
	)
	private void illusion$render2DPre(float tickDelta, CallbackInfo ci, @Local Window window) {
		illusion$window = window;
		IllusionClient.BUS.publish(Render2DEvent.Pre.of(window));
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void illusion$render2DPost(float tickDelta, CallbackInfo ci) {
		IllusionClient.BUS.publish(Render2DEvent.Post.of(illusion$window));
		if (Minecraft.getInstance().screen == null) ClickGui.render(tickDelta);
	}

	@ModifyExpressionValue(
		method = "renderHotbar",
		at = @At(value = "FIELD", target = "Lnet/minecraft/entity/living/player/PlayerInventory;selectedSlot:I")
	)
	private int illusion$silentHotbarSlot(int slot) {
		return SlotSelector.shownSlot(slot);
	}

	@ModifyExpressionValue(
		method = "tick",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/player/PlayerInventory;getSelectedItem()Lnet/minecraft/item/ItemStack;")
	)
	private ItemStack illusion$silentTooltipItem(ItemStack stack) {
		return SlotSelector.shownItem(stack);
	}
}
