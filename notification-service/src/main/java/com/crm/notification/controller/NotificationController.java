package com.crm.notification.controller;

import com.crm.notification.entity.Notification;
import com.crm.notification.service.NotificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/notifications","/api/v1/notifications"})
public class NotificationController {

    @Autowired
    private NotificationService notificationService;

    /**
     * POST /api/notifications/send
     * Used by workflow-service and other services to trigger notifications.
     */
    @PostMapping("/send")
    public ResponseEntity<Map<String, Object>> send(@RequestBody Map<String, Object> payload, @RequestHeader(value="Idempotency-Key",required=false) String key) {
        Map<String,Object> request=new java.util.LinkedHashMap<>(payload);
        if(key!=null){if(request.get("idempotencyKey")!=null&&!key.equals(request.get("idempotencyKey")))throw new IllegalArgumentException("Header and body idempotency keys must match");request.put("idempotencyKey",key);}
        return ResponseEntity.ok(notificationService.sendFromWorkflow(request));
    }

    /**
     * POST /api/notifications
     * Create and send a notification with full details.
     */
    @PostMapping
    public ResponseEntity<Notification> createNotification(@RequestBody Notification notification,@RequestHeader(value="Idempotency-Key",required=false) String key) {
        if(key!=null){if(notification.getIdempotencyKey()!=null&&!key.equals(notification.getIdempotencyKey()))throw new IllegalArgumentException("Header and body idempotency keys must match");notification.setIdempotencyKey(key);}
        return ResponseEntity.status(HttpStatus.CREATED).body(notificationService.sendNotification(notification));
    }

    @PostMapping("/admin/backfill-legacy")
    public Map<String,Object> backfillLegacy(@RequestBody(required=false) Map<String,Boolean> options){return notificationService.backfillLegacy(options==null||!Boolean.FALSE.equals(options.get("dryRun")));}

    @PostMapping("/access-request")
    public ResponseEntity<Notification> requestAccess(@RequestBody Map<String,String> request){return ResponseEntity.status(HttpStatus.CREATED).body(notificationService.requestAccess(request.get("message")));}

    /**
     * GET /api/notifications/user/{userId}
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<List<Notification>> getUserNotifications(@PathVariable Long userId) {
        return ResponseEntity.ok(notificationService.getUserNotifications(userId));
    }

    /**
     * GET /api/notifications/user/{userId}/unread
     */
    @GetMapping("/user/{userId}/unread")
    public ResponseEntity<List<Notification>> getUnread(@PathVariable Long userId) {
        return ResponseEntity.ok(notificationService.getUnreadNotifications(userId));
    }

    /**
     * GET /api/notifications/user/{userId}/unread-count
     */
    @GetMapping("/user/{userId}/unread-count")
    public ResponseEntity<Map<String, Object>> getUnreadCount(@PathVariable Long userId) {
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("unreadCount", notificationService.getUnreadCount(userId));
        return ResponseEntity.ok(result);
    }

    /**
     * PUT /api/notifications/{id}/read
     */
    @PutMapping("/{id}/read")
    public ResponseEntity<Notification> markAsRead(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markAsRead(id));
    }

    /**
     * PUT /api/notifications/user/{userId}/read-all
     */
    @PutMapping("/user/{userId}/read-all")
    public ResponseEntity<Void> markAllAsRead(@PathVariable Long userId) {
        notificationService.markAllAsRead(userId);
        return ResponseEntity.noContent().build();
    }
}
