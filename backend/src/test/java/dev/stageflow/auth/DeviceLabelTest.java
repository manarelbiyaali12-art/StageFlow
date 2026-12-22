package dev.stageflow.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DeviceLabelTest {

    private static final String CHROME_WIN = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    private static final String EDGE_WIN = CHROME_WIN + " Edg/124.0.0.0";
    private static final String FIREFOX_LINUX = "Mozilla/5.0 (X11; Linux x86_64; rv:125.0) Gecko/20100101 Firefox/125.0";
    private static final String SAFARI_MAC = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Safari/605.1.15";
    private static final String SAFARI_IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_4 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.4 Mobile/15E148 Safari/604.1";
    private static final String CHROME_ANDROID = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36";

    @Test
    void recognisesCommonBrowsersAndSystems() {
        assertThat(DeviceLabel.from(CHROME_WIN)).isEqualTo("Chrome · Windows");
        assertThat(DeviceLabel.from(FIREFOX_LINUX)).isEqualTo("Firefox · Linux");
        assertThat(DeviceLabel.from(SAFARI_MAC)).isEqualTo("Safari · macOS");
        assertThat(DeviceLabel.from(SAFARI_IPHONE)).isEqualTo("Safari · iOS");
        assertThat(DeviceLabel.from(CHROME_ANDROID)).isEqualTo("Chrome · Android");
    }

    @Test
    void edgeIsNotMistakenForChrome() {
        assertThat(DeviceLabel.from(EDGE_WIN)).isEqualTo("Edge · Windows");
    }

    @Test
    void missingOrUnreadableUserAgentFallsBackToAGenericLabel() {
        assertThat(DeviceLabel.from(null)).isEqualTo("Unknown device");
        assertThat(DeviceLabel.from("   ")).isEqualTo("Unknown device");
        assertThat(DeviceLabel.from("curl/8.5.0")).isEqualTo("Unknown device");
    }

    @Test
    void neverEchoesTheRawHeader() {
        String label = DeviceLabel.from(CHROME_WIN);
        assertThat(label).doesNotContain("Mozilla").doesNotContain("124.0").hasSizeLessThan(120);
    }
}
