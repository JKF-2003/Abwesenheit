package de.predigt.app;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;

/** Fasst ein Predigt-Transkript mit Claude zusammen. Muss im Hintergrund-Thread laufen. */
final class Summarizer {

    static final String MODEL = "claude-opus-5-5";

    private static final String SYSTEM = String.join("\n",
            "Du erstellst Predigt-Notizen für Gottesdienstbesucher.",
            "Du bekommst das Transkript einer Predigt. Es stammt aus einer automatischen Spracherkennung:",
            "Satzzeichen fehlen oft, Wörter (besonders Namen und Bibelstellen) können falsch erkannt sein,",
            "und am Anfang oder Ende können Teile des Gottesdienstes stehen, die nicht zur Predigt gehören",
            "(Begrüßung, Lieder, Ansagen) – lass diese weg.",
            "",
            "Regeln:",
            "- Gib wieder, was der Prediger gesagt hat. Erfinde keine Inhalte, Bibelstellen oder Zitate dazu.",
            "- Korrigiere offensichtliche Erkennungsfehler stillschweigend (z. B. 'Johannes drei sechzehn' → 'Johannes 3,16').",
            "- Schreibe auf Deutsch, klar und warm, ohne Floskeln. Kurze Sätze – die Notizen werden auch als Grafik gezeigt.",
            "- Wenn das Transkript zu kurz oder unverständlich ist, fasse zusammen, was erkennbar ist,",
            "  und sage das in der Zusammenfassung offen.");

    private final AnthropicClient client;

    Summarizer(String apiKey) {
        client = AnthropicOkHttpClient.builder().apiKey(apiKey).build();
    }

    Summary summarize(String transcript) throws SummarizeException {
        StructuredMessageCreateParams<Summary> params = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(16000L)
                // Falls die Anfrage von einem Sicherheitsfilter abgelehnt wird,
                // beantwortet automatisch ein passendes Ersatzmodell.
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .system(SYSTEM)
                .outputConfig(Summary.class)
                .addUserMessage("<transkript>\n" + transcript.trim() + "\n</transkript>")
                .build();

        StructuredMessage<Summary> msg;
        try {
            msg = client.beta().messages().create(params);
        } catch (UnauthorizedException | PermissionDeniedException e) {
            throw new SummarizeException("Der API-Schlüssel wurde abgelehnt. Bitte in den Einstellungen prüfen.", e);
        } catch (RateLimitException e) {
            throw new SummarizeException("Zu viele Anfragen gerade – bitte in einer Minute nochmal versuchen.", e);
        } catch (AnthropicServiceException e) {
            throw new SummarizeException("Fehler vom Claude-Dienst (" + e.statusCode() + "): " + e.getMessage(), e);
        } catch (AnthropicIoException e) {
            throw new SummarizeException("Keine Verbindung zum Internet oder zum Claude-Dienst.", e);
        }

        if (msg.stopReason().map(r -> r.equals(BetaStopReason.REFUSAL)).orElse(false)) {
            throw new SummarizeException("Claude konnte diese Predigt nicht zusammenfassen.", null);
        }
        if (msg.stopReason().map(r -> r.equals(BetaStopReason.MAX_TOKENS)).orElse(false)) {
            throw new SummarizeException("Die Antwort wurde abgeschnitten – bitte nochmal versuchen.", null);
        }
        return msg.content().stream()
                .flatMap(cb -> cb.text().stream())
                .map(t -> t.text())
                .findFirst()
                .orElseThrow(() -> new SummarizeException("Leere Antwort von Claude.", null));
    }

    static final class SummarizeException extends Exception {
        SummarizeException(String msg, Throwable cause) {
            super(msg, cause);
        }
    }
}
