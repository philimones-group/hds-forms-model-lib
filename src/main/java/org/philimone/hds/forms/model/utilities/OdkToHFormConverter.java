package org.philimone.hds.forms.model.utilities;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.*;
import org.philimone.hds.forms.model.enums.ColumnName;
import org.philimone.hds.forms.model.enums.ColumnType;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.*;

import mz.betainteractive.utilities.StringUtil;

/**
 * EXPERIMENTAL
 * Utility to convert ODK XLSForm files to HForm XLS structure.
 */
public class OdkToHFormConverter {

    private static final List<String> CENTERED_COLUMNS = Arrays.asList(
            "group", "type", "options", "repeat_count", "validation", "default_value", "calculation",
            "required", "readonly", "display_condition", "display_style", "hidden",
            "form_version", "repeat_name", "repeat_xml_node", "value"
    );

    public static void convertFile(File source, File target) throws IOException {
        FileInputStream fis = null;
        XSSFWorkbook odkWorkbook = null;
        XSSFWorkbook hFormWorkbook = null;
        FileOutputStream fos = null;

        try {
            fis = new FileInputStream(source);
            odkWorkbook = new XSSFWorkbook(fis);
            hFormWorkbook = new XSSFWorkbook();

            Styles styles = new Styles(hFormWorkbook);

            XSSFSheet odkSurvey = odkWorkbook.getSheet("survey");
            XSSFSheet odkChoices = odkWorkbook.getSheet("choices");
            XSSFSheet odkSettings = odkWorkbook.getSheet("settings");

            if (odkSurvey != null) {
                XSSFSheet sheet = hFormWorkbook.createSheet(ColumnName.SHEET_COLUMNS.getCode());
                sheet.createFreezePane(0, 1);
                convertSurvey(odkSurvey, sheet, styles);
                resizeColumns(sheet);
            }
            if (odkChoices != null) {
                XSSFSheet sheet = hFormWorkbook.createSheet(ColumnName.SHEET_OPTIONS.getCode());
                sheet.createFreezePane(0, 1);
                convertChoices(odkChoices, sheet, styles);
                resizeColumns(sheet);
            }
            if (odkSettings != null) {
                XSSFSheet sheet = hFormWorkbook.createSheet(ColumnName.SHEET_SETTINGS.getCode());
                sheet.createFreezePane(0, 1);
                convertSettings(odkSettings, sheet, styles);
                resizeColumns(sheet);
            }

            fos = new FileOutputStream(target);
            hFormWorkbook.write(fos);
        } finally {
            if (fis != null) try { fis.close(); } catch (IOException e) {}
            if (fos != null) try { fos.close(); } catch (IOException e) {}
        }
    }

    private static void resizeColumns(XSSFSheet sheet) {

        // 2. Find the max number of columns by checking the first row
        XSSFRow headerRow = sheet.getRow(0);
        if (headerRow == null) {
            return; // Sheet is empty, nothing to resize
        }

        int totalColumns = headerRow.getLastCellNum();

        // 3. Loop through each column index and auto-size it
        for (int i = 0; i < totalColumns; i++) {
            sheet.autoSizeColumn(i);
        }
    }

