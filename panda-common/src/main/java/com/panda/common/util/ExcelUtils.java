package com.panda.common.util;

import cn.idev.excel.FastExcel;
import cn.idev.excel.converters.longconverter.LongStringConverter;
import cn.idev.excel.context.AnalysisContext;
import cn.idev.excel.read.listener.ReadListener;
import cn.idev.excel.write.builder.ExcelWriterBuilder;
import cn.idev.excel.write.builder.ExcelWriterSheetBuilder;
import cn.idev.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.panda.common.exception.BusinessException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.nio.channels.SeekableByteChannel;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.apache.commons.compress.utils.SeekableInMemoryByteChannel;

/**
 * Excel 工具类 - 基于 FastExcel 优化升级
 */
public class ExcelUtils {

    private static final long MAX_XLSX_UNCOMPRESSED_BYTES = 64L * 1024 * 1024;
    private static final String CONTENT_TYPES_ENTRY = "[Content_Types].xml";
    private static final String WORKBOOK_ENTRY = "xl/workbook.xml";
    private static final String WORKSHEET_ENTRY_PREFIX = "xl/worksheets/";

    /**
     * 将列表以 Excel 响应给前端 - 基础版本
     *
     * @param response  响应
     * @param filename  文件名
     * @param sheetName Excel sheet 名
     * @param head      Excel head 头
     * @param data      数据列表
     * @param <T>       泛型，保证 head 和 data 类型的一致性
     * @throws IOException 写入失败的情况
     */
    public static <T> void write(HttpServletResponse response, String filename, String sheetName,
                                 Class<T> head, List<T> data) throws IOException {
        write(response, filename, sheetName, head, data, true);
    }

    /**
     * 将列表以 Excel 响应给前端 - 完整版本
     *
     * @param response         响应
     * @param filename         文件名
     * @param sheetName        Excel sheet 名
     * @param head             Excel head 头
     * @param data             数据列表
     * @param needLongConverter 是否需要Long类型转换器（解决精度丢失问题）
     * @param <T>              泛型，保证 head 和 data 类型的一致性
     * @throws IOException 写入失败的情况
     */
    public static <T> void write(HttpServletResponse response, String filename, String sheetName,
                                 Class<T> head, List<T> data, boolean needLongConverter) throws IOException {
        prepareDownloadResponse(response, filename);
        // 创建 ExcelWriterBuilder
        ExcelWriterBuilder writerBuilder = FastExcel.write(response.getOutputStream(), head)
                .autoCloseStream(false)
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                .registerWriteHandler(new SelectSheetWriteHandler(head));
        
        // 根据需要注册Long转换器，解决精度丢失问题
        if (needLongConverter) {
            writerBuilder.registerConverter(new LongStringConverter());
        }
        
        // 创建sheet并写入数据
        ExcelWriterSheetBuilder sheetBuilder = writerBuilder.sheet(sheetName);
        sheetBuilder.doWrite(data);
        
    }

    /**
     * 读取 Excel 文件内容
     *
     * @param file MultipartFile 文件
     * @param head 数据类型
     * @param <T>  泛型
     * @return 解析后的数据列表
     * @throws IOException 读取失败的情况
     */
    public static <T> List<T> read(MultipartFile file, Class<T> head, int maxRows) throws IOException {
        if (maxRows < 1) {
            throw new IllegalArgumentException("Excel 最大导入行数必须大于 0");
        }
        validateXlsx(file);

        List<T> rows = new ArrayList<>(Math.min(maxRows, 256));
        try (InputStream inputStream = file.getInputStream()) {
            FastExcel.read(inputStream, head, new ReadListener<T>() {
                @Override
                public void invoke(T row, AnalysisContext context) {
                    if (rows.size() >= maxRows) {
                        throw new BusinessException("单次最多导入 " + maxRows + " 条数据！");
                    }
                    rows.add(row);
                }

                @Override
                public void doAfterAllAnalysed(AnalysisContext context) {
                    // 数据在 invoke 中已收集。
                }
            }).autoCloseStream(false).sheet().doRead();
        }
        return rows;
    }

