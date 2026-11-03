package com.southwind.service.impl;

import com.southwind.entity.Room;
import com.southwind.mapper.RoomMapper;
import com.southwind.service.RoomService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RoomServiceImpl implements RoomService {

    private final RoomMapper roomMapper;

    public RoomServiceImpl(RoomMapper roomMapper) {
        this.roomMapper = roomMapper;
    }

    @Override
    public List<Room> list() {
        return roomMapper.selectList(null);
    }
}
