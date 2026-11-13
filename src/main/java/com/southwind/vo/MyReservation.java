package com.southwind.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class MyReservation {
    private Long id;
    private String roomName;
    private Integer seatNo;
    private LocalDate bookDate;
    private Integer startSlot;
    private Integer endSlot;
    private String status;
    private LocalDateTime checkInTime;
    /** 现在能不能签到。由服务端算：浏览器时钟可能和服务器差几分钟，前端自己算会误判。 */
    private boolean canCheckin;
    /** 现在能不能取消。 */
    private boolean canCancel;
}
