package com.southwind.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;

@Data
@TableName("slot_occupy")
public class SlotOccupy {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long seatId;
    private Long userId;
    private LocalDate bookDate;
    private Integer slotCode;
    private Long reservationId;
}
