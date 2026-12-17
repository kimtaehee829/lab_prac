package kr.ac.syu.hnv.domain.auth.dto;

public record CsrfResponse(String token, String headerName) {
}
