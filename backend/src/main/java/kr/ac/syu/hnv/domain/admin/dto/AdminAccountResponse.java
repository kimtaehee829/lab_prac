package kr.ac.syu.hnv.domain.admin.dto;

import kr.ac.syu.hnv.domain.admin.entity.AdminAccount;

public record AdminAccountResponse(String id, String loginId, String role, boolean requiresPasswordChange) {

    public static AdminAccountResponse from(AdminAccount account) {
        return new AdminAccountResponse(account.getId().toString(), account.getLoginId(), account.getRole(),
                account.isRequiresPasswordChange());
    }
}
