package com.panda.service.impl;

import com.panda.system.application.service.impl.SystemMenuServiceImpl;
import com.panda.common.constant.CommonConstant;
import com.panda.common.constant.CommonStatusEnum;
import com.panda.common.constant.MenuTypeEnum;
import com.panda.common.exception.BusinessException;
import com.panda.system.domain.dto.menu.AddSystemMenuDTO;
import com.panda.system.domain.dto.menu.UpdateSystemMenuDTO;
import com.panda.system.domain.entity.SystemMenu;
import com.panda.system.application.service.SystemCacheInvalidationService;
import com.panda.system.application.service.SystemCacheService;
import com.panda.system.application.service.SystemRoleMenuService;
import com.panda.system.application.service.SystemRoleService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.Serializable;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import static com.panda.common.constant.CommonConstant.ID_ROOT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SystemMenuServiceImplTest {

    @Mock
    private SystemRoleMenuService systemRoleMenuService;
    @Mock
    private SystemRoleService systemRoleService;
    @Mock
    private SystemCacheService systemCacheService;
    @Mock
    private SystemCacheInvalidationService systemCacheInvalidationService;

    private CapturingSystemMenuService systemMenuService;

    @BeforeEach
    void setUp() {
        systemMenuService = new CapturingSystemMenuService(
                systemRoleMenuService,
                systemRoleService,
                systemCacheService,
                systemCacheInvalidationService
        );
    }

    @Test
    void rejectsExternalAndProtocolRelativeMenuPaths() {
        AddSystemMenuDTO externalPath = validMenuAddDto();
        externalPath.setPath("https://untrusted.example/route");
        BusinessException externalException = assertThrows(BusinessException.class,
                () -> systemMenuService.addSystemMenu(externalPath));
        assertEquals("顶级菜单路径必须是以 / 开头的站内路由！", externalException.getMessage());

        AddSystemMenuDTO protocolRelativePath = validMenuAddDto();
        protocolRelativePath.setPath("//untrusted.example/route");
        BusinessException protocolRelativeException = assertThrows(BusinessException.class,
                () -> systemMenuService.addSystemMenu(protocolRelativePath));
        assertEquals("顶级菜单路径必须是以 / 开头的站内路由！", protocolRelativeException.getMessage());
    }

    @Test
    void rejectsUnsafeExternalMenuUrls() {
        AddSystemMenuDTO linkDto = validMenuAddDto();
        linkDto.setLink("javascript:alert(1)");
        BusinessException linkException = assertThrows(BusinessException.class,
                () -> systemMenuService.addSystemMenu(linkDto));
        assertEquals("外链地址必须是内部绝对路由或 HTTP(S) 地址！", linkException.getMessage());

        AddSystemMenuDTO iframeDto = validMenuAddDto();
        iframeDto.setIframeSrc("//untrusted.example/embed");
        BusinessException iframeException = assertThrows(BusinessException.class,
                () -> systemMenuService.addSystemMenu(iframeDto));
        assertEquals("iframe 地址必须是内部绝对路由或 HTTP(S) 地址！", iframeException.getMessage());
    }

    @Test
    void rejectsUnsafeMenuRouteReferences() {
        AddSystemMenuDTO redirectDto = validMenuAddDto();
        redirectDto.setRedirect("https://untrusted.example/redirect");
        BusinessException redirectException = assertThrows(BusinessException.class,
                () -> systemMenuService.addSystemMenu(redirectDto));
        assertEquals("重定向路径必须是以 / 开头的站内路由！", redirectException.getMessage());

        AddSystemMenuDTO activePathDto = validMenuAddDto();
        activePathDto.setActivePath("javascript:alert(1)");
        BusinessException activePathException = assertThrows(BusinessException.class,
                () -> systemMenuService.addSystemMenu(activePathDto));
        assertEquals("激活菜单路径必须是以 / 开头的站内路由！", activePathException.getMessage());
    }

    @Test
    void appendParentMenusLoadsMissingParentsInBatchesByHierarchyLevel() throws Exception {
        SystemMenu firstLeaf = menu(10L, 2L);
        SystemMenu secondLeaf = menu(11L, 3L);
        systemMenuService.parentMenuLayers(
                List.of(menu(2L, 1L), menu(3L, 1L)),
                List.of(menu(1L, ID_ROOT))
        );

        List<SystemMenu> result = invokeAppendParentMenus(List.of(firstLeaf, secondLeaf));

        assertEquals(List.of(10L, 11L, 2L, 3L, 1L), result.stream().map(SystemMenu::getId).toList());
        assertEquals(2, systemMenuService.parentMenuBatchQueryCount);
        assertEquals(0, systemMenuService.getByIdCalls);
    }

    @SuppressWarnings("unchecked")
    private List<SystemMenu> invokeAppendParentMenus(List<SystemMenu> menus) throws Exception {
        Method method = SystemMenuServiceImpl.class.getDeclaredMethod("appendParentMenus", List.class);
        method.setAccessible(true);
        Object result = method.invoke(systemMenuService, menus);
        assertInstanceOf(List.class, result);
        return (List<SystemMenu>) result;
    }

    private static SystemMenu menu(Long id, Long parentId) {
        SystemMenu menu = new SystemMenu();
        menu.setId(id);
        menu.setParentId(parentId);
        return menu;
    }

    @Test
    void failedMenuCreationDoesNotInvalidateCaches() {
        systemMenuService.existsResults(false, false);
        systemMenuService.saveResult = false;

        assertFalse(systemMenuService.addSystemMenu(validAddDto()));

        verifyNoInteractions(systemCacheInvalidationService, systemRoleMenuService, systemRoleService, systemCacheService);
    }

    @Test
    void failedMenuUpdateDoesNotInvalidateCaches() {
        systemMenuService.existsResults(true, false, false);
        systemMenuService.updateResult = false;

        assertFalse(systemMenuService.updateSystemMenu(validUpdateDto(42L)));

        verifyNoInteractions(systemCacheInvalidationService, systemRoleMenuService, systemRoleService, systemCacheService);
    }

    @Test
    void failedMenuDeletionLeavesRoleRelationsAndCachesUntouched() {
        systemMenuService.existsResults(false, true);
        systemMenuService.removeResult = false;

        assertFalse(systemMenuService.deleteSystemMenu(42L));

        verifyNoInteractions(systemCacheInvalidationService, systemRoleMenuService, systemRoleService, systemCacheService);
    }

    @Test
    void successfulMenuDeletionRemovesRelationsAfterTheMenuAndThenInvalidatesCaches() {
        systemMenuService.existsResults(false, true);

        assertTrue(systemMenuService.deleteSystemMenu(42L));

        InOrder inOrder = inOrder(systemRoleMenuService, systemCacheInvalidationService);
        inOrder.verify(systemRoleMenuService).deleteByMenuId(42L);
        inOrder.verify(systemCacheInvalidationService).invalidateMenuDeleted(42L);
    }

    private static AddSystemMenuDTO validAddDto() {
        AddSystemMenuDTO dto = new AddSystemMenuDTO();
        dto.setName("菜单管理");
        dto.setType(MenuTypeEnum.DIR.getType());
        dto.setSort(1);
        dto.setParentId(ID_ROOT);
        dto.setPath("/menu-management");
        dto.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return dto;
    }

    private static AddSystemMenuDTO validMenuAddDto() {
        AddSystemMenuDTO dto = validAddDto();
        dto.setType(MenuTypeEnum.MENU.getType());
        return dto;
    }

    private static UpdateSystemMenuDTO validUpdateDto(Long id) {
        UpdateSystemMenuDTO dto = new UpdateSystemMenuDTO();
        dto.setId(id);
        dto.setName("菜单管理");
        dto.setType(MenuTypeEnum.DIR.getType());
        dto.setSort(1);
        dto.setParentId(ID_ROOT);
        dto.setPath("/menu-management");
        dto.setStatus(CommonStatusEnum.ENABLE.getStatus());
        return dto;
    }

    private static final class CapturingSystemMenuService extends SystemMenuServiceImpl {
        private final Deque<Boolean> existsResults = new ArrayDeque<>();
        private boolean saveResult = true;
        private boolean updateResult = true;
        private boolean removeResult = true;
        private final Deque<List<SystemMenu>> parentMenuLayers = new ArrayDeque<>();
        private int parentMenuBatchQueryCount;
        private int getByIdCalls;

        private CapturingSystemMenuService(SystemRoleMenuService systemRoleMenuService,
                                           SystemRoleService systemRoleService,
                                           SystemCacheService systemCacheService,
                                           SystemCacheInvalidationService systemCacheInvalidationService) {
            super(systemRoleMenuService, systemRoleService, systemCacheService, systemCacheInvalidationService);
        }

        private void existsResults(Boolean... results) {
            for (Boolean result : results) {
                existsResults.addLast(result);
            }
        }

        private void parentMenuLayers(List<SystemMenu>... layers) {
            for (List<SystemMenu> layer : layers) {
                parentMenuLayers.addLast(layer);
            }
        }

        @Override
        public SystemMenu getById(Serializable id) {
            getByIdCalls++;
            throw new AssertionError("appendParentMenus must not load parents one at a time");
        }

        @Override
        public List<SystemMenu> list(QueryWrapper queryWrapper) {
            parentMenuBatchQueryCount++;
            return parentMenuLayers.isEmpty() ? List.of() : parentMenuLayers.removeFirst();
        }

        @Override
        public boolean exists(QueryCondition queryCondition) {
            return existsResults.removeFirst();
        }

        @Override
        public boolean save(SystemMenu entity) {
            return saveResult;
        }

        @Override
        public boolean updateById(SystemMenu entity) {
            return updateResult;
        }

        @Override
        public boolean removeById(Serializable id) {
            return removeResult;
        }
    }
}
