package com.acme.tmsdemo.collection;

import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/exceptions")
public class CollectionExceptionController {
    private final CollectionExceptionRepository repository;
    private final CollectionExceptionService service;
    public CollectionExceptionController(CollectionExceptionRepository repository, CollectionExceptionService service) {
        this.repository = repository;
        this.service = service;
    }
    @GetMapping List<CollectionException> list() { return repository.findAllByOrderByCreatedAtDesc(); }
    @GetMapping("/{id}") CollectionException get(@PathVariable long id) {
        return repository.findById(id).orElseThrow(() -> new IllegalArgumentException("异常记录不存在"));
    }
    @PatchMapping("/{id}") CollectionException update(@PathVariable long id,
                                                        @RequestBody java.util.Map<String, Object> draft) {
        return service.updateDraft(id, draft);
    }
    @PostMapping("/{id}/resolve") CollectionException resolve(@PathVariable long id) {
        return service.resolve(id);
    }
}
