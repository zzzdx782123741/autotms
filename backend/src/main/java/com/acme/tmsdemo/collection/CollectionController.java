package com.acme.tmsdemo.collection;

import com.acme.tmsdemo.system.ExternalSystemService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class CollectionController {
    private final ExternalSystemService systems;
    private final BrowserCollectionRuntime runtime;
    private final CollectionPipelineService pipeline;
    private final CollectionRunRepository runs;

    public CollectionController(ExternalSystemService systems, BrowserCollectionRuntime runtime,
                                CollectionPipelineService pipeline, CollectionRunRepository runs) {
        this.systems = systems;
        this.runtime = runtime;
        this.pipeline = pipeline;
        this.runs = runs;
    }

    @PostMapping("/api/external-systems/{id}/probe")
    BrowserCollectionRuntime.ProbeResult probe(@PathVariable long id) {
        return runtime.probe(systems.get(id));
    }

    @PostMapping("/api/external-systems/{id}/collection-runs")
    CollectionRunResult collect(@PathVariable long id) {
        CollectionRun run = pipeline.execute(id, CollectionTrigger.MANUAL);
        return CollectionRunResult.from(run);
    }

    @GetMapping("/api/collection-runs")
    List<CollectionRun> runs() { return runs.findAllByOrderByStartedAtDesc(); }

    record CollectionRunResult(String status, int collectedCount, int successCount,
                               int exceptionCount, int pages, String error) {
        static CollectionRunResult from(CollectionRun run) {
            return new CollectionRunResult(run.getStatus().name(), run.getCollectedCount(),
                run.getSuccessCount(), run.getExceptionCount(), 1, run.getErrorMessage());
        }
    }
}
