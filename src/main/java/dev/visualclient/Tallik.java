package dev.visualclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

import java.util.List;

/**
 * AutoTotem. Кладёт тотем во вторую руку.
 * HP: когда здоровье (с поглощением) не выше порога.
 * Always: тотем в руке постоянно.
 * Smart: порог HP плюс предсказание урона: падение, кристаллы и TNT рядом, огонь.
 * Ищет сначала в хотбаре, потом по всему инвентарю. После срабатывания тотема сразу берёт следующий.
 */
public final class Tallik {
    private static int cooldown;

    public static void tick(MinecraftClient mc) {
        if (cooldown > 0) cooldown--;
        if (!Module.TALLIK.enabled || mc.player == null || mc.world == null
                || mc.interactionManager == null || cooldown > 0) return;
        ClientPlayerEntity p = mc.player;
        if (!p.isAlive() || p.isSpectator()) return;
        if (p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        // Пока открыт сундук или другой контейнер, клики по инвентарю игрока сервер отклонит.
        if (p.currentScreenHandler != p.playerScreenHandler) return;
        if (!needTotem(mc, p)) return;

        int slot = findTotem(p);
        if (slot < 0) return;
        mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slot, 40, SlotActionType.SWAP, p);
        cooldown = 2;
    }

    private static boolean needTotem(MinecraftClient mc, ClientPlayerEntity p) {
        float hp = p.getHealth() + p.getAbsorptionAmount();
        return switch (Config.tallikMode) {
            case 1 -> true;
            case 2 -> hp <= Config.tallikHealth || predictedDamage(mc, p) >= hp - 1f;
            default -> hp <= Config.tallikHealth;
        };
    }

    /** Грубая оценка входящего урона за ближайшие тики. */
    private static float predictedDamage(MinecraftClient mc, ClientPlayerEntity p) {
        float dmg = 0f;
        float hp = p.getHealth() + p.getAbsorptionAmount();
        if (!p.isOnGround() && !p.isTouchingWater() && !p.isClimbing() && p.fallDistance > 3.0) {
            dmg = Math.max(dmg, (float) (p.fallDistance - 3.0));
        }
        List<Entity> boom = mc.world.getOtherEntities(p, p.getBoundingBox().expand(7.0),
                e -> e.getType() == EntityType.END_CRYSTAL || e.getType() == EntityType.TNT);
        if (!boom.isEmpty()) dmg = Math.max(dmg, 12f);
        if (p.isOnFire() && hp <= 10f) dmg = Math.max(dmg, hp);
        return dmg;
    }

    /** Номер слота в playerScreenHandler: хотбар 36-44, остальной инвентарь 9-35. */
    private static int findTotem(ClientPlayerEntity p) {
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return 36 + i;
        }
        for (int i = 9; i < 36; i++) {
            if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }
}
