-- RoomBook 数据库结构
-- 用途：在空库上重建完整结构。不要在有数据的库上直接执行。
-- 这份文件与代码里的 entity 一一对应，改表结构时同步改这里，然后提交。

create database if not exists roombook default charset utf8mb4;
use roombook;

create table room (
                      id         bigint      not null auto_increment,
                      name       varchar(50) not null comment '自习室名',
                      location   varchar(50) not null comment '位置',
                      open_slot  int         not null comment '每天开放的起始时间格，含',
                      close_slot int         not null comment '每天开放的结束时间格，不含',
                      primary key (id),
                      constraint chk_room_slot_order check ( open_slot < close_slot )
) engine=InnoDB default charset=utf8mb4;

create table seat (
                      id      bigint not null auto_increment,
                      room_id bigint not null comment '所属自习室',
                      seat_no int    not null comment '房间内座位号，仅在本房间唯一',
                      primary key (id),
                      unique key uk_room_seat (room_id, seat_no),
                      constraint fk_seat_room foreign key (room_id) references room (id)
) engine=InnoDB default charset=utf8mb4;

create table user (
                      id            bigint       not null auto_increment,
                      username      varchar(50)  not null comment '登录名',
                      password_hash varchar(100) not null comment 'BCrypt 密文，60 字符，留 100 是为了将来换加密算法',
                      create_time   datetime     not null comment '创建时间',
                      primary key (id),
                      unique key uk_username (username)
) engine=InnoDB default charset=utf8mb4;

create table reservation (
                             id            bigint      not null auto_increment,
                             user_id       bigint      not null comment '预约人',
                             seat_id       bigint      not null comment '座位 id，对应 seat.id',
                             book_date     date        not null comment '预约日期',
                             start_slot    int         not null comment '起始时间格，含',
                             end_slot      int         not null comment '结束时间格，不含',
                             status        varchar(20) not null default 'BOOKED' comment 'BOOKED/CHECKED_IN/TEMP_LEFT/COMPLETED/NO_SHOW/CANCELLED',
                             create_time   datetime    not null comment '创建时间',
                             cancel_time   datetime    null     comment '取消时间，status 变为 CANCELLED 时写入',
                             check_in_time datetime    null     comment '签到时间，status 变为 CHECKED_IN 时写入',
                             primary key (id),
                             key idx_seat_date (seat_id, book_date),
                             key idx_user_status_date (user_id, status, book_date, start_slot),
                             constraint chk_slot_order check ( start_slot < end_slot ),
                             constraint chk_status check ( status in ('BOOKED','CHECKED_IN','TEMP_LEFT','COMPLETED','NO_SHOW','CANCELLED') ),
                             constraint fk_reservation_seat foreign key (seat_id) references seat (id),
                             constraint fk_reservation_user foreign key (user_id) references user (id)
) engine=InnoDB default charset=utf8mb4;

create table slot_occupy (
                             id             bigint not null auto_increment,
                             seat_id        bigint not null comment '座位 id，对应 seat.id，不是 seat_no。故意不建外键：与 reservation_id 会形成跨列矛盾',
                             user_id        bigint not null comment '预约人，从 reservation 冗余，只为支撑 uk_user_date_slot，由 Service 层在事务内统一维护，勿单独修改',
                             book_date      date   not null comment '预约日期',
                             slot_code      int    not null comment '占用的时间格，一格一行',
                             reservation_id bigint not null comment '所属预约，取消时按此反查要删哪些行',
                             primary key (id),
                             unique key uk_seat_date_slot (seat_id, book_date, slot_code),
                             unique key uk_user_date_slot (user_id, book_date, slot_code),
                             key idx_reservation (reservation_id),
                             constraint fk_slot_occupy_reservation foreign key (reservation_id) references reservation (id)
) engine=InnoDB default charset=utf8mb4;

insert into room(name, location, open_slot, close_slot) values
                                                            ('图书馆自习室A', '图书馆3层东', 8, 22),
                                                            ('图书馆自习室B', '图书馆3层西', 8, 22);

insert into seat(room_id, seat_no) values
                                       (1,1),(1,2),(1,3),(1,4),(1,5),(1,6),(1,7),(1,8),(1,9),(1,10),(1,11),(1,12),
                                       (2,1),(2,2),(2,3),(2,4),(2,5),(2,6),(2,7),(2,8),(2,9),(2,10),(2,11),(2,12);
