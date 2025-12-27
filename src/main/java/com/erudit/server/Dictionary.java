package com.erudit.server;

import java.io.*;
import java.util.*;

public class Dictionary {
    private final Set<String> words;
    private static final String DICTIONARY_FILE = "russian_words.txt";

    public Dictionary() {
        words = new HashSet<>();
        loadDictionary();
    }

    private void loadDictionary() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(DICTIONARY_FILE);
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {

            String line;
            while ((line = reader.readLine()) != null) {
                String word = line.trim().toUpperCase();
                if (!word.isEmpty() && word.matches("[А-ЯЁ]+")) {
                    words.add(word);
                }
            }
            System.out.println(" Загружено " + words.size() + " слов");

        } catch (Exception e) {
            System.err.println(" Ошибка загрузки словаря: " + e.getMessage());
            initializeTestDictionary();
        }
    }

    private void initializeTestDictionary() {
        String[] testWords = {
                "ПРИВЕТ", "МИР", "СЛОВО", "ИГРА", "ЭРУДИТ",
                "КОТ", "ДОМ", "СОЛНЦЕ", "ВОДА", "ЗЕМЛЯ",
                "ОКНО", "ДВЕРЬ", "СТОЛ", "СТУЛ", "КНИГА",
                "РУЧКА", "БУМАГА", "ЦВЕТОК", "ДЕРЕВО", "ГОРОД",
                "ССАДИНА", "САД", "АД", "ДИНА", "САДИНА", "ИНА", "НА",
                "ОСА", "САД", "ДОМ", "КОТ", "РЫБА", "СТОЛ",
                "МАШИНА", "ТЕЛЕФОН", "КОМПЬЮТЕР"
        };

        words.addAll(Arrays.asList(testWords));
        System.out.println(" Используется тестовый словарь (" + words.size() + " слов)");
    }

    public boolean isValidWord(String word) {
        return words.contains(word.toUpperCase());
    }

    public boolean canBePartOfWord(String letters) {
        String upperLetters = letters.toUpperCase();

        if (upperLetters.length() < 2) {
            return true;
        }

        for (String word : words) {
            if (word.contains(upperLetters)) {
                return true;
            }
        }
        return false;
    }

    public List<String> findWordsContaining(String letters, int maxResults) {
        List<String> results = new ArrayList<>();
        String upperLetters = letters.toUpperCase();

        for (String word : words) {
            if (word.contains(upperLetters)) {
                results.add(word);
                if (results.size() >= maxResults) {
                    break;
                }
            }
        }
        return results;
    }

    public Set<String> getWords() {
        return Collections.unmodifiableSet(words);
    }
}