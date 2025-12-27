package com.erudit.server;

import com.erudit.protocol.BonusCell;
import com.erudit.protocol.Message;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

public class GameRoom {
    private final String roomId;
    private final List<ClientHandler> players;
    private final GameBoard board;
    private final Map<String, Integer> scores;
    private String currentPlayer;
    private boolean gameStarted;
    private boolean gameEnded = false; // ← Флаг завершения игры
    private final List<String> lettersPool;
    private final Map<String, List<String>> playerLetters;
    private ScheduledExecutorService timer;
    private final Dictionary dictionary;
    private ScheduledFuture<?> timerTask;
    private Map<String, List<String>> pendingReturnLetters = new HashMap<>();
    private Map<String, Integer> consecutiveSkips = new HashMap<>();
    private int totalConsecutiveSkips = 0;
    private static final int WINNING_SCORE = 100;
    private static final int MAX_PLAYERS = 5;

    public GameRoom(String roomId) {
        this.roomId = roomId;
        this.players = new ArrayList<>();
        this.board = new GameBoard(15, 15);
        this.scores = new ConcurrentHashMap<>();
        this.gameStarted = false;
        this.lettersPool = createLettersPool();
        this.playerLetters = new ConcurrentHashMap<>();
        this.timer = Executors.newSingleThreadScheduledExecutor();
        this.dictionary = new Dictionary();
    }

    public synchronized boolean addPlayer(ClientHandler player) {
        if (gameEnded) {
            return false;
        }
        if (players.size() >= MAX_PLAYERS) {
            return false;
        }

        players.add(player);
        scores.put(player.getPlayerName(), 0);
        consecutiveSkips.put(player.getPlayerName(), 0);
        List<String> letters = drawLettersWithBalance(7);
        playerLetters.put(player.getPlayerName(), letters);
        player.sendMessage(createLettersMessage(letters));

        if (players.size() >= 2 && !gameStarted) {
            startGame();
        }
        return true;
    }

    public void removePlayer(ClientHandler player) {
        players.remove(player);
        scores.remove(player.getPlayerName());
        playerLetters.remove(player.getPlayerName());
        pendingReturnLetters.remove(player.getPlayerName());
        consecutiveSkips.remove(player.getPlayerName());
        if (players.size() < 2 && gameStarted && !gameEnded) {
            endGame("нет игроков", "Остался только один игрок");
        }
    }

    private List<String> createLettersPool() {
        List<String> pool = new ArrayList<>();
        Map<String, Integer> letterDistribution = new HashMap<>();
        letterDistribution.put("А", 8); letterDistribution.put("Б", 2); letterDistribution.put("В", 4); letterDistribution.put("Г", 2);
        letterDistribution.put("Д", 4); letterDistribution.put("Е", 8); letterDistribution.put("Ё", 1); letterDistribution.put("Ж", 1);
        letterDistribution.put("З", 2); letterDistribution.put("И", 5); letterDistribution.put("Й", 1); letterDistribution.put("К", 4);
        letterDistribution.put("Л", 4); letterDistribution.put("М", 3); letterDistribution.put("Н", 5); letterDistribution.put("О", 10);
        letterDistribution.put("П", 4); letterDistribution.put("Р", 5); letterDistribution.put("С", 5); letterDistribution.put("Т", 5);
        letterDistribution.put("У", 4); letterDistribution.put("Ф", 1); letterDistribution.put("Х", 1); letterDistribution.put("Ц", 1);
        letterDistribution.put("Ч", 2); letterDistribution.put("Ш", 1); letterDistribution.put("Щ", 1); letterDistribution.put("Ъ", 1);
        letterDistribution.put("Ы", 2); letterDistribution.put("Ь", 2); letterDistribution.put("Э", 1); letterDistribution.put("Ю", 1);
        letterDistribution.put("Я", 2);

        for (Map.Entry<String, Integer> entry : letterDistribution.entrySet()) {
            for (int i = 0; i < entry.getValue(); i++) {
                pool.add(entry.getKey());
            }
        }
        Collections.shuffle(pool);
        return pool;
    }