    private static void convertSurvey(Sheet odkSurvey, XSSFSheet hFormColumns, Styles styles) {
        Row odkHeader = odkSurvey.getRow(0);
        Map<String, Integer> odkColMap = getHeaderMap(odkHeader);

        Row hHeader = hFormColumns.createRow(0);
        List<String> hCols = Arrays.asList(
                ColumnName.GROUP.getCode(),
                ColumnName.GROUP_LABEL.getCode(),
                ColumnName.NAME.getCode(),
                ColumnName.TYPE.getCode(),
                ColumnName.OPTIONS.getCode(),
                ColumnName.REPEAT_COUNT.getCode(),
                ColumnName.LABEL.getCode(),
                ColumnName.VALIDATION.getCode(),
                ColumnName.VALIDATION_MESSAGE.getCode(),
                ColumnName.DEFAULT_VALUE.getCode(),
                ColumnName.CALCULATION.getCode(),
                ColumnName.REQUIRED.getCode(),
                ColumnName.READONLY.getCode(),
                ColumnName.DISPLAY_CONDITION.getCode(),
                ColumnName.DISPLAY_STYLE.getCode(),
                ColumnName.HIDDEN.getCode()
        );

        // Add localized headers
        Set<String> localizedHeaders = new TreeSet<>();
        for (String col : odkColMap.keySet()) {
            if (col.contains("::")) localizedHeaders.add(col);
        }
        
        List<String> finalHCols = new ArrayList<>(hCols);
        for (String loc : localizedHeaders) {
            String mapped = mapLocalizedHeader(loc);
            String colName = getColumnNameFrom(loc);
            if (mapped != null && !finalHCols.contains(mapped) && hCols.contains(colName)) {
                //put at the end of last localized header
                int lastIndex = -1;
                for (int i = 0; i < finalHCols.size(); i++) {
                    if (finalHCols.get(i).startsWith(colName)) {
                        lastIndex = i;
                    } else if (lastIndex != -1) {
                        break;
                    }
                }
                finalHCols.add(lastIndex+1, mapped);
            }
        }

        for (int i = 0; i < finalHCols.size(); i++) {
            Cell cell = hHeader.createCell(i);
            cell.setCellValue(finalHCols.get(i));
            cell.setCellStyle(styles.headerStyle);
        }

        String currentGroup = "";
        String currentGroupLabel = "";
        Stack<String> repeatNames = new Stack<>();
        int hRowIdx = 1;

        for (int i = 1; i <= odkSurvey.getLastRowNum(); i++) {
            Row odkRow = odkSurvey.getRow(i);
            if (odkRow == null) continue;

            String type = getCellValue(odkRow, odkColMap, "type");
            String name = getCellValue(odkRow, odkColMap, "name");

            if (type == null || type.trim().isEmpty()) continue;
            type = type.trim();

            if (type.startsWith("begin group")) {
                currentGroup = (name != null && !name.isEmpty()) ? name : "group_" + i;
                currentGroupLabel = getCellValue(odkRow, odkColMap, "label");
                continue;
            }
            if (type.equals("end group")) {
                currentGroup = "";
                currentGroupLabel = "";
                continue;
            }

            if (type.equals("begin repeat")) {
                if (name == null || name.isEmpty()) name = "repeat_" + i;
                repeatNames.push(name);
            }

            if (type.equals("end repeat")) {
                name = repeatNames.isEmpty() ? "end_repeat_" + i : repeatNames.pop();
            }

            if (name == null || name.trim().isEmpty()) {
                if (type.equals("note")) {
                    name = "note_" + i;
                } else {
                    continue;
                }
            }
            name = name.trim();

            Row hRow = hFormColumns.createRow(hRowIdx++);

            String defaultGroupLabel = currentGroupLabel;
            String defaultLabel = getCellValue(odkRow, odkColMap, "label");
            String defaultValidationMessage = getCellValue(odkRow, odkColMap, "constraint_message");

            setCellValue(hRow, finalHCols, ColumnName.GROUP.getCode(), currentGroup, styles);
            setCellValue(hRow, finalHCols, ColumnName.GROUP_LABEL.getCode(), defaultGroupLabel, styles);
            setCellValue(hRow, finalHCols, ColumnName.NAME.getCode(), name, styles);
            
            String mappedType = mapType(type);
            setCellValue(hRow, finalHCols, ColumnName.TYPE.getCode(), mappedType, styles);
            
            if (type.startsWith("select_one ") || type.startsWith("select_multiple ")) {
                String options = type.substring(type.indexOf(" ") + 1).trim();
                setCellValue(hRow, finalHCols, ColumnName.OPTIONS.getCode(), options, styles);
            }

            setCellValue(hRow, finalHCols, ColumnName.LABEL.getCode(), defaultLabel, styles);
            setCellValue(hRow, finalHCols, ColumnName.REPEAT_COUNT.getCode(), getCellValue(odkRow, odkColMap, "repeat_count"), styles);
            setCellValue(hRow, finalHCols, ColumnName.DEFAULT_VALUE.getCode(), getCellValue(odkRow, odkColMap, "default"), styles);
            setCellValue(hRow, finalHCols, ColumnName.CALCULATION.getCode(), getCellValue(odkRow, odkColMap, "calculation"), styles);
            setCellValue(hRow, finalHCols, ColumnName.REQUIRED.getCode(), mapBoolean(getCellValue(odkRow, odkColMap, "required")), styles);
            setCellValue(hRow, finalHCols, ColumnName.VALIDATION.getCode(), getCellValue(odkRow, odkColMap, "constraint"), styles);
            setCellValue(hRow, finalHCols, ColumnName.VALIDATION_MESSAGE.getCode(), defaultValidationMessage, styles);
            setCellValue(hRow, finalHCols, ColumnName.DISPLAY_CONDITION.getCode(), getCellValue(odkRow, odkColMap, "relevant"), styles);
            setCellValue(hRow, finalHCols, ColumnName.READONLY.getCode(), mapBoolean(getCellValue(odkRow, odkColMap, "readonly")), styles);
            setCellValue(hRow, finalHCols, ColumnName.DISPLAY_STYLE.getCode(), getCellValue(odkRow, odkColMap, "appearance"), styles);
            setCellValue(hRow, finalHCols, ColumnName.HIDDEN.getCode(), mapBoolean(getCellValue(odkRow, odkColMap, "hidden")), styles);

            // Map localized columns
            List<String> firstLabels = new ArrayList<>();
            for (String loc : localizedHeaders) {
                String val = getCellValue(odkRow, odkColMap, loc);
                String col = getColumnNameFrom(loc);
                if (val != null && hCols.contains(col)) {
                    setCellValue(hRow, finalHCols, mapLocalizedHeader(loc), val, styles);

                    if (col.equals(ColumnName.GROUP_LABEL.getCode()) && !firstLabels.contains(col) && StringUtil.isBlank(defaultGroupLabel)) {
                        firstLabels.add(col);
                        //set the default label with this localized label
                        setCellValue(hRow, finalHCols, ColumnName.GROUP_LABEL.getCode(), val, styles);
                    }

                    if (col.equals(ColumnName.LABEL.getCode()) && !firstLabels.contains(col) && StringUtil.isBlank(defaultLabel)) {
                        firstLabels.add(col);
                        //set the default label with this localized label
                        setCellValue(hRow, finalHCols, ColumnName.LABEL.getCode(), val, styles);
                    }

                    if (col.equals(ColumnName.VALIDATION_MESSAGE.getCode()) && !firstLabels.contains(col) && StringUtil.isBlank(defaultValidationMessage)) {
                        firstLabels.add(col);
                        //set the default label with this localized label
                        setCellValue(hRow, finalHCols, ColumnName.VALIDATION_MESSAGE.getCode(), val, styles);
                    }
                }
            }
        }

        addTypeCombo(hFormColumns, finalHCols.indexOf(ColumnName.TYPE.getCode()));
    }

