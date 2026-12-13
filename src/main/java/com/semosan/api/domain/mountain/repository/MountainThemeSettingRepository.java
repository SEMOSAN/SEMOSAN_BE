package com.semosan.api.domain.mountain.repository;

import com.semosan.api.domain.mountain.entity.MountainThemeSetting;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MountainThemeSettingRepository extends JpaRepository<MountainThemeSetting, MountainTheme> {

    List<MountainThemeSetting> findByIsActiveTrue();
}
