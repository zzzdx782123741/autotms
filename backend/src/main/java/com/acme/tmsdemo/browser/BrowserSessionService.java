package com.acme.tmsdemo.browser;

import com.acme.tmsdemo.system.ExternalSystem;
import com.acme.tmsdemo.system.ExternalSystemRepository;
import com.acme.tmsdemo.system.ExternalSystemService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class BrowserSessionService {
    private final ExternalSystemService systems;
    private final ExternalSystemRepository repository;
    private final BrowserRuntime runtime;
    private final BrowserStateMachine stateMachine = new BrowserStateMachine();
    private final Map<String, SessionView> sessions = new ConcurrentHashMap<>();

    public BrowserSessionService(ExternalSystemService systems, ExternalSystemRepository repository, BrowserRuntime runtime) {
        this.systems = systems;
        this.repository = repository;
        this.runtime = runtime;
    }

    @Transactional
    public SessionView start(long systemId) {
        ExternalSystem system = systems.get(systemId);
        system.setStatus(BrowserStatus.STARTING);
        BrowserRuntime.RuntimeHandle handle = runtime.start(systemId, system.getLoginUrl());
        system.setStatus(stateMachine.afterStarted(system.getStatus()));
        repository.save(system);
        String id = UUID.randomUUID().toString();
        SessionView view = new SessionView(id, systemId, system.getStatus(), handle.remoteUrl(),
            Instant.now(), Instant.now().plusSeconds(30 * 60L), handle.runtimeId(), null);
        sessions.put(id, view);
        return view;
    }

    @Transactional
    public SessionView complete(String id) {
        SessionView current = get(id);
        ExternalSystem system = systems.get(current.systemId());
        system.setStatus(stateMachine.afterLogin(system.getStatus(), system.getBrowserMode()));
        repository.save(system);
        String currentUrl = runtime.currentUrl(
            new BrowserRuntime.RuntimeHandle(current.runtimeId(), current.remoteUrl())).orElse(null);
        SessionView updated = current.withStatus(system.getStatus(), currentUrl);
        sessions.put(id, updated);
        return updated;
    }

    public SessionView get(String id) {
        SessionView session = sessions.get(id);
        if (session == null) throw new java.util.NoSuchElementException("浏览器会话不存在");
        return session;
    }

    public CurrentPageView captureCurrentPage(String id) {
        SessionView current = get(id);
        String currentUrl = runtime.currentUrl(
            new BrowserRuntime.RuntimeHandle(current.runtimeId(), current.remoteUrl()))
            .orElseThrow(() -> new IllegalArgumentException("无法读取远程浏览器当前页面，请确认浏览器已启动"));
        return new CurrentPageView(current.systemId(), currentUrl);
    }

    public record CurrentPageView(long systemId, String currentUrl) {}

    public record SessionView(String id, long systemId, BrowserStatus status, String remoteUrl,
                              Instant createdAt, Instant expiresAt, String runtimeId, String currentUrl) {
        SessionView withStatus(BrowserStatus next, String currentUrl) {
            return new SessionView(id, systemId, next, remoteUrl, createdAt, expiresAt, runtimeId, currentUrl);
        }
    }
}
