package com.southwind.common;

/**
 * 预约状态。
 * 取值必须和数据库 reservation.status 的 chk_status 约束、以及 ReservationMapper.xml 里的
 * in ('BOOKED','CHECKED_IN') 保持一致。改这里之前先看那两处。
 */
public enum ReservationStatus {
    BOOKED,
    CHECKED_IN,
    TEMP_LEFT,
    COMPLETED,
    NO_SHOW,
    CANCELLED
}
