package com.erudit.protocol;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;

public class Message {

    public enum Type {
        JOIN,
        MOVE,
        SKIP,
        ROLLBACK,
        END_GAME,
        END_GAME_REQUEST,
        NEW_GAME_REQUEST,
        GAME_STATE,
        CHAT,
        ERROR,
        START_GAME,
        LETTERS_UPDATE,
        TURN
    }

    private Type type;
    private String data;

    @JsonCreator
    public Message(
            @JsonProperty("type") Type type,
            @JsonProperty("data") String data) {
        this.type = type;
        this.data = data;
    }

    public Message(Type type, Object data) throws JsonProcessingException {
        this.type = type;
        ObjectMapper mapper = new ObjectMapper();
        this.data = mapper.writeValueAsString(data);
    }

    public Message(Type type) {
        this.type = type;
        this.data = "{}";
    }

    @JsonProperty("type")
    public Type getType() { return type; }

    @JsonProperty("data")
    public String getData() { return data; }

    public <T> T getDataAs(Class<T> valueType) throws JsonProcessingException {
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(data, valueType);
    }

    public String toJson() throws JsonProcessingException {
        ObjectMapper mapper = new ObjectMapper();
        return mapper.writeValueAsString(this);
    }

    public static Message fromJson(String json) throws JsonProcessingException {
        ObjectMapper mapper = new ObjectMapper();
        return mapper.readValue(json, Message.class);
    }

    @Override
    public String toString() {
        return "Message{type=" + type + ", data='" + data + "'}";
    }

    public static class JoinData {
        private String playerName;

        public JoinData() {}

        public JoinData(String playerName) {
            this.playerName = playerName;
        }

        @JsonProperty("playerName")
        public String getPlayerName() {
            return playerName;
        }

        public void setPlayerName(String playerName) {
            this.playerName = playerName;
        }
    }

    public static class MoveData {
        private String word;
        private int row;
        private int col;
        private boolean horizontal;
        private List<String> letters;

        public MoveData() {}

        public MoveData(String word, int row, int col, boolean horizontal, List<String> letters) {
            this.word = word;
            this.row = row;
            this.col = col;
            this.horizontal = horizontal;
            this.letters = letters;
        }

        @JsonProperty("word")
        public String getWord() {
            return word;
        }

        public void setWord(String word) {
            this.word = word;
        }

        @JsonProperty("row")
        public int getRow() {
            return row;
        }

        public void setRow(int row) {
            this.row = row;
        }

        @JsonProperty("col")
        public int getCol() {
            return col;
        }

        public void setCol(int col) {
            this.col = col;
        }

        @JsonProperty("horizontal")
        public boolean isHorizontal() {
            return horizontal;
        }

        public void setHorizontal(boolean horizontal) {
            this.horizontal = horizontal;
        }

        @JsonProperty("letters")
        public List<String> getLetters() {
            return letters;
        }

        public void setLetters(List<String> letters) {
            this.letters = letters;
        }
    }

    public static class GameStateData {
        private char[][] board;
        private Map<String, Integer> scores;
        private String currentPlayer;
        private List<String> players;
        private BonusCell[][] bonuses;

        public GameStateData() {}

        public GameStateData(char[][] board, BonusCell[][] bonuses,
                             Map<String, Integer> scores,
                             String currentPlayer, List<String> players) {
            this.board = board;
            this.bonuses = bonuses;
            this.scores = scores;
            this.currentPlayer = currentPlayer;
            this.players = players;
        }

        @JsonProperty("bonuses")
        public BonusCell[][] getBonuses() {
            return bonuses;
        }

        public void setBonuses(BonusCell[][] bonuses) {
            this.bonuses = bonuses;
        }

        @JsonProperty("board")
        public char[][] getBoard() {
            return board;
        }

        public void setBoard(char[][] board) {
            this.board = board;
        }

        @JsonProperty("scores")
        public Map<String, Integer> getScores() {
            return scores;
        }

        public void setScores(Map<String, Integer> scores) {
            this.scores = scores;
        }

        @JsonProperty("currentPlayer")
        public String getCurrentPlayer() {
            return currentPlayer;
        }

        public void setCurrentPlayer(String currentPlayer) {
            this.currentPlayer = currentPlayer;
        }

        @JsonProperty("players")
        public List<String> getPlayers() {
            return players;
        }

        public void setPlayers(List<String> players) {
            this.players = players;
        }
    }

    public static class ErrorData {
        private String message;

        public ErrorData() {}

        public ErrorData(String message) {
            this.message = message;
        }

        @JsonProperty("message")
        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }

    public static class LettersData {
        private List<String> letters;

        public LettersData() {}

        public LettersData(List<String> letters) {
            this.letters = letters;
        }

        @JsonProperty("letters")
        public List<String> getLetters() {
            return letters;
        }

        public void setLetters(List<String> letters) {
            this.letters = letters;
        }
    }

    public static class TurnData {
        private String playerName;
        private int timeLeft;

        public TurnData() {}

        public TurnData(String playerName, int timeLeft) {
            this.playerName = playerName;
            this.timeLeft = timeLeft;
        }

        @JsonProperty("playerName")
        public String getPlayerName() {
            return playerName;
        }

        public void setPlayerName(String playerName) {
            this.playerName = playerName;
        }

        @JsonProperty("timeLeft")
        public int getTimeLeft() {
            return timeLeft;
        }

        public void setTimeLeft(int timeLeft) {
            this.timeLeft = timeLeft;
        }
    }

    public static class EndGameData {
        private String winner;
        private Map<String, Integer> finalScores;
        private String reason;

        public EndGameData() {}

        public EndGameData(String winner, Map<String, Integer> finalScores, String reason) {
            this.winner = winner;
            this.finalScores = finalScores;
            this.reason = reason;
        }

        @JsonProperty("winner")
        public String getWinner() {
            return winner;
        }

        public void setWinner(String winner) {
            this.winner = winner;
        }

        @JsonProperty("finalScores")
        public Map<String, Integer> getFinalScores() {
            return finalScores;
        }

        public void setFinalScores(Map<String, Integer> finalScores) {
            this.finalScores = finalScores;
        }

        @JsonProperty("reason")
        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }

    public static class EndGameRequestData {
        private String requesterName;
        private String reason;

        public EndGameRequestData() {}

        public EndGameRequestData(String requesterName, String reason) {
            this.requesterName = requesterName;
            this.reason = reason;
        }

        @JsonProperty("requesterName")
        public String getRequesterName() {
            return requesterName;
        }

        public void setRequesterName(String requesterName) {
            this.requesterName = requesterName;
        }

        @JsonProperty("reason")
        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }
    public static class NewGameRequestData {
        private String playerName;

        public NewGameRequestData() {}

        public NewGameRequestData(String playerName) {
            this.playerName = playerName;
        }

        @JsonProperty("playerName")
        public String getPlayerName() {
            return playerName;
        }

        public void setPlayerName(String playerName) {
            this.playerName = playerName;
        }
    }
}