    private synchronized List<String> drawLettersWithBalance(int count) {
        if (count <= 0) return new ArrayList<>();
        if (count > 7) throw new IllegalArgumentException("Максимум 7 букв");

        Set<String> vowels = Set.of("А", "Е", "Ё", "И", "О", "У", "Ы", "Э", "Ю", "Я");
        Set<String> consonants = Set.of("Б", "В", "Г", "Д", "Ж", "З", "Й", "К", "Л", "М",
                "Н", "П", "Р", "С", "Т", "Ф", "Х", "Ц", "Ч", "Ш", "Щ", "Ъ", "Ь");

        List<String> drawn = new ArrayList<>();
        Random rand = new Random();

        if (count == 7) {
            for (int i = 0; i < 2; i++) {
                String letter = drawFromSet(lettersPool, vowels);
                if (letter != null) drawn.add(letter);
            }
            for (int i = 0; i < 2; i++) {
                String letter = drawFromSet(lettersPool, consonants);
                if (letter != null) drawn.add(letter);
            }
            while (drawn.size() < 7 && !lettersPool.isEmpty()) {
                drawn.add(lettersPool.remove(rand.nextInt(lettersPool.size())));
            }
            while (drawn.size() < 7) {
                drawn.add(rand.nextBoolean() ? "А" : "Б");
            }
        } else {
            while (drawn.size() < count && !lettersPool.isEmpty()) {
                drawn.add(lettersPool.remove(rand.nextInt(lettersPool.size())));
            }
            while (drawn.size() < count) drawn.add("А");
        }

        Collections.shuffle(drawn);
        return drawn;
    }

    private String drawFromSet(List<String> pool, Set<String> targetSet) {
        for (int i = 0; i < pool.size(); i++) {
            if (targetSet.contains(pool.get(i))) {
                return pool.remove(i);
            }
        }
        return null;
    }

    private void startGame() {
        gameStarted = true;
        gameEnded = false;
        currentPlayer = players.get(0).getPlayerName();
        broadcastGameState();
        startTurnTimer();
        broadcastMessage(createMessage(Message.Type.CHAT,
                "Игра началась! Первый ход у " + currentPlayer));
    }

    public synchronized boolean handleMove(String playerName, String word, int row, int col, boolean horizontal, List<String> usedLetters) {
        if (gameEnded) {
            getPlayerByName(playerName).sendMessage(createErrorMessage("Игра уже завершена!"));
            return false;
        }

        if (!playerName.equals(currentPlayer)) {
            getPlayerByName(playerName).sendMessage(createErrorMessage("Не ваш ход!"));
            return false;
        }

        if (word == null || word.trim().isEmpty()) {
            getPlayerByName(playerName).sendMessage(createErrorMessage("Слово не может быть пустым!"));
            return false;
        }

        String wordUpper = word.trim().toUpperCase();

        if (!dictionary.isValidWord(wordUpper)) {
            pendingReturnLetters.put(playerName, new ArrayList<>(usedLetters));
            getPlayerByName(playerName).sendMessage(createErrorMessage("Слово '" + wordUpper + "' не найдено в словаре. Нажмите 'Отменить ход', чтобы вернуть буквы."));
            return false;
        }

        if (!isValidPlacementAnywhere(wordUpper, row, col, horizontal)) {
            getPlayerByName(playerName).sendMessage(createErrorMessage("Невозможно разместить слово в этой позиции!"));
            return false;
        }

        List<String> playerHand = new ArrayList<>(playerLetters.get(playerName));
        for (String letter : usedLetters) {
            if (!playerHand.remove(letter)) {
                getPlayerByName(playerName).sendMessage(createErrorMessage("У вас нет буквы '" + letter + "'!"));
                return false;
            }
        }

        board.placeWord(wordUpper, row, col, horizontal);
        int points = calculatePoints(wordUpper, row, col, horizontal);
        int newScore = scores.get(playerName) + points;
        scores.put(playerName, newScore);
        playerLetters.put(playerName, playerHand);

        int lettersNeeded = 7 - playerHand.size();
        if (lettersNeeded > 0) {
            List<String> newLetters = drawLettersWithBalance(lettersNeeded);
            playerHand.addAll(newLetters);
            playerLetters.put(playerName, playerHand);
        }

        consecutiveSkips.put(playerName, 0);
        totalConsecutiveSkips = 0;
        pendingReturnLetters.remove(playerName);

        if (newScore >= WINNING_SCORE) {
            endGame(playerName, "достиг " + WINNING_SCORE + " очков!");
            return true;
        }

        switchToNextPlayer();
        broadcastGameState();
        startTurnTimer();
        getPlayerByName(playerName).sendMessage(createMessage(Message.Type.LETTERS_UPDATE,
                new Message.LettersData(playerHand)));
        broadcastMessage(createMessage(Message.Type.CHAT, playerName + " составил слово '" + wordUpper + "' и получил " + points + " очков!"));
        return true;
    }

