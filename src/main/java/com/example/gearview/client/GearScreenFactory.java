package com.example.gearview.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.network.packet.c2s.play.CreativeInventoryActionC2SPacket;
import java.util.List;

public class GearScreenFactory {

    public static void open(String targetName, List<ItemStack> items) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        // Создаем инвентарь на 54 слота (9x6)
        SimpleInventory spyInventory = new SimpleInventory(54);
        for (int i = 0; i < Math.min(items.size(), 54); i++) {
            spyInventory.setStack(i, items.get(i).copy());
        }

        client.execute(() -> {
            client.setScreen(new SpyScreen(spyInventory, client.player.getInventory(), Text.literal("Gear: " + targetName)));
        });
    }

    private static class SpyScreen extends GenericContainerScreen {
        public SpyScreen(SimpleInventory inventory, PlayerInventory playerInventory, Text title) {
            super(new GenericContainerScreenHandler(ScreenHandlerType.GENERIC_9X6, 0, playerInventory, inventory, 6), playerInventory, title);
        }

        @Override
        protected void onMouseClick(Slot slot, int slotId, int button, SlotActionType actionType) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.getNetworkHandler() == null) return;

            // Игнорируем клики вне окна
            if (slotId == -999 || slot == null) return;

            // 1. ВЗАИМОДЕЙСТВИЕ С ЧУЖИМ ИНВЕНТАРЕМ (Верхние 54 слота)
            if (slotId >= 0 && slotId < 54) {
                if (client.player.isCreative()) {
                    ItemStack stackToCopy = slot.getStack().copy();
                    // Просто копируем в виртуальную руку (серверу пакеты не шлем)
                    this.handler.setCursorStack(stackToCopy);
                }
                return;
            }

            // 2. ВЗАИМОДЕЙСТВИЕ СО СВОИМ ИНВЕНТАРЕМ (Слоты 54-89)
            if (slotId >= 54) {
                if (client.player.isCreative()) {
                    int serverSlot = convertToSystemSlot(slotId);
                    if (serverSlot != -1) {
                        ItemStack stackOnCursor = this.handler.getCursorStack().copy();
                        ItemStack stackInSlot = slot.getStack().copy();

                        // МЕНЯЕМ МЕСТАМИ (Локально на клиенте)
                        slot.setStack(stackOnCursor);
                        this.handler.setCursorStack(stackInSlot);

                        // Уведомляем сервер ТОЛЬКО о содержимом реального слота
                        client.getNetworkHandler().sendPacket(
                                new CreativeInventoryActionC2SPacket(serverSlot, stackOnCursor)
                        );

                        // Если рука стала пустой, гасим курсор на сервере, чтобы не было дропа
                        if (stackInSlot.isEmpty()) {
                            client.getNetworkHandler().sendPacket(
                                    new CreativeInventoryActionC2SPacket(-1, ItemStack.EMPTY)
                            );
                        }
                    }
                }
                // super.onMouseClick НЕ вызываем, чтобы не дублировать пакеты
                return;
            }
        }

        @Override
        public void close() {
            // Очищаем курсор ЛОКАЛЬНО перед закрытием (чтобы предмет из мода не дропнулся)
            if (this.handler != null) {
                this.handler.setCursorStack(ItemStack.EMPTY);
            }

            // Принудительно гасим курсор на сервере, чтобы избежать "фантомного" дропа
            if (MinecraftClient.getInstance().getNetworkHandler() != null) {
                MinecraftClient.getInstance().getNetworkHandler().sendPacket(
                        new CreativeInventoryActionC2SPacket(-1, ItemStack.EMPTY)
                );
            }
            super.close();
        }

        private int convertToSystemSlot(int windowSlot) {
            // Инвентарь (9-35)
            if (windowSlot >= 54 && windowSlot <= 80) return (windowSlot - 54) + 9;
            // Хотбар (0-8)
            if (windowSlot >= 81 && windowSlot <= 89) return (windowSlot - 81);
            return -1;
        }
    }
}