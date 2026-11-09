# RoomBook 座位预约系统

> 本文是摘要视图。表结构的权威定义在 `db/schema.sql`，端点行为的权威定义在 Controller 源码。本文不抄字段类型和长度，表结构加列改类型时不需要同步这里；索引和约束变了才需要改。

自习室的座位预约后端。两条约束：一个座位在同一时段只能被一个人占，一个人在同一时段只能占一个座位。冲突不由 Java 代码判断，交给数据库唯一索引兜底。

技术栈：Spring Boot 2.7.6、JDK 8、MyBatis-Plus 3.3.2、MySQL 8.0。前端原生 HTML/JS，不引框架。

## 怎么跑起来

一，确认 MySQL 服务已启动（服务名 MySQL80）。

二，`db/schema.sql` 是**项目根目录下的源码文件**，用 Navicat 打开执行，不是 MySQL 自带的文件。它会建库、建五张表（含 `user`）、插入两个自习室和 24 个座位。

如果改用命令行：`mysql --default-character-set=utf8mb4 -u root -p < db/schema.sql`。文件含中文注释，客户端字符集不是 utf8mb4 时中文会变乱码，建出来的表注释和房间名都是错的——`source` 命令本身没限制，问题在客户端连接的字符集。

三，改 `src/main/resources/application.yml` 里的连接信息（url、username、password）。

四，在 IDEA 里运行 `RoombookApplication` 主类。**不要用 `mvn spring-boot:run` 或 `java -jar`** —— `pom.xml` 里 `spring-boot-maven-plugin` 配了 `<skip>true</skip>`，jar 不会被打出来。

五，浏览器打开 `http://localhost:8181/`。

## HTTP 端点

快速概览用，完整的请求体、参数约束和错误码以 Apifox 里的接口定义或 Controller 源码为准。

除登录和房间列表外，其余端点都要求已登录——`LoginInterceptor` 拦 `/api/**`，排除 `/api/auth/login` 和 `/api/rooms`；未登录一律 401。

- `POST /api/auth/login` —— 登录（公开）。请求体 `username`、`password`，成功后把 `userId` 和 `username` 写进 Session，响应头下发 `JSESSIONID`
- `GET /api/rooms` —— 房间列表（公开）
- `GET /api/seats/available` —— 参数 `roomId`、`bookDate`、`startSlot`、`endSlot`，返回该房间每个座位在这几个时间格内是否可约
- `POST /api/reservations` —— 建预约，请求体四个字段：`seatId`、`bookDate`、`startSlot`、`endSlot`。**没有 `userId`**，身份从会话取，DTO 里也没有这个字段，客户端传了会被 Jackson 直接丢弃
- `DELETE /api/reservations/{id}` —— 取消预约。只有 `BOOKED` 状态能取消（已签到的会被拒），不是自己的返回 403
- `POST /api/reservations/{id}/checkin` —— 签到，把 `BOOKED` 改成 `CHECKED_IN` 并写 `check_in_time`。窗口是「预约开始前 15 分钟到开始后 30 分钟」，且必须是当天
- `GET /api/reservations/my` —— **无参数**，从会话取 `userId`，返回该用户 `BOOKED` 和 `CHECKED_IN` 的预约

## 表结构（摘要）

五张表。关系：`user` 1 对多 `reservation`；`room` 1 对多 `seat`；`seat` 1 对多 `reservation`；`reservation` 1 对多 `slot_occupy`。

`user` —— 登录账号。`username` 唯一（`uk_username`），`password_hash` 存 BCrypt 密文（`$2a$10$` 开头、60 字符），**不存明文**。初始账号由 `DataInitializer` 在启动时插入，上线前必须删掉那个类。

`room` —— 自习室。`open_slot` 到 `close_slot` 是每天开放的时间格范围。约束 `chk_room_slot_order(open_slot < close_slot)`。

