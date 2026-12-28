package ai.saathi.portal.security;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import tools.jackson.databind.json.JsonMapper;

@Component
@Profile("prod")
public class SmsHttpOtpProvider implements OtpProvider {
    private record SmsRequest(String to, String from, String message, String clientReference) {
    }

    private final URI endpoint;
    private final String apiKey;
    private final String senderId;
    private final HttpClient httpClient;
    private final JsonMapper jsonMapper;

    public SmsHttpOtpProvider(
            @Value("${app.sms.endpoint}") URI endpoint,
            @Value("${app.sms.api-key}") String apiKey,
            @Value("${app.sms.sender-id}") String senderId,
            JsonMapper jsonMapper) {
        if (!"https".equalsIgnoreCase(endpoint.getScheme())) {
            throw new IllegalArgumentException("The production SMS provider endpoint must use HTTPS.");
        }
        this.endpoint = endpoint;
        this.apiKey = apiKey;
        this.senderId = senderId;
        this.jsonMapper = jsonMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public void sendOtp(UUID challengeId, String phoneNumber, String code) {
        try {
            String payload = jsonMapper.writeValueAsString(new SmsRequest(
                    phoneNumber,
                    senderId,
                    "Your Saathi verification code is " + code + ". It expires in 5 minutes.",
                    challengeId.toString()));
            HttpRequest request = HttpRequest.newBuilder(endpoint)
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            HttpResponse<Void> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new SmsDeliveryException();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SmsDeliveryException();
        } catch (Exception exception) {
            if (exception instanceof SmsDeliveryException deliveryException) {
                throw deliveryException;
            }
            throw new SmsDeliveryException();
        }
    }

    public static class SmsDeliveryException extends RuntimeException {
        public SmsDeliveryException() {
            super("The SMS provider could not deliver the message.");
        }
    }
}
