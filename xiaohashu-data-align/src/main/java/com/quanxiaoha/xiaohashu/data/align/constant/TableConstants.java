package com.quanxiaoha.xiaohashu.data.align.constant;

import java.util.regex.Pattern;

/**
 * 日增量表名常量及拼接工具。
 */
public final class TableConstants {

    private static final String TABLE_NAME_SEPARATOR = "_";
    private static final Pattern SAFE_TABLE_NAME_SUFFIX = Pattern.compile("\\d{8}_\\d+");

    private TableConstants() {
    }

    /**
     * 按“日期_分片序号”拼接表名后缀，例如：20260728_0。
     */
    public static String buildTableNameSuffix(String date, long hashKey) {
        String tableNameSuffix = date + TABLE_NAME_SEPARATOR + hashKey;
        validateTableNameSuffix(tableNameSuffix);
        return tableNameSuffix;
    }

    /**
     * 动态表名使用 ${} 拼接，调用 Mapper 前必须校验，防止 SQL 注入。
     */
    public static void validateTableNameSuffix(String tableNameSuffix) {
        if (!SAFE_TABLE_NAME_SUFFIX.matcher(tableNameSuffix).matches()) {
            throw new IllegalArgumentException("非法的日增量表名后缀：" + tableNameSuffix);
        }
    }
}
