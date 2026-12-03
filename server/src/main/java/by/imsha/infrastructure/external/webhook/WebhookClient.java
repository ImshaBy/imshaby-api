package by.imsha.infrastructure.external.webhook;

import by.imsha.domain.dto.MassInfo;
import by.imsha.domain.dto.mapper.MassInfoMapper;
import by.imsha.infrastructure.persistence.mass.entity.Mass;
import by.imsha.properties.ImshaProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class WebhookClient {
    private final WebClient webClient = WebClient.builder().build();
    private final ImshaProperties properties;
    private final MassInfoMapper massInfoMapper;

    public Mono<String> send(String url, Mass mass) {
        return webClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + properties.getWebHookToken())
                .body(Mono.just(massInfoMapper.toMassInfo(mass)), MassInfo.class)
                .retrieve()
                .bodyToMono(String.class)
                .onErrorResume(error -> Mono.just("Error " + error.getMessage()));
    }
}
