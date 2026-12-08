package com.ptoubekis.musicplayer.viewmodels;

public class LibraryAction {

    public enum Type {
        REFRESH_ALBUM_LIST
    }

    private final Type type;

    public LibraryAction(Type type) {
        this.type = type;
    }

    public Type getType() {
        return type;
    }

}
