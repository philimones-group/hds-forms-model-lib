package org.philimone.hds.forms.model.parsers;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.philimone.hds.forms.model.Column;
import org.philimone.hds.forms.model.ColumnGroup;
import org.philimone.hds.forms.model.ColumnRepeatGroup;
import org.philimone.hds.forms.model.HForm;
import org.philimone.hds.forms.model.enums.ColumnName;
import org.philimone.hds.forms.model.enums.ColumnType;
import org.philimone.hds.forms.model.parsers.form.model.FormOptions;
import org.philimone.hds.forms.model.parsers.form.model.FormSettings;
import mz.betainteractive.utilities.StringUtil;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Stack;

public class ExcelFormParser implements FormParser {

    private File excelFile;
    private HForm form;
    private String language;
    private DataFormatter formatter = new DataFormatter();

    private ExcelFormParser(){
        this.language = Locale.getDefault().getLanguage();
    }
    public ExcelFormParser(File excelFile) {
        this();
        this.excelFile = excelFile;

        try {
            FileInputStream fileInputStream = new FileInputStream(excelFile);
            this.form = parseFromFile(fileInputStream);
        } catch (Exception ex){

        }
    }

    public ExcelFormParser(InputStream inputStream) {
        this();

        try {
            this.form = parseFromFile(inputStream);
        } catch (Exception ex){

        }
    }

    public static String getFormId(InputStream inputStream) {
        ExcelFormParser parser = new ExcelFormParser();
        return parser.parseFormIdFromFile(inputStream);
    }

    public static String getFormId(File excelFile) {
        ExcelFormParser parser = new ExcelFormParser(excelFile);
        try {
            return parser.parseFormIdFromFile(new FileInputStream(excelFile));
        } catch (FileNotFoundException e) {
            e.printStackTrace();

            return null;
        }
    }

