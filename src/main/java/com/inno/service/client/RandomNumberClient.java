package com.inno.service.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class RandomNumberClient {

    private final RestClient restClient;

    public RandomNumberClient(
            RestClient.Builder builder,
            @Value("${random-number.api.base-url:https://www.random.org}") String baseUrl
    ) {
        this.restClient = builder
                .baseUrl(baseUrl)
                .build();
    }

    public int generateRandomNumber() {
        String response = restClient.get()
                .uri("/integers/?num=1&min=1&max=100&col=1&base=10&format=plain&rnd=new")
                .retrieve()
                .body(String.class);

        if (response == null || response.isBlank()) {
            throw new IllegalStateException(
                    "Random Number API returned empty response"
            );
        }

        return Integer.parseInt(response.trim());
    }
}