`seat` —— 座位。`seat_no` 只在所属房间内唯一（房间 A 和房间 B 都有 1 号座），所以唯一键是 `uk_room_seat(room_id, seat_no)`，不是 `seat_no` 单列。这也是 `slot_occupy.seat_id` 存的是 `seat.id` 而不是 `seat_no` 的原因——`seat_no` 单列不唯一，指不到具体座位。

`reservation` —— 一次预约。存区间 `start_slot`、`end_slot` 表示意图。`status` 共六个取值：`BOOKED`、`CHECKED_IN`、`TEMP_LEFT`、`COMPLETED`、`NO_SHOW`、`CANCELLED`，业务上目前流转到的有三个：`BOOKED`（预约成功）、`CHECKED_IN`（已签到）、`CANCELLED`（已取消），另外三个仍是空壳。另有两列时间戳，都可空：`cancel_time` 在取消时写，`check_in_time` 在签到时写。约束 `chk_slot_order(start_slot < end_slot)`。索引两个：`idx_seat_date(seat_id, book_date)` 给选座查询用；`idx_user_status_date(user_id, status, book_date, start_slot)` 给「我的预约」用——后者的列顺序让 `where user_id = ? and status = ? order by book_date, start_slot` 连排序一起走索引，不产生 filesort。

`slot_occupy` —— 占用的时间格，一格一行。**两条唯一索引对应两条业务规则**：`uk_seat_date_slot(seat_id, book_date, slot_code)` 管「一个座位这一格只能被一个人占」，`uk_user_date_slot(user_id, book_date, slot_code)` 管「一个人这一格只能占一个座位」。读 schema 时看到两个唯一键，要自己推理哪个对哪条规则，这里替你写死。另有一个普通索引 `idx_reservation(reservation_id)`，专给取消时那句 `delete ... where reservation_id = ?` 用，没有它每次取消都是全表扫。

**一个潜在隐患**：MySQL 的 CHECK 约束在表达式结果为 NULL 时是放行的（UNKNOWN 视为通过）。现在 `start_slot`、`end_slot` 都是 `NOT NULL`，所以碰不到；如果哪天把这两列改成可空，`chk_slot_order` 会对 NULL 静默失效，变成一道摆设。

## 六条取舍

### 一、时间段拆成格子表，而不是只存区间

`reservation` 里用 `start_slot`、`end_slot` 表示区间，另有 `slot_occupy` 表，一个时间格一行。

原因：区间表挡不住重叠。9 点到 11 点和 8 点到 10 点在同一个座位，`start_slot` 一个是 9 一个是 8，值不同，任何唯一索引都会放行，但这两段在 9 点上是撞的。展开成一格一行才能逐格比对。

代价：建一次预约要往 `slot_occupy` 插 N 行，取消要按 `reservation_id` 反查删掉这 N 行。区间表本身只存一行，格子表永远是「一行区间 + 若干行格子」。

### 二、唯一索引不能建在 `reservation` 上

`uk_seat_date_slot(seat_id, book_date, slot_code)` 建在 `slot_occupy` 上。

原因和上一条同源：索引只能比较「某一列的值是否相同」，比较不了「两段有没有交集」。所以它必须建在已经展开成格子的那张表上。这也是需要一张独立 `slot_occupy` 的原因，而不是在 `reservation` 上另想办法。

这条取舍直接决定了取消怎么做：取消时把格子行**物理删掉**、`status` 改成 `CANCELLED`。因为索引只约束“存在的行”，删行本身就是释放。MySQL 没有部分索引，写不出 `where status = 'BOOKED'` 这种条件索引，所以只能靠删行；代价是丢失占用明细的历史，只留在 `reservation` 的状态里。

### 三、`slot_occupy` 冗余一份 `user_id`

这张表有 `reservation_id` 就能追溯到是谁订的，但仍然存了一份 `user_id`。

原因：唯一索引不能引用别的表。要约束「一个人同一天同一格只能占一个座位」，`user_id`、`book_date`、`slot_code` 三列必须在同一张表里，才能建 `uk_user_date_slot`。

