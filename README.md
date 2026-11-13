# RoomBook 座位预约系统

> 本文是摘要视图。表结构的权威定义在 `db/schema.sql`，端点行为的权威定义在 Controller 源码。本文不抄字段类型和长度，表结构加列改类型时不需要同步这里；索引和约束变了才需要改。

自习室的座位预约后端。两条约束：一个座位在同一时段只能被一个人占，一个人在同一时段只能占一个座位。冲突不由 Java 代码判断，交给数据库唯一索引兜底。

技术栈：Spring Boot 2.7.6、JDK 8、MyBatis-Plus 3.3.2、MySQL 8.0。前端原生 HTML/JS，不引框架。

## 怎么跑起来

一，确认 MySQL 服务已启动（服务名 MySQL80）。

二，`db/schema.sql` 是**项目根目录下的源码文件**，用 Navicat 打开执行，不是 MySQL 自带的文件。它会建库、建五张表（含 `user`）、插入两个自习室和 24 个座位。

如果改用命令行：`mysql --default-character-set=utf8mb4 -u root -p < db/schema.sql`。文件含中文注释，客户端字符集不是 utf8mb4 时中文会变乱码，建出来的表注释和房间名都是错的——`source` 命令本身没限制，问题在客户端连接的字符集。

三，改 `src/main/resources/application.yml` 里的连接信息（url、username、password）。

四，开发时在 IDEA 里运行 `RoombookApplication` 主类就够了。

也可以打成独立 jar 跑：`mvn clean package -DskipTests`，产物在 `target/` 下，`java -jar target/roombook-0.0.1-SNAPSHOT.jar`。

两种启动方式的差别在 profile。`application.yml` 里默认 `active: dev`，`DataInitializer` 只在这个 profile 下被创建，会自动插入初始账号；加 `--spring.profiles.active=prod` 启动则不插账号，这是部署时该用的方式。

五，浏览器打开 `http://localhost:8181/`。

## HTTP 端点

快速概览用，完整的请求体、参数约束和错误码以 Apifox 里的接口定义或 Controller 源码为准。

除登录、退出和房间列表外，其余端点都要求已登录——`LoginInterceptor` 拦 `/api/**`，排除 `/api/auth/login`、`/api/auth/logout`、`/api/rooms`；未登录一律 401。

- `POST /api/auth/login` —— 登录（公开）。请求体 `username`、`password`，成功后把 `userId` 和 `username` 写进 Session，响应头下发 `JSESSIONID`
- `POST /api/auth/logout` —— 退出（公开）。`session.invalidate()` 让整个会话作废，不只是清掉那两个属性
- `GET /api/rooms` —— 房间列表（公开）
- `GET /api/seats/available` —— 参数 `roomId`、`bookDate`、`startSlot`、`endSlot`，返回该房间每个座位在这几个时间格内是否可约
- `POST /api/reservations` —— 建预约，请求体四个字段：`seatId`、`bookDate`、`startSlot`、`endSlot`。**没有 `userId`**，身份从会话取，DTO 里也没有这个字段，客户端传了会被 Jackson 直接丢弃
- `DELETE /api/reservations/{id}` —— 取消预约。只有 `BOOKED` 能取消，其余五种状态走 `requireBooked` 各自给出说法（已取消 / 已签到 / 已爽约 / 已完成 / 已暂离），不是自己的返回 403
- `POST /api/reservations/{id}/checkin` —— 签到，把 `BOOKED` 改成 `CHECKED_IN` 并写 `check_in_time`。窗口是「预约开始前 15 分钟到开始后 30 分钟」，且必须是当天
- `GET /api/reservations/my` —— **无参数**，从会话取 `userId`，返回该用户的**全部**预约（含已取消、已爽约、已完成），按日期和时段倒序。每条带两个服务端算好的布尔字段：`canCheckin`、`canCancel`

`canCheckin` 和 `canCancel` 由服务端算，不让前端自己判断，原因是时间基准——前端算「现在」用的是浏览器时钟，用户机器时间差几分钟就会把能点的按钮变灰，或者把不能点的变亮。**凡是判断里含「现在」，结果就必须由服务端给出。**

## 表结构（摘要）

五张表。关系：`user` 1 对多 `reservation`（有外键 `fk_reservation_user`）；`room` 1 对多 `seat`；`seat` 1 对多 `reservation`；`reservation` 1 对多 `slot_occupy`。

`slot_occupy` 的 `seat_id` 和 `user_id` **故意不建外键**：它们是 `reservation` 的冗余副本，一致性由 `reservation_id` 那条外键间接保证——只要关联的预约是真的，副本就是真的。再给副本建外键是重复约束，每次插入多一次检查。

`user` —— 登录账号。`username` 唯一（`uk_username`），`password_hash` 存 BCrypt 密文（`$2a$10$` 开头、60 字符），**不存明文**。初始账号由 `DataInitializer` 插入，那个类带 `@Profile("dev")`，只在 dev 环境下被创建；用 `--spring.profiles.active=prod` 启动时它根本不存在，不会凭空造出账号。

