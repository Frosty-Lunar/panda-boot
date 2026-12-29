package com.panda.system.application.service.auth;

import com.panda.system.domain.dto.auth.SystemLoginRequest;
import com.panda.system.domain.dto.auth.UpdatePasswordRequest;
import com.panda.system.domain.dto.auth.UpdateProfileRequest;
import com.panda.system.domain.vo.auth.SystemLoginResponse;
import com.panda.system.domain.vo.auth.SystemUserInfoResponse;
import com.panda.common.entity.PageParam;
import com.panda.common.entity.PageResult;
import com.panda.api.log.LoginLogVO;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/**
 * 管理端认证服务接口
 *
 * @author Panda
 */
public interface SystemAuthService {

    /**
     * 管理员登录
     */
    SystemLoginResponse login(SystemLoginRequest request, HttpServletRequest httpRequest);

    /**
     * 用 refreshToken 换取新的登录态（双 token 模式）。
     * 旧 refreshToken 一次性作废，返回新 accessToken + 新 refreshToken。
     */
    SystemLoginResponse refresh(String refreshToken, String deviceId, HttpServletRequest httpRequest);

    /**
     * 获取当前登录管理员信息
     */
    SystemUserInfoResponse getLoginUserInfo();

    /**
     * 获取权限码列表
     */
    List<String> getPermissionCodes();

    /**
     * 获取当前管理员自己的登录历史。
     */
    PageResult<LoginLogVO> getMyLoginLogs(PageParam pageParam);

    /**
     * 管理员退出
     */
    void logout();


    /**
     * 更新当前用户个人信息
     */
    void updateProfile(UpdateProfileRequest request);

    /**
     * 修改当前用户密码
     */
    void updatePassword(UpdatePasswordRequest request);
}
