package com.example.poc.hub.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
@EnableConfigurationProperties(HubProperties.class)
public class AppConfig {

  @Bean
  WebClient.Builder webClientBuilder() {
    return WebClient.builder();
  }
}
