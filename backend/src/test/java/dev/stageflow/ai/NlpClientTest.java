package dev.stageflow.ai;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class NlpClientTest {
    @Test void disabledClientDoesNotCallNetwork() {
        var client = new NlpClient("", "", false, false);
        assertThat(client.match("Java SQL", List.of())).isEmpty();
        assertThat(client.extract(new byte[0])).isEmpty();
    }
    @Test void ocrRequiresConfiguredAntivirusAndToken() {
        assertThatThrownBy(() -> new NlpClient("http://ai-engine:8090", "x".repeat(32), true, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new NlpClient("http://ai-engine:8090", "short", false, true)).isInstanceOf(IllegalArgumentException.class);
    }
}
