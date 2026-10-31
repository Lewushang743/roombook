package com.southwind.controller;

import com.southwind.common.BizException;
import com.southwind.common.Result;
import com.southwind.mapper.SeatMapper;
import com.southwind.vo.SeatAvailability;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/seats")
public class SeatController {

    private final SeatMapper seatMapper;

    public SeatController(SeatMapper seatMapper) {
        this.seatMapper = seatMapper;
    }

    @GetMapping("/available")
    public Result<List<SeatAvailability>> available(
            @RequestParam(value = "roomId",required = false) Long roomId,
            @RequestParam(value = "bookDate",required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookDate,
            @RequestParam(value = "startSlot",required = false) Integer startSlot,
            @RequestParam(value = "endSlot",required = false) Integer endSlot) {
        if (roomId == null) {
           throw new BizException(400,"roomId 不能为空");
        }
        if (bookDate == null) {
            throw new BizException(400,"bookDate 不能为空");
        }
        if (startSlot == null || endSlot == null) {
           throw new BizException(400,"startSlot 和 endSlot 都不能为空");
        }
        if (startSlot >= endSlot) {
          throw new BizException(400,"开始时段必需小于结束时段");
        }
        return Result.ok(seatMapper.selectAvailability(roomId,bookDate,startSlot,endSlot));
    }
}
