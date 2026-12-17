package org.codeberg.illusionclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.entity.living.LivingEntity;
import org.codeberg.illusionclient.IllusionClient;
import org.codeberg.illusionclient.event.player.JumpDelayEvent;
import org.codeberg.illusionclient.event.player.JumpEvent;
import org.codeberg.illusionclient.event.player.JumpYawEvent;
import org.codeberg.illusionclient.event.player.MoveEvent;
import org.codeberg.illusionclient.util.PlayerUtils;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
	@ModifyExpressionValue(method = "mobTick", at = @At(value = "CONSTANT", args = "intValue=10"))
	private int illusion$jumpDelay(int ticks) {
		if (!PlayerUtils.isLocalPlayer(this)) return ticks;

		JumpDelayEvent event = JumpDelayEvent.of(ticks);
		IllusionClient.BUS.publish(event);
		return event.ticks;
	}

	@ModifyExpressionValue(method = "mobTick", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/living/LivingEntity;onGround:Z", opcode = Opcodes.GETFIELD))
	private boolean illusion$jump(boolean onGround) {
		if (!onGround || !PlayerUtils.isLocalPlayer(this)) return onGround;

		JumpEvent event = JumpEvent.of();
		IllusionClient.BUS.publish(event);
		return !event.cancelled;
	}

	@ModifyExpressionValue(method = "jump",at = @At(value = "FIELD", target = "Lnet/minecraft/entity/living/LivingEntity;yaw:F", opcode = Opcodes.GETFIELD))
	private float illusion$jumpYaw(float yaw) {
		if (!PlayerUtils.isLocalPlayer(this)) return yaw;

		JumpYawEvent event = JumpYawEvent.of(yaw);
		IllusionClient.BUS.publish(event);
		return event.yaw;
	}

	@WrapOperation(method = "moveRelative(FF)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/living/LivingEntity;move(DDD)V"))
	private void illusion$move(LivingEntity entity, double x, double y, double z, Operation<Void> original) {
		if (!PlayerUtils.isLocalPlayer(entity)) {
			original.call(entity, x, y, z);
			return;
		}

		MoveEvent event = MoveEvent.of(x, y, z);
		IllusionClient.BUS.publish(event);
		original.call(entity, event.x, event.y, event.z);
	}
}
