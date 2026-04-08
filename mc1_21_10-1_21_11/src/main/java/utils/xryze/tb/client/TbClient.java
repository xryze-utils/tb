package utils.xryze.tb.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWKeyCallbackI;

public class TbClient implements ClientModInitializer {
    public static boolean isEnabled = false;

    private GLFWKeyCallbackI previousKeyCallback;

    @Override
    public void onInitializeClient() {
        WorldRenderEvents.AFTER_ENTITIES.register(this::onRenderFrame);

        ClientLifecycleEvents.CLIENT_STARTED.register(client -> setupGlfwKeyListener());
    }

    private void setupGlfwKeyListener() {
        long windowHandle = MinecraftClient.getInstance().getWindow().getHandle();

        previousKeyCallback = GLFW.glfwSetKeyCallback(windowHandle, (window, key, scancode, action, mods) -> {
            if (previousKeyCallback != null) {
                previousKeyCallback.invoke(window, key, scancode, action, mods);
            }

            if (key == GLFW.GLFW_KEY_R && action == GLFW.GLFW_PRESS) {
                handleToggle();
            }
        });
    }

    private void handleToggle() {
        MinecraftClient client = MinecraftClient.getInstance();

        if (client.currentScreen != null) return;

        isEnabled = !isEnabled;

//        if (client.player != null) {
//            Text message = isEnabled
//                    ? Text.literal("enabled").formatted(Formatting.GREEN)
//                    : Text.literal("disabled").formatted(Formatting.RED);
//
//            client.player.sendMessage(message, false);
//        }
    }

    private void onRenderFrame(WorldRenderContext context) {
        if (!isEnabled) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.interactionManager == null || client.currentScreen != null) {
            return;
        }

        PlayerEntity player = client.player;

        HitResult hitResult = client.crosshairTarget;
        if (!(hitResult instanceof EntityHitResult entityHitResult)) return;

        Entity entity = entityHitResult.getEntity();
        if (!(entity instanceof PlayerEntity target) || target == player || !target.isAlive()) {
            return;
        }

        if (target.isBlocking()) {
            Vec3d directionToAttacker = player.getEyePos().subtract(target.getEyePos()).normalize();
            Vec3d targetLookDirection = target.getRotationVector().normalize();

            double dotProduct = directionToAttacker.dotProduct(targetLookDirection);

            if (dotProduct > -0.15) {
                return;
            }
        }

        if (player.isUsingItem() && player.getActiveHand() == Hand.OFF_HAND) {
            return;
        }

        if (player.squaredDistanceTo(target) > 12.25) {
            return;
        }

        if (target.hasStatusEffect(StatusEffects.INVISIBILITY) &&
                target.getEquippedStack(EquipmentSlot.HEAD).isEmpty() &&
                target.getEquippedStack(EquipmentSlot.CHEST).isEmpty() &&
                target.getEquippedStack(EquipmentSlot.LEGS).isEmpty() &&
                target.getEquippedStack(EquipmentSlot.FEET).isEmpty()) {
            return;
        }

        ItemStack mainHand = player.getMainHandStack();
        if (!(mainHand.isIn(ItemTags.SWORDS) || mainHand.isIn(ItemTags.AXES))) {
            return;
        }

        boolean isElytraFlying = player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)
                && player.getPose() == EntityPose.GLIDING;

        boolean skipFallingCheck = player.isTouchingWater()
                || player.isInLava()
                || player.isClimbing()
                || player.isFlyingVehicle()
                || isElytraFlying;

        boolean isFalling = player.getVelocity().y < 0;

        if (!skipFallingCheck &&
                (player.isOnGround()
                        || !isFalling
                        || player.fallDistance <= 0.0f)) {
            return;
        }

        float cooldown = player.getAttackCooldownProgress(0.0f);
        if (cooldown < 0.875f) {
            return;
        }

        client.interactionManager.attackEntity(player, target);
        player.swingHand(Hand.MAIN_HAND);
    }
}