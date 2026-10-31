package com.southwind.common;

import lombok.Data;

@Data
public class Result<T> {
    private Integer code;
    private String msg;
    private T data;
    public static <T> Result<T> ok(T data) {
        Result<T> r=new Result<>();
        r.setCode(0);
        r.setMsg("ok");
        r.setData(data);
        return r;
    }
    public static <T> Result<T> fail(Integer code, String msg) {
        Result<T> r=new Result<>();
        r.setMsg(msg);
        r.setCode(code);
        return r;
    }
}
