package com.panda.system.application.service.cache;

import com.panda.common.constant.CacheConstant;

import com.panda.system.domain.entity.SystemUserRole;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.FindSystemDictTypeVO;
import com.panda.system.domain.vo.dict.GetAllSystemDictTypeVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.domain.vo.menu.FindSystemMenuVO;
import com.panda.system.domain.vo.menu.GetSystemMenuTreeVO;
import com.panda.system.domain.vo.menu.QuerySystemMenuVO;
import com.panda.system.domain.vo.role.FindSystemRoleVO;
import com.panda.system.domain.vo.role.GetAllSystemRoleVO;
import com.panda.system.domain.vo.role.SystemRoleVO;
import com.panda.system.domain.vo.auth.UiPreferenceDocument;
import com.panda.system.domain.vo.user.QuerySystemUserVO;
import com.panda.framework.cache.BusinessCacheType;

import java.util.List;
import java.util.Set;

/**
 * 系统业务缓存的值类型注册表。
 *
 * <p>每个缓存分区只允许一种稳定的 JSON 类型，避免 Redis 数据依赖运行时类名。</p>
 *
 * <h2>L1 存活时间分档</h2>
 * 分区声明的本地 TTL 只是「跨实例广播失败时的最长陈旧窗口」，不是数据新鲜度
 * 上限——正常路径靠写操作 afterCommit 精准失效 + Redis 广播。因此取舍原则是：
 * 广播可达时放宽无成本，广播不可达时收紧才不会放大故障。
 * <ul>
 *   <li>{@link #LOCAL_TTL_STATIC}：管理员低频改动、影响面限于展示（配置、字典）。</li>
 *   <li>{@link #LOCAL_TTL_SEMI_STATIC}：随管理操作变化，短窗口可接受（菜单、角色定义）。</li>
 *   <li>{@link #LOCAL_TTL_DYNAMIC}：与授权判定、本人操作直接相关，必须紧跟写操作
 *       （权限码、用户菜单树、本人偏好）。</li>
 * </ul>
 */
public final class SystemBusinessCacheTypes {

    /** 静态：仅管理员改动，广播失效之外允许较长兜底窗口。 */
    private static final long LOCAL_TTL_STATIC = 3600L;
    /** 准静态：随管理操作变化，保留短兜底窗口。 */
    private static final long LOCAL_TTL_SEMI_STATIC = 600L;
    /** 动态：参与鉴权判定或用户本人即改即生效，兜底窗口必须最短。 */
    private static final long LOCAL_TTL_DYNAMIC = 60L;

    private SystemBusinessCacheTypes() {
    }

    public static final BusinessCacheType<String> CONFIG_VALUE =
            BusinessCacheType.value(CacheConstant.CONFIG_VALUE, String.class, LOCAL_TTL_STATIC);

    public static final BusinessCacheType<UiPreferenceDocument> UI_PREFERENCE_DOCUMENT =
            BusinessCacheType.value(CacheConstant.UI_PREFERENCE, UiPreferenceDocument.class, LOCAL_TTL_DYNAMIC);

    public static final BusinessCacheType<QuerySystemUserVO> USER_INFO =
            BusinessCacheType.value(CacheConstant.USER_INFO, QuerySystemUserVO.class, LOCAL_TTL_SEMI_STATIC);
    public static final BusinessCacheType<Set<Long>> USER_ROLE_IDS =
            BusinessCacheType.set(CacheConstant.USER_ROLE_IDS, Long.class, LOCAL_TTL_DYNAMIC);
    public static final BusinessCacheType<List<SystemRoleVO>> USER_ROLES =
            BusinessCacheType.list(CacheConstant.USER_ROLES, SystemRoleVO.class, LOCAL_TTL_DYNAMIC);
    public static final BusinessCacheType<List<SystemUserRole>> USER_ROLE_RELATIONS =
            BusinessCacheType.list(CacheConstant.USER_ROLE_RELATIONS, SystemUserRole.class, LOCAL_TTL_DYNAMIC);
    public static final BusinessCacheType<List<String>> USER_PERMISSION_CODES =
            BusinessCacheType.list(CacheConstant.USER_PERMISSION_CODES, String.class, LOCAL_TTL_DYNAMIC);
    public static final BusinessCacheType<List<GetSystemMenuTreeVO>> USER_MENU_TREE =
            BusinessCacheType.list(CacheConstant.USER_MENU_TREE, GetSystemMenuTreeVO.class, LOCAL_TTL_DYNAMIC);

    public static final BusinessCacheType<FindSystemRoleVO> ROLE_INFO =
            BusinessCacheType.value(CacheConstant.ROLE_INFO, FindSystemRoleVO.class, LOCAL_TTL_SEMI_STATIC);
    public static final BusinessCacheType<List<GetAllSystemRoleVO>> ROLE_LIST_ENABLED =
            BusinessCacheType.list(CacheConstant.ROLE_LIST_ENABLED, GetAllSystemRoleVO.class, LOCAL_TTL_SEMI_STATIC);
    public static final BusinessCacheType<Set<Long>> ROLE_MENUS =
            BusinessCacheType.set(CacheConstant.ROLE_MENUS, Long.class, LOCAL_TTL_DYNAMIC);

    public static final BusinessCacheType<FindSystemMenuVO> MENU_INFO =
            BusinessCacheType.value(CacheConstant.MENU_INFO, FindSystemMenuVO.class, LOCAL_TTL_SEMI_STATIC);
    public static final BusinessCacheType<List<QuerySystemMenuVO>> MENU_LIST_ENABLED =
            BusinessCacheType.list(CacheConstant.MENU_LIST_ENABLED, QuerySystemMenuVO.class, LOCAL_TTL_SEMI_STATIC);

    public static final BusinessCacheType<FindSystemDictTypeVO> DICT_TYPE_INFO =
            BusinessCacheType.value(CacheConstant.DICT_TYPE_INFO, FindSystemDictTypeVO.class, LOCAL_TTL_STATIC);
    public static final BusinessCacheType<List<GetAllSystemDictTypeVO>> DICT_TYPE_LIST_ALL =
            BusinessCacheType.list(CacheConstant.DICT_TYPE_LIST_ALL, GetAllSystemDictTypeVO.class, LOCAL_TTL_STATIC);
    public static final BusinessCacheType<List<DictDataVO>> DICT_ITEM_LIST_BY_TYPE_ID =
            BusinessCacheType.list(CacheConstant.DICT_ITEM_LIST_BY_TYPE_ID, DictDataVO.class, LOCAL_TTL_STATIC);
    public static final BusinessCacheType<List<DictDataVO>> DICT_ITEM_LIST_BY_TYPE_CODE =
            BusinessCacheType.list(CacheConstant.DICT_ITEM_LIST_BY_TYPE_CODE, DictDataVO.class, LOCAL_TTL_STATIC);
    public static final BusinessCacheType<List<QueryAllSystemDictVO>> DICT_ITEM_ALL_ENABLED =
            BusinessCacheType.list(CacheConstant.DICT_ITEM_ALL_ENABLED, QueryAllSystemDictVO.class, LOCAL_TTL_STATIC);
    public static final BusinessCacheType<FindSystemDictItemVO> DICT_ITEM_INFO =
            BusinessCacheType.value(CacheConstant.DICT_ITEM_INFO, FindSystemDictItemVO.class, LOCAL_TTL_STATIC);
}