package com.southwind.vo;

import lombok.Data;

@Data
public class SeatAvailability {
    private Long seatId;
    private Integer seatNo;
    private Boolean available;
}
