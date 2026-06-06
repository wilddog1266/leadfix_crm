package com.leadfix.common.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private int loginCapacity = 5;
    private int loginRefillMinutes = 1;
    private int registerCapacity = 3;
    private int registerRefillMinutes = 1;
    private int refreshCapacity = 20;
    private int refreshRefillMinutes = 1;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getLoginCapacity() {
        return loginCapacity;
    }

    public void setLoginCapacity(int loginCapacity) {
        this.loginCapacity = loginCapacity;
    }

    public int getLoginRefillMinutes() {
        return loginRefillMinutes;
    }

    public void setLoginRefillMinutes(int loginRefillMinutes) {
        this.loginRefillMinutes = loginRefillMinutes;
    }

    public int getRegisterCapacity() {
        return registerCapacity;
    }

    public void setRegisterCapacity(int registerCapacity) {
        this.registerCapacity = registerCapacity;
    }

    public int getRegisterRefillMinutes() {
        return registerRefillMinutes;
    }

    public void setRegisterRefillMinutes(int registerRefillMinutes) {
        this.registerRefillMinutes = registerRefillMinutes;
    }

    public int getRefreshCapacity() {
        return refreshCapacity;
    }

    public void setRefreshCapacity(int refreshCapacity) {
        this.refreshCapacity = refreshCapacity;
    }

    public int getRefreshRefillMinutes() {
        return refreshRefillMinutes;
    }

    public void setRefreshRefillMinutes(int refreshRefillMinutes) {
        this.refreshRefillMinutes = refreshRefillMinutes;
    }
}
