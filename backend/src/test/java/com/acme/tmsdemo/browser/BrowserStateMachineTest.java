package com.acme.tmsdemo.browser;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrowserStateMachineTest {
    private final BrowserStateMachine machine = new BrowserStateMachine();

    @Test
    void 按需模式登录后进入保活并最终休眠() {
        assertThat(machine.afterStarted(BrowserStatus.STARTING)).isEqualTo(BrowserStatus.AWAITING_LOGIN);
        assertThat(machine.afterLogin(BrowserStatus.AWAITING_LOGIN, BrowserMode.ON_DEMAND)).isEqualTo(BrowserStatus.KEEP_ALIVE);
        assertThat(machine.afterIdle(BrowserStatus.KEEP_ALIVE, BrowserMode.ON_DEMAND)).isEqualTo(BrowserStatus.HIBERNATED);
    }

    @Test
    void 常驻模式登录后保持运行() {
        assertThat(machine.afterLogin(BrowserStatus.AWAITING_LOGIN, BrowserMode.ALWAYS_ON)).isEqualTo(BrowserStatus.ALWAYS_ON);
        assertThat(machine.afterIdle(BrowserStatus.ALWAYS_ON, BrowserMode.ALWAYS_ON)).isEqualTo(BrowserStatus.ALWAYS_ON);
    }

    @Test
    void 登录失效进入补登且非法转换被拒绝() {
        assertThat(machine.reauthRequired(BrowserStatus.COLLECTING)).isEqualTo(BrowserStatus.REAUTH_REQUIRED);
        assertThatThrownBy(() -> machine.afterLogin(BrowserStatus.HIBERNATED, BrowserMode.ON_DEMAND))
            .isInstanceOf(IllegalStateException.class);
    }
}