    private static void addTypeCombo(XSSFSheet sheet, int colIdx) {
        if (colIdx == -1) return;
        DataValidationHelper validationHelper = sheet.getDataValidationHelper();
        List<String> types = new ArrayList<>();
        for (ColumnType type : ColumnType.values()) {
            if (type == ColumnType.INSTANCE_UUID || type == ColumnType.EXECUTION_STATUS || type == ColumnType.MEDIA_COLLECTED) continue;
            types.add(type.getCode());
        }
        DataValidationConstraint constraint = validationHelper.createExplicitListConstraint(types.toArray(new String[0]));
        CellRangeAddressList addressList = new CellRangeAddressList(1, 1000, colIdx, colIdx);
        DataValidation validation = validationHelper.createValidation(constraint, addressList);
        sheet.addValidationData(validation);
    }

    private static void convertChoices(Sheet odkChoices, XSSFSheet hFormOptions, Styles styles) {
        Row odkHeader = odkChoices.getRow(0);
        if (odkHeader == null) return;
        Map<String, Integer> odkColMap = getHeaderMap(odkHeader);

        Row hHeader = hFormOptions.createRow(0);
        List<String> hCols = new ArrayList<>(Arrays.asList(
                ColumnName.NAME.getCode(),
                ColumnName.VALUE.getCode(),
                ColumnName.LABEL.getCode(),
                ColumnName.READONLY.getCode(),
                ColumnName.DISPLAY_STYLE.getCode(),
                ColumnName.DISPLAY_CONDITION.getCode()
        ));

        // Add localized headers
        Set<String> localizedHeaders = new TreeSet<>();
        for (String col : odkColMap.keySet()) {
            if (col.contains("::")) localizedHeaders.add(col);
        }
        for (String loc : localizedHeaders) {
            if (loc.startsWith("label::")){
                String colName = "label";
                if (!hCols.contains(loc)) {
                    //put at the end of last localized header
                    int lastIndex = -1;
                    for (int i = 0; i < hCols.size(); i++) {
                        if (hCols.get(i).startsWith(colName)) {
                            lastIndex = i;
                        } else if (lastIndex != -1) {
                            break;
                        }
                    }
                    hCols.add(lastIndex+1, loc);
                }
            }
        }

        for (int i = 0; i < hCols.size(); i++) {
            Cell cell = hHeader.createCell(i);
            cell.setCellValue(hCols.get(i));
            cell.setCellStyle(styles.headerStyle);
        }

        for (int i = 1; i <= odkChoices.getLastRowNum(); i++) {
            Row odkRow = odkChoices.getRow(i);
            if (odkRow == null) continue;

            String defaultLabel = getCellValue(odkRow, odkColMap, "label");

            Row hRow = hFormOptions.createRow(i);
            setCellValue(hRow, hCols, ColumnName.NAME.getCode(), getCellValue(odkRow, odkColMap, "list_name"), styles);
            setCellValue(hRow, hCols, ColumnName.VALUE.getCode(), getCellValue(odkRow, odkColMap, "name"), styles);
            setCellValue(hRow, hCols, ColumnName.LABEL.getCode(), defaultLabel, styles);
            setCellValue(hRow, hCols, ColumnName.READONLY.getCode(), "", styles);
            setCellValue(hRow, hCols, ColumnName.DISPLAY_STYLE.getCode(), "", styles);
            setCellValue(hRow, hCols, ColumnName.DISPLAY_CONDITION.getCode(), getCellValue(odkRow, odkColMap, "choice_filter"), styles);

            boolean firstLabel = false;
            for (String loc : localizedHeaders) {
                if (loc.startsWith("label::")) {
                    String labelValue = getCellValue(odkRow, odkColMap, loc);
                    setCellValue(hRow, hCols, loc, labelValue, styles);

                    if (!firstLabel && StringUtil.isBlank(defaultLabel)) {
                        firstLabel = true;
                        //set the default label with this localized label
                        setCellValue(hRow, hCols, ColumnName.LABEL.getCode(), labelValue, styles);
                    }
                }
            }
        }
    }

