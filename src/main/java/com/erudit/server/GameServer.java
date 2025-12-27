package com.erudit.server;

import com.erudit.protocol.Message;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;

public class GameServer {
    private ServerSocket serverSocket;
    private final List<ClientHandler> clients = Collections.synchronizedList(new ArrayList<>());
    private int playerCounter = 0;
    private final LobbyManager lobbyManager;

    public GameServer() {
        this.lobbyManager = new LobbyManager();
    }

    public void start(int port) throws IOException {
        if (serverSocket == null || serverSocket.isClosed()) {
            this.serverSocket = new ServerSocket(port);
        }

        System.out.println(" Сервер Эрудит запущен на порту " + port);
        System.out.println(" Ожидание подключений...");

        while (!serverSocket.isClosed()) {
            try {
                Socket clientSocket = serverSocket.accept();
                playerCounter++;

                System.out.println(" Новое подключение #" + playerCounter + " (" +
                        clientSocket.getInetAddress() + ")");

                ClientHandler client = new ClientHandler(clientSocket, playerCounter, this);
                clients.add(client);
                client.start();

            } catch (IOException e) {
                if (!serverSocket.isClosed()) {
                    System.err.println(" Ошибка при принятии подключения: " + e.getMessage());
                }
            }
        }
    }

    public void handleMessage(ClientHandler client, Message message) {
        try {
            switch (message.getType()) {
                case JOIN:
                    handleJoin(client, message);
                    break;
                case MOVE:
                    handleMove(client, message);
                    break;
                case SKIP:
                    handleSkip(client);
                    break;
                case ROLLBACK:
                    handleRollback(client);
                    break;
                case END_GAME_REQUEST:
                    handleEndGameRequest(client, message);
                    break;
                case CHAT:
                    handleChat(client, message);
                    break;
                default:
                    System.out.println(" Неизвестный тип сообщения: " + message.getType());
            }
        } catch (Exception e) {
            System.err.println(" Ошибка обработки сообщения: " + e.getMessage());
            client.sendMessage(createErrorMessage("Внутренняя ошибка сервера"));
        }
    }

    private void handleEndGameRequest(ClientHandler client, Message message) throws JsonProcessingException {
        Message.EndGameRequestData requestData = message.getDataAs(Message.EndGameRequestData.class);
        String requesterName = requestData.getRequesterName();
        String reason = requestData.getReason();

        System.out.println(" Игрок " + requesterName + " завершил игру: " + reason);

        String roomId = client.getCurrentRoomId();
        if (roomId != null) {
            GameRoom room = lobbyManager.getRoom(roomId);
            if (room != null) {
                room.handleEndGameRequest(requesterName, reason);
            }
        }
    }

    private void handleJoin(ClientHandler client, Message message) throws JsonProcessingException {
        Message.JoinData joinData = message.getDataAs(Message.JoinData.class);
        String playerName = joinData.getPlayerName();
        client.setPlayerName(playerName);

        System.out.println(" Игрок " + client.getPlayerId() + " : " + playerName);

        List<String> availableRooms = lobbyManager.getAvailableRooms();
        if (!availableRooms.isEmpty()) {
            String roomId = availableRooms.get(0);
            client.setCurrentRoomId(roomId);
            if (lobbyManager.joinRoom(roomId, client)) {
                client.sendMessage(createMessage(Message.Type.CHAT,
                        "Привет, " + playerName + "! Вы в комнате " + roomId));
            }
        } else {
            client.sendMessage(createErrorMessage("Нет доступных комнат"));
        }

        broadcast(createMessage(Message.Type.CHAT,
                "Игрок " + playerName + " присоединился к игре"), client);
    }

    private void handleMove(ClientHandler client, Message message) throws JsonProcessingException {
        Message.MoveData moveData = message.getDataAs(Message.MoveData.class);
        System.out.println(" Игрок " + client.getPlayerName() + " делает ход: " + moveData.getWord());

        String roomId = client.getCurrentRoomId();
        if (roomId != null) {
            GameRoom room = lobbyManager.getRoom(roomId);
            if (room != null) {
                boolean success = room.handleMove(client.getPlayerName(),
                        moveData.getWord(),
                        moveData.getRow(),
                        moveData.getCol(),
                        moveData.isHorizontal(),
                        moveData.getLetters());

                if (!success) {
                    client.sendMessage(createErrorMessage("Невозможно сделать ход"));
                }
            } else {
                client.sendMessage(createErrorMessage("Вы не в комнате"));
            }
        } else {
            client.sendMessage(createErrorMessage("Сначала присоединитесь к комнате"));
        }
    }

    private void handleSkip(ClientHandler client) {
        System.out.println(" Игрок " + client.getPlayerName() + " пропускает ход");

        String roomId = client.getCurrentRoomId();
        if (roomId != null) {
            GameRoom room = lobbyManager.getRoom(roomId);
            if (room != null) {
                room.handleSkip(client.getPlayerName());
            }
        }

        broadcast(createMessage(Message.Type.CHAT,
                client.getPlayerName() + " пропускает ход"), client);
    }

    private void handleRollback(ClientHandler client) {
        System.out.println(" Игрок " + client.getPlayerName() + " отменяет ход");

        String roomId = client.getCurrentRoomId();
        if (roomId != null) {
            GameRoom room = lobbyManager.getRoom(roomId);
            if (room != null) {
                room.handleRollback(client.getPlayerName());
            }
        }

        client.sendMessage(createMessage(Message.Type.CHAT, "Ход отменён"));
    }

    private void handleChat(ClientHandler client, Message message) {
        try {
            String text = message.getData();
            System.out.println(" " + client.getPlayerName() + ": " + text);


            Message chatMsg = createMessage(Message.Type.CHAT, client.getPlayerName() + ": " + text);
            broadcast(chatMsg, client);

        } catch (Exception e) {
            System.err.println("Ошибка при обработке CHAT: " + e.getMessage());
            client.sendMessage(createErrorMessage("Ошибка обработки сообщения в чате"));
        }
    }

    private void broadcast(Message message, ClientHandler exclude) {
        synchronized (clients) {
            for (ClientHandler client : clients) {
                if (client != exclude && client.isConnected()) {
                    client.sendMessage(message);
                }
            }
        }
    }

    public void removePlayer(ClientHandler player) {
        String roomId = player.getCurrentRoomId();
        if (roomId != null) {
            lobbyManager.leaveRoom(roomId, player);
        }

        clients.remove(player);
        System.out.println("Игрок " + player.getPlayerId() + " (" + player.getPlayerName() + ") удалён из списка");
    }

    private Message createMessage(Message.Type type, Object data) {
        try {
            return new Message(type, data);
        } catch (JsonProcessingException e) {
            System.err.println("Ошибка создания сообщения типа " + type + ": " + e.getMessage());
            String errorJson = "{\"message\":\"Ошибка формирования сообщения\"}";
            return new Message(Message.Type.ERROR, errorJson);
        }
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

    public void stop() {
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
                System.out.println("Сервер остановлен");
            }
        } catch (IOException e) {
            System.err.println("Ошибка при остановке сервера: " + e.getMessage());
        }
    }
}