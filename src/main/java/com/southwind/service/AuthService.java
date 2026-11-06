package com.southwind.service;

import com.southwind.vo.LoginVO;
import com.southwind.dto.LoginRequest;

public interface AuthService {

    LoginVO login(LoginRequest request);
}
