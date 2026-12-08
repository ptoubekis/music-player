package com.ptoubekis.musicplayer.data;

import android.net.Uri;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;

import androidx.annotation.NonNull;

import java.io.Serializable;

public class RadioStation implements Serializable, Parcelable {

    private final String name;
    private final Uri uri;

    public RadioStation(String name, Uri uri) {
        this.name = name;
        this.uri = uri;
    }

    protected RadioStation(Parcel in) {
        name = in.readString();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            uri = in.readParcelable(Uri.class.getClassLoader(), Uri.class);
        } else {
            //noinspection deprecation
            uri = in.readParcelable(Uri.class.getClassLoader());
        }
    }

    public String getName() {
        return name;
    }

    public Uri getUri() {
        return uri;
    }

    public static final Creator<RadioStation> CREATOR = new Creator<>() {
        @Override
        public RadioStation createFromParcel(Parcel in) {
            return new RadioStation(in);
        }

        @Override
        public RadioStation[] newArray(int size) {
            return new RadioStation[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(name);
        dest.writeParcelable(uri, flags);
    }

    @NonNull
    @Override
    public String toString() {
        if (name == null) return "";
        return name;
    }
}
