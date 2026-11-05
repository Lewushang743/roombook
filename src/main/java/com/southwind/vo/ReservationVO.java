package com.southwind.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ReservationVO {
    private Long id;
    private Long seatId;
    private Integer seatNo;
    private String roomName;
    private LocalDate bookDate;
    private Integer startSlot;
    private Integer endSlot;
    private String status;
    private LocalDateTime createTime;
}
