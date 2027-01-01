package com.finops.platform.audit;

import com.finops.platform.security.AesGcmEncryptionService;
import com.finops.platform.security.PlatformUserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private final AesGcmEncryptionService encryptionService;
    private final AuditLogService auditLogService;
    private final PlatformUserRepository userRepository;
    private final List<ChatMessageRecord> messages = new CopyOnWriteArrayList<>();

    public ChatController(
            AesGcmEncryptionService encryptionService,
            AuditLogService auditLogService,
            PlatformUserRepository userRepository) {
        this.encryptionService = encryptionService;
        this.auditLogService = auditLogService;
        this.userRepository = userRepository;
    }

    private String resolveTenant(Principal principal) {
        if (principal == null) return "TENANT-1";
        return userRepository.findById(principal.getName())
                .map(u -> u.getTenantId())
                .orElse("TENANT-1");
    }

    @PostMapping("/send")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public ChatMessageRecord send(@Valid @RequestBody ChatSendRequest request, Principal principal) {
        String sender = principal != null ? principal.getName() : "system";
        String tenantId = resolveTenant(principal);
        String messageId = "MSG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String ciphertext = encryptionService.encrypt(request.body());
        ChatMessageRecord record = new ChatMessageRecord(
                messageId,
                tenantId,
                sender,
                request.room(),
                ciphertext,
                Instant.now().toString()
        );
        messages.add(record);
        auditLogService.record(sender, "IB_CHAT_SENT", "CHAT", messageId, "room=" + request.room(), Instant.now());
        return record;
    }

    @GetMapping("/messages")
    @PreAuthorize("hasAnyRole('TRADER', 'OPS_MAKER', 'OPS_CHECKER', 'COMPLIANCE_OFFICER', 'ADMIN')")
    public List<ChatMessageRecord> listMessages(Principal principal) {
        String tenantId = resolveTenant(principal);
        return messages.stream()
                .filter(m -> tenantId.equals(m.tenantId()))
                .toList();
    }

    public record ChatSendRequest(@NotBlank String room, @NotBlank String body) {}
    public record ChatMessageRecord(String messageId, String tenantId, String sender, String room, String ciphertext, String sentAt) {}
}
