package org.philimone.hds.forms.model.parsers;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.philimone.hds.forms.model.FormValidationError;
import org.philimone.hds.forms.model.FormValidationResult;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

@RunWith(Parameterized.class)
public class ExcelFormValidatorTest {

    private File excelFile;

    public ExcelFormValidatorTest(File excelFile) {
        this.excelFile = excelFile;
    }

    @Parameterized.Parameters(name = "{0}")
    public static Collection<File> data() {
        //File folder = new File("/home/paul/local/personal/codes/hds-explorer/hds-explorer-server/src/main/resources/samples/extension-forms/xls-hforms/");
        File folder = new File("/home/paul/local/personal/codes/hds-explorer/hds-explorer-resources/forms/custom-hforms-extensions/");
        List<File> files = new ArrayList<>();
        if (folder.exists() && folder.isDirectory()) {
            File[] listFiles = folder.listFiles();
            if (listFiles != null) {
                for (File file : listFiles) {
                    if (file.getName().endsWith(".xlsx") && !file.getName().startsWith(".~")) {
                        files.add(file);
                    }
                }
            }
        }
        return files;
    }

    @Test
    public void validateHForm() {
        Assert.assertTrue("Excel file should exist at " + excelFile.getAbsolutePath(), excelFile.exists());

        ExcelFormValidator validator = new ExcelFormValidator(excelFile);
        FormValidationResult result = validator.validate();

        if (result.hasErrors()) {
            System.err.println("Validation failed for " + excelFile.getName() + ":");
            for (FormValidationError error : result.getErrors()) {
                String message = error.getLocalizedMessage(Locale.ENGLISH);
                System.err.println(String.format("[%s] Sheet: %s, Row: %d, Column: %d - %s", 
                        error.getErrorCode(), error.getSheetName(), error.getRow() + 1, error.getColumn() + 1, message));
            }
        } else {
            System.out.println("Validation successful for " + excelFile.getName());
        }

        Assert.assertFalse("Form " + excelFile.getName() + " should not have validation errors", result.hasErrors());
    }
}
