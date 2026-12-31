package com.panda.system.interfaces.web.auth;

import com.panda.common.result.CommonResult;
import com.panda.security.auth.StpSystem;
import com.panda.system.application.service.auth.UserSavedViewPolicy;
import com.panda.system.application.service.auth.UserSavedViewService;
import com.panda.system.domain.vo.view.UserSavedView;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;

@RestController
@RequiredArgsConstructor
@Tag(name = "管理端 - 用户筛选视图")
@RequestMapping("/system/saved-views")
public class SystemUserSavedViewController {
    private final UserSavedViewService service;
    private final UserSavedViewPolicy policy;

    @GetMapping("/{pageKey}")
    public CommonResult<List<UserSavedView>> list(@PathVariable String pageKey) {
        return CommonResult.data(service.list(StpSystem.getLoginIdAsLong(), pageKey));
    }

    @PostMapping(value = "/{pageKey}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CommonResult<UserSavedView> create(@PathVariable String pageKey, HttpServletRequest request) throws IOException {
        long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(service.create(userId, pageKey, parse(request, false)));
    }

    @PutMapping(value = "/{pageKey}/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CommonResult<UserSavedView> update(@PathVariable String pageKey, @PathVariable String id,
                                               HttpServletRequest request) throws IOException {
        long userId = StpSystem.getLoginIdAsLong();
        return CommonResult.data(service.update(userId, pageKey, id, parse(request, true)));
    }

    @DeleteMapping("/{pageKey}/{id}")
    public CommonResult<Boolean> delete(@PathVariable String pageKey, @PathVariable String id, @RequestParam int version) {
        return CommonResult.data(service.delete(StpSystem.getLoginIdAsLong(), pageKey, id, version));
    }

    private UserSavedViewPolicy.Edit parse(HttpServletRequest request, boolean update) throws IOException {
        return policy.parse(request.getInputStream().readNBytes(UserSavedViewPolicy.MAX_BYTES + 1), update);
    }
}
