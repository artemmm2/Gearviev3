package com.example.gearview.client;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import java.util.*;

public class GearDataCollector {
    // Храним историю для каждого игрока по его UUID
    private static final Map<UUID, List<ItemStack>> historyMap = new HashMap<>();
    private static final Map<UUID, ItemStack> lastSeenHand = new HashMap<>();

    public static void tick(PlayerEntity target) {
        if (target == null) return;

        UUID uuid = target.getUuid();
        ItemStack currentHand = target.getMainHandStack().copy();
        ItemStack last = lastSeenHand.getOrDefault(uuid, ItemStack.EMPTY);

        // Если предмет в руке изменился — записываем в историю
        if (!ItemStack.areEqual(currentHand, last) && !currentHand.isEmpty()) {
            List<ItemStack> history = historyMap.computeIfAbsent(uuid, k -> new ArrayList<>());

            // Добавляем старый предмет в лог, если его там нет
            if (!last.isEmpty()) {
                history.add(0, last.copy());
                if (history.size() > 36) history.remove(36); // Лимит 4 ряда
            }

            lastSeenHand.put(uuid, currentHand.copy());
        }
    }

    public static List<ItemStack> getHistory(UUID uuid) {
        return historyMap.getOrDefault(uuid, new ArrayList<>());
    }
}