`room` —— 自习室。`open_slot` 到 `close_slot` 是每天开放的时间格范围。约束 `chk_room_slot_order(open_slot < close_slot)`。

`seat` —— 座位。`seat_no` 只在所属房间内唯一（房间 A 和房间 B 都有 1 号座），所以唯一键是 `uk_room_seat(room_id, seat_no)`，不是 `seat_no` 单列。这也是 `slot_occupy.seat_id` 存的是 `seat.id` 而不是 `seat_no` 的原因——`seat_no` 单列不唯一，指不到具体座位。

`reservation` —— 一次预约。存区间 `start_slot`、`end_slot` 表示意图。`status` 六个取值里有五个会真实出现：`BOOKED`（建单）、`CHECKED_IN`（签到）、`CANCELLED`（取消）、`NO_SHOW`（开始后 30 分钟没签到，由定时任务写入）、`COMPLETED`（签到后过了结束时间，由定时任务写入）；`TEMP_LEFT` 仍是预留，暂离功能没做。另有两列时间戳，都可空：`cancel_time` 在取消时写，`check_in_time` 在签到时写。约束三条：`chk_slot_order(start_slot < end_slot)`、`chk_status`、以及两条外键（`seat_id` 指向 `seat`、`user_id` 指向 `user`）。

索引两个，其中一个已经不匹配现在的查询。`idx_seat_date(seat_id, book_date)` 给选座查询用。`idx_user_status_date(user_id, status, book_date, start_slot)` 原本是为「我的预约」按状态过滤加按时间排序设计的——那时查询是 `where user_id = ? and status = ? order by book_date, start_slot`，四列连成一条路，连 filesort 都能省掉。

后来「我的预约」改成查全部历史、不再按状态过滤，这条索引的第二列就没有条件可用了。`user_id` 等值仍然走得上，但排序断在 `status` 这一列，**现在会产生 filesort**。几十条数据下无感；量上去之后正确做法是把索引改成 `(user_id, book_date, start_slot)`——纯粹去掉中间那一列。现在不改，是因为没有慢查询可优化，留着这个不匹配比删了再建更省事。

`slot_occupy` —— 占用的时间格，一格一行。**两条唯一索引对应两条业务规则**：`uk_seat_date_slot(seat_id, book_date, slot_code)` 管「一个座位这一格只能被一个人占」，`uk_user_date_slot(user_id, book_date, slot_code)` 管「一个人这一格只能占一个座位」。读 schema 时看到两个唯一键，要自己推理哪个对哪条规则，这里替你写死。另有一个普通索引 `idx_reservation(reservation_id)`，专给取消时那句 `delete ... where reservation_id = ?` 用，没有它每次取消都是全表扫。

**一个潜在隐患**：MySQL 的 CHECK 约束在表达式结果为 NULL 时是放行的（UNKNOWN 视为通过）。现在 `start_slot`、`end_slot` 都是 `NOT NULL`，所以碰不到；如果哪天把这两列改成可空，`chk_slot_order` 会对 NULL 静默失效，变成一道摆设。

## 九条取舍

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

### 七、并发写状态用条件更新，不用 `updateById`

签到和取消都是「读出来 → 判断 → 改回去」三步。两个请求同时进来，都会读到 `status = BOOKED`、都通过状态检查，然后一个改成 `CHECKED_IN`、一个删占用改 `CANCELLED`，**最后写的赢，中间那一次操作凭空消失**。

放大这个问题的是 `updateById` 本身：它按主键重写整行所有列。对象是从库里查出来的，字段全非 null，所以两个请求各拿一份完整快照去覆盖——不只是状态，连 `cancel_time`、`check_in_time` 都会被对方那份快照抹掉。

补法是让数据库来做判断，把条件写进 `where`：

```java
int affected = reservationMapper.update(null,
        new LambdaUpdateWrapper<Reservation>()
                .eq(Reservation::getId, id)
                .eq(Reservation::getStatus, ReservationStatus.BOOKED.name())
                .set(Reservation::getStatus, ReservationStatus.CHECKED_IN.name())
                .set(Reservation::getCheckInTime, now));
if (affected == 0) {
    throw new BizException(409, "该预约状态已变化，请刷新后重试");
}
```

`where id = ?` 保证改对行，`where status = BOOKED` 保证改对时机。**`affected = 0` 就是"这次判断输了"的证据**——不只是没改成，而是明确知道"别人先动了"。

没有用乐观锁（加一列 `version`）。理由：**状态字段本身就是一个天然的版本号**，它已经表达了"这条记录处在哪个阶段"，再叠一个只增不减的 `version` 是同一个意思说两遍。

验证方法：两个 `curl` 并发发同一个 DELETE，预期一个 200、一个 409。但两个进程启动、建连、分发之间的耗时差异往往几十毫秒，而 `selectById` 到 `update` 之间只有几毫秒，窗口对不上；要稳定复现得在 `selectById` 之后临时插一句 `Thread.sleep(2000)` 把窗口撑开，验完删掉。**并发 bug 的本质是"读和写之间有一段窗口"，验证并发就是人为把这段窗口撑开。**

### 八、`LocalDate` 和 `LocalDateTime` 的粒度