    private boolean isValidPlacementAnywhere(String word, int row, int col, boolean horizontal) {
        int len = word.length();

        if (horizontal) {
            if (col < 0 || col + len > 15 || row < 0 || row >= 15) return false;
        } else {
            if (row < 0 || row + len > 15 || col < 0 || col >= 15) return false;
        }

        if (!board.hasAnyLetter()) {
            return len >= 2;
        }

        boolean intersects = false;
        boolean adjacent = false;

        for (int i = 0; i < len; i++) {
            int r = horizontal ? row : row + i;
            int c = horizontal ? col + i : col;

            char boardChar = board.getBoardAsChars()[r][c];
            char wordChar = word.charAt(i);

            if (boardChar != ' ') {
                if (boardChar != wordChar) {
                    return false;
                }
                intersects = true;
            } else {
                if (board.hasAdjacentLetter(r, c)) {
                    adjacent = true;
                }
            }
        }

        return intersects || adjacent;
    }

    public void handleRollback(String playerName) {
        ClientHandler player = getPlayerByName(playerName);
        if (player == null) return;

        if (pendingReturnLetters.containsKey(playerName)) {
            List<String> letters = pendingReturnLetters.get(playerName);
            List<String> hand = new ArrayList<>(playerLetters.get(playerName));
            hand.addAll(letters);
            while (hand.size() > 7) hand.remove(hand.size() - 1);
            playerLetters.put(playerName, hand);
            player.sendMessage(createMessage(Message.Type.LETTERS_UPDATE, new Message.LettersData(hand)));
            broadcastMessage(createMessage(Message.Type.CHAT, "Буквы возвращены " + playerName));
            pendingReturnLetters.remove(playerName);
            return;
        }
        player.sendMessage(createErrorMessage("Нет букв для возврата"));
    }

    public void handleEndGameRequest(String requesterName, String reason) {
        if (gameEnded) return;
        if (players.stream().anyMatch(p -> p.getPlayerName().equals(requesterName))) {
            forceEndGame(requesterName, reason);
        } else {
            getPlayerByName(requesterName).sendMessage(createErrorMessage("Нельзя завершить игру"));
        }
    }

    public void handleSkip(String playerName) {
        if (playerName.equals(currentPlayer)) {
            consecutiveSkips.put(playerName, consecutiveSkips.get(playerName) + 1);
            totalConsecutiveSkips++;
            if (totalConsecutiveSkips >= players.size() * 2) {
                endGame("ничья", "Все игроки пропустили ход 2 раза подряд");
                return;
            }
            switchToNextPlayer();
            broadcastGameState();
            startTurnTimer();
            broadcastMessage(createMessage(Message.Type.TURN, new Message.TurnData(currentPlayer, 60)));
            broadcastMessage(createMessage(Message.Type.CHAT, playerName + " пропускает ход"));
        }
    }

    private void endGame(String winnerName, String reason) {
        if (gameEnded) return;
        gameEnded = true;
        gameStarted = false;

        if (timerTask != null && !timerTask.isDone()) timerTask.cancel(true);
        timer.shutdown();

        String actualWinner = winnerName.equals("ничья") ?
                scores.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse("") :
                winnerName;

        Message.EndGameData data = new Message.EndGameData(actualWinner, new HashMap<>(scores), reason);
        broadcastMessage(createMessage(Message.Type.END_GAME, data));
        String msg = "ИГРА ЗАВЕРШЕНА! Победитель: " + actualWinner + " (" + scores.get(actualWinner) + " очков)! Причина: " + reason;
        broadcastMessage(createMessage(Message.Type.CHAT, msg));
        System.out.println("Игра завершена в " + roomId + ". Победитель: " + actualWinner);
    }

    private void forceEndGame(String requester, String reason) {
        String winner = scores.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(players.get(0).getPlayerName());
        endGame(winner, "игра завершена игроком " + requester + ": " + reason);
    }

    private ClientHandler getPlayerByName(String name) {
        return players.stream().filter(p -> p.getPlayerName().equals(name)).findFirst().orElse(null);
    }

