package kr.ac.syu.hnv.global.exception;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/** 컨트롤러 밖(보안 필터)에서 같은 형식의 오류 응답을 쓴다. */
public final class ProblemWriter {

    private ProblemWriter() {
    }

    public static void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        String code = errorCode.name();
        response.setStatus(errorCode.getStatus());
        response.setContentType("application/problem+json");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("""
                {"type":"about:blank","title":"%s","status":%d,"code":"%s","detail":"%s"}"""
                .formatted(code, errorCode.getStatus(), code, code));
    }
}
