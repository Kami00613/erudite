package com.erudit.server;

import java.util.*;

public class LobbyManager {
    private final Map<String, GameRoom> rooms;
    private final Dictionary dictionary;
    private final int maxRooms = 10;

    public LobbyManager() {
        this.rooms = new HashMap<>();
        this.dictionary = new Dictionary();
        createDefaultRooms();
    }

    private void createDefaultRooms() {
        for (int i = 1; i <= maxRooms; i++) {
            String roomId = "room_" + i;
            rooms.put(roomId, new GameRoom(roomId));
        }
    }

    public List<String> getAvailableRooms() {
        List<String> available = new ArrayList<>();
        for (Map.Entry<String, GameRoom> entry : rooms.entrySet()) {
            GameRoom room = entry.getValue();
            if ((!room.isGameStarted() || room.isGameEnded()) && room.getPlayers().size() < 4) {
                available.add(entry.getKey());
            }
        }
        if (available.isEmpty() && rooms.size() < maxRooms) {
            String newRoomId = "room_" + (rooms.size() + 1);
            rooms.put(newRoomId, new GameRoom(newRoomId));
            return Arrays.asList(newRoomId);
        }
        return available;
    }

    public boolean joinRoom(String roomId, ClientHandler player) {
        GameRoom room = rooms.get(roomId);
        if (room != null && (!room.isGameStarted() || room.isGameEnded())) {
            return room.addPlayer(player);
        }
        return false;
    }

    public void leaveRoom(String roomId, ClientHandler player) {
        GameRoom room = rooms.get(roomId);
        if (room != null) {
            room.removePlayer(player);
        }
    }

    public Dictionary getDictionary() {
        return dictionary;
    }

    public GameRoom getRoom(String roomId) {
        return rooms.get(roomId);
    }
}