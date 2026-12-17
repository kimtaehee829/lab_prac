package kr.ac.syu.hnv.global.common;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

public record OrderRequest(@NotNull List<@NotNull @Valid Item> items) {
    public record Item(@NotNull @Pattern(regexp = "[1-9][0-9]*") String id,
                       @NotNull @PositiveOrZero Long version) { }
}
