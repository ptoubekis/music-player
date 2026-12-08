package com.ptoubekis.musicplayer.validation;

import com.ptoubekis.musicplayer.R;
import com.ptoubekis.musicplayer.StringResource;
import com.ptoubekis.musicplayer.UiText;

import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.net.URL;

public class UrlValidation implements ValidationRule {

    @Override
    public UiText validate(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }
        try {
            new URL(text).toURI();
        } catch (MalformedURLException | URISyntaxException e) {
            return new StringResource(R.string.validation_url);
        }
        return null;
    }
}
