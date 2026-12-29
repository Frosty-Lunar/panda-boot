package com.panda.api.log;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Login history HTTP shape, shared without a dependency on the log application module. */
public class LoginLogVO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private Long creator;
    private LocalDateTime createTime;
    private Long updater;
    private LocalDateTime updateTime;
    private Long userId;
    private String username;
    private String realName;
    private String loginIp;
    private String loginLocation;
    private String browser;
    private String os;
    private Integer loginType;
    private Integer loginStatus;
    private String loginMessage;
    private LocalDateTime loginTime;
    private LocalDateTime logoutTime;
    private Long duration;
    private String durationFormatted;
    private Boolean online;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getCreator() { return creator; }
    public void setCreator(Long creator) { this.creator = creator; }

    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }

    public Long getUpdater() { return updater; }
    public void setUpdater(Long updater) { this.updater = updater; }

    public LocalDateTime getUpdateTime() { return updateTime; }
    public void setUpdateTime(LocalDateTime updateTime) { this.updateTime = updateTime; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getRealName() { return realName; }
    public void setRealName(String realName) { this.realName = realName; }

    public String getLoginIp() { return loginIp; }
    public void setLoginIp(String loginIp) { this.loginIp = loginIp; }

    public String getLoginLocation() { return loginLocation; }
    public void setLoginLocation(String loginLocation) { this.loginLocation = loginLocation; }

    public String getBrowser() { return browser; }
    public void setBrowser(String browser) { this.browser = browser; }

    public String getOs() { return os; }
    public void setOs(String os) { this.os = os; }

    public Integer getLoginType() { return loginType; }
    public void setLoginType(Integer loginType) { this.loginType = loginType; }

    public Integer getLoginStatus() { return loginStatus; }
    public void setLoginStatus(Integer loginStatus) { this.loginStatus = loginStatus; }

    public String getLoginMessage() { return loginMessage; }
    public void setLoginMessage(String loginMessage) { this.loginMessage = loginMessage; }

    public LocalDateTime getLoginTime() { return loginTime; }
    public void setLoginTime(LocalDateTime loginTime) { this.loginTime = loginTime; }

    public LocalDateTime getLogoutTime() { return logoutTime; }
    public void setLogoutTime(LocalDateTime logoutTime) { this.logoutTime = logoutTime; }

    public Long getDuration() { return duration; }
    public void setDuration(Long duration) { this.duration = duration; }

    public String getDurationFormatted() { return durationFormatted; }
    public void setDurationFormatted(String durationFormatted) { this.durationFormatted = durationFormatted; }

    public Boolean getOnline() { return online; }
    public void setOnline(Boolean online) { this.online = online; }
}
