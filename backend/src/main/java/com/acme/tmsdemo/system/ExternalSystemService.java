package com.acme.tmsdemo.system;

import com.acme.tmsdemo.browser.BrowserMode;
import com.acme.tmsdemo.security.SafeUrlValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ExternalSystemService {
    private final ExternalSystemRepository repository;
    private final SafeUrlValidator urlValidator;

    public ExternalSystemService(ExternalSystemRepository repository, SafeUrlValidator urlValidator) {
        this.repository = repository;
        this.urlValidator = urlValidator;
    }

    @Transactional
    public ExternalSystem create(String name, String loginUrl, String waybillUrl, BrowserMode mode) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("系统名称必填");
        if (repository.existsByTenantIdAndName("demo", name.trim())) throw new IllegalArgumentException("系统名称已存在");
        urlValidator.validate(loginUrl);
        if (waybillUrl != null && !waybillUrl.isBlank()) urlValidator.validate(waybillUrl);
        return repository.save(new ExternalSystem(name.trim(), loginUrl, waybillUrl, mode));
    }

    public ExternalSystem get(long id) {
        return repository.findById(id).orElseThrow(() -> new java.util.NoSuchElementException("外部系统不存在"));
    }

    @Transactional
    public ExternalSystem save(ExternalSystem system) {
        return repository.save(system);
    }

    public List<ExternalSystem> list() { return repository.findAll(); }

    @Transactional
    public ExternalSystem updateWaybillUrl(long id, String waybillUrl) {
        urlValidator.validate(waybillUrl);
        ExternalSystem system = get(id);
        system.setWaybillUrl(waybillUrl);
        return repository.save(system);
    }
}
