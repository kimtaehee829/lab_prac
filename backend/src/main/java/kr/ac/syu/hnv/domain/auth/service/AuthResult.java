package kr.ac.syu.hnv.domain.auth.service;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;
import kr.ac.syu.hnv.global.exception.ErrorCode;

/** 실패도 값으로 반환한다. 예외를 던지면 트랜잭션이 되돌아가 실패 횟수가 저장되지 않는다. */
public record AuthResult(AdminAccount account, ErrorCode error) {

    public static AuthResult success(AdminAccount account) {
        return new AuthResult(account, null);
    }

    public static AuthResult failure(ErrorCode error) {
        return new AuthResult(null, error);
    }

    public boolean isFailure() {
        return error != null;
    }
}
