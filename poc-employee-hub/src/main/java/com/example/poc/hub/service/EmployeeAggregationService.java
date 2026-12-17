package com.example.poc.hub.service;

import com.example.poc.hub.client.DownstreamClients;
import com.example.poc.hub.web.HubDtos.EmployeeAggregateResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class EmployeeAggregationService {

  private final DownstreamClients clients;

  public Mono<EmployeeAggregateResponse> getEmployee(UUID employeeId) {
    return Mono.zip(clients.getEmployee(employeeId), clients.getProjects(employeeId))
        .map(
            tuple ->
                EmployeeAggregateResponse.builder()
                    .id(tuple.getT1().getId())
                    .firstName(tuple.getT1().getFirstName())
                    .lastName(tuple.getT1().getLastName())
                    .salary(tuple.getT1().getSalary())
                    .dateOfBirth(tuple.getT1().getDateOfBirth())
                    .projects(tuple.getT2().getProjects())
                    .build());
  }
}
