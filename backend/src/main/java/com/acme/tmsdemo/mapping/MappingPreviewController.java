package com.acme.tmsdemo.mapping;

import com.acme.tmsdemo.collection.BrowserCollectionRuntime;
import com.acme.tmsdemo.system.ExternalSystemService;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
public class MappingPreviewController {
    private final ExternalSystemService systems;
    private final BrowserCollectionRuntime runtime;
    private final MappingVersionService versions;
    private final MappingEngine engine;

    public MappingPreviewController(ExternalSystemService systems, BrowserCollectionRuntime runtime,
                                    MappingVersionService versions, MappingEngine engine) {
        this.systems = systems;
        this.runtime = runtime;
        this.versions = versions;
        this.engine = engine;
    }

    @PostMapping("/api/external-systems/{systemId}/mapping-preview")
    MappingPreviewResponse preview(@PathVariable long systemId, @RequestBody MappingPreviewRequest request) {
        List<MappingRule> rules = request.rules() == null || request.rules().isEmpty()
            ? versions.active(systemId).rules() : request.rules();
        List<MappingSample> samples = new ArrayList<>();
        runtime.collect(systems.get(systemId)).stream().limit(2).forEach(raw -> {
            List<RuleResult> ruleResults = rules.stream().map(rule -> previewRule(raw, rule)).toList();
            try {
                samples.add(new MappingSample(raw, engine.map(raw, rules), null, ruleResults));
            } catch (RuntimeException exception) {
                samples.add(new MappingSample(raw, null,
                    exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage(),
                    ruleResults));
            }
        });
        List<String> errors = samples.stream().flatMap(sample -> {
            List<String> values = new ArrayList<>();
            if (sample.error() != null) values.add(sample.error());
            sample.ruleResults().stream().map(RuleResult::error).filter(java.util.Objects::nonNull).forEach(values::add);
            return values.stream();
        }).distinct().toList();
        return new MappingPreviewResponse(samples, new ValidationSummary(errors.isEmpty(), errors));
    }

    private RuleResult previewRule(Map<String, Object> raw, MappingRule rule) {
        Object input = raw.get(rule.sourceField());
        try {
            return new RuleResult(rule.sourceField(), rule.targetField(), input,
                engine.transformValue(input, rule), null);
        } catch (RuntimeException exception) {
            return new RuleResult(rule.sourceField(), rule.targetField(), input, null,
                exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage());
        }
    }

    record MappingPreviewRequest(List<MappingRule> rules) {}
    record MappingPreviewResponse(List<MappingSample> samples, ValidationSummary validation) {}
    record MappingSample(Map<String, Object> raw, Map<String, Object> canonical, String error,
                         List<RuleResult> ruleResults) {}
    record RuleResult(String sourceField, String targetField, Object input, Object output, String error) {}
    record ValidationSummary(boolean valid, List<String> errors) {}
}
