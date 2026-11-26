package com.farmtomarket.notification.controller;

import java.util.UUID;

import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.farmtomarket.common.response.ApiResponse;
import com.farmtomarket.common.response.PageResponse;
import com.farmtomarket.notification.dto.NotificationResponse;
import com.farmtomarket.notification.service.NotificationService;
import com.farmtomarket.security.CurrentUser;

@Tag(name = "Notifications", description = "In-app notifications for buyers and farmers")
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final CurrentUser currentUser;

    @Operation(summary = "List the authenticated user's notifications")
    @GetMapping
    public ApiResponse<PageResponse<NotificationResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok("Notifications retrieved successfully",
                notificationService.list(currentUser.id(), page, size));
    }

    @Operation(summary = "Count the authenticated user's unread notifications")
    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount() {
        return ApiResponse.ok("Unread count retrieved successfully",
                notificationService.unreadCount(currentUser.id()));
    }

    @Operation(summary = "Mark a notification as read")
    @PatchMapping("/{id}/read")
    public ApiResponse<NotificationResponse> markRead(@PathVariable UUID id) {
        return ApiResponse.ok("Notification marked as read",
                notificationService.markRead(currentUser.id(), id));
    }

    @Operation(summary = "Mark all notifications as read")
    @PostMapping("/read-all")
    public ApiResponse<Integer> markAllRead() {
        return ApiResponse.ok("All notifications marked as read",
                notificationService.markAllRead(currentUser.id()));
    }
}
