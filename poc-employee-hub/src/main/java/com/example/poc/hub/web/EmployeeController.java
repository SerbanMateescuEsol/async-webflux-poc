package com.example.poc.hub.web;

import com.example.poc.hub.service.AuditedGatewayService;
import com.example.poc.hub.web.HubDtos.EmployeeAggregateResponse;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/employees")
@RequiredArgsConstructor
public class EmployeeController {

  private final AuditedGatewayService auditedGatewayService;

  @GetMapping("/{id}")
  public Mono<EmployeeAggregateResponse> getEmployee(@PathVariable UUID id) {
    return auditedGatewayService.getEmployee(id);
  }
}
