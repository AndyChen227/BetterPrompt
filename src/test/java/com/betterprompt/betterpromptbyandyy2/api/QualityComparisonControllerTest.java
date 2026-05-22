package com.betterprompt.betterpromptbyandyy2.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class QualityComparisonControllerTest {

    private final QualityComparisonController controller = new QualityComparisonController();

    @Test
    void missingTokensBeforeReturnsBadRequest() {
        ResponseEntity<?> response = controller.compare(Map.of(
                "originalPrompt", "Explain arrays.",
                "optimizedPrompt", "Explain arrays briefly.",
                "tokensAfter", 4
        ));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatusCode.valueOf(400));
        assertThat(response.getBody()).isInstanceOfSatisfying(Map.class, body ->
                assertThat(body).containsEntry("error", "tokensBefore must be a number greater than 0"));
    }
}
