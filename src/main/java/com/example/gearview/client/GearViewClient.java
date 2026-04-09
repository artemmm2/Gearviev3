package com.example.gearview.client;

import com.mojang.brigadier.CommandDispatcher; // ДОБАВЛЕНО
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.command.CommandSource;

import java.util.ArrayList;
import java.util.List;

public class GearViewClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        System.out.println("[GEARVIEW] CLIENT STARTING...");

        // Инициализируем обработчик клавиш и кэша
        GearKeyHandler.register();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            // Команды просмотра
            registerCommand(dispatcher, "inv");
            registerCommand(dispatcher, "piska");

            // Команда очистки конкретного игрока
            dispatcher.register(ClientCommandManager.literal("invci")
                    .then(ClientCommandManager.argument("target", StringArgumentType.string())
                            .suggests((context, builder) -> {
                                return CommandSource.suggestMatching(GearKeyHandler.cachedItems.keySet(), builder);
                            })
                            .executes(context -> {
                                MinecraftClient client = MinecraftClient.getInstance();
                                String targetName = StringArgumentType.getString(context, "target");

                                // Используем планировщик клиента для потокобезопасности
                                client.execute(() -> {
                                    if (client.player == null) return;

                                    String keyToRemove = null;
                                    for (String key : GearKeyHandler.cachedItems.keySet()) {
                                        if (key.equalsIgnoreCase(targetName)) {
                                            keyToRemove = key;
                                            break;
                                        }
                                    }

                                    if (keyToRemove != null) {
                                        GearKeyHandler.cachedItems.remove(keyToRemove);
                                        client.player.sendMessage(Text.literal("§a[GearView] Игрок " + keyToRemove + " удален из базы."), false);
                                    } else {
                                        client.player.sendMessage(Text.literal("§e[GearView] Игрок " + targetName + " не найден в кэше."), false);
                                    }
                                });
                                return 1;
                            })
                    )
            );

            // Команда полной очистки всей базы
            dispatcher.register(ClientCommandManager.literal("invallcl")
                    .executes(context -> {
                        MinecraftClient client = MinecraftClient.getInstance();
                        int count = GearKeyHandler.cachedItems.size();
                        GearKeyHandler.cachedItems.clear();

                        // Отправляем фидбек через source
                        context.getSource().sendFeedback(Text.literal("§a[GearView] База полностью очищена! Удалено записей: " + count));
                        return 1;
                    })
            );
        });
    }

    private void registerCommand(CommandDispatcher<FabricClientCommandSource> dispatcher, String label) {
        dispatcher.register(ClientCommandManager.literal(label)
                .then(ClientCommandManager.argument("target", StringArgumentType.string())
                        .suggests((context, builder) -> {
                            List<String> candidates = new ArrayList<>();
                            MinecraftClient client = MinecraftClient.getInstance();

                            // Подсказки из таба (игроки рядом)
                            if (client.getNetworkHandler() != null) {
                                for (PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
                                    candidates.add(entry.getProfile().getName());
                                }
                            }
                            // Подсказки из истории (кто был просканирован)
                            candidates.addAll(GearKeyHandler.cachedItems.keySet());

                            return CommandSource.suggestMatching(candidates, builder);
                        })
                        .executes(context -> {
                            String targetName = StringArgumentType.getString(context, "target");

                            // ФИКС: Обязательно через execute, иначе GUI может не открыться из потока сетевых команд
                            MinecraftClient.getInstance().execute(() -> {
                                executeOpenLogic(targetName);
                            });

                            return 1;
                        })));
    }

    private void executeOpenLogic(String targetName) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) return;

        // 1. Сначала ищем в кэше (это позволяет смотреть "оффлайн" данные)
        for (String key : GearKeyHandler.cachedItems.keySet()) {
            if (key.equalsIgnoreCase(targetName)) {
                GearScreenFactory.open(key, new ArrayList<>(GearKeyHandler.cachedItems.get(key)));
                return;
            }
        }

        // 2. Если в кэше нет, ищем живого игрока в мире вокруг
        for (PlayerEntity p : client.world.getPlayers()) {
            if (p.getName().getString().equalsIgnoreCase(targetName)) {
                // Вызываем метод открытия из твоего KeyHandler
                GearKeyHandler.openUI(p);
                return;
            }
        }

        client.player.sendMessage(Text.literal("§c[GearView] Игрок '" + targetName + "' не найден ни в мире, ни в кэше."), false);
    }
}