package de.predigt.app;

import static org.junit.Assert.assertTrue;

import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;

import org.junit.Test;

/** Prüft, dass die Anfrage (inkl. JSON-Schema aus Summary) gebaut werden kann. */
public class RequestTest {
    @Test
    public void buildsStructuredRequest() {
        StructuredMessageCreateParams<Summary> p = MessageCreateParams.builder()
                .model(Summarizer.MODEL)
                .maxTokens(16000L)
                .fallbacksDefault()
                .outputConfig(Summary.class)
                .addUserMessage("test")
                .build();
        String body = p.rawParams()._body().toString();
        System.out.println(body);
        assertTrue(body.contains("hauptpunkte"));
    }
}
