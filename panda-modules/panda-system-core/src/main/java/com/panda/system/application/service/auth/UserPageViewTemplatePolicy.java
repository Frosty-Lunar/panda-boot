package com.panda.system.application.service.auth;

import com.panda.common.exception.BusinessException;
import com.panda.system.domain.vo.view.UserPageViewColumn;
import com.panda.system.domain.vo.view.UserPageViewTemplate;
import com.panda.system.domain.vo.view.ViewColumnAlign;
import com.panda.system.domain.vo.view.ViewColumnFieldType;
import com.panda.system.domain.vo.view.ViewDateFormat;
import com.panda.system.domain.vo.view.ViewNumberGrouping;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 页面视图模板的边界校验。
 */
@Component
public class UserPageViewTemplatePolicy {
    public static final int MAX_BYTES = 32_768;
    private static final int MAX_QUERY_FIELDS = 40;
    private static final int MAX_COLUMNS = 80;
    private static final int MAX_ORDER = 80;
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z][a-z0-9_-]{0,63}", Pattern.CASE_INSENSITIVE);
    private static final Pattern DICT_PATTERN = Pattern.compile("[a-z0-9_-]{1,64}", Pattern.CASE_INSENSITIVE);
    private static final Set<String> ROOT_FIELDS =
            Set.of("schemaVersion", "queryMode", "queryFields", "columns", "order");
    private static final Set<String> COLUMN_FIELDS = Set.of(
            "visible", "displayName", "fieldType", "dictType", "width", "decimals", "dateFormat",
            "numberGrouping", "numberScale", "align", "prefix", "suffix");
    /** 已合并进 date 的历史取值，读旧数据时归一，避免旧视图整份失效 */
    private static final String LEGACY_DATETIME_TYPE = "datetime";
    private static final Set<String> FIELD_TYPES = Set.copyOf(ViewColumnFieldType.codes());
    private static final Set<String> DATE_FORMATS = Set.copyOf(ViewDateFormat.codes());
    private static final Set<String> NUMBER_GROUPINGS = Set.copyOf(ViewNumberGrouping.codes());
    private static final Set<String> ALIGNS = Set.copyOf(ViewColumnAlign.codes());
    /** 前端展示用的小数位上限；再大没有展示意义，也便于限制落库取值 */
    private static final int MAX_DECIMALS = 6;
    /** 前缀 / 后缀是展示用的短标记，禁止放长文本或控制字符 */
    private static final int MAX_AFFIX_LENGTH = 16;
    /** 倍数用于单位换算，限制在合理区间并禁止 0 与负数 */
    private static final double MIN_NUMBER_SCALE = 0.000_001;
    private static final double MAX_NUMBER_SCALE = 1_000_000;
    private final ObjectMapper mapper;

    public UserPageViewTemplatePolicy(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    public void validatePageKey(String pageKey) {
        if (pageKey == null || !ID_PATTERN.matcher(pageKey).matches()) {
            throw invalid("pageKey");
        }
    }

    public UserPageViewTemplate parse(byte[] bytes) {
        if (bytes == null || bytes.length > MAX_BYTES) {
            throw new BusinessException(413, "页面视图模板不能超过 32KB");
        }
        JsonNode root;
        try {
            root = mapper.readTree(bytes);
        } catch (RuntimeException exception) {
            throw invalid("JSON");
        }
        if (root == null || !root.isObject() || !hasExactFields(root, ROOT_FIELDS)) {
            throw invalid("fields");
        }
        if (!root.path("schemaVersion").isInt() || root.path("schemaVersion").intValue() != 1) {
            throw invalid("schemaVersion");
        }
        String queryMode = root.path("queryMode").asString("basic");
        if (!Set.of("basic", "advanced").contains(queryMode)) {
            throw invalid("queryMode");
        }
        validateQueryFields(root.path("queryFields"));
        validateColumns(root.path("columns"));
        validateOrder(root.path("order"));
        UserPageViewTemplate template = mapper.treeToValue(root, UserPageViewTemplate.class);
        return new UserPageViewTemplate(
                template.schemaVersion(),
                queryMode,
                template.queryFields(),
                template.columns(),
                template.order());
    }

    public UserPageViewTemplate validate(UserPageViewTemplate template) {
        return parse(mapper.writeValueAsString(template).getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 读取已落库的模板：反序列化后做一次归一化再走同一套校验。
     *
     * <p>历史数据可能带已合并的字段类型，直接校验会整份失败并丢掉用户视图；
     * 这里先把旧编码改写为现行编码，坏 JSON 仍由调用方按空模板兜底。</p>
     */
    public UserPageViewTemplate read(String json) {
        UserPageViewTemplate template = mapper.readValue(json, UserPageViewTemplate.class);
        return validate(normalizeLegacy(template));
    }

    /** 把已合并的字段类型改写为现行编码，其余取值保持原样交给校验。 */
    private UserPageViewTemplate normalizeLegacy(UserPageViewTemplate template) {
        Map<String, UserPageViewColumn> columns = new LinkedHashMap<>();
        template.columns().forEach((columnId, column) ->
                columns.put(columnId, normalizeLegacy(column)));
        return new UserPageViewTemplate(
                template.schemaVersion(),
                template.queryMode(),
                template.queryFields(),
                columns,
                template.order());
    }

    private UserPageViewColumn normalizeLegacy(UserPageViewColumn column) {
        if (!LEGACY_DATETIME_TYPE.equals(column.fieldType())) {
            return column;
        }
        String dateFormat = column.dateFormat() != null
                ? column.dateFormat()
                : ViewDateFormat.DATE_TIME.code();
        return new UserPageViewColumn(
                column.visible(), column.displayName(), ViewColumnFieldType.DATE.code(),
                column.dictType(), column.width(), column.decimals(), dateFormat,
                column.numberGrouping(), column.numberScale(), column.align(),
                column.prefix(), column.suffix());
    }

    private void validateQueryFields(JsonNode values) {
        if (!values.isObject() || values.size() > MAX_QUERY_FIELDS) {
            throw invalid("queryFields");
        }
        for (Map.Entry<String, JsonNode> entry : values.properties()) {
            if (!ID_PATTERN.matcher(entry.getKey()).matches() || !entry.getValue().isBoolean()) {
                throw invalid("queryFields." + entry.getKey());
            }
        }
    }

    private void validateColumns(JsonNode values) {
        if (!values.isObject() || values.size() > MAX_COLUMNS) {
            throw invalid("columns");
        }
        for (Map.Entry<String, JsonNode> entry : values.properties()) {
            String columnId = entry.getKey();
            if (!ID_PATTERN.matcher(columnId).matches()) {
                throw invalid("columns." + columnId);
            }
            JsonNode column = entry.getValue();
            if (!column.isObject() || !hasExactFields(column, COLUMN_FIELDS)) {
                throw invalid("columns." + columnId);
            }
            JsonNode visible = column.path("visible");
            if (!visible.isMissingNode() && !visible.isBoolean()) {
                throw invalid("columns." + columnId + ".visible");
            }
            JsonNode displayName = column.path("displayName");
            if (!displayName.isMissingNode()) {
                String text = displayName.isString() ? displayName.asString().trim() : "";
                if (text.isEmpty() || text.length() > 40 || containsControlCharacter(text)) {
                    throw invalid("columns." + columnId + ".displayName");
                }
            }
            JsonNode fieldType = column.path("fieldType");
            if (!fieldType.isMissingNode() && (!fieldType.isString()
                    || !FIELD_TYPES.contains(fieldType.asString()))) {
                throw invalid("columns." + columnId + ".fieldType");
            }
            JsonNode dictType = column.path("dictType");
            if (!dictType.isMissingNode()
                    && (!dictType.isString() || !DICT_PATTERN.matcher(dictType.asString()).matches())) {
                throw invalid("columns." + columnId + ".dictType");
            }
            JsonNode width = column.path("width");
            if (!width.isMissingNode() && (!width.isIntegralNumber()
                    || width.intValue() < 48 || width.intValue() > 600)) {
                throw invalid("columns." + columnId + ".width");
            }
            JsonNode decimals = column.path("decimals");
            if (!decimals.isMissingNode() && (!decimals.isIntegralNumber()
                    || decimals.intValue() < 0 || decimals.intValue() > MAX_DECIMALS)) {
                throw invalid("columns." + columnId + ".decimals");
            }
            JsonNode dateFormat = column.path("dateFormat");
            if (!dateFormat.isMissingNode()
                    && (!dateFormat.isString() || !DATE_FORMATS.contains(dateFormat.asString()))) {
                throw invalid("columns." + columnId + ".dateFormat");
            }
            JsonNode numberGrouping = column.path("numberGrouping");
            if (!numberGrouping.isMissingNode()
                    && (!numberGrouping.isString() || !NUMBER_GROUPINGS.contains(numberGrouping.asString()))) {
                throw invalid("columns." + columnId + ".numberGrouping");
            }
            JsonNode align = column.path("align");
            if (!align.isMissingNode() && (!align.isString() || !ALIGNS.contains(align.asString()))) {
                throw invalid("columns." + columnId + ".align");
            }
            JsonNode numberScale = column.path("numberScale");
            if (!numberScale.isMissingNode()) {
                double scale = numberScale.isNumber() ? numberScale.asDouble() : Double.NaN;
                if (!Double.isFinite(scale) || scale < MIN_NUMBER_SCALE || scale > MAX_NUMBER_SCALE) {
                    throw invalid("columns." + columnId + ".numberScale");
                }
            }
            validateAffix(column, "prefix", columnId);
            validateAffix(column, "suffix", columnId);
        }
    }

    /** 前缀 / 后缀只用于展示，长度受限且不允许控制字符，避免把布局写坏。 */
    private void validateAffix(JsonNode column, String field, String columnId) {
        JsonNode value = column.path(field);
        if (value.isMissingNode()) {
            return;
        }
        if (!value.isString()) {
            throw invalid("columns." + columnId + "." + field);
        }
        String text = value.asString();
        if (text.trim().isEmpty() || text.length() > MAX_AFFIX_LENGTH || containsControlCharacter(text)) {
            throw invalid("columns." + columnId + "." + field);
        }
    }

    private void validateOrder(JsonNode values) {
        if (!values.isArray() || values.size() > MAX_ORDER) {
            throw invalid("order");
        }
        Set<String> seen = new HashSet<>();
        for (JsonNode item : values) {
            if (!item.isString() || !ID_PATTERN.matcher(item.asString()).matches()
                    || !seen.add(item.asString())) {
                throw invalid("order");
            }
        }
    }

    private static boolean hasExactFields(JsonNode node, Set<String> allowed) {
        Set<String> actual = new HashSet<>();
        for (String property : node.propertyNames()) {
            actual.add(property);
        }
        return allowed.containsAll(actual);
    }

    private static boolean containsControlCharacter(String value) {
        return value.chars().anyMatch(Character::isISOControl);
    }

    private static BusinessException invalid(String field) {
        return new BusinessException(400, "页面视图模板字段或取值无效：" + field);
    }
}
