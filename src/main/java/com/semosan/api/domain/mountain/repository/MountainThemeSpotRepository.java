package com.semosan.api.domain.mountain.repository;

import com.semosan.api.domain.mountain.entity.MountainThemeSpot;
import com.semosan.api.domain.mountain.enums.MountainTheme;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MountainThemeSpotRepository extends JpaRepository<MountainThemeSpot, Long> {

    @Query("SELECT s FROM MountainThemeSpot s WHERE s.theme IN :themes AND s.mountain.id IN :mountainIds")
    List<MountainThemeSpot> findByThemesAndMountainIds(
            @Param("themes") Collection<MountainTheme> themes,
            @Param("mountainIds") Collection<Long> mountainIds
    );
}
