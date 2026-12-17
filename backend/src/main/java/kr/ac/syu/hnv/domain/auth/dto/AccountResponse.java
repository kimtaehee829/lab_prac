package kr.ac.syu.hnv.domain.auth.dto;

import kr.ac.syu.hnv.domain.auth.entity.AdminAccount;

public record AccountResponse(String id, String loginId, String role, boolean requiresPasswordChange) {

    public static AccountResponse from(AdminAccount account) {
        return new AccountResponse(account.getId().toString(), account.getLoginId(), account.getRole(),
                account.isRequiresPasswordChange());
    }
}
