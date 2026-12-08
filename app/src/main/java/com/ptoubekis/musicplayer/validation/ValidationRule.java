package com.ptoubekis.musicplayer.validation;

import com.ptoubekis.musicplayer.UiText;

public interface ValidationRule {

    /**
     * @param text the String to be validated
     * @return null if the provided text is valid, otherwise returns a validation error
     */
    UiText validate(String text);
}
