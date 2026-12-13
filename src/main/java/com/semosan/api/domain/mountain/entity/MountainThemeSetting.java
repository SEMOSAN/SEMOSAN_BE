package com.semosan.api.domain.mountain.entity;

import com.semosan.api.common.base.BaseEntity;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Table(name = "mountain_theme_settings")
@Getter
@Entity
@Builder(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MountainThemeSetting extends BaseEntity {

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "theme", nullable = false, length = 20)
    private MountainTheme theme;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    public static MountainThemeSetting create(MountainTheme theme, boolean isActive) {
        return MountainThemeSetting.builder()
                .theme(theme)
                .isActive(isActive)
                .build();
    }

    public void updateActive(boolean isActive) {
        this.isActive = isActive;
    }
}