代价：数据冗余一份，将来支持「转赠预约」这类功能时要同步改两处。那一列的注释写明了它存在的唯一目的——防止有人做数据清理时顺手删掉，删掉之后这条约束会静默消失，不报任何错。

### 四、数据库 CHECK 和 Java 校验都保留

`reservation` 上有 `chk_slot_order check (start_slot < end_slot)`，代码里也有一条 `if (startSlot >= endSlot) throw`。

两处不重复，挡的对象不同。CHECK 挡的是**所有写入路径**——将来加后台管理、加定时任务、或者在 Navicat 里手工插，都会经过它。Java 校验挡的不是数据，是**表达**：让用户收到 400 加一句「开始时段必须小于结束时段」，而不是 500 加「服务器开小差了」。

后者需要额外写一个处理器。CHECK 被违反时 MySQL 报错误码 3819，MyBatis-Spring 翻译成 `DataIntegrityViolationException`，没有对应处理器就会落到兜底的 `Exception` 处理器变成 500。这个项目选择把它翻译成 400 加人话——**这是取舍不是强制**，只记日志、对外返 500 也是合法选择，代价是用户看到一个没有信息量的错误。所以那个处理器是要多维护的一块，不是白来的。

### 五、业务逻辑在 Service，Controller 只做 HTTP 翻译

三个 Controller 里每个方法都只有一句：接参数、调 service、包 `Result`。校验、事务、跨表写入全在 Service 里。

原因：事务边界属于业务操作。建一次预约要往两张表写，必须原子，这个决定该由知道业务的层来做；Controller 的职责止于把 HTTP 请求翻译成方法调用，它不该知道里面动了几张表。

`ReservationController` 改造前九十多行、直接依赖四个 Mapper、校验事务 SQL 调用全在里面；改造后四十行、一个依赖。

`RoomService` 目前是个空壳——`list()` 进去就是一句 `roomMapper.selectList(null)`，看着多余。留着它是因为**分层纪律不能有例外**：一旦开了「这个太简单所以跳过」的先例，以后每看一眼都要问“为什么这个不一样”，面试时也得为它单独解释一句。十行空壳换纪律无例外，划算。

`SeatService` 不做 DTO，和 `ReservationService.create` 不同：后者接的是实体，实体里有 `id`、`status`、`createTime` 三个客户端不该填的字段，必须用 DTO 挡掉；前者接的是四个 `@RequestParam`，参数名在注解里就写死了，客户端多传什么都绑不上。**没有多余字段要挡，就不需要 DTO。**

同时把三种数据形状分开：`entity` 对应表的一行、`dto` 对应进来的一次请求、`vo` 对应出去的一次响应。**Entity 不穿过 HTTP 边界**，Controller 的参数和返回值里都不出现它。现在五个响应类型全是 VO：`RoomVO`、`ReservationVO`、`SeatAvailability`、`MyReservation`、`LoginVO`。

`LoginVO` 只有 `userId` 和 `username` 两个字段。登录成功不能返回 `User` 实体，它身上有 `password_hash`——靠“记得把它置空”保安全，忘一次就泄露；两个字段的 VO 从类型上就带不出密码。`RoomVO` 那种隔离是预防性的，`LoginVO` 这种是必要的，两者的区别在这里。

其中 `RoomVO` 与 `Room` 实体字段完全一致，这是**预期的预防性隔离，不是失误**：它的作用是在 `room` 表将来加列（楼层、容量、是否可预约）时，前端契约保持不变。代价是它现在看上去像个复制品——但删掉它，将来加列就会直接泄漏进接口响应。

`ReservationVO` 与实体有三处差异，这三处差异才是它存在的理由：

一是**不带 `userId`**——它由服务端从会话里取，回显没有意义；更实际的理由是，一旦回显，前端就会开始依赖它，那就又埋回了“客户端传 userId”的坑。

