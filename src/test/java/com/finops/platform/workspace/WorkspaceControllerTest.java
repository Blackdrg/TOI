package com.finops.platform.workspace;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class WorkspaceControllerTest {

    @Test
    void getAndSaveLayoutAndCommands() {
        WorkspaceLayoutRepository layoutRepo = mock(WorkspaceLayoutRepository.class);
        UserCommandHistoryRepository cmdRepo = mock(UserCommandHistoryRepository.class);

        when(layoutRepo.findByTenantIdAndUsername("T1", "trader")).thenReturn(Optional.empty());
        when(layoutRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cmdRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cmdRepo.findTop50ByTenantIdAndUsernameOrderByExecutedAtDesc("T1", "trader")).thenReturn(List.of());

        WorkspaceController controller = new WorkspaceController(layoutRepo, cmdRepo);
        var auth = new UsernamePasswordAuthenticationToken("trader", "n/a");

        ResponseEntity<WorkspaceLayout> def = controller.getLayout(auth, "T1");
        assertEquals(200, def.getStatusCode().value());
        assertEquals("2x2", def.getBody().getLayoutMode());

        ResponseEntity<WorkspaceLayout> saved = controller.saveLayout(auth, "T1", Map.of(
                "layoutMode", "1x2",
                "theme", "amber",
                "density", "standard",
                "panelsJson", "[{\"id\":\"p1\"}]"));
        assertEquals(200, saved.getStatusCode().value());
        assertEquals("amber", saved.getBody().getTheme());

        ResponseEntity<UserCommandHistory> cmd = controller.recordCommand(auth, "T1", Map.of("commandText", "NVDA RISK"));
        assertEquals(200, cmd.getStatusCode().value());
        assertEquals("NVDA RISK", cmd.getBody().getCommandText());
    }
}