    private HForm parseFromFile(InputStream inputStream) {

        //get to rows and columns

        try {

            XSSFWorkbook workbook = new XSSFWorkbook(inputStream);
            XSSFSheet sheet_columns = workbook.getSheet(ColumnName.SHEET_COLUMNS.getCode());

            FormSettings settings = getFormSettings(workbook);
            FormOptions options = getFormOptions(workbook);
            Map<String, Integer> mapHeaderIndex = getRowHeaders(sheet_columns);
            Map<String, Integer> mapLocalizedCellIndex = getLocalizedCellsIndex(sheet_columns);


            int group_index = mapHeaderIndex.get(ColumnName.GROUP.getCode());
            int group_label_index = mapLocalizedCellIndex.get(ColumnName.GROUP_LABEL.getCode())==null ? mapHeaderIndex.get(ColumnName.GROUP_LABEL.getCode()) : mapLocalizedCellIndex.get(ColumnName.GROUP_LABEL.getCode());
            int name_index = mapHeaderIndex.get(ColumnName.NAME.getCode());
            int type_index = mapHeaderIndex.get(ColumnName.TYPE.getCode());
            int options_index = mapHeaderIndex.get(ColumnName.OPTIONS.getCode());
            int repeat_index = mapHeaderIndex.get(ColumnName.REPEAT_COUNT.getCode());
            int label_index = mapLocalizedCellIndex.get(ColumnName.LABEL.getCode())==null ? mapHeaderIndex.get(ColumnName.LABEL.getCode()) : mapLocalizedCellIndex.get(ColumnName.LABEL.getCode());
            int default_value_index = mapHeaderIndex.get(ColumnName.DEFAULT_VALUE.getCode());
            int calculation_index = mapHeaderIndex.get(ColumnName.CALCULATION.getCode());
            int required_index = mapHeaderIndex.get(ColumnName.REQUIRED.getCode());
            int readonly_index = mapHeaderIndex.get(ColumnName.READONLY.getCode());
            int display_index = mapHeaderIndex.get(ColumnName.DISPLAY_CONDITION.getCode());
            int validation_index = mapHeaderIndex.containsKey(ColumnName.VALIDATION.getCode()) ? mapHeaderIndex.get(ColumnName.VALIDATION.getCode()) : -1;
            int validation_msg_index = mapLocalizedCellIndex.containsKey(ColumnName.VALIDATION_MESSAGE.getCode()) ? mapLocalizedCellIndex.get(ColumnName.VALIDATION_MESSAGE.getCode()) : (mapHeaderIndex.containsKey(ColumnName.VALIDATION_MESSAGE.getCode()) ? mapHeaderIndex.get(ColumnName.VALIDATION_MESSAGE.getCode()) : -1);
            int display_style_index = mapHeaderIndex.get(ColumnName.DISPLAY_STYLE.getCode());
            int hidden_index = mapHeaderIndex.containsKey(ColumnName.HIDDEN.getCode()) ? mapHeaderIndex.get(ColumnName.HIDDEN.getCode()) : -1;
            int sensitive_type_index = mapHeaderIndex.getOrDefault(ColumnName.SENSITIVE_TYPE.getCode(), -1);


            HForm form = new HForm(settings.formId, settings.formName);

            Map<String, ColumnGroup> mapGroup = new LinkedHashMap<>();
            Stack<ColumnRepeatGroup> repeatGroups = new Stack<>();
            ColumnGroup lastColumnGroup = null;
            Column lastColumn = null;

            for (Row row : sheet_columns) {
                if (row.getRowNum() != 0) {
                    String cellGroup = getCellValue(row.getCell(group_index));
                    String cellGroupLabel = getCellValue(row.getCell(group_label_index));
                    String cellName = getCellValue(row.getCell(name_index));
                    String cellType = getCellValue(row.getCell(type_index));
                    String cellOptions = getCellValue(row.getCell(options_index));
                    String cellSensitiveType = sensitive_type_index == -1 ? null : getCellValue(row.getCell(sensitive_type_index));
                    String cellRepeat = getCellValue(row.getCell(repeat_index));
                    String cellLabel = getCellValue(row.getCell(label_index));
                    String defaultValue = getCellValue(row.getCell(default_value_index));
                    String cellCalculation = getCellValue(row.getCell(calculation_index));
                    String cellRequired = getCellValue(row.getCell(required_index));
                    String cellReadonly = getCellValue(row.getCell(readonly_index));
                    String cellDisplay = getCellValue(row.getCell(display_index));
                    String cellValidation = validation_index == -1 ? null : getCellValue(row.getCell(validation_index));
                    String cellValidationMsg = validation_msg_index == -1 ? null : getCellValue(row.getCell(validation_msg_index));
                    String cellDisplayStyle = getCellValue(row.getCell(display_style_index));
                    String cellHidden =hidden_index==-1 ? null : getCellValue(row.getCell(hidden_index));

                    if (cellName == null || cellName.isEmpty()) continue;

                    //CONVERT TRUE OR FALSE TO UPPERCASE
                    cellCalculation = convertBooleanUppercase(cellCalculation);
                    cellRequired = convertBooleanUppercase(cellRequired);
                    cellReadonly = convertBooleanUppercase(cellReadonly);
                    cellDisplay = convertBooleanUppercase(cellDisplay);
                    cellValidation = convertBooleanUppercase(cellValidation);
                    cellHidden = convertBooleanUppercase(cellHidden);

                    if (cellType.equals(ColumnType.START_REPEAT.getCode())){ //"start repeat"

                        ColumnRepeatGroup repeatGroup = new ColumnRepeatGroup(cellName, settings.getRepeatNodeName(cellName));
                        repeatGroup.setHeader(false);
                        repeatGroup.setName(cellName);
                        repeatGroup.setLabel(cellLabel);
                        repeatGroup.setRepeatCount(cellRepeat);
                        repeatGroup.setDisplayCondition(cellDisplay);

                        repeatGroups.push(repeatGroup);

                        continue;
                    }

                    if (cellType.equals(ColumnType.END_REPEAT.getCode())){ //"end repeat"
                        if (!repeatGroups.isEmpty()) {
                            //get and remove/close the current repeat group from the stack list
                            ColumnRepeatGroup currentRepeatGroup = repeatGroups.pop();

                            //verify if a parent repeat group exists - if exists the previous repeat group is nested in another repeat group
                            if (!repeatGroups.isEmpty()) {
                                //nest the currentRepeatGroup
                                repeatGroups.peek().addColumn(currentRepeatGroup);
                            } else {
                                //its a repeat group located in the form root
                                form.addColumn(currentRepeatGroup);
                            }
                        }

                        continue;
                    }

                    ColumnGroup group = mapGroup.get(cellGroup);

                    if (group == null) {
                        group = new ColumnGroup();
                        group.setHeader(cellGroup.equalsIgnoreCase(ColumnName.HEADER.getCode()));
                        group.setName(cellGroup);
                        group.setLabel(cellGroupLabel);

                        if (!StringUtil.isBlank(group.getName())) {
                            mapGroup.put(group.getName(), group);
                        }
                    }

                    //Log.d("hidden cell", ""+cellHidden);
                    Column column = new Column(cellName, ColumnType.getFrom(cellType), options.getOptions(cellOptions), cellSensitiveType, cellRepeat, cellLabel, defaultValue, cellRequired, cellReadonly, cellCalculation, cellValidation, cellValidationMsg, cellDisplay, cellDisplayStyle, getBooleanValue(cellHidden));
                    group.addColumn(column);

                    if (!repeatGroups.isEmpty()) {
                        //add regular column groups to the parent repeat group
                        repeatGroups.peek().addColumn(group);
                        continue;
                    }

                    //add the column group to the form, if its not a repeat group inner column
                    form.addColumn(group);

                }
            }

            //close file
            inputStream.close();

            return form;

        }catch (Exception ex){
            ex.printStackTrace();
        }

        return null;
    }

