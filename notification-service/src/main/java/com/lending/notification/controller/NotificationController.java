package com.lending.notification.controller;

import com.lending.notification.dto.NotificationLogResponse;
import com.lending.notification.service.NotificationQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationQueryService queryService;

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<List<NotificationLogResponse>> getNotificationsForCustomer(@PathVariable UUID customerId) {
        return ResponseEntity.ok(queryService.getCustomerNotifications(customerId));
    }
}
