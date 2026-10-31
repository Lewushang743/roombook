package com.southwind.controller;

import com.southwind.common.Result;
import com.southwind.entity.Room;
import com.southwind.mapper.RoomMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {
    private final RoomMapper roomMapper;
    public RoomController(RoomMapper roomMapper) {
        this.roomMapper = roomMapper;
    }

    @GetMapping
    public Result<List<Room>> list(){
        return Result.ok(roomMapper.selectList(null));
    }
}