    private String parseFormIdFromFile(InputStream inputStream) {

        try {
            XSSFWorkbook workbook = new XSSFWorkbook(inputStream);
            FormSettings settings = getFormSettings(workbook);
            return settings.formId;
        }catch (Exception ex){
            ex.printStackTrace();
        }

        return null;
    }

    private String convertBooleanUppercase(String cellCalculation) {
        if (cellCalculation == null) return cellCalculation;

        //only convert single words
        cellCalculation = cellCalculation.trim().equalsIgnoreCase("TRUE") ? "true" : cellCalculation; // cellCalculation.replace("TRUE", "true");
        cellCalculation = cellCalculation.trim().equalsIgnoreCase("FALSE") ? "false" : cellCalculation; // cellCalculation.replace("FALSE", "false");
        cellCalculation = cellCalculation.trim().equalsIgnoreCase("YES") ? "true" : cellCalculation; // cellCalculation.replace("YES", "true");
        cellCalculation = cellCalculation.trim().equalsIgnoreCase("NO") ? "false" : cellCalculation; // cellCalculation.replace("NO", "false");
        return cellCalculation;
    }

    private boolean getBooleanValue(String booleanValue) {
        return booleanValue.equalsIgnoreCase("true") || booleanValue.equalsIgnoreCase("yes");
    }

    public ColumnGroup getColumnGroup(Column column){
        ColumnGroup group = new ColumnGroup();

        group.addColumn(column);

        return group;
    }

    private String getCellValue(Cell cell) {
        String value = formatter.formatCellValue(cell);
        return value==null ? null : value.trim();
    }

    private FormOptions getFormOptions(XSSFWorkbook workbook) {

        FormOptions formOptions = new FormOptions();

        XSSFSheet sheet1 = workbook.getSheet(ColumnName.SHEET_OPTIONS.getCode()); //options

        Map<String, Integer> mapHeaderIndex = getRowHeaders(sheet1);
        Map<String, Integer> mapLocaleCellIndex = getLocalizedCellsIndex(sheet1);
        Integer defaultLabelIndex = mapHeaderIndex.get(ColumnName.LABEL.getCode());
        Integer localizLabelIndex = mapLocaleCellIndex.get(ColumnName.LABEL.getCode());
        Integer readonlyIndex = mapHeaderIndex.get(ColumnName.READONLY.getCode());
        Integer displaycIndex = mapHeaderIndex.get(ColumnName.DISPLAY_CONDITION.getCode());
        int labelIndex = (localizLabelIndex==null) ? defaultLabelIndex : localizLabelIndex;

        for (Row row : sheet1) {

            if (row.getRowNum() == 0) continue;

            Cell cellName = row.getCell(0);
            Cell cellValue = row.getCell(1);
            Cell cellLabel = row.getCell(labelIndex);
            Cell cellReadonly = readonlyIndex!=null ? row.getCell(readonlyIndex) : null;
            Cell cellDisplayCondition = displaycIndex!=null ? row.getCell(displaycIndex) : null;

            String name = getCellValue(cellName);
            String value = getCellValue(cellValue);
            String label = getCellValue(cellLabel);
            String readonlyCondition = getCellValue(cellReadonly);
            boolean readonly = (readonlyCondition != null && !readonlyCondition.isEmpty()) ? getBooleanValue(readonlyCondition) : false;
            String displayCondition = getCellValue(cellDisplayCondition);

            formOptions.put(name, value==null ? "" : value, label, readonlyCondition, displayCondition);
            //Log.d("display-"+name, ""+value+", readonly="+readonly);
        }

        return formOptions;
    }

