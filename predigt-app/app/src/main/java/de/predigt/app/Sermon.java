package de.predigt.app;

import org.json.JSONException;
import org.json.JSONObject;

/** Eine aufgenommene Predigt: Transkript und (optional) Zusammenfassung als JSON. */
public class Sermon {
    public String id;
    public long createdAt;
    public long durationMs;
    public String transcript = "";
    public String summaryJson = "";   // leer = noch nicht zusammengefasst
    public String source = SOURCE_AUDIO;

    static final String SOURCE_AUDIO = "audio";   // mitgeschriebene Predigt
    static final String SOURCE_PHOTO = "photo";   // abfotografierter Text

    boolean isPhoto() {
        return SOURCE_PHOTO.equals(source);
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("id", id)
                .put("createdAt", createdAt)
                .put("durationMs", durationMs)
                .put("transcript", transcript)
                .put("summaryJson", summaryJson)
                .put("source", source);
    }

    static Sermon fromJson(JSONObject o) {
        Sermon s = new Sermon();
        s.id = o.optString("id");
        s.createdAt = o.optLong("createdAt");
        s.durationMs = o.optLong("durationMs");
        s.transcript = o.optString("transcript");
        s.summaryJson = o.optString("summaryJson");
        s.source = o.optString("source", SOURCE_AUDIO);
        return s;
    }

    Summary summary() {
        return SummaryJson.parse(summaryJson);
    }

    String displayTitle() {
        Summary sm = summary();
        if (sm != null && !sm.titel.isEmpty()) return sm.titel;
        return (isPhoto() ? "Text vom " : "Predigt vom ") + Format.date(createdAt);
    }
}
