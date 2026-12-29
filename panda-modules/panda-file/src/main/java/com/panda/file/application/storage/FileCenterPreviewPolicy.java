package com.panda.file.application.storage;

import com.panda.file.domain.vo.filecenter.FileCenterPreviewCategory;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class FileCenterPreviewPolicy {

    private static final long MIB = 1024L * 1024L;
    private static final Set<String> DANGEROUS_MIME_TYPES = Set.of(
            "text/html", "application/xhtml+xml", "image/svg+xml",
            "application/javascript", "text/javascript", "application/x-shockwave-flash");
    private static final Map<String, FileCenterPreviewCategory> EXTENSIONS = Map.ofEntries(
            Map.entry("png", FileCenterPreviewCategory.IMAGE), Map.entry("jpg", FileCenterPreviewCategory.IMAGE),
            Map.entry("jpeg", FileCenterPreviewCategory.IMAGE), Map.entry("gif", FileCenterPreviewCategory.IMAGE),
            Map.entry("webp", FileCenterPreviewCategory.IMAGE), Map.entry("bmp", FileCenterPreviewCategory.IMAGE),
            Map.entry("pdf", FileCenterPreviewCategory.PDF), Map.entry("docx", FileCenterPreviewCategory.WORD),
            Map.entry("xlsx", FileCenterPreviewCategory.SHEET), Map.entry("xls", FileCenterPreviewCategory.SHEET),
            Map.entry("pptx", FileCenterPreviewCategory.SLIDE), Map.entry("txt", FileCenterPreviewCategory.TEXT),
            Map.entry("log", FileCenterPreviewCategory.TEXT), Map.entry("md", FileCenterPreviewCategory.TEXT),
            Map.entry("csv", FileCenterPreviewCategory.TEXT), Map.entry("json", FileCenterPreviewCategory.TEXT),
            Map.entry("xml", FileCenterPreviewCategory.TEXT), Map.entry("yaml", FileCenterPreviewCategory.TEXT),
            Map.entry("yml", FileCenterPreviewCategory.TEXT), Map.entry("java", FileCenterPreviewCategory.TEXT),
            Map.entry("ts", FileCenterPreviewCategory.TEXT), Map.entry("vue", FileCenterPreviewCategory.TEXT),
            Map.entry("css", FileCenterPreviewCategory.TEXT), Map.entry("sql", FileCenterPreviewCategory.TEXT),
            Map.entry("mp3", FileCenterPreviewCategory.AUDIO), Map.entry("wav", FileCenterPreviewCategory.AUDIO),
            Map.entry("ogg", FileCenterPreviewCategory.AUDIO), Map.entry("m4a", FileCenterPreviewCategory.AUDIO),
            Map.entry("mp4", FileCenterPreviewCategory.VIDEO), Map.entry("webm", FileCenterPreviewCategory.VIDEO));

    private FileCenterPreviewPolicy() {
    }

    public static PreviewDecision classify(String objectKey, String contentType, Long size) {
        String extension = extension(objectKey);
        String mime = normalizeMime(contentType);
        FileCenterPreviewCategory category = category(extension, mime);
        if (category == FileCenterPreviewCategory.UNSUPPORTED) {
            return new PreviewDecision(category, false, "该文件类型不支持在线预览");
        }
        if (DANGEROUS_MIME_TYPES.contains(mime) || isMacroDocument(extension)) {
            return new PreviewDecision(FileCenterPreviewCategory.UNSUPPORTED, false, "该文件类型不能安全地在线预览");
        }
        if (!mime.isEmpty() && !"application/octet-stream".equals(mime) && !mimeMatches(category, mime)) {
            return new PreviewDecision(FileCenterPreviewCategory.UNSUPPORTED, false, "文件扩展名与内容类型不匹配");
        }
        if (size != null && size > maxBytes(category)) {
            return new PreviewDecision(category, false, "文件超过在线预览大小限制");
        }
        return new PreviewDecision(category, true, null);
    }

    private static FileCenterPreviewCategory category(String extension, String mime) {
        if ("ogg".equals(extension) && mime.startsWith("video/")) {
            return FileCenterPreviewCategory.VIDEO;
        }
        return EXTENSIONS.getOrDefault(extension, FileCenterPreviewCategory.UNSUPPORTED);
    }

    public static String extension(String objectKey) {
        if (objectKey == null) {
            return "";
        }
        int slash = objectKey.lastIndexOf('/');
        int dot = objectKey.lastIndexOf('.');
        return dot > slash && dot < objectKey.length() - 1
                ? objectKey.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    private static boolean mimeMatches(FileCenterPreviewCategory category, String mime) {
        return switch (category) {
            case IMAGE -> mime.startsWith("image/") && !"image/svg+xml".equals(mime);
            case PDF -> "application/pdf".equals(mime);
            case WORD -> mime.contains("wordprocessingml");
            case SHEET -> mime.contains("spreadsheetml") || "application/vnd.ms-excel".equals(mime);
            case SLIDE -> mime.contains("presentationml");
            case TEXT -> mime.startsWith("text/") || mime.equals("application/json") || mime.endsWith("+json")
                    || mime.equals("application/xml") || mime.endsWith("+xml");
            case AUDIO -> mime.startsWith("audio/");
            case VIDEO -> mime.startsWith("video/");
            case UNSUPPORTED -> false;
        };
    }

    private static long maxBytes(FileCenterPreviewCategory category) {
        return switch (category) {
            case TEXT -> 2 * MIB;
            case IMAGE -> 20 * MIB;
            case PDF, WORD, SHEET, SLIDE -> 30 * MIB;
            case AUDIO -> 50 * MIB;
            case VIDEO -> 100 * MIB;
            case UNSUPPORTED -> 0;
        };
    }

    private static String normalizeMime(String contentType) {
        if (contentType == null) {
            return "";
        }
        int parameter = contentType.indexOf(';');
        return (parameter >= 0 ? contentType.substring(0, parameter) : contentType).trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isMacroDocument(String extension) {
        return Set.of("docm", "xlsm", "pptm").contains(extension);
    }

    public record PreviewDecision(FileCenterPreviewCategory category, boolean previewable, String disabledReason) {
    }
}