    private FormSettings getFormSettings(XSSFWorkbook workbook) throws Exception {

        XSSFSheet sheet2 = workbook.getSheet(ColumnName.SHEET_SETTINGS.getCode()); //settings

        //read settings
        Map<String, Integer> mapHeaderIndex = getRowHeaders(sheet2);
        Map<String, Integer> mapLocaleCellIndex = getLocalizedCellsIndex(sheet2);
        Integer localizableFormNameIndex = mapLocaleCellIndex.get(ColumnName.FORM_NAME.getCode());
        Integer defaultFormNameIndex = mapHeaderIndex.get(ColumnName.FORM_NAME.getCode());
        Integer formNameIndex = (localizableFormNameIndex==null) ? defaultFormNameIndex : localizableFormNameIndex;
        Integer formVersionIndex = mapHeaderIndex.get(ColumnName.FORM_VERSION.getCode());
        Integer formRepeatsIndex = mapHeaderIndex.get(ColumnName.REPEAT_NAME.getCode());
        Integer formNodeNameIndex = mapHeaderIndex.get(ColumnName.REPEAT_XML_NODE.getCode());

        if (formNameIndex == null) {
            throw new Exception("There is no default 'form_name'");
        }

        XSSFRow rowValues = sheet2.getRow(1);

        String formId = rowValues.getCell(mapHeaderIndex.get(ColumnName.FORM_ID.getCode())).getStringCellValue();
        String formName = getCellValue(rowValues.getCell(formNameIndex));
        String formVersion = formVersionIndex==null ? null : getCellValue(rowValues.getCell(formVersionIndex));
        Map<String, String> repeatNameNodesMap = new LinkedHashMap<>();

        for (Row row : sheet2) { //to get repeat names
            if (row.getRowNum() == 0) continue;

            Cell cellRepeatName = formRepeatsIndex==null ? null : row.getCell(formRepeatsIndex);
            Cell cellRepeatNode = formNodeNameIndex==null ? null : row.getCell(formNodeNameIndex);

            if (cellRepeatName != null && cellRepeatNode != null){
                repeatNameNodesMap.put(getCellValue(cellRepeatName), getCellValue(cellRepeatNode));
            }

        }

        return new FormSettings(formId, formName, formVersion, repeatNameNodesMap);
    }

    /*
     * Get map with, columns header name and cell index
     */
    private Map<String, Integer> getRowHeaders(XSSFSheet sheet){

        Map<String, Integer> map = new LinkedHashMap<>();

        XSSFRow headerRow = sheet.getRow(0);

        for (Cell cell : headerRow) {
            String cellValue = cell.getStringCellValue();

            if (cellValue != null) {
                map.put(cellValue, cell.getColumnIndex());
            }
        }

        return map;
    }

    /*
     * Get map with, columns header name/identifier with their respective index in the row
     */
    private Map<String, Integer> getLocalizedCellsIndex(XSSFSheet sheet){

        Map<String, Integer> map = new LinkedHashMap<>();

        XSSFRow headerRow = sheet.getRow(0);

        for (Cell cell : headerRow) {
            String cellValue = cell.getStringCellValue();
            //Log.d("tag", ""+cellValue);

            if (cellValue != null && cellValue.endsWith("::" + language)) {
                String[] values = cellValue.split("::");

                map.put(values[0], cell.getColumnIndex());
            }
        }

        return map;
    }

    @Override
    public HForm getForm() {
        return this.form;
    }

}
