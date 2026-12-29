package com.panda.common.util;

import com.panda.common.util.ExcelUtils;
import cn.idev.excel.FastExcel;
import cn.idev.excel.annotation.ExcelProperty;
import com.panda.common.exception.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ExcelUtilsTest {

    @Test
    void writesDownloadHeadersBeforeWritingXlsx() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ExcelUtils.write(response, "导出 报表.xlsx", "数据", ExportRow.class, List.of(new ExportRow("value")));

        assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;charset=UTF-8", response.getContentType());
        assertEquals("attachment;filename*=UTF-8''%E5%AF%BC%E5%87%BA%20%E6%8A%A5%E8%A1%A8.xlsx",
                response.getHeader("Content-Disposition"));
        assertTrue(response.getContentAsByteArray().length > 4);
        assertArrayEquals(new byte[]{'P', 'K', 3, 4}, java.util.Arrays.copyOf(response.getContentAsByteArray(), 4));
    }

    @Test
    void writesFormulaLikeTextAsAStringCell() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        ExcelUtils.write(response, "formula-safe", "数据", ExportRow.class, List.of(new ExportRow("=1+1")));

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var cell = workbook.getSheetAt(0).getRow(1).getCell(0);
            assertEquals(CellType.STRING, cell.getCellType());
            assertEquals("=1+1", cell.getStringCellValue());
        }
    }
    @Test
    void rejectsAZipFileThatOnlyPretendsToBeAnXlsxWorkbook() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zipOutputStream = new ZipOutputStream(output)) {
            zipOutputStream.putNextEntry(new ZipEntry("unrelated.txt"));
            zipOutputStream.write("not an Office workbook".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            zipOutputStream.closeEntry();
        }
        MockMultipartFile file = new MockMultipartFile("file", "users.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());

        BusinessException exception = assertThrows(BusinessException.class,
                () -> ExcelUtils.read(file, ExportRow.class, 10));

        assertEquals("请上传有效的 .xlsx 格式 Excel 文件！", exception.getMessage());
    }

    @Test
    void rejectsLegacyXlsExtensionBeforeParsing() {
        MockMultipartFile file = new MockMultipartFile("file", "users.xls", "application/vnd.ms-excel", new byte[]{1});

        BusinessException exception = assertThrows(BusinessException.class,
                () -> ExcelUtils.read(file, ExportRow.class, 10));

        assertEquals("请上传 .xlsx 格式的 Excel 文件！", exception.getMessage());
    }

    @Test
    void stopsReadingWhenTheConfiguredImportRowLimitIsExceeded() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        FastExcel.write(output, ExportRow.class).sheet("数据")
                .doWrite(List.of(new ExportRow("first"), new ExportRow("second")));
        MockMultipartFile file = new MockMultipartFile("file", "users.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", output.toByteArray());

        BusinessException exception = assertThrows(BusinessException.class,
                () -> ExcelUtils.read(file, ExportRow.class, 1));

        assertEquals("单次最多导入 1 条数据！", exception.getMessage());
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportRow {
        @ExcelProperty("值")
        private String value;
    }
}