    private void switchToNextPlayer() {
        int idx = players.indexOf(getPlayerByName(currentPlayer));
        if (idx != -1) {
            currentPlayer = players.get((idx + 1) % players.size()).getPlayerName();
        }
    }

    private void startTurnTimer() {
        if (timerTask != null && !timerTask.isDone()) timerTask.cancel(true);
        final int[] timeLeft = {60};
        timerTask = timer.scheduleAtFixedRate(() -> {
            try {
                if (timeLeft[0] <= 0) {
                    handleSkip(currentPlayer);
                    timerTask.cancel(true);
                } else {
                    broadcastMessage(createMessage(Message.Type.TURN, new Message.TurnData(currentPlayer, timeLeft[0])));
                    timeLeft[0]--;
                }
            } catch (Exception e) {
                System.err.println("Ошибка в таймере: " + e.getMessage());
            }
        }, 0, 1, TimeUnit.SECONDS);
    }

    private int calculatePoints(String word, int row, int col, boolean horizontal) {
        int total = 0, wordMult = 1;
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            int letterPoints = getLetterPoints(c);
            int letterMult = 1;
            int r = horizontal ? row : row + i;
            int cIdx = horizontal ? col + i : col;
            if (r >= 0 && r < 15 && cIdx >= 0 && cIdx < 15) {
                BonusCell bonus = board.getBonuses()[r][cIdx];
                switch (bonus) {
                    case DOUBLE_LETTER -> letterMult = 2;
                    case TRIPLE_LETTER -> letterMult = 3;
                    case DOUBLE_WORD -> wordMult *= 2;
                    case TRIPLE_WORD -> wordMult *= 3;
                }
            }
            total += letterPoints * letterMult;
        }
        return total * wordMult;
    }

    private int getLetterPoints(char letter) {
        Map<Character, Integer> points = new HashMap<>();
        points.put('А', 1); points.put('Б', 3); points.put('В', 2); points.put('Г', 3);
        points.put('Д', 2); points.put('Е', 1); points.put('Ё', 3); points.put('Ж', 5);
        points.put('З', 5); points.put('И', 1); points.put('Й', 4); points.put('К', 2);
        points.put('Л', 2); points.put('М', 2); points.put('Н', 1); points.put('О', 1);
        points.put('П', 2); points.put('Р', 2); points.put('С', 2); points.put('Т', 2);
        points.put('У', 3); points.put('Ф', 8); points.put('Х', 5); points.put('Ц', 5);
        points.put('Ч', 5); points.put('Ш', 8); points.put('Щ',10); points.put('Ъ',10);
        points.put('Ы', 5); points.put('Ь', 5); points.put('Э', 8); points.put('Ю', 8);
        points.put('Я', 3);
        return points.getOrDefault(Character.toUpperCase(letter), 0);
    }

    private void broadcastGameState() {
        Message.GameStateData state = new Message.GameStateData(
                board.getBoardAsChars(),
                board.getBonuses(),
                new HashMap<>(scores),
                currentPlayer,
                getPlayerNames()
        );
        broadcastMessage(createMessage(Message.Type.GAME_STATE, state));
    }

    private void broadcastMessage(Message message) {
        players.forEach(p -> {
            try {
                p.sendMessage(message);
            } catch (Exception e) { }
        });
    }

    private Message createLettersMessage(List<String> letters) {
        return createMessage(Message.Type.LETTERS_UPDATE, new Message.LettersData(letters));
    }

    private Message createMessage(Message.Type type, Object data) {
        try {
            return new Message(type, data);
        } catch (JsonProcessingException e) {
            return createErrorMessage("Ошибка сервера");
        }
    }

    private Message createErrorMessage(String msg) {
        return new Message(Message.Type.ERROR, "{\"message\":\"" + escapeJson(msg) + "\"}");
    }

    private String escapeJson(String input) {
        return input == null ? "" : input.replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    private List<String> getPlayerNames() {
        return players.stream().map(ClientHandler::getPlayerName).collect(Collectors.toList());
    }

    public String getRoomId() { return roomId; }
    public List<ClientHandler> getPlayers() { return players; }
    public boolean isGameStarted() { return gameStarted; }
    public boolean isGameEnded() { return gameEnded; }
    public GameBoard getBoard() { return board; }
    public Map<String, Integer> getScores() { return scores; }
}