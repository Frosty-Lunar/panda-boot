package com.panda.system.interfaces.web.auth;

import com.panda.common.result.CommonResult;
import com.panda.system.domain.vo.auth.UiPreferenceDocument;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.auth.UiPreferencePolicy;
import com.panda.system.application.service.auth.UiPreferenceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@Validated
@RestController
@RequiredArgsConstructor
@Tag(name = "管理端 - 个人界面偏好")
@RequestMapping("/system/auth/preferences")
public class SystemUiPreferenceController {
    private final UiPreferenceService service;
    private final UiPreferencePolicy policy;

    @GetMapping
    public CommonResult<UiPreferenceDocument> get() {
        return CommonResult.data(service.get(StpSystem.getLoginIdAsLong()));
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public CommonResult<UiPreferenceDocument> save(HttpServletRequest request) throws IOException {
        Long userId = StpSystem.getLoginIdAsLong();
        // Bound the input before JSON allocation, including chunked bodies without Content-Length.
        byte[] body = request.getInputStream().readNBytes(UiPreferencePolicy.MAX_BYTES + 1);
        return CommonResult.data(service.save(userId, policy.parse(body)));
    }

    @PostMapping("/reset/{scope}")
    public CommonResult<UiPreferenceDocument> reset(@PathVariable String scope) {
        return CommonResult.data(service.reset(StpSystem.getLoginIdAsLong(), scope));
    }
}
