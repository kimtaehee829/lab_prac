package kr.ac.syu.hnv.domain.member.repository;

import kr.ac.syu.hnv.domain.member.entity.Member;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MemberRepository extends JpaRepository<Member, Long> {

    List<Member> findAllByDeletedAtIsNull();

    List<Member> findAllByDeletedAtIsNullAndPhotoId(Long photoId);
}
