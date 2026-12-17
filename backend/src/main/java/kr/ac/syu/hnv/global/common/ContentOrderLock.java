package kr.ac.syu.hnv.global.common;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "content_order_lock")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ContentOrderLock {
    @Id
    private String catalogue;
}
