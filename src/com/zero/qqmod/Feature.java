package com.zero.qqmod;

/** 一条功能定义。 */
public class Feature {

    public static final int P_NONE = 0;
    public static final int P_NUMBER = 1;
    public static final int P_TEXT = 2;
    public static final int P_SLIDER = 3;

    public final String id;       // 存储用
    public final String category; // 页面分组
    public final String name;     // 显示名
    public final String desc;     // 一句说明
    public final int pType;
    public final String pLabel;
    public final int pMin;
    public final int pMax;
    public final String pDefault;

    public Feature(String id, String name, String desc) {
        this("其他", id, name, desc, P_NONE, null, 0, 0, null);
    }

    public Feature(String id, String name, String desc, int pType, String pLabel,
                   int pMin, int pMax, String pDefault) {
        this("其他", id, name, desc, pType, pLabel, pMin, pMax, pDefault);
    }

    public Feature(String category, String id, String name, String desc) {
        this(category, id, name, desc, P_NONE, null, 0, 0, null);
    }

    public Feature(String category, String id, String name, String desc,
                   int pType, String pLabel, int pMin, int pMax, String pDefault) {
        this.category = category;
        this.id = id;
        this.name = name;
        this.desc = desc;
        this.pType = pType;
        this.pLabel = pLabel;
        this.pMin = pMin;
        this.pMax = pMax;
        this.pDefault = pDefault;
    }

    public boolean hasParam() {
        return pType != P_NONE;
    }
}
