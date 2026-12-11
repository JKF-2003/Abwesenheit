package de.predigt.app;

import android.content.Context;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Speichert jede Predigt als JSON-Datei im privaten App-Speicher. */
final class SermonStore {
    private final File dir;

    SermonStore(Context ctx) {
        dir = new File(ctx.getFilesDir(), "sermons");
        //noinspection ResultOfMethodCallIgnored
        dir.mkdirs();
    }

    Sermon create() {
        Sermon s = new Sermon();
        s.id = UUID.randomUUID().toString();
        s.createdAt = System.currentTimeMillis();
        return s;
    }

    void save(Sermon s) {
        File tmp = new File(dir, s.id + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(s.toJson().toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return;
        }
        //noinspection ResultOfMethodCallIgnored
        tmp.renameTo(new File(dir, s.id + ".json"));
    }

    Sermon load(String id) {
        try {
            byte[] data = Files.readAllBytes(new File(dir, id + ".json").toPath());
            return Sermon.fromJson(new JSONObject(new String(data, StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return null;
        }
    }

    List<Sermon> all() {
        List<Sermon> list = new ArrayList<>();
        File[] files = dir.listFiles((d, n) -> n.endsWith(".json"));
        if (files != null) {
            for (File f : files) {
                Sermon s = load(f.getName().substring(0, f.getName().length() - 5));
                if (s != null) list.add(s);
            }
        }
        list.sort((a, b) -> Long.compare(b.createdAt, a.createdAt));
        return list;
    }

    void delete(String id) {
        //noinspection ResultOfMethodCallIgnored
        new File(dir, id + ".json").delete();
    }
}
