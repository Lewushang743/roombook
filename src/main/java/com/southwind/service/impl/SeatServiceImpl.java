package com.southwind.service.impl;

import com.southwind.common.BizException;
import com.southwind.entity.Room;
import com.southwind.mapper.RoomMapper;
import com.southwind.mapper.SeatMapper;
import com.southwind.service.SeatService;
import com.southwind.vo.SeatAvailability;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class SeatServiceImpl implements SeatService {

    private final SeatMapper seatMapper;
    private final RoomMapper roomMapper;

    public SeatServiceImpl(SeatMapper seatMapper, RoomMapper roomMapper) {
        this.seatMapper = seatMapper;
        this.roomMapper = roomMapper;
    }

    @Override
    public List<SeatAvailability> available(Long roomId, LocalDate bookDate,
                                            Integer startSlot, Integer endSlot) {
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

        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BizException(400, "房间不存在");
        }
        if (startSlot < room.getOpenSlot() || endSlot > room.getCloseSlot()) {
            throw new BizException(400,
                    "该房间开放时段是 " + room.getOpenSlot() + " 点到 " + room.getCloseSlot() + " 点");
        }

        return seatMapper.selectAvailability(roomId, bookDate, startSlot, endSlot);
    }
}
