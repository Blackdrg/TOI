package com.finops.platform.reconciliation;

import com.finops.platform.audit.AuditLogService;
import com.finops.platform.common.BitemporalTimestamp;
import jakarta.annotation.PostConstruct;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages training, versioning, and persistence of the logistic regression fail-risk model.
 */
@Service
public class FailRiskModelService {

    private final FailRiskPredictor predictor;
    private final FailRiskModelVersionRepository modelRepository;
    private final AuditLogService auditLogService;

    public FailRiskModelService(
            FailRiskPredictor predictor,
            FailRiskModelVersionRepository modelRepository,
            AuditLogService auditLogService) {
        this.predictor = predictor;
        this.modelRepository = modelRepository;
        this.auditLogService = auditLogService;
    }

    @PostConstruct
    void loadActiveModelIfPresent() {
        modelRepository.findTopByActiveTrueOrderByVersionNumberDesc().ifPresent(this::applyToPredictor);
    }

    @Transactional
    public FailRiskModelVersion trainAndPersistFromCsv(String csvDataset, double learningRate, int epochs, String actor) {
        List<FailRiskPredictor.FailFeatures> features = new java.util.ArrayList<>();
        List<Boolean> labels = new java.util.ArrayList<>();
        for (String raw : csvDataset.split("\\R")) {
            String line = raw.trim();
            if (line.isEmpty() || line.toLowerCase().startsWith("hasbreak,")) {
                continue;
            }
            String[] cols = line.split(",");
            features.add(new FailRiskPredictor.FailFeatures(
                    Boolean.parseBoolean(cols[0].trim()),
                    Boolean.parseBoolean(cols[1].trim()),
                    Boolean.parseBoolean(cols[2].trim()),
                    Boolean.parseBoolean(cols[3].trim()),
                    Double.parseDouble(cols[4].trim())));
            labels.add(Boolean.parseBoolean(cols[5].trim()));
        }
        return trainAndPersist(features, labels, learningRate, epochs, actor);
    }

    @Transactional
    public FailRiskModelVersion trainAndPersist(
            List<FailRiskPredictor.FailFeatures> samples,
            List<Boolean> failedLabels,
            double learningRate,
            int epochs,
            String actor) {
        predictor.fit(samples, failedLabels, learningRate, epochs);

        modelRepository.findTopByActiveTrueOrderByVersionNumberDesc().ifPresent(prev -> {
            prev.deactivate();
            modelRepository.save(prev);
        });

        int nextVersion = modelRepository.findTopByOrderByVersionNumberDesc()
                .map(v -> v.getVersionNumber() + 1)
                .orElse(1);

        String weightsStr = Arrays.stream(predictor.getWeightsSnapshot())
                .mapToObj(Double::toString)
                .collect(Collectors.joining(","));

        Instant now = Instant.now();
        FailRiskModelVersion saved = modelRepository.save(new FailRiskModelVersion(
                UUID.randomUUID().toString(),
                nextVersion,
                predictor.getInterceptSnapshot(),
                weightsStr,
                samples.size(),
                true,
                actor,
                new BitemporalTimestamp(now, now)));

        auditLogService.record(actor, "FAIL_RISK_MODEL_TRAINED", "FAIL_RISK_MODEL",
                saved.getModelVersionId(), "v" + nextVersion + "|n=" + samples.size(), now);
        return saved;
    }

    public FailRiskPredictor.Prediction predict(FailRiskPredictor.FailFeatures features) {
        return predictor.predict(features);
    }

    public void reloadFromDatabase() {
        modelRepository.findTopByActiveTrueOrderByVersionNumberDesc().ifPresent(this::applyToPredictor);
    }

    private void applyToPredictor(FailRiskModelVersion version) {
        double[] w = Arrays.stream(version.getWeightsJson().split(","))
                .mapToDouble(Double::parseDouble)
                .toArray();
        predictor.loadWeights(version.getIntercept(), w);
    }
}
