package com.southwind.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.southwind.entity.SlotOccupy;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SlotOccupyMapper extends BaseMapper<SlotOccupy> {

    @Delete("delete from slot_occupy where reservation_id=#{reservationId} ")
    int deleteByReservationId(@Param("reservationId") Long reservationId);

}
