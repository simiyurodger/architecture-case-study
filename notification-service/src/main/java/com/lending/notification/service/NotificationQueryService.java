package com.lending.notification.service;

import com.lending.data.repository.query.NotificationQueryRepository;
import com.lending.notification.dto.NotificationLogResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationQueryService {

    private final NotificationQueryRepository notificationQueryRepository;

    public List<NotificationLogResponse> getCustomerNotifications(UUID customerId) {
        return notificationQueryRepository.findLogsByCustomerId(customerId).stream()
                .map(NotificationLogResponse::from)
                .toList();
    }
}
