package dev.stageflow.student;

import dev.stageflow.shared.exception.ApiException;
import dev.stageflow.shared.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Fail closed when configured; production enables this by default. */
@Component
public class UploadScanService {
    private final boolean required;
    private final String host;
    private final int port;
    public UploadScanService(@Value("${stageflow.storage.scan-required:false}") boolean required,
                             @Value("${stageflow.storage.scan-host:}") String host,
                             @Value("${stageflow.storage.scan-port:3310}") int port) {
        this.required = required; this.host = host; this.port = port;
        if (required && (host.isBlank() || port < 1 || port > 65535))
            throw new IllegalArgumentException("CV scanner host and port must be configured");
    }
    public void verify(byte[] bytes) {
        if (!required) return;
        switch (ClamdClient.scan(host, port, bytes, 5000)) {
            case CLEAN -> { }
            case INFECTED -> throw new BadRequestException("unsafe-file", "The file did not pass the security scan.");
            case UNAVAILABLE -> throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "scan-unavailable", "File scanning is temporarily unavailable. Try again later.") {};
        }
    }
}
