package org.philimone.hds.forms.model.parsers;

import org.apache.commons.jexl3.JexlBuilder;
import org.apache.commons.jexl3.JexlEngine;
import org.apache.commons.jexl3.JexlExpression;
import org.apache.commons.jexl3.MapContext;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.philimone.hds.forms.model.FormValidationError;
import org.philimone.hds.forms.model.FormValidationResult;
import org.philimone.hds.forms.model.enums.ColumnDisplayStyle;
import org.philimone.hds.forms.model.enums.ColumnName;
import org.philimone.hds.forms.model.enums.ColumnType;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import mz.betainteractive.utilities.DateUtil;

/**
 * Robust Validator for HForm Excel files based on HFORM_VALIDATION_PLAN.md.
 */
public class ExcelFormValidator {
    private File excelFile;
    private byte[] bytesFile;
    private InputStream inputStreamFile;
    private FormValidationResult result;
    private JexlEngine jexlEngine;

    // Index maps
    private Map<String, ColumnType> columnTypes = new HashMap<>();
    private Set<String> optionListNames = new HashSet<>();
    private Set<String> repeatGroupNames = new HashSet<>();

    private ExcelFormValidator() {
        this.result = new FormValidationResult();
        this.jexlEngine = new JexlBuilder().create();
    }

    public ExcelFormValidator(File excelFile) {
        this();
        this.excelFile = excelFile;

    }

    public ExcelFormValidator(byte[] formBytes) {
        this();
        this.bytesFile = formBytes;
    }

    public ExcelFormValidator(InputStream inputStream) {
        this();
        this.inputStreamFile = inputStream;
    }

    private InputStream createInputStream() throws FileNotFoundException {
        if (this.inputStreamFile != null) {
            return inputStreamFile;
        } else if (this.excelFile != null) {
            return new FileInputStream(excelFile);
        } else if (this.bytesFile != null) {
            return new ByteArrayInputStream(bytesFile);
        }

        return null;
    }

    public FormValidationResult validate() {
        /*if (excelFile == null || !excelFile.exists()) {
            result.addError(new FormValidationError(FormValidationResult.Severity.FATAL, "validator.error.file_not_found", "ERR_FATAL", new Object[]{}));
            return result;
        }*/

        try (InputStream is = createInputStream()) {
            Workbook workbook = new XSSFWorkbook(is);
            
            // Pass 1: Structure and Indexing
            if (!validateStructure(workbook)) return result;
            
            indexingPass(workbook);
            
            // Pass 2 & 3 & 4: Detailed Validation, Logic, and Integrity
            validateSettings(workbook.getSheet(ColumnName.SHEET_SETTINGS.getCode()));
            validateOptions(workbook.getSheet(ColumnName.SHEET_OPTIONS.getCode()));
            validateColumns(workbook.getSheet(ColumnName.SHEET_COLUMNS.getCode()));
            
        } catch (Exception e) {
            result.addError(new FormValidationError(FormValidationResult.Severity.FATAL, "validator.error.fatal", "ERR_FATAL", new Object[]{e.getMessage()}));
        }

        return result;
    }

    private boolean validateStructure(Workbook workbook) {
        String[] requiredSheets = {ColumnName.SHEET_COLUMNS.getCode(), ColumnName.SHEET_OPTIONS.getCode(), ColumnName.SHEET_SETTINGS.getCode()};
        boolean valid = true;
        for (String sheetName : requiredSheets) {
            if (workbook.getSheet(sheetName) == null) {
                result.addError(new FormValidationError(FormValidationResult.Severity.FATAL, "validator.error.missing_sheet", "ERR_001", new Object[]{sheetName}));
                valid = false;
            }
        }
        return valid;
    }

