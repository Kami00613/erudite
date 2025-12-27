package com.erudit.protocol;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum BonusCell {
    NONE,
    DOUBLE_LETTER,
    TRIPLE_LETTER,
    DOUBLE_WORD,
    TRIPLE_WORD,
    START;

    @JsonValue
    public String toJson() {
        return this.name();
    }

    @JsonCreator
    public static BonusCell fromJson(String value) {
        return BonusCell.valueOf(value);
    }
}