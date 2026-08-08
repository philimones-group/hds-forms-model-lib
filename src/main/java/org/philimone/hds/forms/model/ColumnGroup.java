package org.philimone.hds.forms.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import mz.betainteractive.utilities.StringUtil;

public class ColumnGroup implements Cloneable {

    private String name;
    private String label;
    private Map<String, String> translatedLabel;
    private List<Column> columns;
    private boolean header;
    private boolean hasMediaColumns;

    public ColumnGroup() {
        this.columns = new ArrayList<>();
        this.translatedLabel = new LinkedHashMap<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public Map<String, String> getTranslatedLabel() {
        return translatedLabel;
    }

    public void setTranslatedLabel(Map<String, String> translatedLabel) {
        if (translatedLabel != null)
            this.translatedLabel = translatedLabel;
    }

    public void addLabel(String language, String labelText) {
        this.translatedLabel.put(language, labelText);
    }

    public List<Column> getColumns() {
        return columns;
    }

    public Column getColumn(String columnName) {
        for (Column column : this.columns) {
            if (columnName != null && column.getName().equals(columnName)) {
                return column;
            }
        }

        return null;
    }

    public void setColumns(List<Column> columns) {
        if (columns != null) {
            this.columns.addAll(columns);
            for (Column column : columns) {
                this.hasMediaColumns = this.hasMediaColumns || column.isMediaColumn();
            }
        }
    }

    public void addColumn(Column column) {
        this.columns.add(column);

        this.hasMediaColumns = this.hasMediaColumns || column.isMediaColumn();
    }

    public boolean hasMediaColumns() {
        return hasMediaColumns;
    }

    public boolean isHeader() {
        return header;
    }

    public void setHeader(boolean header) {
        this.header = header;
    }

    public void addDisplayCondition(String displayCondition){
        this.columns.forEach( column -> {
            column.addDisplayCondition(displayCondition);
        });
    }

    public boolean isRepeatColumnName(String columnName) {

        if (StringUtil.isBlank(columnName)) return false;

        if (this instanceof ColumnRepeatGroup) {
            ColumnRepeatGroup repeatGroup = (ColumnRepeatGroup) this;

            if (this.getName().equals(columnName)) {
                return true;
            }

            for (ColumnGroup columnGroup : repeatGroup.getColumnsGroups()) {
                if (columnGroup.isRepeatColumnName(columnName)) {
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public String toString() {
        return "ColumnGroup{" +  getColumns().stream().map(t -> t.getName()+":"+t.getType()).collect(Collectors.joining(",")) + "}";
    }

    @Override
    public ColumnGroup clone() {
        try {
            ColumnGroup copy = (ColumnGroup) super.clone();
            copy.translatedLabel = new LinkedHashMap<>(this.translatedLabel);
            copy.columns = new ArrayList<>();
            for (Column c : this.columns) {
                copy.columns.add(c.clone()); // requires Column to implement Cloneable
            }
            return copy;
        } catch (CloneNotSupportedException e) {
            e.printStackTrace();
            throw new AssertionError();
        }
    }
}