    private void indexingPass(Workbook workbook) {
        // Index Columns
        Sheet colSheet = workbook.getSheet(ColumnName.SHEET_COLUMNS.getCode());
        Map<String, Integer> colHeaders = getHeaders(colSheet.getRow(0));
        if (colHeaders.containsKey(ColumnName.NAME.getCode())) {
            int nameIdx = colHeaders.get(ColumnName.NAME.getCode());
            int typeIdx = colHeaders.get(ColumnName.TYPE.getCode());
            int groupIdx = colHeaders.get(ColumnName.GROUP.getCode()) != null ? colHeaders.get(ColumnName.GROUP.getCode()) : -1;
            int repeatCountIdx = colHeaders.get(ColumnName.REPEAT_COUNT.getCode()) != null ? colHeaders.get(ColumnName.REPEAT_COUNT.getCode()) : -1;

            for (int i = 1; i <= colSheet.getLastRowNum(); i++) {
                Row row = colSheet.getRow(i);
                if (row == null) continue;
                String name = getCellValue(row.getCell(nameIdx));
                String typeStr = colHeaders.containsKey(ColumnName.TYPE.getCode()) ? getCellValue(row.getCell(typeIdx)) : "";
                String group = groupIdx != -1 ? getCellValue(row.getCell(groupIdx)) : "";
                String repeatCount = repeatCountIdx != -1 ? getCellValue(row.getCell(repeatCountIdx)) : "";

                if (!isEmpty(name)) {
                    ColumnType type = ColumnType.getFrom(typeStr);
                    columnTypes.put(name, type);
                }
                if (ColumnType.START_REPEAT.getCode().equals(typeStr) && !isEmpty(name)) repeatGroupNames.add(name);
            }
        }

        // Index Options
        Sheet optSheet = workbook.getSheet(ColumnName.SHEET_OPTIONS.getCode());
        Map<String, Integer> optHeaders = getHeaders(optSheet.getRow(0));
        if (optHeaders.containsKey(ColumnName.NAME.getCode())) {
            int nameIdx = optHeaders.get(ColumnName.NAME.getCode());
            for (int i = 1; i <= optSheet.getLastRowNum(); i++) {
                Row row = optSheet.getRow(i);
                if (row == null) continue;
                String listName = getCellValue(row.getCell(nameIdx));
                if (!isEmpty(listName)) optionListNames.add(listName);
            }
        }
    }

