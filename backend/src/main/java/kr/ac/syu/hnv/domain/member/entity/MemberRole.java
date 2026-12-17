package kr.ac.syu.hnv.domain.member.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 선언 순서가 화면 표시 순서다. */
@Getter
@RequiredArgsConstructor
public enum MemberRole {

    PROFESSOR("Faculty"),
    POSTDOC("Postdoctoral researchers"),
    PHD("PhD students"),
    MS("Master’s students"),
    INTEGRATED("Integrated MS/PhD students"),
    UNDERGRADUATE("Undergraduate researchers");

    private final String groupLabel;
}