判「能不能做某个操作」，如果只看日期是否相等，一定漏。

这个坑踩了三次，同一个原因：

一是**创建**。`bookDate.isBefore(LocalDate.now())` 挡的是过去的日子。今天是 11-09，想约今天 8:00–10:00，`isBefore` 返回 false，放行——而那个时段在十个小时前就过完了。

二是**取消**。状态检查通过、日期也对，直接删占用行。但时段已经开始之后取消，释放不了已经过去的时间，对别人毫无价值，等于白送一条"CANCELLED"。

三是**签到**。窗口是「开始前 15 分钟到开始后 30 分钟」，这个窗口只能用时刻算，日期算不出来。

根因是类型不匹配：`bookDate` 是 `LocalDate`，只有年月日；`startSlot` 是个整数，只表示"第几点"。两个都不是时刻，必须拼起来才能和 `LocalDateTime.now()` 比：

```java
LocalDateTime startTime = bookDate.atTime(startSlot, 0);   // 那个 0 就是"一格=一小时"这条前提
LocalDateTime.now().isAfter(startTime)
```

**那个写死的 `0` 是一个隐含假设的落点。** 如果哪天改成半小时一格，这一行必须重写，不改不会报错，只是所有判定晚半小时。

**判据：凡是"今天能不能做某事"的判断，必须精确到 `LocalDateTime`；只看 `LocalDate` 一定会漏掉"今天已经过去的那一段"。**

### 九、定时任务：时间驱动的流转交给调度器

`NO_SHOW` 和 `COMPLETED` 这两个状态没有对应的用户操作——**它们由时间流逝本身产生**。写进任何接口的 `if` 里都不会生效，因为接口只在有人请求时才执行，而"没人请求"恰恰是这条规则要处理的情形。

调度器每分钟扫一次，只做两条：

- `BOOKED` 且（日期已过 或 今天且现在 > 开始 + 30 分钟）→ `NO_SHOW`，**并且删掉占用行**
- `CHECKED_IN` 且（日期已过 或 今天且现在 > 结束时间）→ `COMPLETED`，**占用行保留**

**删不删占用的判据：这条记录对未来还有没有约束力。** 爽约意味着座位本该让出来，占用行留着就把这一格永久锁死；完成意味着座位确实被用过，删了就再也查不出"这天这格归谁"。

**调度器只负责"什么时候"，业务在 Service 里。** 理由不是事务（`@Scheduled` 和 `@Transactional` 写在同一方法上是生效的，因为调用方是 Spring 的调度器，手里拿的是代理对象），而是三条：换触发方式（cron → 手动 / 消息）时业务代码不用动；手动补数据时能复用同一个方法；不依赖调度机制就能单独测。

**整个方法一个事务，失败全量回滚——这个粒度敢用的前提是它幂等。** 每条更新都带 `where status = 旧状态`、`affected = 0` 就跳过，所以跑一次和跑十次结果一样，回滚了下一分钟重来也不会有副作用。反过来说：**如果没有幂等，整体事务就是灾难**，中途失败会把已处理的部分重复处理第二遍。

**它会重复执行，而原因你控制不了**：服务重启、上一分钟没跑完、多实例部署、手动触发。所以不是"设计成不漏"，是"设计成重复也无害"。

**日志只在有处理时打一行。** 每分钟都打会刷出 1440 行，把真要看的日志冲掉。代价是"跑空了看不见"，只能靠数据变化反推——这是有意的，但如果上了生产，需要一条心跳或监控，否则它静默死了没人知道。

## 当前限制

这一节写的是已知缺口，不是没被发现的问题。按补起来的优先级排。

**没有自动化测试。** `src/test` 下只有一个验证上下文能启动的空壳。并发、权限、状态机、定时任务这些最该被锁住的地方，目前全靠手工验证——验过一次，但没有东西防止它下次改坏。这是最该补的一块。

**没有部署到公网，只验证了在本机脱离 IDE 运行。** `mvn package` 能产出胖 jar，`java -jar` 用 prod profile 起得来，说明打包配置是自洽的；但没有在另一台机器上跑过，也就没验证过 JDK 版本、端口、服务端 MySQL 这些只在换机器时才暴露的东西。

**没有分页，「我的预约」会随使用时间一直变长。** 现在查全部历史、按时间倒序，几十条无所谓；数据一多，这个接口会同时变慢和变得不可读。补的时候要一起把「进行中 / 历史」拆成两个接口。

**暂离（`TEMP_LEFT`）只是预留状态。** 没有暂离、返回、超时释放这一整套，`requireBooked` 里那条分支走不到。留着它是因为表结构和枚举要一次想够，但功能本身没有实现。

**状态字符串存在三份。** Java 枚举、数据库 `chk_status` 约束、`ReservationMapper.xml` 里那句 `in ('BOOKED','CHECKED_IN')`。改任何状态名都要同步改三处，漏一处不报错、不提示。

**其余明确未做**：数据库迁移（Flyway 之类）、OpenAPI 接口文档、前端时段跟随房间开放时间、时间来源改为注入 `Clock`、签到窗口的 15/30 分钟从配置读而不是写在代码里。
