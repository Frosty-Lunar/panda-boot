package com.panda.system.interfaces.web.auth;

import com.panda.common.result.CommonResult;
import com.panda.security.auth.StpSystem;
import com.panda.system.domain.vo.view.UserPageViewTemplate;
import com.panda.system.application.service.auth.UserPageViewTemplatePolicy;
import com.panda.system.application.service.auth.UserPageViewTemplateService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@Validated
@RestController
@RequiredArgsConstructor
@Tag(name = "管理端 - 用户页面视图模板")
@RequestMapping("/system/view-templates")
public class SystemUserViewTemplateController {
    private final UserPageViewTemplateService service;
    private final UserPageViewTemplatePolicy policy;

    @GetMapping("/{pageKey}")
    public CommonResult<UserPageViewTemplate> get(@PathVariable String pageKey) {
        return CommonResult.data(service.get(StpSystem.getLoginIdAsLong(), pageKey));
    }

    @PutMapping(value = "/{pageKey}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CommonResult<UserPageViewTemplate> save(
            @PathVariable String pageKey,
            HttpServletRequest request) throws IOException {
        byte[] body = request.getInputStream().readNBytes(UserPageViewTemplatePolicy.MAX_BYTES + 1);
        return CommonResult.data(service.save(
                StpSystem.getLoginIdAsLong(), pageKey, policy.parse(body)));
    }

    @DeleteMapping("/{pageKey}")
    public CommonResult<UserPageViewTemplate> reset(
            @PathVariable String pageKey,
            @RequestParam(defaultValue = "all") String scope) {
        return CommonResult.data(service.reset(StpSystem.getLoginIdAsLong(), pageKey, scope));
    }
}