二是**多出 `seatNo` 和 `roomName`**——这两列 `reservation` 表里都没有，是从 `seat` 和 `room` join 出来的。加这两个字段之前，前端创建成功后只能拿请求参数里的 `seatNo` 去拼提示（`'已预约 ' + seatNo + ' 号'`），等于让前端替服务端补它没返回的数据；换一个调用方（Apifox 手测、将来的小程序）就拿不到座位号了。**这是「接口的读者是前端代码，不是用户」这条原则的反例，也是 VO 字段必须允许和实体对不上的具体原因。** 如果 VO 只是照抄实体，它才真的是复制品。

### 六、索引列顺序 `(seat_id, book_date, slot_code)`

两列等值在前、一列范围在后，这是最左前缀能吃满的写法。

实测：把 `slot_occupy` 造到 724 行（24 个座位 × 30 天）后执行 `analyze table`，再对选座查询跑 `explain`，子查询那行显示 `type=ref`、`key=uk_seat_date_slot`、`key_len=11`、`rows=1`。扫描量被限制在「该座位该日占用了几个格」这个量级（最多 14 行），不随总数据量增长。

这条取舍的价值在于：索引顺序 `(seat_id, book_date, slot_code)` 让优化器**有能力**把三列都用上——最左前缀允许两列等值后面接一列范围。这是**索引设计决定的上限**。

优化器在这个上限之内做选择。实测那次它只吃了两列等值（`seat_id` 8 字节 + `book_date` 3 字节），表现为 `key_len=11`、`type=ref`；它也可以选择把范围一起吃掉，那会是 `key_len=15`、`type=range`。它这次没这么选，是因为两列等值已经把这个座位这一天的候选行压到最多 14 行，再加范围收窄的收益抵不上代价。

所以三者关系是：**索引设计决定能用到哪几列，优化器决定这次实际用几列，`key_len` 和 `type` 是这次决定的两个表现。** `key_len` 不是一条“只统计等值列”的固定规则——`range` 访问下它会包含范围列。

反过来写成 `(book_date, slot_code, seat_id)`，优化器的能力上限就只剩 `book_date` 一个等值列，同样的查询会扫到「这一天所有座位的占用行」再回表过滤 `seat_id`，那才是真错。

## 当前限制

这一节写的是已知缺口，不是没被发现的问题。按补起来的优先级排。

**并发下签到与取消会互相覆盖。** 两个请求同时进来，都读到 `status = BOOKED`、都通过状态检查，然后一个改 `CHECKED_IN`、一个删占用行改 `CANCELLED`，最后写的赢，中间那一次操作凭空消失。放大这个问题的是 `reservationMapper.updateById(reservation)` 会重写整行所有列——对象是从库里查出来的、字段全非 null，两个请求各拿一份完整快照去覆盖。补法是条件更新（`update ... where id = ? and status = 'BOOKED'`）或者乐观锁。单机演示碰不到，但真实并发下这是漏洞。

**只能本地跑，没有部署，没有自动化测试。** 没有 Dockerfile、没有 CI、`pom.xml` 里 `spring-boot-maven-plugin` 仍是 `<skip>true</skip>` 所以打不出可运行 jar；测试只有一个验证上下文能启动的空壳。这些不影响本地演示，但决定了它验证的是设计判断，不是工程交付能力。

**没有历史预约。** `selectMyReservations` 只查 `BOOKED` 和 `CHECKED_IN`，取消的、爽约的查不到。真实系统一定有“我的历史”。

其余明确未做：数据库迁移（Flyway 之类）、分页、暂离（`TEMP_LEFT`）与完成（`COMPLETED`）、超时未签到自动释放（需要定时任务）、OpenAPI 接口文档、前端时段跟随房间开放时间、日志按环境分 profile、时间来源改为注入 `Clock`、签到窗口的 15/30 分钟从配置读而不是写死在代码里、状态值的判断条件里 SQL 那份 `in ('BOOKED','CHECKED_IN')` 枚举管不到。
