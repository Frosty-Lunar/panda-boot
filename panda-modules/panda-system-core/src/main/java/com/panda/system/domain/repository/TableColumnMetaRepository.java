package com.panda.system.domain.repository;

import com.panda.system.domain.vo.view.TableColumn;

import java.util.List;

/**
 * 库表列元数据仓储契约。
 */
public interface TableColumnMetaRepository {

    /** pageKey 未登记时返回空列表，不做查询。 */
    List<TableColumn> listByPageKey(String pageKey);
}
