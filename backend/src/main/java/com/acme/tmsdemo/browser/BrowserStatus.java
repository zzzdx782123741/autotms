package com.acme.tmsdemo.browser;

public enum BrowserStatus {
    LOGGED_OUT,
    STARTING,
    AWAITING_LOGIN,
    KEEP_ALIVE,
    HIBERNATED,
    COLLECTING,
    ALWAYS_ON,
    REAUTH_REQUIRED,
    FAILED
}
