package com.southwind.vo;

import lombok.Data;

@Data
public class RoomVO {
    private Long id;
    private String name;
    private String location;
    private Integer openSlot;
    private Integer closeSlot;
}