    private static void convertSettings(Sheet odkSettings, XSSFSheet hFormSettings, Styles styles) {
        Row odkHeader = odkSettings.getRow(0);
        if (odkHeader == null) return;
        Map<String, Integer> odkColMap = getHeaderMap(odkHeader);

        Row hHeader = hFormSettings.createRow(0);
        List<String> hCols = Arrays.asList(
                ColumnName.FORM_ID.getCode(),
                ColumnName.FORM_NAME.getCode(),
                ColumnName.FORM_VERSION.getCode(),
                ColumnName.REPEAT_NAME.getCode(),
                ColumnName.REPEAT_XML_NODE.getCode());

        for (int i = 0; i < hCols.size(); i++) {
            Cell cell = hHeader.createCell(i);
            cell.setCellValue(hCols.get(i));
            cell.setCellStyle(styles.headerStyle);
        }

        if (odkSettings.getLastRowNum() >= 1) {
            Row odkRow = odkSettings.getRow(1);
            if (odkRow != null) {
                Row hRow = hFormSettings.createRow(1);
                setCellValue(hRow, hCols, ColumnName.FORM_ID.getCode(), getCellValue(odkRow, odkColMap, "form_id"), styles);
                setCellValue(hRow, hCols, ColumnName.FORM_NAME.getCode(), getCellValue(odkRow, odkColMap, "form_title"), styles);
                setCellValue(hRow, hCols, ColumnName.FORM_VERSION.getCode(), getCellValue(odkRow, odkColMap, "version"), styles);
                setCellValue(hRow, hCols, ColumnName.REPEAT_NAME.getCode(), "", styles);
                setCellValue(hRow, hCols, ColumnName.REPEAT_XML_NODE.getCode(), "", styles);
            }
        }
    }

