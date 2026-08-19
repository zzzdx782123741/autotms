package com.acme.tmsdemo.browser;

public class BrowserStateMachine {
    public BrowserStatus afterStarted(BrowserStatus current) {
        require(current, BrowserStatus.STARTING);
        return BrowserStatus.AWAITING_LOGIN;
    }

    public BrowserStatus afterLogin(BrowserStatus current, BrowserMode mode) {
        require(current, BrowserStatus.AWAITING_LOGIN);
        return mode == BrowserMode.ALWAYS_ON ? BrowserStatus.ALWAYS_ON : BrowserStatus.KEEP_ALIVE;
    }

    public BrowserStatus afterIdle(BrowserStatus current, BrowserMode mode) {
        if (mode == BrowserMode.ALWAYS_ON) {
            require(current, BrowserStatus.ALWAYS_ON);
            return BrowserStatus.ALWAYS_ON;
        }
        require(current, BrowserStatus.KEEP_ALIVE);
        return BrowserStatus.HIBERNATED;
    }

    public BrowserStatus reauthRequired(BrowserStatus current) {
        if (current != BrowserStatus.COLLECTING && current != BrowserStatus.ALWAYS_ON
            && current != BrowserStatus.KEEP_ALIVE) {
            throw new IllegalStateException("当前状态不能标记为需要补登: " + current);
        }
        return BrowserStatus.REAUTH_REQUIRED;
    }

    private void require(BrowserStatus actual, BrowserStatus expected) {
        if (actual != expected) {
            throw new IllegalStateException("非法浏览器状态转换: 期望 " + expected + "，实际 " + actual);
        }
    }
}
