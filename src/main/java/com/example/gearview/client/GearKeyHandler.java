package com.example.gearview.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class GearKeyHandler {
    private static KeyBinding key;

    // Глобальное хранилище для доступа из команды /cinv
    public static final Map<String, List<ItemStack>> cachedItems = new HashMap<>();

    public static void register() {
        key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.gearview.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_G,
                "category.gearview"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player == null || client.world == null) return;

            // Сбор данных об игроках вокруг
            for (PlayerEntity p : client.world.getPlayers()) {
                if (p != client.player) {
                    updateCache(p);
                }
            }

            // Обработка нажатия G
            while (key.wasPressed()) {
                if (client.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof PlayerEntity target) {
                    openUI(target);
                }
            }
        });
    }

    private static void updateCache(PlayerEntity p) {
        String name = p.getName().getString();
        List<ItemStack> history = cachedItems.computeIfAbsent(name, k -> new ArrayList<>());

        // Сканируем всё, что на виду: броня, хотбар и руки
        List<ItemStack> currentVisible = new ArrayList<>();

        // Броня
        p.getInventory().armor.forEach(stack -> { if(!stack.isEmpty()) currentVisible.add(stack.copy()); });

        // Хотбар (все 9 слотов)
        for (int i = 0; i < 9; i++) {
            ItemStack stack = p.getInventory().getStack(i);
            if (!stack.isEmpty()) currentVisible.add(stack.copy());
        }

        // Руки (на всякий случай, если сервер шлет их отдельно)
        if (!p.getMainHandStack().isEmpty()) currentVisible.add(p.getMainHandStack().copy());
        if (!p.getOffHandStack().isEmpty()) currentVisible.add(p.getOffHandStack().copy());

        for (ItemStack stack : currentVisible) {
            // Проверка уникальности по NBT и ID
            boolean exists = history.stream().anyMatch(s -> ItemStack.areEqual(s, stack));
            if (!exists) {
                if (history.size() >= 54) history.remove(0); // FIFO
                history.add(stack);
            }
        }
    }

    public static void openUI(PlayerEntity target) {
        String name = target.getName().getString();
        List<ItemStack> history = new ArrayList<>(cachedItems.getOrDefault(name, new ArrayList<>()));

        // Создаем сетку 9x6 (54 слота)
        List<ItemStack> display = new ArrayList<>(Collections.nCopies(54, ItemStack.EMPTY));

        // --- 1 СТРОКА: БРОНЯ И РУКИ ---
        display.set(0, target.getInventory().armor.get(3).copy()); // Шлем
        display.set(1, target.getInventory().armor.get(2).copy()); // Нагрудник
        display.set(2, target.getInventory().armor.get(1).copy()); // Поножи
        display.set(3, target.getInventory().armor.get(0).copy()); // Ботинки

        display.set(5, target.getMainHandStack().copy()); // Основная рука
        display.set(6, target.getOffHandStack().copy());  // Левая рука

        // --- 2 СТРОКА: ХОТБАР (9-17) ---
        for (int i = 0; i < 9; i++) {
            display.set(9 + i, target.getInventory().getStack(i).copy());
        }

        // --- ОСТАЛЬНОЕ: ИСТОРИЯ (18-53) ---
        int slotIndex = 18;
        for (ItemStack histStack : history) {
            if (slotIndex >= 54) break;

            // Проверяем, не дублируется ли предмет с уже показанными (0-17)
            boolean alreadyShown = false;
            for (int i = 0; i < 18; i++) {
                if (ItemStack.areEqual(display.get(i), histStack)) {
                    alreadyShown = true;
                    break;
                }
            }

            if (!alreadyShown) {
                display.set(slotIndex++, histStack.copy());
            }
        }

        GearScreenFactory.open(name, display);
    }
}