package com.erudit.server;

import com.erudit.protocol.Message;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.io.*;
import java.net.Socket;

public class ClientHandler {
    private final Socket socket;
    private final int playerId;
    private PrintWriter out;
    private BufferedReader in;
    private String playerName;
    private volatile boolean connected = true;
    private String currentRoomId;
    private GameServer gameServer;

    public ClientHandler(Socket socket, int playerId, GameServer gameServer) {
        this.socket = socket;
        this.playerId = playerId;
        this.gameServer = gameServer;
        this.playerName = "Игрок " + playerId;
    }

    public void start() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            new Thread(this::run).start();
        } catch (IOException e) {
            disconnect();
        }
    }

    private void run() {
        try {
            sendMessage(createMessage(Message.Type.CHAT, "Добро пожаловать в Эрудит! Вы игрок #" + playerId));

            String jsonMessage;
            while ((jsonMessage = in.readLine()) != null && connected) {
                try {
                    Message message = Message.fromJson(jsonMessage);
                    System.out.println(" [" + playerName + "]: " + message.getType());

                    gameServer.handleMessage(this, message);

                } catch (Exception e) {
                    System.err.println(" Ошибка обработки сообщения: " + e.getMessage());
                    sendMessage(createErrorMessage("Ошибка обработки сообщения"));
                }
            }

        } catch (IOException e) {
            System.out.println(" Игрок " + playerId + " отключился: " + e.getMessage());
        } finally {
            disconnect();
        }
    }

    public String getPlayerName() {
        return playerName;
    }

    public int getPlayerId() {
        return playerId;
    }

    public String getCurrentRoomId() {
        return currentRoomId;
    }

    public void setCurrentRoomId(String roomId) {
        this.currentRoomId = roomId;
    }

    public void setPlayerName(String playerName) {
        this.playerName = playerName;
    }

    public void sendMessage(Message message) {
        try {
            if (out != null && connected) {
                String json = message.toJson();
                out.println(json);
                System.out.println(" Отправлено игроку " + playerId + ": " + message.getType());
            }
        } catch (JsonProcessingException e) {
            System.err.println(" Ошибка сериализации сообщения: " + e.getMessage());
        } catch (Exception e) {
            System.err.println(" Ошибка отправки сообщения: " + e.getMessage());
        }
    }

    public Message createMessage(Message.Type type, Object data) {
        try {
            return new Message(type, data);
        } catch (JsonProcessingException e) {
            System.err.println(" Ошибка создания сообщения типа " + type + ": " + e.getMessage());
            String errorJson = "{\"message\":\"Ошибка формирования сообщения\"}";
            return new Message(Message.Type.ERROR, errorJson);
        }
    }

    private Message createMessage(Message.Type type) {
        return new Message(type);
    }

    private Message createErrorMessage(String message) {
        String errorJson = "{\"message\":\"" + escapeJson(message) + "\"}";
        return new Message(Message.Type.ERROR, errorJson);
    }

    private String escapeJson(String input) {
        if (input == null) return "";
        return input.replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    public void disconnect() {
        connected = false;
        try {
            if (out != null) {
                out.close();
            }
            if (in != null) {
                in.close();
            }
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            System.err.println("Ошибка при закрытии ресурсов: " + e.getMessage());
        }

        if (gameServer != null) {
            gameServer.removePlayer(this);
        }
    }

    public boolean isConnected() {
        return connected && socket != null && !socket.isClosed();
    }
}