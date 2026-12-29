package com.panda.common.util;

import java.util.List;

/** Supplies dictionary labels without coupling spreadsheet support to a business module. */
public interface ExcelDictionaryProvider {
    List<String> getDictDataLabelList(String typeCode);
}
