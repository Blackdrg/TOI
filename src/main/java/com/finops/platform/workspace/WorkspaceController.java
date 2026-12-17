package com.finops.platform.workspace;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/workspace")
public class WorkspaceController {

    private final WorkspaceLayoutRepository layoutRepository;
    private final UserCommandHistoryRepository commandHistoryRepository;

    public WorkspaceController(
            WorkspaceLayoutRepository layoutRepository,
            UserCommandHistoryRepository commandHistoryRepository) {
        this.layoutRepository = layoutRepository;
        this.commandHistoryRepository = commandHistoryRepository;
    }

    @GetMapping("/layout")
    public ResponseEntity<WorkspaceLayout> getLayout(
            Authentication auth,
            @RequestHeader(value = "X-Tenant-Id", defaultValue = "DEFAULT") String tenantId) {
        String username = auth != null ? auth.getName() : "anonymous";
        return layoutRepository.findByTenantIdAndUsername(tenantId, username)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.ok(new WorkspaceLayout(
                        UUID.randomUUID().toString(),
                        tenantId,
                        username,
                        "2x2",
                        "obsidian",
                        "compact",
                        "[]",
                        "[]",
                        Instant.now()
                )));
    }

    @PutMapping("/layout")
    public ResponseEntity<WorkspaceLayout> saveLayout(
            Authentication auth,
            @RequestHeader(value = "X-Tenant-Id", defaultValue = "DEFAULT") String tenantId,
            @RequestBody Map<String, Object> body) {
        String username = auth != null ? auth.getName() : "anonymous";
        WorkspaceLayout layout = layoutRepository.findByTenantIdAndUsername(tenantId, username)
                .orElseGet(() -> new WorkspaceLayout(
                        UUID.randomUUID().toString(),
                        tenantId,
                        username,
                        "2x2",
                        "obsidian",
                        "compact",
                        "[]",
                        "[]",
                        Instant.now()
                ));

        String layoutMode = body.containsKey("layoutMode") ? String.valueOf(body.get("layoutMode")) : layout.getLayoutMode();
        String theme = body.containsKey("theme") ? String.valueOf(body.get("theme")) : layout.getTheme();
        String density = body.containsKey("density") ? String.valueOf(body.get("density")) : layout.getDensity();
        String panelsJson = body.containsKey("panelsJson") ? String.valueOf(body.get("panelsJson")) : layout.getPanelsJson();
        String launchpadJson = body.containsKey("launchpadJson") ? String.valueOf(body.get("launchpadJson")) : layout.getLaunchpadJson();

        layout.update(layoutMode, theme, density, panelsJson, launchpadJson, Instant.now());
        return ResponseEntity.ok(layoutRepository.save(layout));
    }

    @GetMapping("/commands")
    public ResponseEntity<List<UserCommandHistory>> getCommands(
            Authentication auth,
            @RequestHeader(value = "X-Tenant-Id", defaultValue = "DEFAULT") String tenantId) {
        String username = auth != null ? auth.getName() : "anonymous";
        return ResponseEntity.ok(
                commandHistoryRepository.findTop50ByTenantIdAndUsernameOrderByExecutedAtDesc(tenantId, username));
    }

    @PostMapping("/commands")
    public ResponseEntity<UserCommandHistory> recordCommand(
            Authentication auth,
            @RequestHeader(value = "X-Tenant-Id", defaultValue = "DEFAULT") String tenantId,
            @RequestBody Map<String, String> body) {
        String username = auth != null ? auth.getName() : "anonymous";
        String commandText = body.getOrDefault("commandText", "").trim();
        if (commandText.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        UserCommandHistory entry = new UserCommandHistory(tenantId, username, commandText, Instant.now());
        return ResponseEntity.ok(commandHistoryRepository.save(entry));
    }
}
