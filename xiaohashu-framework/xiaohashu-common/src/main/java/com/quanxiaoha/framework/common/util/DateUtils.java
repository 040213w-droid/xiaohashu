package com.quanxiaoha.framework.common.util;

import org.checkerframework.checker.nullness.qual.MonotonicNonNull;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * @description: 日期工具类
 **/
public class DateUtils {

    /**
     * LocalDateTime 转时间戳
     *
     * @param localDateTime
     * @return
     */
    public static long localDateTime2Timestamp(@MonotonicNonNull LocalDateTime localDateTime) {
        return localDateTime.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    public static String localDateTime2String(LocalDateTime time) {
        return time.format(com.quanxiaoha.framework.common.constant.DateConstants.DATE_FORMAT_Y_M_D_H_M_S);
    }

    public static String formatRelativeTime(LocalDateTime dateTime) {
        LocalDateTime now = LocalDateTime.now();
        long daysDiff = ChronoUnit.DAYS.between(dateTime, now);
        long hoursDiff = ChronoUnit.HOURS.between(dateTime, now);
        long minutesDiff = ChronoUnit.MINUTES.between(dateTime, now);

        if (daysDiff < 1) {
            return hoursDiff < 1 ? minutesDiff + "分钟前" : hoursDiff + "小时前";
        } else if (daysDiff == 1) {
            return "昨天 " + dateTime.format(com.quanxiaoha.framework.common.constant.DateConstants.DATE_FORMAT_H_M);
        } else if (daysDiff < 7) {
            return daysDiff + "天前";
        } else if (dateTime.getYear() == now.getYear()) {
            return dateTime.format(com.quanxiaoha.framework.common.constant.DateConstants.DATE_FORMAT_M_D);
        }
        return dateTime.format(com.quanxiaoha.framework.common.constant.DateConstants.DATE_FORMAT_Y_M_D);
    }

    public static long date2Timestamp(Date date) {
        return date.toInstant().toEpochMilli();
    }

    /**
     * 根据生日计算周岁；生日为空或晚于当前日期时统一返回 0。
     */
    public static int calculateAge(Date birthday) {
        if (birthday == null) {
            return 0;
        }
        LocalDate birthDate = birthday.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        LocalDate today = LocalDate.now();
        return birthDate.isAfter(today) ? 0 : Period.between(birthDate, today).getYears();
    }
}


