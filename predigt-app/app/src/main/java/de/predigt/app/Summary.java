package de.predigt.app;

import com.fasterxml.jackson.annotation.JsonClassDescription;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.ArrayList;
import java.util.List;

/** Strukturierte Zusammenfassung einer Predigt (wird von Claude als JSON geliefert). */
@JsonClassDescription("Zusammenfassung einer Predigt")
public class Summary {

    @JsonProperty("titel")
    @JsonPropertyDescription("Kurzer, treffender Titel der Predigt (max. 8 Wörter)")
    public String titel = "";

    @JsonProperty("prediger")
    @JsonPropertyDescription("Name des Predigers, falls genannt, sonst leerer String")
    public String prediger = "";

    @JsonProperty("bibelstellen")
    @JsonPropertyDescription("Zitierte oder ausgelegte Bibelstellen in deutscher Schreibweise, z. B. 'Johannes 3,16'")
    public List<String> bibelstellen = new ArrayList<>();

    @JsonProperty("kernaussage")
    @JsonPropertyDescription("Die zentrale Botschaft in einem Satz")
    public String kernaussage = "";

    @JsonProperty("hauptpunkte")
    @JsonPropertyDescription("Die 3 bis 5 Hauptpunkte der Predigt in ihrer Reihenfolge")
    public List<Punkt> hauptpunkte = new ArrayList<>();

    @JsonProperty("zusammenfassung")
    @JsonPropertyDescription("Zusammenfassung in 1 bis 3 kurzen Absätzen (Absätze mit \\n\\n trennen)")
    public String zusammenfassung = "";

    @JsonProperty("anwendung")
    @JsonPropertyDescription("2 bis 4 konkrete Anregungen für den Alltag, je ein kurzer Satz")
    public List<String> anwendung = new ArrayList<>();

    @JsonProperty("zitat")
    @JsonPropertyDescription("Ein prägnanter Satz aus der Predigt, möglichst wörtlich; leer, wenn keiner passt")
    public String zitat = "";

    public static class Punkt {
        @JsonProperty("titel")
        @JsonPropertyDescription("Überschrift des Punktes, 2 bis 6 Wörter")
        public String titel = "";

        @JsonProperty("text")
        @JsonPropertyDescription("Erklärung in 1 bis 2 Sätzen")
        public String text = "";
    }
}
