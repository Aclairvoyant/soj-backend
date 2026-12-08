package com.sjdddd.sojbackend;

import com.sjdddd.sojbackend.common.BaseResponse;
import com.sjdddd.sojbackend.common.ErrorCode;
import com.sjdddd.sojbackend.common.ResultUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 后端核心契约与 Java 25 运行时基线冒烟测试（离线可运行）
 */
class MainApplicationTests {

    @Test
    void java25AndResponseContract() {
        assertTrue(Runtime.version().feature() >= 25, "Expected Java 25+ runtime");

        BaseResponse<String> ok = ResultUtils.success("hello");
        assertEquals(ErrorCode.SUCCESS.getCode(), ok.getCode());
        assertEquals(200, ok.getCode());
        assertEquals("hello", ok.getData());

        BaseResponse<?> err = ResultUtils.error(ErrorCode.NO_AUTH_ERROR, "无权限");
        assertEquals(ErrorCode.NO_AUTH_ERROR.getCode(), err.getCode());
        assertNull(err.getData());
    }
}
