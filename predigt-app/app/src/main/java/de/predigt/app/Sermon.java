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

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("id", id)
                .put("createdAt", createdAt)
                .put("durationMs", durationMs)
                .put("transcript", transcript)
                .put("summaryJson", summaryJson);
    }

    static Sermon fromJson(JSONObject o) {
        Sermon s = new Sermon();
        s.id = o.optString("id");
        s.createdAt = o.optLong("createdAt");
        s.durationMs = o.optLong("durationMs");
        s.transcript = o.optString("transcript");
        s.summaryJson = o.optString("summaryJson");
        return s;
    }

    Summary summary() {
        return SummaryJson.parse(summaryJson);
    }

    String displayTitle() {
        Summary sm = summary();
        if (sm != null && !sm.titel.isEmpty()) return sm.titel;
        return "Predigt vom " + Format.date(createdAt);
    }
}
