package com.finops.platform.chat;

import com.finops.platform.common.PageResult;
import com.finops.platform.security.TenantAccessService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.security.Principal;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/chat")
public class IbChatController {

    private final IbChatService chatService;
    private final TenantAccessService tenantAccessService;

    public IbChatController(IbChatService chatService, TenantAccessService tenantAccessService) {
        this.chatService = chatService;
        this.tenantAccessService = tenantAccessService;
    }

    @GetMapping("/channels")
    @PreAuthorize("isAuthenticated()")
    public List<IbChatChannel> listChannels(Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        return chatService.listChannels(tenantId);
    }

    @PostMapping("/channels")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public IbChatChannel createChannel(@Valid @RequestBody CreateChannelRequest req, Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        return chatService.createChannel(tenantId, req.name(), req.channelType(), principal.getName());
    }

    @GetMapping("/channels/{channelId}/messages")
    @PreAuthorize("isAuthenticated()")
    public PageResult<IbChatMessage> getMessages(
            @PathVariable String channelId,
            @PageableDefault(size = 50) Pageable pageable,
            Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        return chatService.getMessages(tenantId, channelId, pageable);
    }

    @PostMapping("/channels/{channelId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("isAuthenticated()")
    public IbChatMessage sendMessage(
            @PathVariable String channelId,
            @Valid @RequestBody SendMessageRequest req,
            Principal principal) {
        String tenantId = tenantAccessService.requireUser(principal.getName()).getTenantId();
        return chatService.sendMessage(tenantId, channelId, principal.getName(), req.body(), req.tickerTag());
    }

    public record CreateChannelRequest(@NotBlank String name, String channelType) {}

    public record SendMessageRequest(@NotBlank String body, String tickerTag) {}
}
