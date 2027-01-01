package com.finops.platform.surveillance;

import static org.assertj.core.api.Assertions.assertThat;

import com.finops.platform.common.BitemporalTimestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SurveillanceAlertsOrderTest {

    @Autowired
    private SurveillanceCaseRepository repository;

    @Autowired
    private SurveillanceAlertsQueryController controller;

    @Test
    @WithMockUser(roles = "COMPLIANCE_OFFICER")
    void listAlertsSortsByEventTimeDesc() {
        Instant now = Instant.now();
        repository.save(new SurveillanceCase(
                "CASE-OLD", SurveillanceRuleType.WASH_TRADE, "R1", "ACC-1", "NVDA", "t1",
                "LOW", "{}", "{}", new BitemporalTimestamp(now.minusSeconds(600), now)));
        repository.save(new SurveillanceCase(
                "CASE-NEW", SurveillanceRuleType.SPOOFING, "R1", "ACC-1", "AAPL", "t1",
                "HIGH", "{}", "{}", new BitemporalTimestamp(now, now)));
        repository.flush();

        Map<String, Object> result = controller.listAlerts(null, "", "", "", "", 0, 10);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) result.get("items");
        assertThat(items).hasSizeGreaterThanOrEqualTo(2);
        assertThat(items.get(0).get("CASE_ID")).isEqualTo("CASE-NEW");
    }
}
