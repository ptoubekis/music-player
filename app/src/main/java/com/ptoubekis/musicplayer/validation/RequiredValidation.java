package com.ptoubekis.musicplayer.validation;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.StringResource;
import com.ptoubekis.musicplayer.UiText;

public class RequiredValidation implements ValidationRule {

    @Override
    public UiText validate(String text) {
        if (text == null || text.trim().isEmpty()) {
            return new StringResource(R.string.error_empty_field);
        }
        return null;
    }
}
