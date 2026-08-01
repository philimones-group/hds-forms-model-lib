package org.philimone.hds.forms.model.utilities;

import org.junit.Test;

import java.io.File;

public class OdkToHFormConverterTest {

    public static void main(String[] args) {

    }

    @Test
    public void runConversion() {

        final String SOURCE_DIR = "/home/paul/local/personal/codes/hds-explorer/hds-explorer-server/src/main/resources/samples/extension-forms/xls/";
        final String TARGET_DIR = "/home/paul/local/personal/codes/hds-explorer/hds-explorer-server/src/main/resources/samples/extension-forms/xls-hforms/";

        File sourceFolder = new File(SOURCE_DIR);
        File targetFolder = new File(TARGET_DIR);

        if (!targetFolder.exists()) {
            targetFolder.mkdirs();
        }

        File[] files = sourceFolder.listFiles((dir, name) -> name.endsWith(".xlsx") && !name.startsWith(".~"));
        if (files == null) return;

        for (File file : files) {
            try {
                System.out.println("Converting: " + file.getName());
                OdkToHFormConverter.convertFile(file, new File(targetFolder, file.getName()));
            } catch (Exception e) {
                System.err.println("Failed to convert " + file.getName());
                e.printStackTrace();
            }
        }

        //OdkToHFormConverter.main(new String[0]);
    }
}
