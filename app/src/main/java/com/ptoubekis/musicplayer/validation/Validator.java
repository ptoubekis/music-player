package com.ptoubekis.musicplayer.validation;

import android.text.Editable;
import android.widget.EditText;

import androidx.annotation.Nullable;

import com.ptoubekis.musicplayer.UiText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Validator {

    private final LinkedHashMap<EditText, List<ValidationRule>> map;
    private final LinkedHashMap<EditText, UiText> errors;
    private final LinkedHashMap<String, EditText> fields;
    private final LinkedHashMap<String, UiText> errorsFromKeys;

    public Validator() {
        map = new LinkedHashMap<>();
        errors = new LinkedHashMap<>();
        fields = new LinkedHashMap<>();
        errorsFromKeys = new LinkedHashMap<>();
    }

    public void register(EditText input, ValidationRule rule) {
        register(null, input, rule);
    }

    public void register(@Nullable String fieldName, EditText input, ValidationRule rule) {
        List<ValidationRule> rules = map.get(input);
        if (rules == null) {
            rules = new ArrayList<>();
            map.put(input, rules);
        }
        rules.add(rule);
        if (fieldName != null) {
            fields.put(fieldName, input);
        }
    }

    public void validate() {
        errors.clear();
        for (Map.Entry<EditText, List<ValidationRule>> entry : map.entrySet()) {
            EditText input = entry.getKey();
            Editable editable = input.getText();
            String inputText = editable == null ? null : editable.toString();
            for (ValidationRule rule : entry.getValue()) {
                UiText error = rule.validate(inputText);
                if (error != null) {
                    errors.put(input, error);
                    break; // stop at first error for this field
                }
            }
        }
        errorsFromKeys.clear();
        for (Map.Entry<String, EditText> entry : fields.entrySet()) {
            UiText error = errors.get(entry.getValue());
            if (error != null) {
                errorsFromKeys.put(entry.getKey(), error);
            }
        }
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public boolean hasError(EditText input) {
        return errors.containsKey(input);
    }

    @Nullable
    public UiText getError(EditText input) {
        return errors.get(input);
    }

    public Map<String, UiText> getErrors() {
        return new LinkedHashMap<>(errorsFromKeys);
    }

    /**
     * Returns the first input field that has an error in the last validation. The order in which
     * the input fields are considered is the order in which they were registered using the {@link
     * #register(EditText, ValidationRule) register} method.
     *
     * @return the first input field that has an error
     */
    public EditText getFirstErrorField() {
        if (errors.isEmpty()) {
            return null;
        }
        return errors.keySet().iterator().next();
    }
}
