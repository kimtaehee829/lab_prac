package kr.ac.syu.hnv.global.security;

import java.io.Serializable;
import java.security.Principal;

/** 세션에 저장하는 로그인 정보. credentialVersion이 계정과 다르면 이전 비밀번호로 만든 세션이다. */
public record AdminPrincipal(long id, String loginId, long credentialVersion) implements Serializable, Principal {

    @Override
    public String getName() {
        return loginId;
    }
}