    private static String mapType(String odkType) {
        if (odkType == null) return null;
        if (odkType.startsWith("select_one ")) return "select";
        if (odkType.startsWith("select_multiple ")) return "multi_select";
        if (odkType.equals("begin repeat")) return "start repeat";
        if (odkType.equals("end repeat")) return "end repeat";
        if (odkType.equals("text")) return "string";
        if (odkType.equals("deviceid")) return "device_id";
        if (odkType.equals("geopoint")) return "gps";
        return odkType;
    }

    private static String mapBoolean(String val) {
        if (val == null) return null;
        val = val.trim();
        if (val.equalsIgnoreCase("yes") || val.equalsIgnoreCase("true")) return "true";
        if (val.equalsIgnoreCase("no") || val.equalsIgnoreCase("false")) return "false";
        return val;
    }

    private static String mapLocalizedHeader(String odkHeader) {
        if (odkHeader == null) return null;
        if (odkHeader.startsWith("label::")) return odkHeader;
        if (odkHeader.startsWith("hint::")) return odkHeader.replace("hint::", "hint::");
        if (odkHeader.startsWith("constraint_message::")) return odkHeader.replace("constraint_message::", ColumnName.VALIDATION_MESSAGE.getCode() + "::");
        return null;
    }

    private static String getColumnNameFrom(String localizedHeader) {
        if (StringUtil.isBlank(localizedHeader)) return "";

        String[] spt = localizedHeader.split("::");

        return spt[0];
    }

    private static Map<String, Integer> getHeaderMap(Row header) {
        Map<String, Integer> map = new HashMap<>();
        if (header == null) return map;
        for (Cell cell : header) {
            if (cell != null && cell.getCellType() == Cell.CELL_TYPE_STRING) {
                map.put(cell.getStringCellValue(), cell.getColumnIndex());
            }
        }
        return map;
    }

    private static String getCellValue(Row row, Map<String, Integer> map, String colName) {
        Integer idx = map.get(colName);
        if (idx == null) return null;
        Cell cell = row.getCell(idx);
        if (cell == null) return null;
        if (cell.getCellType() == Cell.CELL_TYPE_NUMERIC) return String.valueOf((int)cell.getNumericCellValue());
        if (cell.getCellType() == Cell.CELL_TYPE_BOOLEAN) return String.valueOf(cell.getBooleanCellValue());
        if (cell.getCellType() == Cell.CELL_TYPE_STRING) {
            String val = cell.getStringCellValue();
            return (val == null) ? null : val.trim();
        }
        return null;
    }

    private static void setCellValue(Row row, List<String> hCols, String colName, String value, Styles styles) {
        int idx = hCols.indexOf(colName);
        if (idx != -1) {
            Cell cell = row.createCell(idx);
            cell.setCellValue(value == null ? "" : value);
            if (styles != null) {
                cell.setCellStyle(styles.getStyle(colName));
            }
        }
    }

    private static class Styles {
        CellStyle headerStyle;
        CellStyle textStyle;
        CellStyle centerTextStyle;

        Styles(XSSFWorkbook workbook) {
            headerStyle = workbook.createCellStyle();
            headerStyle.setAlignment(CellStyle.ALIGN_CENTER);
            Font headerFont = workbook.createFont();
            headerFont.setBoldweight(Font.BOLDWEIGHT_NORMAL);
            headerStyle.setFont(headerFont);
            headerStyle.setDataFormat(workbook.createDataFormat().getFormat("@"));

            textStyle = workbook.createCellStyle();
            textStyle.setDataFormat(workbook.createDataFormat().getFormat("@"));

            centerTextStyle = workbook.createCellStyle();
            centerTextStyle.setAlignment(CellStyle.ALIGN_CENTER);
            centerTextStyle.setDataFormat(workbook.createDataFormat().getFormat("@"));
        }

        CellStyle getStyle(String colName) {
            if (CENTERED_COLUMNS.contains(colName)) {
                return centerTextStyle;
            }
            return textStyle;
        }
    }
}
