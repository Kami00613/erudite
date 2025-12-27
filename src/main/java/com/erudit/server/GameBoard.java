package com.erudit.server;

import com.erudit.protocol.BonusCell;

public class GameBoard {
    private final int rows;
    private final int cols;
    private final char[][] board;
    private final BonusCell[][] bonuses;
    private boolean firstMoveMade = false;

    public GameBoard(int rows, int cols) {
        this.rows = rows;
        this.cols = cols;
        this.board = new char[rows][cols];
        this.bonuses = new BonusCell[rows][cols];

        initializeBoard();
        initializeBonuses();
    }

    private void initializeBoard() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                board[i][j] = ' ';
            }
        }
    }

    private void initializeBonuses() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                bonuses[i][j] = BonusCell.NONE;
            }
        }

        // Triple Word (×3 за слово)
        bonuses[0][0] = BonusCell.TRIPLE_WORD;
        bonuses[0][14] = BonusCell.TRIPLE_WORD;
        bonuses[14][0] = BonusCell.TRIPLE_WORD;
        bonuses[14][14] = BonusCell.TRIPLE_WORD;

        // Double Word (×2 за слово)
        bonuses[7][7] = BonusCell.DOUBLE_WORD;
        bonuses[0][7] = BonusCell.DOUBLE_WORD;
        bonuses[7][0] = BonusCell.DOUBLE_WORD;
        bonuses[7][14] = BonusCell.DOUBLE_WORD;
        bonuses[14][7] = BonusCell.DOUBLE_WORD;

        // Triple Letter (×3 за букву)
        bonuses[5][5] = BonusCell.TRIPLE_LETTER;
        bonuses[5][9] = BonusCell.TRIPLE_LETTER;
        bonuses[9][5] = BonusCell.TRIPLE_LETTER;
        bonuses[9][9] = BonusCell.TRIPLE_LETTER;

        // Double Letter (×2 за букву)
        bonuses[3][3] = BonusCell.DOUBLE_LETTER;
        bonuses[3][11] = BonusCell.DOUBLE_LETTER;
        bonuses[11][3] = BonusCell.DOUBLE_LETTER;
        bonuses[11][11] = BonusCell.DOUBLE_LETTER;
        bonuses[6][6] = BonusCell.DOUBLE_LETTER;
        bonuses[6][8] = BonusCell.DOUBLE_LETTER;
        bonuses[8][6] = BonusCell.DOUBLE_LETTER;
        bonuses[8][8] = BonusCell.DOUBLE_LETTER;
    }

    public boolean canPlaceWordWithExisting(String word, int row, int col, boolean horizontal) {
        if (word == null || word.isEmpty()) {
            return false;
        }

        int wordLen = word.length();

        if (horizontal) {
            if (row < 0 || row >= rows || col < 0 || col + wordLen > cols) {
                return false;
            }
        } else {
            if (col < 0 || col >= cols || row < 0 || row + wordLen > rows) {
                return false;
            }
        }

        for (int i = 0; i < wordLen; i++) {
            int r = horizontal ? row : row + i;
            int c = horizontal ? col + i : col;

            char existingChar = board[r][c];
            char newChar = word.charAt(i);

            if (existingChar != ' ' && existingChar != newChar) {
                return false;
            }
        }

        if (!firstMoveMade) {
            return wordLen >= 2;
        }

        boolean intersects = false;
        boolean touches = false;

        for (int i = 0; i < wordLen; i++) {
            int r = horizontal ? row : row + i;
            int c = horizontal ? col + i : col;

            if (board[r][c] != ' ') {
                intersects = true;
            } else {
                if (hasAdjacentLetter(r, c)) {
                    touches = true;
                }
            }
        }

        return intersects || touches;
    }

    public void placeWord(String word, int row, int col, boolean horizontal) {
        for (int i = 0; i < word.length(); i++) {
            int r = horizontal ? row : row + i;
            int c = horizontal ? col + i : col;
            board[r][c] = word.charAt(i);
        }
        if (!firstMoveMade) {
            firstMoveMade = true;
        }
    }

    public boolean hasAnyLetter() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                if (board[i][j] != ' ') {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean hasAdjacentLetter(int row, int col) {
        if (row > 0 && board[row - 1][col] != ' ') return true;
        if (row < rows - 1 && board[row + 1][col] != ' ') return true;
        if (col > 0 && board[row][col - 1] != ' ') return true;
        if (col < cols - 1 && board[row][col + 1] != ' ') return true;
        return false;
    }

    public void clearBoard() {
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < cols; j++) {
                board[i][j] = ' ';
            }
        }
        firstMoveMade = false;
    }

    public char[][] getBoardAsChars() {
        return board;
    }

    public BonusCell[][] getBonuses() {
        return bonuses;
    }

    public boolean isFirstMoveMade() {
        return firstMoveMade;
    }
}