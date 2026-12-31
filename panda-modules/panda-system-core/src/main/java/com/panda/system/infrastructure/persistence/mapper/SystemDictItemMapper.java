package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.panda.system.infrastructure.persistence.dataobject.SystemDictItemDO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.ArrayList;
import java.util.List;

import static com.panda.system.infrastructure.persistence.dataobject.table.SystemDictItemDOTableDef.SYSTEM_DICT_ITEM_DO;
import static com.panda.system.infrastructure.persistence.dataobject.table.SystemDictTypeDOTableDef.SYSTEM_DICT_TYPE_DO;

@Mapper
public interface SystemDictItemMapper extends BaseMapper<SystemDictItemDO> {

    default List<QueryAllSystemDictVO> selectAllEnabledWithType() {
        return selectListByQueryAs(enabledWithTypeWrapper(), QueryAllSystemDictVO.class);
    }

    default FindSystemDictItemVO selectDetailById(Long id) {
        return selectOneByQueryAs(baseDictWrapper()
                .select(SYSTEM_DICT_ITEM_DO.REMARK)
                .where(SYSTEM_DICT_ITEM_DO.ID.eq(id)), FindSystemDictItemVO.class);
    }

    default List<DictDataVO> selectEnabledByTypeCode(String typeCode) {
        return selectListByQueryAs(enabledWithTypeWrapper()
                .where(SYSTEM_DICT_TYPE_DO.TYPE_CODE.eq(typeCode)), DictDataVO.class);
    }

    default List<DictDataVO> selectEnabledByTypeId(Long dictTypeId) {
        return selectListByQueryAs(enabledWithTypeWrapper()
                .where(SYSTEM_DICT_ITEM_DO.DICT_TYPE_ID.eq(dictTypeId)), DictDataVO.class);
    }

    /**
     * 字典项与字典类型的联查基础包装器（不含过滤条件）。
     */
    private QueryWrapper baseDictWrapper() {
        List<QueryColumn> columns = new ArrayList<>();
        columns.add(SYSTEM_DICT_ITEM_DO.ID.as("dictItemId"));
        columns.add(SYSTEM_DICT_ITEM_DO.DICT_TYPE_ID.as("dictTypeId"));
        columns.add(SYSTEM_DICT_TYPE_DO.TYPE_CODE.as("typeCode"));
        columns.add(SYSTEM_DICT_ITEM_DO.SORT);
        columns.add(SYSTEM_DICT_ITEM_DO.LABEL_ZH_CN.as("labelZhCn"));
        columns.add(SYSTEM_DICT_ITEM_DO.LABEL_EN.as("labelEn"));
        columns.add(SYSTEM_DICT_ITEM_DO.VALUE);
        columns.add(SYSTEM_DICT_ITEM_DO.TAG_TYPE.as("tagType"));
        columns.add(SYSTEM_DICT_ITEM_DO.STATUS);
        columns.add(SYSTEM_DICT_ITEM_DO.COLOR_TYPE.as("colorType"));
        columns.add(SYSTEM_DICT_ITEM_DO.CSS_CLASS.as("cssClass"));
        return QueryWrapper.create()
                .select(columns.toArray(new QueryColumn[0]))
                .from(SYSTEM_DICT_ITEM_DO)
                .innerJoin(SYSTEM_DICT_TYPE_DO).on(SYSTEM_DICT_ITEM_DO.DICT_TYPE_ID.eq(SYSTEM_DICT_TYPE_DO.ID));
    }

    private QueryWrapper enabledWithTypeWrapper() {
        return baseDictWrapper()
                .where(SYSTEM_DICT_ITEM_DO.STATUS.eq(0))
                .and(SYSTEM_DICT_TYPE_DO.STATUS.eq(0))
                .orderBy(SYSTEM_DICT_ITEM_DO.SORT, true)
                .orderBy(SYSTEM_DICT_ITEM_DO.ID, true);
    }
}
