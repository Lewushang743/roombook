package com.southwind.service.impl;

import com.southwind.common.BizException;
import com.southwind.mapper.SeatMapper;
import com.southwind.service.SeatService;
import com.southwind.vo.SeatAvailability;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class SeatServiceImpl implements SeatService {

    private final SeatMapper seatMapper;

    public SeatServiceImpl(SeatMapper seatMapper) {
        this.seatMapper = seatMapper;
    }

    @Override
    public List<SeatAvailability> available(Long roomId, LocalDate bookDate, Integer startSlot, Integer endSlot) {
        if (roomId == null) {
            throw new BizException(400, "roomId 不能为空");
        }
        if (bookDate == null) {
            throw new BizException(400, "bookDate 不能为空");
        }
        if (startSlot == null || endSlot == null) {
            throw new BizException(400, "startSlot 和 endSlot 都不能为空");
        }
        if (startSlot >= endSlot) {
            throw new BizException(400, "开始时段必须小于结束时段");
        }
        return seatMapper.selectAvailability(roomId, bookDate, startSlot, endSlot);
    }
}
