package com.kwonder.model;

/**
 * 密码条目的自定义扩展字段。
 */
public class CustomField {
    private String name;
    private String value;
    private boolean sensitive;

    public CustomField(String name, String value, boolean sensitive) {
        this.name = name == null ? "" : name;
        this.value = value == null ? "" : value;
        this.sensitive = sensitive;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? "" : name;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value == null ? "" : value;
    }

    public boolean isSensitive() {
        return sensitive;
    }

    public void setSensitive(boolean sensitive) {
        this.sensitive = sensitive;
    }

    public CustomField copy() {
        return new CustomField(name, value, sensitive);
    }
}
