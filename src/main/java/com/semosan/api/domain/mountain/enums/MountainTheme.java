package com.semosan.api.domain.mountain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Comparator;

@Getter
@RequiredArgsConstructor
public enum MountainTheme {
    SUNRISE(1),
    SNOW(2);

    public static final Comparator<MountainTheme> BY_PRIORITY = Comparator.comparingInt(MountainTheme::getPriority);

    private final int priority;
}
