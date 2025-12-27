package com.erudit;

import com.erudit.server.GameServer;

public class ServerMain {
    public static void main(String[] args) {
        int port = 8888;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Неверный формат порта. Используется порт по умолчанию: 8888");
            }
        }
        GameServer server = new GameServer();
        try {
            server.start(port);

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                System.out.println("\n Получен сигнал завершения...");
                server.stop();
            }));

        } catch (Exception e) {
            System.err.println("Ошибка запуска сервера: " + e.getMessage());
            e.printStackTrace();
        }
    }
}