    private static void validateXlsx(MultipartFile file) throws IOException {
        String originalFilename = file == null ? null : file.getOriginalFilename();
        if (file == null || file.isEmpty() || originalFilename == null
                || !originalFilename.toLowerCase(Locale.ROOT).endsWith(".xlsx")) {
            throw new BusinessException("请上传 .xlsx 格式的 Excel 文件！");
        }

        boolean hasContentTypes = false;
        boolean hasWorkbook = false;
        boolean hasWorksheet = false;
        long uncompressedBytes = 0;
        try (SeekableByteChannel channel = new SeekableInMemoryByteChannel(file.getBytes());
             ZipFile zipFile = new ZipFile(channel)) {
            var entries = zipFile.getEntries();
            while (entries.hasMoreElements()) {
                ZipArchiveEntry entry = entries.nextElement();
                if (entry.isDirectory() || !zipFile.canReadEntryData(entry) || entry.getSize() < 0) {
                    throw new BusinessException("请上传有效的 .xlsx 格式 Excel 文件！");
                }

                String entryName = entry.getName();
                hasContentTypes |= CONTENT_TYPES_ENTRY.equals(entryName);
                hasWorkbook |= WORKBOOK_ENTRY.equals(entryName);
                hasWorksheet |= entryName.startsWith(WORKSHEET_ENTRY_PREFIX) && entryName.endsWith(".xml");

                uncompressedBytes = Math.addExact(uncompressedBytes, entry.getSize());
                if (uncompressedBytes > MAX_XLSX_UNCOMPRESSED_BYTES) {
                    throw new BusinessException("Excel 文件解压后的内容过大！");
                }
            }
        } catch (IOException | IllegalArgumentException | ArithmeticException e) {
            throw new BusinessException("请上传有效的 .xlsx 格式 Excel 文件！");
        }

        if (!hasContentTypes || !hasWorkbook || !hasWorksheet) {
            throw new BusinessException("请上传有效的 .xlsx 格式 Excel 文件！");
        }
    }

    /**
     * 写入多个Sheet的Excel文件
     *
     * @param response  响应
     * @param filename  文件名
     * @param sheetData 多个Sheet的数据，Map的key为sheetName，value为数据列表
     * @throws IOException 写入失败的情况
     */
    public static void writeMultiSheet(HttpServletResponse response, String filename,
                                      java.util.Map<String, MultiSheetData<?>> sheetData) throws IOException {
        prepareDownloadResponse(response, filename);
        // 创建 ExcelWriter
        try (var excelWriter = FastExcel.write(response.getOutputStream())
                .autoCloseStream(false)
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                .build()) {

            // 写入每个Sheet
            for (java.util.Map.Entry<String, MultiSheetData<?>> entry : sheetData.entrySet()) {
                String sheetName = entry.getKey();
                MultiSheetData<?> data = entry.getValue();
                
                var writerSheet = FastExcel.writerSheet(sheetName)
                        .head(data.getHeadClass())
                        .build();
                        
                // 如果需要Long转换器
                if (data.isNeedLongConverter()) {
                    excelWriter.write(data.getData(), writerSheet);
                } else {
                    excelWriter.write(data.getData(), writerSheet);
                }
            }
        }
        
    }

    private static void prepareDownloadResponse(HttpServletResponse response, String filename) {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + HttpUtils.encodeUtf8(normalizeFilename(filename))
                .replace("+", "%20"));
    }

    private static String normalizeFilename(String filename) {
        String normalized = filename == null ? "export" : filename.replaceAll("[\r\n]", "").trim();
        if (normalized.isEmpty()) {
            normalized = "export";
        }
        String lowerCaseName = normalized.toLowerCase(Locale.ROOT);
        if (lowerCaseName.endsWith(".xlsx")) {
            return normalized;
        }
        return normalized + ".xlsx";
    }

    /**
     * 多Sheet数据封装类
     */
    public static class MultiSheetData<T> {
        private final Class<T> headClass;
        private final List<T> data;
        private final boolean needLongConverter;

        public MultiSheetData(Class<T> headClass, List<T> data) {
            this(headClass, data, true);
        }

        public MultiSheetData(Class<T> headClass, List<T> data, boolean needLongConverter) {
            this.headClass = headClass;
            this.data = data;
            this.needLongConverter = needLongConverter;
        }

        public Class<T> getHeadClass() {
            return headClass;
        }

        public List<T> getData() {
            return data;
        }

        public boolean isNeedLongConverter() {
            return needLongConverter;
        }
    }

}
