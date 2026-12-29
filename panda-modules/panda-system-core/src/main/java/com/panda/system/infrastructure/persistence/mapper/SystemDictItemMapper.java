package com.panda.system.infrastructure.persistence.mapper;

import com.panda.system.domain.entity.SystemDictItem;
import com.panda.system.domain.vo.dict.DictDataVO;
import com.panda.system.domain.vo.dict.FindSystemDictItemVO;
import com.panda.system.domain.vo.dict.QueryAllSystemDictVO;
import com.mybatisflex.core.BaseMapper;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.ArrayList;
import java.util.List;

import static com.panda.system.domain.entity.table.SystemDictItemTableDef.SYSTEM_DICT_ITEM;
import static com.panda.system.domain.entity.table.SystemDictTypeTableDef.SYSTEM_DICT_TYPE;

@Mapper
public interface SystemDictItemMapper extends BaseMapper<SystemDictItem> {

    default List<QueryAllSystemDictVO> selectAllEnabledWithType() {
        return selectListByQueryAs(enabledWithTypeWrapper(), QueryAllSystemDictVO.class);
    }

    default FindSystemDictItemVO selectDetailById(Long id) {
        return selectOneByQueryAs(baseDictWrapper()
                .select(SYSTEM_DICT_ITEM.REMARK)
                .where(SYSTEM_DICT_ITEM.ID.eq(id)), FindSystemDictItemVO.class);
    }

    default List<DictDataVO> selectEnabledByTypeCode(String typeCode) {
        return selectListByQueryAs(enabledWithTypeWrapper()
                .where(SYSTEM_DICT_TYPE.TYPE_CODE.eq(typeCode)), DictDataVO.class);
    }

    default List<DictDataVO> selectEnabledByTypeId(Long dictTypeId) {
        return selectListByQueryAs(enabledWithTypeWrapper()
                .where(SYSTEM_DICT_ITEM.DICT_TYPE_ID.eq(dictTypeId)), DictDataVO.class);
    }

    /**
     * 字典项与字典类型的联查基础包装器（不含过滤条件）。
     */
    private QueryWrapper baseDictWrapper() {
        List<QueryColumn> columns = new ArrayList<>();
        columns.add(SYSTEM_DICT_ITEM.ID.as("dictItemId"));
        columns.add(SYSTEM_DICT_ITEM.DICT_TYPE_ID.as("dictTypeId"));
        columns.add(SYSTEM_DICT_TYPE.TYPE_CODE.as("typeCode"));
        columns.add(SYSTEM_DICT_ITEM.SORT);
        columns.add(SYSTEM_DICT_ITEM.LABEL_ZH_CN.as("labelZhCn"));
        columns.add(SYSTEM_DICT_ITEM.LABEL_EN.as("labelEn"));
        columns.add(SYSTEM_DICT_ITEM.VALUE);
        columns.add(SYSTEM_DICT_ITEM.TAG_TYPE.as("tagType"));
        columns.add(SYSTEM_DICT_ITEM.STATUS);
        columns.add(SYSTEM_DICT_ITEM.COLOR_TYPE.as("colorType"));
        columns.add(SYSTEM_DICT_ITEM.CSS_CLASS.as("cssClass"));
        return QueryWrapper.create()
                .select(columns.toArray(new QueryColumn[0]))
                .from(SYSTEM_DICT_ITEM)
                .innerJoin(SYSTEM_DICT_TYPE).on(SYSTEM_DICT_ITEM.DICT_TYPE_ID.eq(SYSTEM_DICT_TYPE.ID));
    }

    private QueryWrapper enabledWithTypeWrapper() {
        return baseDictWrapper()
                .where(SYSTEM_DICT_ITEM.STATUS.eq(0))
                .and(SYSTEM_DICT_TYPE.STATUS.eq(0))
                .orderBy(SYSTEM_DICT_ITEM.SORT, true)
                .orderBy(SYSTEM_DICT_ITEM.ID, true);
    }
}
