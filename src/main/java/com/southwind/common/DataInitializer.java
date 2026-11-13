package com.southwind.common;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.southwind.entity.User;
import com.southwind.mapper.UserMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 本地开发的初始账号初始化，只在 dev 环境下生效。
 * 只在 user 表里没有 DEFAULT_USERNAME 这个用户名时插入一条，已有就什么都不做（重启不会重复插）。
 * 上线时用 --spring.profiles.active=prod 启动，这个类不会被加载。
 */
@Slf4j
@Component
@Profile("dev")
public class DataInitializer implements CommandLineRunner {

    private static final String DEFAULT_USERNAME = "student01";
    private static final String DEFAULT_PASSWORD = "123456";

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    public DataInitializer(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        User exist = userMapper.selectOne(
                new QueryWrapper<User>().eq("username", DEFAULT_USERNAME));
        if (exist != null) {
            return;
        }

        User user = new User();
        user.setUsername(DEFAULT_USERNAME);
        user.setPasswordHash(passwordEncoder.encode(DEFAULT_PASSWORD));
        user.setCreateTime(LocalDateTime.now());
        userMapper.insert(user);

        log.warn("已插入初始账号 {} / {} —— 仅用于本地开发，上线时用 prod profile 启动即可关闭",
                DEFAULT_USERNAME, DEFAULT_PASSWORD);
    }
}
