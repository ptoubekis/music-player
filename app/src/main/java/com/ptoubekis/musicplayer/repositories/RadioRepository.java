package com.ptoubekis.musicplayer.repositories;

import android.content.Context;
import android.net.Uri;

import androidx.core.util.AtomicFile;

import com.ptoubekis.musicplayer.data.RadioStation;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;

/**
 * Utility class for importing and exporting radio station data from/to external sources.
 */
public class RadioRepository {

    public static final String RADIO_STATIONS_FILE = "radio_stations.json";

    private final Context context;

    public RadioRepository(Context context) {
        this.context = context.getApplicationContext();
    }

    /**
     * Imports radio stations from a JSON file specified by a Uri.
     *
     * @param uri          The Uri of the JSON file to import.
     * @param radioEntries The list to which the imported radio stations will be added.
     * @throws JSONException If the JSON content is malformed.
     * @throws IOException   If an error occurs while reading the file.
     */
    public void importFromFile(Uri uri, List<RadioStation> radioEntries) throws JSONException, IOException {
        try (InputStream inputStream = context.getContentResolver().openInputStream(uri)) {
            if (inputStream == null) {
                throw new IOException("Failed to open input stream for uri: " + uri);
            }
            importFromInputStream(inputStream, radioEntries);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException
                 | UnsupportedOperationException e) {
            // The content resolver reports some failures, such as a revoked permission, with
            // unchecked exceptions
            throw new IOException("Failed to import from uri: " + uri, e);
        }
    }

    /**
     * Reads the list of radio stations from the app's internal directory.
     *
     * @param radioEntries The list to which the read radio stations will be added.
     * @throws JSONException If the JSON content is malformed.
     * @throws IOException   If an error occurs while reading the file.
     */
    public void readFromFile(List<RadioStation> radioEntries) throws JSONException, IOException {
        try (FileInputStream inputStream = getStationsFile().openRead()) {
            importFromInputStream(inputStream, radioEntries);
        } catch (FileNotFoundException ignored) {
        }
    }

    /**
     * Imports radio stations from a JSON file specified by a Uri.
     * The file is expected to contain a JSON array of objects, each having "name" and "uri" fields.
     *
     * @param inputStream  The input stream to read from.
     * @param radioEntries The list to which the imported radio stations will be added.
     * @throws JSONException If the JSON content is malformed.
     * @throws IOException   If an error occurs while reading the file.
     */
    private static void importFromInputStream(InputStream inputStream, List<RadioStation> radioEntries) throws JSONException, IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            StringBuilder stringBuilder = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                stringBuilder.append(line);
            }
            parseJson(stringBuilder.toString(), radioEntries);
        }
    }

    /**
     * Parses a JSON string into a list of {@link RadioStation} objects.
     *
     * @param json         The JSON string to parse.
     * @param radioEntries The list to which the parsed radio stations will be added. Nothing is
     *                     added if the JSON content is malformed.
     * @throws JSONException If the JSON content is malformed.
     */
    private static void parseJson(String json, List<RadioStation> radioEntries) throws JSONException {
        JSONArray jsonArray = new JSONArray(json);
        List<RadioStation> parsed = new ArrayList<>(jsonArray.length());
        for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject obj = jsonArray.getJSONObject(i);
            String name = obj.getString("name");
            String uriString = obj.getString("uri");
            parsed.add(new RadioStation(name, Uri.parse(uriString)));
        }
        radioEntries.addAll(parsed);
    }

    /**
     * Saves the list of radio stations to the app's internal directory.
     *
     * @param radioEntries The list of radio stations to save.
     * @throws JSONException If an error occurs while creating JSON.
     * @throws IOException   If an error occurs while writing to the file.
     */
    public void saveToFile(List<RadioStation> radioEntries) throws JSONException, IOException {
        // Written to a temporary file that replaces the saved stations only when the write
        // succeeds, so that a failed write, e.g. when the storage is full, keeps them
        AtomicFile file = getStationsFile();
        FileOutputStream outputStream = file.startWrite();
        try {
            exportToOutputStream(outputStream, radioEntries);
            file.finishWrite(outputStream);
        } catch (IOException | JSONException | RuntimeException e) {
            file.failWrite(outputStream);
            throw e;
        }
    }

    private AtomicFile getStationsFile() {
        return new AtomicFile(new File(context.getFilesDir(), RADIO_STATIONS_FILE));
    }

    /**
     * Exports the list of radio stations to an external JSON file specified by a Uri.
     *
     * @param uri          The Uri of the JSON file to export to.
     * @param radioEntries The list of radio stations to export.
     * @throws JSONException If an error occurs while creating JSON.
     * @throws IOException   If an error occurs while writing to the file.
     */
    public void exportToFile(Uri uri, List<RadioStation> radioEntries) throws JSONException, IOException {
        // "wt" truncates the file: some providers keep the old content after the written part in
        // the default "w" mode, which leaves invalid JSON when overwriting a longer file
        try (OutputStream outputStream = context.getContentResolver().openOutputStream(uri, "wt")) {
            if (outputStream == null) {
                throw new IOException("Failed to open output stream for uri: " + uri);
            }
            exportToOutputStream(outputStream, radioEntries);
        } catch (SecurityException | IllegalArgumentException | IllegalStateException
                 | UnsupportedOperationException e) {
            // The content resolver reports some failures, such as a revoked permission or a
            // provider that doesn't support the mode, with unchecked exceptions
            throw new IOException("Failed to export to uri: " + uri, e);
        }
    }

    /**
     * Exports the list of radio stations to an output stream, which is flushed but not closed,
     * so that the caller can sync it before closing it.
     *
     * @param outputStream the output stream to write to
     * @param radioEntries The list of radio stations to export.
     * @throws JSONException If an error occurs while creating JSON.
     * @throws IOException   If an error occurs while writing to the file.
     */
    private static void exportToOutputStream(OutputStream outputStream, List<RadioStation> radioEntries) throws JSONException, IOException {
        JSONArray jsonArray = new JSONArray();
        for (RadioStation station : radioEntries) {
            JSONObject obj = new JSONObject();
            obj.put("name", station.getName());
            obj.put("uri", station.getUri().toString());
            jsonArray.put(obj);
        }

        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(outputStream));
        writer.write(jsonArray.toString());
        writer.flush();
    }
}
