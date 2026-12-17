package com.example.poc.hub.client;

import com.example.poc.hub.client.DownstreamDtos.CreateLeaveRequest;
import com.example.poc.hub.client.DownstreamDtos.HrEmployee;
import com.example.poc.hub.client.DownstreamDtos.LeaveResponse;
import com.example.poc.hub.client.DownstreamDtos.PmProjects;
import com.example.poc.hub.config.HubProperties;
import com.example.poc.hub.error.DownstreamException;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@Component
public class DownstreamClients {

  private final WebClient hrClient;
  private final WebClient pmClient;
  private final WebClient leavesClient;

  public DownstreamClients(HubProperties properties, WebClient.Builder webClientBuilder) {
    this.hrClient =
        webClientBuilder
            .clone()
            .baseUrl(properties.getServices().getHumanResourcesBaseUrl())
            .build();
    this.pmClient =
        webClientBuilder
            .clone()
            .baseUrl(properties.getServices().getProjectManagementBaseUrl())
            .build();
    this.leavesClient =
        webClientBuilder
            .clone()
            .baseUrl(properties.getServices().getEmployeeLeavesBaseUrl())
            .build();
  }

  public Mono<HrEmployee> getEmployee(UUID employeeId) {
    return get(hrClient, "human-resources", "/employees/" + employeeId, HrEmployee.class);
  }

  public Mono<PmProjects> getProjects(UUID employeeId) {
    return get(
        pmClient, "project-management", "/employees/" + employeeId + "/projects", PmProjects.class);
  }

  public Mono<LeaveResponse> createLeave(CreateLeaveRequest request) {
    return leavesClient
        .post()
        .uri("/leaves")
        .bodyValue(request)
        .retrieve()
        .bodyToMono(LeaveResponse.class)
        .onErrorMap(WebClientResponseException.class, e -> mapResponse("employee-leaves", e))
        .onErrorMap(
            WebClientRequestException.class,
            e -> new DownstreamException("employee-leaves", "employee-leaves call failed", e));
  }

  private <T> Mono<T> get(WebClient client, String service, String path, Class<T> type) {
    return client
        .get()
        .uri(path)
        .retrieve()
        .bodyToMono(type)
        .onErrorMap(WebClientResponseException.class, e -> mapResponse(service, e))
        .onErrorMap(
            WebClientRequestException.class,
            e -> new DownstreamException(service, service + " call failed", e));
  }

  private static DownstreamException mapResponse(String service, WebClientResponseException e) {
    return new DownstreamException(
        service,
        e.getStatusCode(),
        service + " returned " + e.getStatusCode().value() + ": " + e.getResponseBodyAsString());
  }
}
