package com.southwind.common;

import javax.servlet.http.HttpSession;

public final class SessionUtils {

    public static final String USER_ID = "userId";
    public static final String USERNAME = "username";

    private SessionUtils() {
    }

    public static Long currentUserId(HttpSession session) {
        Object value = session.getAttribute(USER_ID);
        if (value == null) {
            return null;
        }
        return ((Number) value).longValue();
    }
}
