package com.example.poc.hub.service;

import com.example.poc.hub.client.DownstreamClients;
import com.example.poc.hub.client.DownstreamDtos.CreateLeaveRequest;
import com.example.poc.hub.client.DownstreamDtos.LeaveResponse;
import com.example.poc.hub.web.HubDtos.CreateEmployeeLeaveRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class EmployeeLeaveOrchestrationService {

  private final DownstreamClients clients;

  public Mono<LeaveResponse> createLeave(CreateEmployeeLeaveRequest request) {
    return Mono.zip(
            clients.getEmployee(request.getEmployeeId()),
            clients.getProjects(request.getEmployeeId()))
        .flatMap(
            tuple ->
                clients.createLeave(
                    CreateLeaveRequest.builder()
                        .employeeId(request.getEmployeeId())
                        .firstName(tuple.getT1().getFirstName())
                        .lastName(tuple.getT1().getLastName())
                        .projects(tuple.getT2().getProjects())
                        .leaveStartDate(request.getLeaveStartDate())
                        .leaveEndDate(request.getLeaveEndDate())
                        .build()));
  }
}
