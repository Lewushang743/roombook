package com.southwind.service.impl;

import com.southwind.entity.Room;
import com.southwind.mapper.RoomMapper;
import com.southwind.service.RoomService;
import com.southwind.vo.RoomVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RoomServiceImpl implements RoomService {

    private final RoomMapper roomMapper;

    public RoomServiceImpl(RoomMapper roomMapper) {
        this.roomMapper = roomMapper;
    }

    @Override
    public List<RoomVO> list() {
        List<Room> rooms = roomMapper.selectList(null);
        List<RoomVO> result = new ArrayList<>();
        for (Room room : rooms) {
            RoomVO vo = new RoomVO();
            vo.setId(room.getId());
            vo.setName(room.getName());
            vo.setLocation(room.getLocation());
            vo.setOpenSlot(room.getOpenSlot());
            vo.setCloseSlot(room.getCloseSlot());
            result.add(vo);
        }
        return result;
    }
}