    private void validateSettings(Sheet sheet) {
        Map<String, Integer> headers = getHeaders(sheet.getRow(0));
        validateRequiredHeaders(headers, ColumnName.SHEET_SETTINGS.getCode(), new String[]{ColumnName.FORM_ID.getCode(), ColumnName.FORM_NAME.getCode()});
        if (result.hasErrors()) return;

        Row row = sheet.getRow(1);
        if (row == null) {
            result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_SETTINGS.getCode(), 1, 0, "validator.error.settings.missing_value", "ERR_031", new Object[]{ColumnName.FORM_ID.getCode()}));
            return;
        }

        // Validate mandatory values
        String[] required = {ColumnName.FORM_ID.getCode(), ColumnName.FORM_NAME.getCode()};
        for (String key : required) {
            String value = getCellValue(row.getCell(headers.get(key)));
            if (isEmpty(value)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_SETTINGS.getCode(), 1, headers.get(key), "validator.error.settings.missing_value", "ERR_031", new Object[]{key}));
            }
        }

        // Validate form_version if the column exists
        if (headers.containsKey(ColumnName.FORM_VERSION.getCode())) {
            String value = getCellValue(row.getCell(headers.get(ColumnName.FORM_VERSION.getCode())));
            // If it's a version, it might contain dots or numbers starting. Let's be more lenient or remove regex if not strictly required for ID rules.
            // But if it's supposed to be a name-like string:
            if (!isEmpty(value) && !value.matches("^[a-zA-Z0-9._-]*$")) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_SETTINGS.getCode(), 1, headers.get(ColumnName.FORM_VERSION.getCode()), "validator.error.settings.invalid_name", "ERR_013", new Object[]{value, ColumnName.FORM_VERSION.getCode()}));
            }
        }

        // form_id regex
        String formId = getCellValue(row.getCell(headers.get(ColumnName.FORM_ID.getCode())));
        if (!isEmpty(formId) && !formId.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_SETTINGS.getCode(), 1, headers.get(ColumnName.FORM_ID.getCode()), "validator.error.settings.invalid_name", "ERR_013", new Object[]{formId, ColumnName.FORM_ID.getCode()}));
        }

        // repeat_name integrity
        if (headers.containsKey(ColumnName.REPEAT_NAME.getCode())) {
            String repeatName = getCellValue(row.getCell(headers.get(ColumnName.REPEAT_NAME.getCode())));
            if (!isEmpty(repeatName) && !repeatGroupNames.contains(repeatName)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_SETTINGS.getCode(), 1, headers.get(ColumnName.REPEAT_NAME.getCode()), "validator.error.settings.invalid_repeat_name", "ERR_032", new Object[]{repeatName}));
            }
        }

        // repeat_xml_node format
        if (headers.containsKey(ColumnName.REPEAT_XML_NODE.getCode())) {
            String xmlNode = getCellValue(row.getCell(headers.get(ColumnName.REPEAT_XML_NODE.getCode())));
            if (!isEmpty(xmlNode) && !xmlNode.matches("^[a-zA-Z_][a-zA-Z0-9._-]*$")) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_SETTINGS.getCode(), 1, headers.get(ColumnName.REPEAT_XML_NODE.getCode()), "validator.error.settings.invalid_xml_node", "ERR_033", new Object[]{xmlNode}));
            }
        }
    }

    private void validateOptions(Sheet sheet) {
        Map<String, Integer> headers = getHeaders(sheet.getRow(0));
        validateRequiredHeaders(headers, ColumnName.SHEET_OPTIONS.getCode(), new String[]{ColumnName.NAME.getCode(), ColumnName.VALUE.getCode(), ColumnName.LABEL.getCode()});

        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String name = getCellValue(row.getCell(headers.get(ColumnName.NAME.getCode())));
            String val = getCellValue(row.getCell(headers.get(ColumnName.VALUE.getCode())));
            String lbl = getCellValue(row.getCell(headers.get(ColumnName.LABEL.getCode())));

            if (isEmpty(name) && isEmpty(val) && isEmpty(lbl)) continue;

            if (isEmpty(name)) result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_OPTIONS.getCode(), i, headers.get(ColumnName.NAME.getCode()), "validator.error.options.missing_value", "ERR_022", new Object[]{i + 1, ColumnName.NAME.getCode()}));
            if (isEmpty(val)) result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_OPTIONS.getCode(), i, headers.get(ColumnName.VALUE.getCode()), "validator.error.options.missing_value", "ERR_022", new Object[]{i + 1, ColumnName.VALUE.getCode()}));
            
            // The default label must have a value (it cannot be empty even if there are translations)
            if (isEmpty(lbl)) result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_OPTIONS.getCode(), i, headers.get(ColumnName.LABEL.getCode()), "validator.error.options.missing_value", "ERR_022", new Object[]{i + 1, ColumnName.LABEL.getCode()}));

            // Logic columns
            validateJexlField(row, headers, ColumnName.READONLY.getCode(), ColumnName.SHEET_OPTIONS.getCode(), i, ExpectedType.BOOLEAN);
            validateJexlField(row, headers, ColumnName.DISPLAY_CONDITION.getCode(), ColumnName.SHEET_OPTIONS.getCode(), i, ExpectedType.BOOLEAN);

            // Validate Label references
            Map<Integer, String> invHeaders = getInvertedHeaders(sheet.getRow(0));
            for (Map.Entry<Integer, String> headerEntry : invHeaders.entrySet()) {
                String headerName = headerEntry.getValue();
                int colIdx = headerEntry.getKey();
                String prefix = headerName.contains("::") ? headerName.substring(0, headerName.indexOf("::")) : headerName;

                if (prefix.equals(ColumnName.LABEL.getCode())) {
                    validateTextReferences(row, colIdx, headerName, ColumnName.SHEET_OPTIONS.getCode(), i);
                }
            }

            // Display style
            if (headers.containsKey(ColumnName.DISPLAY_STYLE.getCode())) {
                String style = getCellValue(row.getCell(headers.get(ColumnName.DISPLAY_STYLE.getCode())));
                if (!isEmpty(style) && ColumnDisplayStyle.getFrom(style) == null) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_OPTIONS.getCode(), i, headers.get(ColumnName.DISPLAY_STYLE.getCode()), "validator.error.columns.invalid_display_style", "ERR_016", new Object[]{i + 1, style}));
                }
            }
        }
    }

    private void validateColumns(Sheet sheet) {
        Map<String, Integer> headers = getHeaders(sheet.getRow(0));
        validateRequiredHeaders(headers, ColumnName.SHEET_COLUMNS.getCode(), new String[]{ColumnName.TYPE.getCode(), ColumnName.NAME.getCode(), ColumnName.LABEL.getCode()});

        Set<String> seenNames = new HashSet<>();
        Stack<RepeatGroupState> activeRepeats = new Stack<>();

        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) continue;

            String type = getCellValue(row.getCell(headers.get(ColumnName.TYPE.getCode())));
            String name = getCellValue(row.getCell(headers.get(ColumnName.NAME.getCode())));
            String lbl = headers.containsKey(ColumnName.LABEL.getCode()) ? getCellValue(row.getCell(headers.get(ColumnName.LABEL.getCode()))) : "";

            if (isEmpty(type) && isEmpty(name)) continue;

            // Name validation
            if (isEmpty(name)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.NAME.getCode()), "validator.error.columns.missing_value", "ERR_022", new Object[]{i+1, ColumnName.NAME.getCode()}));
            } else {
                boolean isStartRepeat = ColumnType.START_REPEAT.getCode().equals(type);
                boolean isEndRepeat = ColumnType.END_REPEAT.getCode().equals(type);
                boolean alreadySeen = seenNames.contains(name);

                if (isStartRepeat) {
                    activeRepeats.push(new RepeatGroupState(name, i));
                }

                if (isEndRepeat) {
                    if (activeRepeats.isEmpty()) {
                        // "end repeat" found without a matching "start repeat"
                        result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.NAME.getCode()), "validator.error.columns.invalid_repeat_end", "ERR_018", new Object[]{i + 1, name}));
                    } else {
                        RepeatGroupState startState = activeRepeats.pop();
                        if (!name.equals(startState.name)) {
                            result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.NAME.getCode()), "validator.error.columns.repeat_name_mismatch", "ERR_052", new Object[]{i + 1, name, startState.name, startState.rowIdx + 1}));
                        }
                    }
                }

                if (alreadySeen && !isEndRepeat) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.NAME.getCode()), "validator.error.columns.duplicate_name", "ERR_012", new Object[]{i + 1, name}));
                } else if (!name.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.NAME.getCode()), "validator.error.columns.invalid_name", "ERR_013", new Object[]{i + 1, name}));
                }
                
                // Only add to seenNames if it's not the end of a repeat (so we can still detect duplicates of the repeat name itself elsewhere)
                if (!isEndRepeat) {
                    seenNames.add(name);
                }
            }

            // Type validation
            if (isEmpty(type)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.TYPE.getCode()), "validator.error.columns.missing_value", "ERR_022", new Object[]{i+1, ColumnName.TYPE.getCode()}));
            } else if (!isValidColumnType(type)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.TYPE.getCode()), "validator.error.columns.invalid_type", "ERR_011", new Object[]{i + 1, type}));
            }

            // The default label must have a value (it cannot be empty even if there are translations)
            if (!ColumnType.END_REPEAT.getCode().equals(type) && isEmpty(lbl)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.LABEL.getCode()), "validator.error.columns.missing_value", "ERR_022", new Object[]{i + 1, ColumnName.LABEL.getCode()}));
            }

            // Options integrity
            if ((ColumnType.SELECT.getCode().equals(type) || ColumnType.MULTI_SELECT.getCode().equals(type))) {
                Integer optIdx = headers.get(ColumnName.OPTIONS.getCode());
                String optList = optIdx != null ? getCellValue(row.getCell(optIdx)) : "";
                if (isEmpty(optList)) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, optIdx != null ? optIdx : headers.get(ColumnName.TYPE.getCode()), "validator.error.columns.missing_option_list", "ERR_014", new Object[]{i + 1, type}));
                } else if (!optionListNames.contains(optList)) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, optIdx, "validator.error.columns.option_list_not_found", "ERR_015", new Object[]{i + 1, optList}));
                }
            }

            // Logic columns
            ColumnType colType = ColumnType.getFrom(type);
            ExpectedType varExpected = ExpectedType.ANY;
            if (colType != null) {
                if (colType == ColumnType.INTEGER || colType == ColumnType.DECIMAL) varExpected = ExpectedType.INTEGER;
                else if (colType == ColumnType.DATE || colType == ColumnType.DATETIME || colType == ColumnType.TIME) varExpected = ExpectedType.DATE;
                else if (colType == ColumnType.STRING || colType == ColumnType.BARCODE) varExpected = ExpectedType.STRING;
            }

            validateJexlField(row, headers, ColumnName.VALIDATION.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, ExpectedType.BOOLEAN);
            validateJexlField(row, headers, ColumnName.DEFAULT_VALUE.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, varExpected);
            validateJexlField(row, headers, ColumnName.CALCULATION.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, varExpected);
            validateJexlField(row, headers, ColumnName.DISPLAY_CONDITION.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, ExpectedType.BOOLEAN);
            validateJexlField(row, headers, ColumnName.READONLY.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, ExpectedType.BOOLEAN);
            validateJexlField(row, headers, ColumnName.HIDDEN.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, ExpectedType.BOOLEAN);
            validateJexlField(row, headers, ColumnName.REQUIRED.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, ExpectedType.BOOLEAN);
            validateJexlField(row, headers, ColumnName.REPEAT_COUNT.getCode(), ColumnName.SHEET_COLUMNS.getCode(), i, ExpectedType.INTEGER);
            
            // Display style
            if (headers.containsKey(ColumnName.DISPLAY_STYLE.getCode())) {
                String style = getCellValue(row.getCell(headers.get(ColumnName.DISPLAY_STYLE.getCode())));
                if (!isEmpty(style) && ColumnDisplayStyle.getFrom(style) == null) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), i, headers.get(ColumnName.DISPLAY_STYLE.getCode()), "validator.error.columns.invalid_display_style", "ERR_016", new Object[]{i + 1, style}));
                }
            }

            // Validate Labels - check reference variables
            Map<Integer, String> invHeaders = getInvertedHeaders(sheet.getRow(0));
            for (Map.Entry<Integer, String> headerEntry : invHeaders.entrySet()) {
                String headerName = headerEntry.getValue();
                int colIdx = headerEntry.getKey();
                String prefix = headerName.contains("::") ? headerName.substring(0, headerName.indexOf("::")) : headerName;

                if (prefix.equals(ColumnName.LABEL.getCode()) ||
                    prefix.equals(ColumnName.VALIDATION_MESSAGE.getCode()) ||
                    prefix.equals(ColumnName.GROUP_LABEL.getCode())) {

                    validateTextReferences(row, colIdx, headerName, ColumnName.SHEET_COLUMNS.getCode(), i);
                }
            }
        }

        // Final integrity check for unclosed repeats
        while (!activeRepeats.isEmpty()) {
            RepeatGroupState state = activeRepeats.pop();
            result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, ColumnName.SHEET_COLUMNS.getCode(), state.rowIdx, headers.get(ColumnName.NAME.getCode()), "validator.error.columns.unclosed_repeat", "ERR_053", new Object[]{state.rowIdx + 1, state.name}));
        }
    }

    private enum ExpectedType { BOOLEAN, INTEGER, DATE, STRING, ANY }

    private void validateJexlField(Row row, Map<String, Integer> headers, String fieldName, String sheetName, int rowIdx, ExpectedType expected) {
        Integer idx = headers.get(fieldName);
        if (idx == null) return;
        String expression = getCellValue(row.getCell(idx));
        if (isEmpty(expression)) return;

        // If it's repeat_count and it's a fixed number or $external, skip JEXL validation
        if ("repeat_count".equals(fieldName)) {
            if (expression.matches("^\\d+$") || "$external".equalsIgnoreCase(expression)) return;
        }

        // Reference Pass first
        Pattern pattern = Pattern.compile("\\$\\{([^}]+)\\}");
        Matcher matcher = pattern.matcher(expression);
        String expressionWithMockVars = expression;

        while (matcher.find()) {
            String var = matcher.group(1);
            if (!columnTypes.containsKey(var)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, rowIdx, idx, "validator.error.expression.invalid_ref", "ERR_041", new Object[]{rowIdx + 1, fieldName, var}));
            } else {
                ColumnType type = columnTypes.get(var);
                String mockValue = getMockValueForType(type);
                expressionWithMockVars = expressionWithMockVars.replace("${" + var + "}", mockValue);
            }
        }

        // Multi-Trial Evaluation Pass for external methods
        String[] callMocks = {"true", "1", "'2023-01-01'", "'mock'"};
        boolean anySuccess = false;
        String lastErrorMsg = null;
        Object lastEvalResult = null;

        for (String callMock : callMocks) {
            String trialExpression = expressionWithMockVars.replaceAll("call:.*?\\(.*?\\)", callMock);
            
            // Translation aliases
            String translated = trialExpression.replaceAll("(?i)\\band\\b", "&&")
                                          .replaceAll("(?i)\\bor\\b", "||")
                                          .replaceAll("(?<![<>=!])=(?![=])", "==")
                                          .replaceAll("<>", "!=");

            try {
                JexlExpression jexlExpr = jexlEngine.createExpression(translated);
                Object evalResult = jexlExpr.evaluate(new MapContext());
                
                if (isTypeMatch(evalResult, expected)) {
                    anySuccess = true;
                    break;
                }
                lastEvalResult = evalResult;
            } catch (Exception e) {
                lastErrorMsg = e.getMessage();
            }
        }

        if (!anySuccess) {
            if (lastErrorMsg != null) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, rowIdx, idx, "validator.error.expression.syntax", "ERR_040", new Object[]{rowIdx + 1, fieldName, lastErrorMsg}));
            } else {
                String foundType = lastEvalResult == null ? "null" : lastEvalResult.getClass().getSimpleName();
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, rowIdx, idx, "validator.error.expression.type_mismatch", "ERR_042", new Object[]{rowIdx + 1, fieldName, expected.name(), foundType}));
            }
        }
    }

    private void validateTextReferences(Row row, int colIdx, String headerName, String sheetName, int rowIdx) {
        String text = getCellValue(row.getCell(colIdx));
        if (isEmpty(text)) return;

        Pattern pattern = Pattern.compile("\\$\\{([^}]+)\\}");
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String var = matcher.group(1);
            if (!columnTypes.containsKey(var)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, rowIdx, colIdx, "validator.error.label.invalid_ref", "ERR_051", new Object[]{rowIdx + 1, headerName, var}));
            }
        }
    }

    private Map<Integer, String> getInvertedHeaders(Row row) {
        Map<Integer, String> map = new HashMap<>();
        if (row == null) return map;
        for (Cell cell : row) {
            String val = getCellValue(cell);
            if (!isEmpty(val)) {
                map.put(cell.getColumnIndex(), val.toLowerCase());
            }
        }
        return map;
    }

    private void validateHtml(String text, String sheetName, int rowIdx, int colIdx, String fieldName) {
        if (isEmpty(text)) return;

        // Strip variable references ${...} before checking HTML to avoid false positives
        String textToValidate = text.replaceAll("\\$\\{[^}]+\\}", "var");

        // Simple stack-based tag validation
        Stack<String> stack = new Stack<>();
        Pattern tagPattern = Pattern.compile("</?([a-zA-Z0-9]+)[^>]*>");
        Matcher matcher = tagPattern.matcher(textToValidate);

        Set<String> selfClosing = new HashSet<>(Arrays.asList("br", "hr", "img", "input", "link", "meta"));

        while (matcher.find()) {
            String fullTag = matcher.group(0);
            String tagName = matcher.group(1).toLowerCase();

            if (fullTag.startsWith("</")) {
                // End tag
                if (stack.isEmpty() || !stack.pop().equals(tagName)) {
                    result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, rowIdx, colIdx, "validator.error.columns.invalid_html", "ERR_019", new Object[]{rowIdx + 1, fieldName}));
                    return;
                }
            } else if (!fullTag.endsWith("/>") && !selfClosing.contains(tagName)) {
                // Start tag (that isn't self-closing)
                stack.push(tagName);
            }
        }

        if (!stack.isEmpty()) {
            result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, rowIdx, colIdx, "validator.error.columns.invalid_html", "ERR_019", new Object[]{rowIdx + 1, fieldName}));
        }
    }

    private boolean isTypeMatch(Object value, ExpectedType expected) {
        if (expected == ExpectedType.ANY) return true;
        if (value == null) return false;
        
        switch (expected) {
            case BOOLEAN: return value instanceof Boolean;
            case INTEGER: return value instanceof Number;
            case DATE:    return value instanceof String && DateUtil.isDate(value+"");
            case STRING:  return value instanceof String;
            default:      return true;
        }
    }

    private String getMockValueForType(ColumnType type) {
        if (type == ColumnType.INTEGER || type == ColumnType.DECIMAL) return "1";
        if (type == ColumnType.START_TIMESTAMP || type == ColumnType.END_TIMESTAMP || type == ColumnType.DATE || type == ColumnType.DATETIME) return "'2023-01-01'";
        return "'abc'";
    }

    private boolean isValidColumnType(String type) {
        return ColumnType.getFrom(type) != null;
    }

    private void validateRequiredHeaders(Map<String, Integer> headers, String sheetName, String[] required) {
        for (String req : required) {
            if (!headers.containsKey(req)) {
                result.addError(new FormValidationError(FormValidationResult.Severity.ERROR, sheetName, 0, 0, "validator.error." + sheetName + ".missing_header", "ERR_010", new Object[]{req}));
            }
        }
    }

    private Map<String, Integer> getHeaders(Row row) {
        Map<String, Integer> headers = new HashMap<>();
        if (row == null) return headers;
        for (Cell cell : row) {
            String val = getCellValue(cell);
            if (!isEmpty(val)) {
                // Handle localized headers like label::pt by taking the prefix
                String key = val.toLowerCase();
                if (key.contains("::")) {
                    key = key.substring(0, key.indexOf("::"));
                }
                if (!headers.containsKey(key)) {
                    headers.put(key, cell.getColumnIndex());
                }
            }
        }
        return headers;
    }

    private String getCellValue(Cell cell) {
        if (cell == null) return "";
        try {
            int cellType = cell.getCellType();
            if (cellType == Cell.CELL_TYPE_STRING) return cell.getStringCellValue().trim();
            if (cellType == Cell.CELL_TYPE_NUMERIC) {
                double val = cell.getNumericCellValue();
                if (val == (long) val) return String.valueOf((long) val);
                return String.valueOf(val);
            }
            if (cellType == Cell.CELL_TYPE_BOOLEAN) return String.valueOf(cell.getBooleanCellValue());
            return "";
        } catch (Exception e) {
            return "";
        }
    }

    private boolean isEmpty(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static class RepeatGroupState {
        String name;
        int rowIdx;

        RepeatGroupState(String name, int rowIdx) {
            this.name = name;
            this.rowIdx = rowIdx;
        }
    }
}
